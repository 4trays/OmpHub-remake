package id.omphub

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class NotifType { SUCCESS, ERROR, UPDATE, INFO }

data class AppNotif(
    val type: NotifType,
    val title: String,
    val message: String,
    val time: Long,
    val read: Boolean,
    val url: String?,
    val version: String? = null
)

object NotifCenter {
    const val LATEST_RELEASE_API = "https://api.github.com/repos/4trays/OmpHub-remake/releases/latest"
    private const val PREF = "omphub_notif"
    private const val MAX = 50
    private const val CHECK_INTERVAL_MS = 60 * 60 * 1000L

    val items = mutableStateOf<List<AppNotif>>(emptyList())
    val latest = mutableStateOf<String?>(null)
    private var loaded = false
    private val sp get() = Env.ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    @Synchronized
    fun load() {
        if (loaded) return
        loaded = true
        latest.value = sp.getString("latestTag", null)
        val raw = sp.getString("items", null) ?: return
        items.value = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AppNotif(
                    type = runCatching { NotifType.valueOf(o.getString("type")) }.getOrDefault(NotifType.INFO),
                    title = o.getString("title"),
                    message = o.optString("message"),
                    time = o.getLong("time"),
                    read = o.optBoolean("read"),
                    url = o.optString("url").ifBlank { null },
                    version = o.optString("version").ifBlank { null }
                        ?: o.optString("title").substringAfterLast("v", "").ifBlank { null }
                )
            }
        }.getOrDefault(emptyList())
        pruneUpdates()
    }

    private fun pruneUpdates() {
        val kept = items.value.filterNot { n ->
            n.type == NotifType.UPDATE && (n.version == null || !isNewer(n.version, BuildConfig.VERSION_NAME))
        }
        if (kept.size != items.value.size) {
            items.value = kept
            persist()
        }
    }

    private fun persist() {
        val arr = JSONArray()
        items.value.forEach { n ->
            arr.put(
                JSONObject()
                    .put("type", n.type.name)
                    .put("title", n.title)
                    .put("message", n.message)
                    .put("time", n.time)
                    .put("read", n.read)
                    .put("url", n.url ?: "")
                    .put("version", n.version ?: "")
            )
        }
        sp.edit().putString("items", arr.toString()).apply()
    }

    @Synchronized
    fun add(type: NotifType, title: String, message: String, url: String? = null, version: String? = null) {
        load()
        items.value = (listOf(AppNotif(type, title, message, System.currentTimeMillis(), false, url, version)) + items.value).take(MAX)
        persist()
    }

    @Synchronized
    fun markAllRead() {
        load()
        if (items.value.none { !it.read }) return
        items.value = items.value.map { it.copy(read = true) }
        persist()
    }

    @Synchronized
    fun clear() {
        load()
        items.value = items.value.filter { it.type == NotifType.UPDATE }
        persist()
    }

    fun checkUpdate() {
        load()
        val now = System.currentTimeMillis()
        if (now - sp.getLong("lastCheck", 0L) < CHECK_INTERVAL_MS) return
        val body = runCatching { fetch() }.getOrNull() ?: return
        sp.edit().putLong("lastCheck", now).apply()
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return
        val tag = json.optString("tag_name").removePrefix("v").removePrefix("V")
        if (tag.isBlank()) return
        sp.edit().putString("latestTag", tag).apply()
        latest.value = tag
        if (!isNewer(tag, BuildConfig.VERSION_NAME)) return
        if (sp.getString("notifiedTag", "") == tag) return
        sp.edit().putString("notifiedTag", tag).apply()
        val title = json.optString("name").trim().ifBlank { "Update tersedia" }
        val notes = cleanNotes(json.optString("body"))
        add(
            NotifType.UPDATE,
            title,
            notes.ifBlank { "Versi terpasang ${BuildConfig.VERSION_NAME}. Ketuk untuk membuka halaman rilis." },
            json.optString("html_url").ifBlank { null },
            tag
        )
    }

    private fun fetch(): String? {
        val c = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "OmpHub")
            if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            c.disconnect()
        }
    }

    private fun cleanNotes(raw: String): String =
        raw.replace("\r", "").lines()
            .joinToString("\n") { it.trimEnd().replace(Regex("^#{1,6}\\s*"), "").replace("**", "").replace("`", "") }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .take(1500)

    fun isNewer(a: String, b: String): Boolean {
        val x = a.split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val y = b.split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }
}
