package com.example.blockunknowncalls

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Atualização do app pelos Releases do GitHub: procura versão nova, baixa o APK,
 * confere o SHA-256 e entrega ao instalador do Android (que só aceita APK
 * assinado com a mesma chave). O estado só muda na thread principal.
 */
object Updater {
    enum class State { IDLE, CHECKING, UP_TO_DATE, DOWNLOADING, READY, INSTALLING, ERROR }

    private const val REPO = "luizotcunha/BlockUnknown-Calls"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val DOWNLOADS = "https://github.com/$REPO/releases/download/"
    private const val ACTION_RESULT = "com.example.blockunknowncalls.INSTALL_RESULT"
    private const val CHECK_INTERVAL = 6 * 3_600_000L // o GitHub limita consultas por hora

    var state = State.IDLE
        private set
    var newVersion: String? = null
        private set
    /** Mensagem da última falha de instalação, se houver. */
    var installError: String? = null
        private set
    var listener: (() -> Unit)? = null

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var lastCheck: Long? = null
    private var receiverRegistered = false

    fun installedVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** [force]: pedido do usuário, ignora o intervalo entre verificações. */
    fun check(context: Context, force: Boolean = false) {
        if (state !in setOf(State.IDLE, State.UP_TO_DATE, State.ERROR)) return
        val now = SystemClock.elapsedRealtime()
        if (!force && lastCheck?.let { now - it < CHECK_INTERVAL } == true) return

        val app = context.applicationContext
        installError = null
        update(State.CHECKING)
        worker.execute {
            val file = apkFile(app)
            try {
                val json = open(LATEST) { it.bufferedReader().readText() }
                val release = Release.newerThan(installedVersion(app), json)
                if (release == null) {
                    file.delete() // sobra de uma atualização já instalada
                } else {
                    main.post { newVersion = release.version; update(State.DOWNLOADING) }
                    download(release, file)
                }
                main.post {
                    lastCheck = now
                    update(if (release == null) State.UP_TO_DATE else State.READY)
                }
            } catch (e: Exception) {
                // Sem internet é normal: tenta de novo na próxima abertura.
                main.post { update(State.ERROR) }
            }
        }
    }

    /** Instala o APK baixado. Com sucesso, o Android encerra o app. */
    fun install(context: Context) {
        if (state != State.READY) return
        val app = context.applicationContext
        registerReceiver(app)
        installError = null
        update(State.INSTALLING)
        worker.execute {
            val installer = app.packageManager.packageInstaller
            var id = -1
            try {
                val apk = apkFile(app)
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(app.packageName)
                // Depois que o próprio app se instalou uma vez, dispensa a confirmação.
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    session.openWrite("app.apk", 0, apk.length()).use { out ->
                        apk.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val intent = Intent(ACTION_RESULT).setPackage(app.packageName)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    session.commit(PendingIntent.getBroadcast(app, id, intent, flags).intentSender)
                }
            } catch (e: Exception) {
                if (id != -1) runCatching { installer.abandonSession(id) }
                main.post {
                    // O cache pode ter sido limpo: volta a procurar e baixar.
                    lastCheck = null
                    installError = app.getString(R.string.update_install_failed)
                    update(State.ERROR)
                }
            }
        }
    }

    private val resultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirm != null) {
                        context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else {
                        installError = context.getString(R.string.update_install_failed)
                        update(State.READY)
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> update(State.UP_TO_DATE)
                PackageInstaller.STATUS_FAILURE_ABORTED -> update(State.READY) // cancelado pelo usuário
                else -> {
                    installError = context.getString(R.string.update_install_failed)
                    update(State.READY)
                }
            }
        }
    }

    private fun registerReceiver(app: Context) {
        if (receiverRegistered) return
        ContextCompat.registerReceiver(
            app, resultReceiver, IntentFilter(ACTION_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun update(new: State) {
        state = new
        listener?.invoke()
    }

    /** Baixa o APK, ou aproveita o já baixado se o hash conferir. */
    private fun download(release: Release, file: File) {
        if (!release.url.startsWith(DOWNLOADS)) throw IOException("endereço inesperado")
        if (file.exists() && sha256(file) == release.sha256) return
        open(release.url) { input -> file.outputStream().use { input.copyTo(it) } }
        if (sha256(file) != release.sha256) {
            file.delete()
            throw IOException("o arquivo baixado não confere com o publicado")
        }
    }

    private fun <T> open(url: String, read: (java.io.InputStream) -> T): T {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.useCaches = false
        try {
            if (connection.responseCode != 200) throw IOException("resposta ${connection.responseCode}")
            return connection.inputStream.use(read)
        } finally {
            connection.disconnect()
        }
    }

    private fun apkFile(app: Context) = File(app.cacheDir, "update.apk")

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
