package com.example.deltaai

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Locale


/** OCR/scan input. Prices are nullable until a scan has a usable value. */
data class PriceScanObservation(
    val itemName: String,
    val matchKey: String? = null,
    val referencePrice: Long? = null,
    val marketPrice: Long? = null,
    val source: String = "screen_ocr",
    val confidence: Float = 1.0f,
    val observedAtMs: Long = System.currentTimeMillis(),
    val scanSessionId: String? = null,
    val note: String? = null
)

data class PriceMemoryItem(
    val id: Long,
    val itemName: String,
    val matchKey: String,
    val referencePrice: Long?,
    val referenceIsManual: Boolean,
    val latestMarketPrice: Long?,
    val updatedAtMs: Long,
    val source: String,
    val scanCount: Long,
    val lastConfidence: Float,
    val stabilityPercent: Int?,
    val stabilitySamples: Int,
    val historyCount: Int = 0
)

data class PriceHistoryRecord(
    val id: Long,
    val referencePrice: Long?,
    val marketPrice: Long?,
    val observedAtMs: Long,
    val source: String,
    val confidence: Float,
    val scanSessionId: String?,
    val isManual: Boolean,
    val note: String?
)

/** Local-only SQLite store. It performs no network calls and never invents missing prices. */
class PriceMemoryDb(context: Context) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {
    private val appContext = context.applicationContext
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        appContext.assets.open("price_memory_schema.sql").bufferedReader().use { reader ->
            reader.readText().split(';').map(String::trim).filter(String::isNotEmpty).forEach(db::execSQL)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Deliberately fail closed rather than erase local price history. Future upgrades must migrate.
        throw IllegalStateException("No safe migration defined from DB $oldVersion to $newVersion")
    }

    companion object {
        private const val DATABASE_NAME = "delta_ai_price_memory.db"
        private const val DATABASE_VERSION = 1
    }
}


class PriceMemoryRepository(context: Context) {
    private val helper = PriceMemoryDb(context.applicationContext)



    /**
     * Adds one scan record. Low-confidence OCR is kept in history but is not promoted to
     * the latest/reference price. A manually corrected reference price is never replaced
     * by subsequent scans.
     */
    fun recordScan(input: PriceScanObservation): Long {
        val name = input.itemName.trim()
        require(name.isNotEmpty()) { "物品名称不能为空" }
        require(input.referencePrice != null || input.marketPrice != null) { "参考价和交易行价不能同时为空" }
        validatePrice(input.referencePrice)
        validatePrice(input.marketPrice)
        require(input.confidence.isFinite() && input.confidence in 0f..1f) { "置信度必须为 0 到 1" }
        val key = normalizeMatchKey(input.matchKey?.takeIf { it.isNotBlank() } ?: name)
        require(key.isNotEmpty()) { "匹配键不能为空" }
        val source = input.source.trim().ifEmpty { "unknown" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val existing = findByMatchKey(db, key)
            val itemId: Long
            if (existing == null) {
                val values = ContentValues().apply {
                    put("item_name", name)
                    put("match_key", key)
                    putNullableLong("reference_price", input.referencePrice.takeIf { input.confidence >= REFERENCE_CONFIDENCE })
                    put("reference_is_manual", 0.toInt())
                    putNullableLong("latest_market_price", input.marketPrice.takeIf { input.confidence >= LATEST_CONFIDENCE })
                    put("updated_at_ms", input.observedAtMs)
                    put("source", source)
                    put("scan_count", 1.toInt())
                    put("last_confidence", input.confidence)
                    put("created_at_ms", input.observedAtMs)
                }
                itemId = db.insertOrThrow("price_items", null, values)
            } else {
                itemId = existing.id
                val canUpdateReference = !existing.referenceIsManual && input.referencePrice != null && input.confidence >= REFERENCE_CONFIDENCE
                val canUpdateMarket = input.marketPrice != null && input.confidence >= LATEST_CONFIDENCE
                db.execSQL(
                    "UPDATE price_items SET item_name=?, updated_at_ms=?, source=?, scan_count=scan_count+1, last_confidence=? WHERE id=?",
                    arrayOf(name, input.observedAtMs, source, input.confidence, itemId)
                )
                if (canUpdateReference) {
                    db.execSQL("UPDATE price_items SET reference_price=? WHERE id=?", arrayOf(input.referencePrice, itemId))
                }
                if (canUpdateMarket) {
                    db.execSQL("UPDATE price_items SET latest_market_price=? WHERE id=?", arrayOf(input.marketPrice, itemId))
                }
            }
            insertObservation(db, itemId, input.referencePrice, input.marketPrice, input.observedAtMs, source,
                input.confidence, input.scanSessionId, manual = false, input.note)
            db.setTransactionSuccessful()
            return itemId
        } finally {
            db.endTransaction()
        }
    }


