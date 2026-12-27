package dev.cheonha.app.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.cheonha.app.CheonhaApp
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

private const val REPO = "HPotty36/cheonha"
private const val DAY = 24L * 60 * 60 * 1000

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val version: String, val url: String, val size: Long, val sha256: String) : UpdateState
    data class Downloading(val version: String, val percent: Int) : UpdateState
    data class Installing(val version: String) : UpdateState

    /** 이 앱이 APK 를 설치해도 된다는 허락을 아직 받지 못했다. */
    data class NeedPermission(val version: String) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** "0.2.10" 과 "0.2.9" 를 숫자로 견준다. */
fun newer(candidate: String, current: String): Boolean {
    val a = candidate.trim().removePrefix("v").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val b = current.trim().removePrefix("v").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

/**
 * GitHub 릴리스에서 새 APK 를 받아 설치한다.
 * 받은 파일은 릴리스에 적힌 크기와 SHA-256 이 맞을 때만 설치에 넘기고, 서명이 다른 APK 는 안드로이드가 거부한다.
 */
class Updater(private val ctx: Context) {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    val current: String = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    /** 디버그 빌드는 서명이 달라 릴리스 APK 를 덮어 설치할 수 없다. */
    val enabled: Boolean = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) == 0

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val prefs = ctx.getSharedPreferences("update", Context.MODE_PRIVATE)
    private var found: UpdateState.Available? = null

    private fun post(s: UpdateState) { main.post { state = s } }

    /** 하루에 한 번만, 실패해도 조용히 넘어간다. */
    fun checkQuietly() {
        if (!enabled || state != UpdateState.Idle) return
        if (System.currentTimeMillis() - prefs.getLong("last", 0L) < DAY) return
        check(manual = false)
    }

    fun check(manual: Boolean) {
        if (!enabled) { state = UpdateState.Failed("개발용 빌드에서는 업데이트를 받지 않습니다."); return }
        if (state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing) return
        state = UpdateState.Checking
        io.execute {
            val result = runCatching { fetchLatest() }
            prefs.edit().putLong("last", System.currentTimeMillis()).apply()
            val latest = result.getOrNull()
            when {
                result.isFailure -> post(if (manual) UpdateState.Failed("새 버전을 확인하지 못했습니다. 인터넷 연결을 확인하십시오.") else UpdateState.Idle)
                latest != null && newer(latest.version, current) -> { found = latest; post(latest) }
                else -> post(if (manual) UpdateState.Latest else UpdateState.Idle)
            }
        }
    }

    private fun fetchLatest(): UpdateState.Available? {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "cheonha-android")
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val version = json.getString("tag_name").removePrefix("v")
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val url = a.optString("browser_download_url")
                val digest = a.optString("digest")
                if (!a.optString("name").endsWith(".apk")) continue
                // 이 레포의 릴리스 주소이고, 대조할 해시가 있는 파일만 받는다.
                if (!url.startsWith("https://github.com/$REPO/releases/download/") || !digest.startsWith("sha256:")) continue
                return UpdateState.Available(version, url, a.getLong("size"), digest.removePrefix("sha256:").lowercase())
            }
            return null
        } finally {
            conn.disconnect()
        }
    }

    /** 안드로이드 8부터는 앱마다 '출처를 알 수 없는 앱 설치'를 따로 허용해야 한다. */
    private fun allowed(): Boolean = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun openPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(intent) }
    }

    /** 실패한 뒤 다시 한다. 받을 버전을 알고 있으면 바로 받고, 아니면 확인부터 한다. */
    fun retry() { if (found != null) install() else check(manual = true) }

    fun install() {
        val target = (state as? UpdateState.Available) ?: found ?: return
        if (state is UpdateState.Downloading) return
        if (!allowed()) { state = UpdateState.NeedPermission(target.version); return }
        state = UpdateState.Downloading(target.version, 0)
        io.execute {
            val file = File(ctx.cacheDir, "update.apk")
            val ok = runCatching { download(target, file) }
            if (ok.isFailure) {
                file.delete()
                post(UpdateState.Failed(ok.exceptionOrNull()?.message?.takeIf { it.startsWith("받은") } ?: "내려받지 못했습니다. 잠시 뒤에 다시 해 보십시오."))
                return@execute
            }
            post(UpdateState.Installing(target.version))
            runCatching { commit(file) }.onFailure { post(UpdateState.Failed("설치를 시작하지 못했습니다.")) }
        }
    }

    private fun download(target: UpdateState.Available, file: File) {
        val conn = URL(target.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", "cheonha-android")
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var shown = -1
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        if (done > target.size) error("받은 파일이 릴리스에 적힌 것보다 큽니다.")
                        val pct = (done * 100 / maxOf(1L, target.size)).toInt()
                        if (pct != shown) { shown = pct; post(UpdateState.Downloading(target.version, pct)) }
                    }
                }
            }
            val hash = md.digest().joinToString("") { "%02x".format(it) }
            if (done != target.size || hash != target.sha256) error("받은 파일이 릴리스에 올라온 것과 다릅니다. 설치하지 않았습니다.")
        } finally {
            conn.disconnect()
        }
    }

    private fun commit(file: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(file.length())
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val intent = Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName)
            session.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
        file.delete()
    }

    fun onInstallResult(ok: Boolean, cancelled: Boolean) {
        main.post {
            state = when {
                ok -> UpdateState.Idle
                cancelled -> found ?: UpdateState.Idle
                else -> UpdateState.Failed("설치하지 못했습니다. 저장 공간을 확인하고 다시 해 보십시오.")
            }
        }
    }
}

/** 설치 세션의 진행 상황을 받는다. 확인 화면이 필요하면 띄운다. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as? CheonhaApp)?.updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { updater?.onInstallResult(ok = false, cancelled = false) }
            }
            PackageInstaller.STATUS_SUCCESS -> updater?.onInstallResult(ok = true, cancelled = false)
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater?.onInstallResult(ok = false, cancelled = true)
            else -> updater?.onInstallResult(ok = false, cancelled = false)
        }
    }
}
