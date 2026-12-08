package pl.cashshare.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.cashshare.BuildConfigInfo
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val apkUrl: String, val pageUrl: String)

/** Checks the GitHub Releases of the app's repository for a newer version. */
object Updates {
    const val REPO = "Novicek000/cash-share"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases/latest"
    private const val PREFS = "updates"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_VERSION = "version"
    private const val KEY_APK = "apk"
    private const val KEY_PAGE = "page"
    private const val KEY_NOTIFIED = "notified"
    private const val DAY = 24L * 60 * 60 * 1000

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    val available: StateFlow<UpdateInfo?> = _available.asStateFlow()

    /** Loads the last known result (no network). */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val v = prefs.getString(KEY_VERSION, null)
        val current = BuildConfigInfo.versionName(context)
        _available.value = if (v != null && isNewer(v, current)) {
            UpdateInfo(v, prefs.getString(KEY_APK, null) ?: RELEASES_PAGE, prefs.getString(KEY_PAGE, null) ?: RELEASES_PAGE)
        } else null
    }

    /** Checks at most once a day unless [force]. Returns the available update, if any. */
    suspend fun check(context: Context, force: Boolean = false): UpdateInfo? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(KEY_LAST_CHECK, 0) < DAY) {
            load(context)
            return@withContext _available.value
        }
        val info = runCatching { fetchLatest() }.getOrNull()
        val edit = prefs.edit().putLong(KEY_LAST_CHECK, now)
        if (info != null) {
            edit.putString(KEY_VERSION, info.version).putString(KEY_APK, info.apkUrl).putString(KEY_PAGE, info.pageUrl)
        }
        edit.apply()
        load(context)
        _available.value
    }

    /** Returns true the first time it is called for a given version (to notify only once). */
    fun shouldNotify(context: Context, version: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_NOTIFIED, null) == version) return false
        prefs.edit().putString(KEY_NOTIFIED, version).apply()
        return true
    }

    private fun fetchLatest(): UpdateInfo? {
        val conn = (URL(API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "CashShare-Android")
        }
        try {
            if (conn.responseCode != 200) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = Json.parseToJsonElement(text).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.content ?: return null
            val page = obj["html_url"]?.jsonPrimitive?.content ?: RELEASES_PAGE
            val apk = (obj["assets"] as? JsonArray)?.jsonArray
                ?.map { it as JsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
                ?.get("browser_download_url")?.jsonPrimitive?.content
            return UpdateInfo(tag.removePrefix("v"), apk ?: page, page)
        } finally {
            conn.disconnect()
        }
    }

    /** Compares dotted version strings, e.g. "1.0.10" > "1.0.9". */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
