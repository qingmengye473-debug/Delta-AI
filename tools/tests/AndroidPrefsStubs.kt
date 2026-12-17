package android.content

class Context {
    val applicationContext: Context get() = this
    @Suppress("UNUSED_PARAMETER") fun getSharedPreferences(name: String, mode: Int): SharedPreferences = FakeStore.stores.getOrPut(name) { FakeSharedPreferences() }
    companion object { const val MODE_PRIVATE = 0 }
}

interface SharedPreferences {
    fun getString(key: String, default: String?): String?
    fun getLong(key: String, default: Long): Long
    fun getInt(key: String, default: Int): Int
    fun contains(key: String): Boolean
    fun edit(): Editor
    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putLong(key: String, value: Long): Editor
        fun putInt(key: String, value: Int): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun apply()
    }
}
private object FakeStore { val stores = mutableMapOf<String, FakeSharedPreferences>() }
private class FakeSharedPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any>()
    override fun getString(key: String, default: String?): String? = values[key] as? String ?: default
    override fun getLong(key: String, default: Long): Long = values[key] as? Long ?: default
    override fun getInt(key: String, default: Int): Int = values[key] as? Int ?: default
    override fun contains(key: String): Boolean = values.containsKey(key)
    override fun edit(): SharedPreferences.Editor = FakeEditor(values)
    private class FakeEditor(private val values: MutableMap<String, Any>) : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()
        private var clear = false
        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putLong(key: String, value: Long) = apply { changes[key] = value }
        override fun putInt(key: String, value: Int) = apply { changes[key] = value }
        override fun remove(key: String) = apply { changes[key] = null }
        override fun clear() = apply { clear = true; changes.clear() }
        override fun apply() { if (clear) values.clear(); changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value } }
    }
}
