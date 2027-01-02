package com.example.deltaai

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * Versioned, dependency-free serialization for OCR page snapshots.
 * The hex payload can be stored by the caller in a file or database without Android APIs.
 */
object TradingPageSnapshotCodec {
    private const val MAGIC = 0x44414950 // "DAIP"
    private const val VERSION = 1
    private const val MAX_COLLECTION_SIZE = 10_000
    private const val MAX_STRING_BYTES = 1_048_576
    private const val MAX_PAYLOAD_BYTES = 16 * 1_048_576

    fun encode(snapshot: TradingPageSnapshot): String {
        require(snapshot.textLines.size in 0..MAX_COLLECTION_SIZE) { "页面文字行数超出限制" }
        require(snapshot.candidates.size in 0..MAX_COLLECTION_SIZE) { "页面数字候选数量超出限制" }
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            writeString(out, snapshot.sessionId)
            out.writeLong(snapshot.capturedAtMs)
            out.writeInt(snapshot.textLines.size)
            snapshot.textLines.forEach { writeString(out, it) }
            out.writeInt(snapshot.candidates.size)
            snapshot.candidates.forEach { candidate ->
                out.writeLong(candidate.value)
                out.writeFloat(candidate.confidence)
                writeString(out, candidate.sourceLine)
                writeNullableInt(out, candidate.left)
                writeNullableInt(out, candidate.top)
                writeNullableInt(out, candidate.right)
                writeNullableInt(out, candidate.bottom)
            }
        }
        val encodedBytes = bytes.toByteArray()
        require(encodedBytes.size <= MAX_PAYLOAD_BYTES) { "页面快照过大" }
        return encodedBytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun decode(payload: String): TradingPageSnapshot {
        require(payload.length % 2 == 0) { "页面快照编码长度无效" }
        require(payload.length / 2 <= MAX_PAYLOAD_BYTES) { "页面快照过大" }
        val bytes = ByteArray(payload.length / 2) { index ->
            val pair = payload.substring(index * 2, index * 2 + 2)
            pair.toIntOrNull(16)?.toByte() ?: throw IllegalArgumentException("页面快照包含非法十六进制字符")
        }
        return DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC) { "页面快照标识不匹配" }
            require(input.readInt() == VERSION) { "不支持的页面快照版本" }
            val sessionId = readString(input)
            val capturedAtMs = input.readLong()
            val lineCount = readCount(input)
            val lines = List(lineCount) { readString(input) }
            val candidateCount = readCount(input)
            val candidates = List(candidateCount) {
                OcrPriceCandidate(
                    value = input.readLong(),
                    confidence = input.readFloat(),
                    sourceLine = readString(input),
                    left = readNullableInt(input),
                    top = readNullableInt(input),
                    right = readNullableInt(input),
                    bottom = readNullableInt(input)
                )
            }
            require(input.available() == 0) { "页面快照存在多余数据" }
            TradingPageSnapshot(sessionId, capturedAtMs, lines, candidates)
        }
    }

    private fun readCount(input: DataInputStream): Int =
        input.readInt().also { require(it in 0..MAX_COLLECTION_SIZE) { "页面快照项目数量无效" } }

    private fun writeString(out: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_STRING_BYTES) { "页面文字过长" }
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun readString(input: DataInputStream): String {
        val size = input.readInt()
        require(size in 0..MAX_STRING_BYTES && size <= input.available()) { "页面文字长度无效" }
        val bytes = ByteArray(size)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun writeNullableInt(out: DataOutputStream, value: Int?) {
        out.writeBoolean(value != null)
        if (value != null) out.writeInt(value)
    }

    private fun readNullableInt(input: DataInputStream): Int? =
        if (input.readBoolean()) input.readInt() else null
}
