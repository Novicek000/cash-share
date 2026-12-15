package pl.cashshare.util

import android.content.Context
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.cashshare.BuildConfigInfo
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val apkUrl: String, val pageUrl: String, val notes: String = "")

/** Where the in-app update is: shown on the full-screen update page. */
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    /** [progress] is 0..1, or null while the size is unknown. */
    data class Downloading(val progress: Float?) : UpdateStatus
    data object Installing : UpdateStatus
    /** The system needs the user to confirm the install; the page starts [intent]. */
    data class NeedsConfirmation(val intent: Intent) : UpdateStatus
    data object Failed : UpdateStatus
}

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
    private const val KEY_NOTES = "notes"
    private const val DAY = 24L * 60 * 60 * 1000

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    val available: StateFlow<UpdateInfo?> = _available.asStateFlow()

    /** The downloaded APK of [available], once ready. */
    private val _downloaded = MutableStateFlow<File?>(null)
    val downloaded: StateFlow<File?> = _downloaded.asStateFlow()

    private val _downloading = MutableStateFlow(false)
    val downloading: StateFlow<Boolean> = _downloading.asStateFlow()

    private const val KEY_AUTO_OPENED = "auto_opened"
    const val ACTION_INSTALL_STATUS = "pl.cashshare.action.INSTALL_STATUS"

    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    /** Whether the full-screen update page is open. */
    private val _screen = MutableStateFlow(false)
    val screen: StateFlow<Boolean> = _screen.asStateFlow()

    fun openScreen() { _screen.value = true }

    fun closeScreen() {
        _screen.value = false
        val st = _status.value
        if (st is UpdateStatus.Failed || st is UpdateStatus.NeedsConfirmation) _status.value = UpdateStatus.Idle
    }

    fun setStatus(status: UpdateStatus) { _status.value = status }

    /**
     * Downloads (with progress) and installs [info] via PackageInstaller, falling back to the
     * system installer intent. The status is reported through [status].
     */
    suspend fun downloadAndInstall(context: Context, info: UpdateInfo) {
        val st = _status.value
        if (st is UpdateStatus.Downloading || st is UpdateStatus.Installing) return
        _status.value = UpdateStatus.Downloading(null)
        val apk = download(context, info)
        if (apk == null) {
            _status.value = UpdateStatus.Failed
            return
        }
        _status.value = UpdateStatus.Installing
        val ok = withContext(Dispatchers.IO) { runCatching { installSession(context, apk) }.isSuccess }
        if (!ok) {
            if (install(context, apk)) _status.value = UpdateStatus.Idle else _status.value = UpdateStatus.Failed
        }
    }

    private fun installSession(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val intent = Intent(context, InstallReceiver::class.java).setAction(ACTION_INSTALL_STATUS)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    /** Release notes in the user's language: the "## <lang>" section, else "## en", else all of it. */
    fun notesFor(body: String, language: String = java.util.Locale.getDefault().language): List<String> {
        val sections = mutableMapOf<String, MutableList<String>>()
        var current: String? = null
        val loose = mutableListOf<String>()
        body.lines().forEach { raw ->
            val line = raw.trim()
            val header = Regex("^##\\s+([a-zA-Z]{2})\\s*$").find(line)
            when {
                header != null -> { current = header.groupValues[1].lowercase(); sections.getOrPut(current!!) { mutableListOf() } }
                line.isEmpty() || line.startsWith("#") || line.startsWith("<!--") -> Unit
                current != null -> sections.getValue(current!!).add(clean(line))
                else -> loose.add(clean(line))
            }
        }
        return (sections[language] ?: sections["en"] ?: loose.filterNot { it.startsWith("Full Changelog") })
            .filter { it.isNotBlank() }
    }

    private fun clean(line: String): String = line
        .removePrefix("- ").removePrefix("* ").removePrefix("• ")
        .replace(Regex("\\s+by @\\S+ in https://\\S+"), "")
        .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
        .replace(Regex("\\[(.+?)]\\(.+?\\)"), "$1")
        .trim()

    private fun apkFile(context: Context, version: String) =
        File(File(context.cacheDir, "updates"), "CashShare-$version.apk")

    /** Downloads the APK of [info] into the cache (once). Returns the file or null on failure. */
    private val downloadLock = kotlinx.coroutines.sync.Mutex()

    suspend fun download(context: Context, info: UpdateInfo): File? = downloadLock.withLock { downloadLocked(context, info) }

    private suspend fun downloadLocked(context: Context, info: UpdateInfo): File? = withContext(Dispatchers.IO) {
        val target = apkFile(context, info.version)
        if (target.exists() && target.length() > 0) {
            _downloaded.value = target
            return@withContext target
        }
        if (!info.apkUrl.endsWith(".apk")) return@withContext null
        _downloading.value = true
        try {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".part")
            var url = URL(info.apkUrl)
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "CashShare-Android")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirects < 5) {
                    val loc = conn.getHeaderField("Location") ?: break
                    conn.disconnect()
                    url = URL(url, loc)
                    redirects++
                    continue
                }
                break
            }
            try {
                if (conn.responseCode != 200) return@withContext null
                val length = conn.contentLengthLong
                conn.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var lastShown = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (length > 0) {
                                val pct = (done * 100 / length).toInt()
                                if (pct != lastShown) {
                                    lastShown = pct
                                    if (_status.value is UpdateStatus.Downloading) {
                                        _status.value = UpdateStatus.Downloading(done.toFloat() / length)
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (!tmp.renameTo(target)) return@withContext null
            _downloaded.value = target
            target
        } catch (_: Exception) {
            null
        } finally {
            _downloading.value = false
        }
    }

    /** Intent that opens the system installer for [apk]. */
    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Opens the installer; returns false if it could not be started. */
    fun install(context: Context, apk: File): Boolean = runCatching {
        context.startActivity(installIntent(context, apk))
    }.isSuccess

    /** True the first time it is called for [version] on a given day (to auto-open the installer at most daily). */
    fun shouldAutoOpen(context: Context, version: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = version + "@" + java.time.LocalDate.now()
        if (prefs.getString(KEY_AUTO_OPENED, null) == key) return false
        prefs.edit().putString(KEY_AUTO_OPENED, key).apply()
        return true
    }

    /** Loads the last known result (no network). */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val v = prefs.getString(KEY_VERSION, null)
        val current = BuildConfigInfo.versionName(context)
        _available.value = if (v != null && isNewer(v, current)) {
            UpdateInfo(
                v,
                prefs.getString(KEY_APK, null) ?: RELEASES_PAGE,
                prefs.getString(KEY_PAGE, null) ?: RELEASES_PAGE,
                prefs.getString(KEY_NOTES, null).orEmpty(),
            )
        } else null
        val avail = _available.value
        val file = avail?.let { apkFile(context, it.version) }
        _downloaded.value = file?.takeIf { it.exists() && it.length() > 0 }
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
                .putString(KEY_NOTES, info.notes)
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
            val body = (obj["body"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
            return UpdateInfo(tag.removePrefix("v"), apk ?: page, page, body)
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