    /** Manual reference-price edit; scan OCR cannot overwrite this until reset to non-manual. */
    fun setReferencePrice(itemId: Long, price: Long?, note: String? = null) {
        validatePrice(price)
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            requireItemExists(db, itemId)
            db.execSQL("UPDATE price_items SET reference_price=?, reference_is_manual=?, updated_at_ms=?, source='manual' WHERE id=?",
                arrayOf(price, if (price == null) 0 else 1, now, itemId))
            insertObservation(db, itemId, price, null, now, "manual", 1f, null, manual = true, note ?: "手动修改参考价")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    /** Manual correction of the latest market price. The original scan remains in history. */
    fun correctLatestMarketPrice(itemId: Long, price: Long, note: String? = null) {
        validatePrice(price)
        require(price >= 0) { "价格不能为负数" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            requireItemExists(db, itemId)
            db.execSQL("UPDATE price_items SET latest_market_price=?, updated_at_ms=?, source='manual', last_confidence=1.0 WHERE id=?",
                arrayOf(price, now, itemId))
            insertObservation(db, itemId, null, price, now, "manual", 1f, null, manual = true, note ?: "手动修正交易行价")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    /** Rename or refine a matching key. Duplicate keys are rejected to avoid merging histories silently. */
    fun updateItemIdentity(itemId: Long, newName: String, newMatchKey: String? = null) {
        val name = newName.trim()
        require(name.isNotEmpty()) { "物品名称不能为空" }
        val key = normalizeMatchKey(newMatchKey?.takeIf { it.isNotBlank() } ?: name)
        val db = helper.writableDatabase
        val values = ContentValues().apply { put("item_name", name); put("match_key", key); put("updated_at_ms", System.currentTimeMillis()) }
        try {
            val rows = db.update("price_items", values, "id=?", arrayOf(itemId.toString()))
            if (rows == 0) throw IllegalArgumentException("物品不存在")
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            throw IllegalArgumentException("匹配键已被另一个物品使用，未合并历史记录", e)
        }
    }


    fun getItem(itemId: Long): PriceMemoryItem? = helper.readableDatabase.use { db ->
        db.query("price_items", null, "id=?", arrayOf(itemId.toString()), null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) null else itemFromCursor(db, cursor)
        }
    }


    fun listItems(searchText: String? = null): List<PriceMemoryItem> = helper.readableDatabase.use { db ->
        val q = searchText?.trim().orEmpty()
        val cursor = if (q.isEmpty()) {
            db.query("price_items", null, null, null, null, null, "updated_at_ms DESC, id DESC")
        } else {
            db.query("price_items", null, "instr(lower(item_name), lower(?)) > 0 OR instr(lower(match_key), lower(?)) > 0",
                arrayOf(q, q), null, null, "updated_at_ms DESC, id DESC")
        }
        cursor.use { c ->
            val items = mutableListOf<PriceMemoryItem>()
            while (c.moveToNext()) items.add(itemFromCursor(db, c))
            items
        }
    }


    /** Creates a consistent CSV snapshot in memory; caller decides whether and where to save it. */
    fun exportCsv(): String {
        val items = listItems()
        val histories = items.associate { item -> item.id to history(item.id, 1000) }
        return PriceMemoryCsvExporter.export(items, histories)
    }


    fun history(itemId: Long, limit: Int = 100): List<PriceHistoryRecord> = helper.readableDatabase.use { db ->
        db.query("price_observations", null, "item_id=?", arrayOf(itemId.toString()), null, null,
            "observed_at_ms DESC, id DESC", limit.coerceIn(1, 1000).toString()).use { c ->
            val records = mutableListOf<PriceHistoryRecord>()
            while (c.moveToNext()) {
                records.add(PriceHistoryRecord(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    referencePrice = c.nullableLong("observed_reference_price"),
                    marketPrice = c.nullableLong("observed_market_price"),
                    observedAtMs = c.getLong(c.getColumnIndexOrThrow("observed_at_ms")),
                    source = c.getString(c.getColumnIndexOrThrow("source")),
                    confidence = c.getFloat(c.getColumnIndexOrThrow("confidence")),
                    scanSessionId = c.getString(c.getColumnIndexOrThrow("scan_session_id")),
                    isManual = c.getInt(c.getColumnIndexOrThrow("is_manual")) != 0,
                    note = c.getString(c.getColumnIndexOrThrow("note"))
                ))
            }
            records
        }
    }


    fun deleteItem(itemId: Long) {
        helper.writableDatabase.delete("price_items", "id=?", arrayOf(itemId.toString()))
        // Observation history is removed by the database foreign-key cascade.
    }


    fun close() = helper.close()


    private fun itemFromCursor(db: SQLiteDatabase, c: Cursor): PriceMemoryItem {
        val id = c.getLong(c.getColumnIndexOrThrow("id"))
        val stability = stabilityFor(db, id)
        return PriceMemoryItem(
            id = id,
            itemName = c.getString(c.getColumnIndexOrThrow("item_name")),
            matchKey = c.getString(c.getColumnIndexOrThrow("match_key")),
            referencePrice = c.nullableLong("reference_price"),
            referenceIsManual = c.getInt(c.getColumnIndexOrThrow("reference_is_manual")) != 0,
            latestMarketPrice = c.nullableLong("latest_market_price"),
            updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at_ms")),
            source = c.getString(c.getColumnIndexOrThrow("source")),
            scanCount = c.getLong(c.getColumnIndexOrThrow("scan_count")),
            lastConfidence = c.getFloat(c.getColumnIndexOrThrow("last_confidence")),
            stabilityPercent = stability.first,
            stabilitySamples = stability.second,
            historyCount = historyCountFor(db, id)
        )
    }


    private fun historyCountFor(db: SQLiteDatabase, itemId: Long): Int = db.rawQuery(
        "SELECT COUNT(*) FROM price_observations WHERE item_id=?",
        arrayOf(itemId.toString())
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }


    /** Stability is the modal-price share of the latest five valid market observations. */
    private fun stabilityFor(db: SQLiteDatabase, itemId: Long): Pair<Int?, Int> {
        val values = db.rawQuery(
            "SELECT observed_market_price FROM price_observations WHERE item_id=? AND observed_market_price IS NOT NULL ORDER BY observed_at_ms DESC, id DESC LIMIT 5",
            arrayOf(itemId.toString())
        ).use { c ->
            val samples = mutableListOf<Long>()
            while (c.moveToNext()) samples.add(c.getLong(0))
            samples
        }
        if (values.size < 2) return null to values.size
        val modeCount = values.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
        return ((modeCount * 100) / values.size) to values.size
    }


    private fun findByMatchKey(db: SQLiteDatabase, key: String): PriceMemoryItem? =
        db.query("price_items", null, "match_key=?", arrayOf(key), null, null, null).use { c ->
            if (!c.moveToFirst()) null else itemFromCursor(db, c)
        }


    private fun insertObservation(
        db: SQLiteDatabase, itemId: Long, referencePrice: Long?, marketPrice: Long?, atMs: Long,
        source: String, confidence: Float, sessionId: String?, manual: Boolean, note: String?
    ) {
        val values = ContentValues().apply {
            put("item_id", itemId)
            putNullableLong("observed_reference_price", referencePrice)
            putNullableLong("observed_market_price", marketPrice)
            put("observed_at_ms", atMs)
            put("source", source)
            put("confidence", confidence)
            putNullableString("scan_session_id", sessionId)
            put("is_manual", (if (manual) 1 else 0).toInt())
            putNullableString("note", note)
        }
        db.insertOrThrow("price_observations", null, values)
    }


    private fun requireItemExists(db: SQLiteDatabase, itemId: Long) {
        db.rawQuery("SELECT 1 FROM price_items WHERE id=?", arrayOf(itemId.toString())).use { c ->
            if (!c.moveToFirst()) throw IllegalArgumentException("物品不存在")
        }
    }

    private fun validatePrice(price: Long?) {
        require(price == null || price >= 0) { "价格不能为负数" }
    }

    private fun normalizeMatchKey(name: String): String = name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    private fun ContentValues.putNullableLong(key: String, value: Long?) { if (value == null) putNull(key) else put(key, value) }
    private fun ContentValues.putNullableString(key: String, value: String?) { if (value == null) putNull(key) else put(key, value) }
    private fun Cursor.nullableLong(key: String): Long? { val index = getColumnIndexOrThrow(key); return if (isNull(index)) null else getLong(index) }

    companion object {
        private const val LATEST_CONFIDENCE = 0.65f
        private const val REFERENCE_CONFIDENCE = 0.80f
    }
}
