package com.soumit.technovision.util

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File

enum class InstallLaunchMode {
    SESSION_COMMITTED,
    LEGACY_INTENT_LAUNCHED
}

sealed interface ApkInstallEvent {
    data class PendingUserAction(val confirmIntent: Intent) : ApkInstallEvent
    data object Success : ApkInstallEvent
    data object Cancelled : ApkInstallEvent
    data class Error(val message: String) : ApkInstallEvent
}

object ApkInstaller {

    internal const val ACTION_INSTALL_STATUS = "com.soumit.technovision.ACTION_APK_INSTALL_STATUS"

    private val _installEvents = MutableSharedFlow<ApkInstallEvent>(extraBufferCapacity = 4)
    val installEvents: SharedFlow<ApkInstallEvent> = _installEvents.asSharedFlow()

    fun canRequestPackageInstalls(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Unknown-sources install settings are not available on this device.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    suspend fun installApk(context: Context, apkFile: File): Result<InstallLaunchMode> {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Downloaded APK file is missing or empty."))
        }
        val appContext = context.applicationContext
        val sessionResult = withContext(Dispatchers.IO) {
            installViaSession(appContext, apkFile)
        }

        if (sessionResult.isSuccess) {
            return Result.success(InstallLaunchMode.SESSION_COMMITTED)
        }

        val sessionError = sessionResult.exceptionOrNull()
        if (sessionError is CancellationException) {
            throw sessionError
        }

        // Fallback to legacy ACTION_VIEW installer if PackageInstaller session setup fails on an OEM ROM
        return installApkLegacy(context, apkFile).map { InstallLaunchMode.LEGACY_INTENT_LAUNCHED }
    }

    private fun installViaSession(context: Context, apkFile: File): Result<Unit> = runCatching {
        require(apkFile.exists() && apkFile.length() > 0L) {
            "Downloaded APK file is missing or empty."
        }

        val packageInstaller = context.packageManager.packageInstaller

        // Clean up any stale, uncommitted sessions owned by our app to avoid hitting session limits
        runCatching {
            packageInstaller.mySessions.forEach { info ->
                if (!info.isActive) {
                    packageInstaller.abandonSession(info.sessionId)
                }
            }
        }

        val apkSize = apkFile.length()
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setAppPackageName(context.packageName)
            setSize(apkSize)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = packageInstaller.createSession(params)
        var session: PackageInstaller.Session? = null
        var committed = false

        try {
            session = packageInstaller.openSession(sessionId)
            session.openWrite("technovision_update.apk", 0L, apkSize).use { out ->
                apkFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                session.fsync(out)
            }

            val callbackIntent = Intent(context, ApkInstallReceiver::class.java).apply {
                action = ACTION_INSTALL_STATUS
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

            val statusIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                pendingFlags
            )

            session.commit(statusIntent.intentSender)
            committed = true
        } finally {
            if (!committed) {
                runCatching { session?.abandon() }
                runCatching { packageInstaller.abandonSession(sessionId) }
            }
            runCatching { session?.close() }
        }
    }

    fun installApkLegacy(context: Context, apkFile: File): Result<Unit> = runCatching {
        val apkUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            apkFile
        )

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun onInstallCallback(intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        val event = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    ApkInstallEvent.PendingUserAction(confirmIntent)
                } else {
                    ApkInstallEvent.Error("Unable to open the system package installer prompt.")
                }
            }

            PackageInstaller.STATUS_SUCCESS -> ApkInstallEvent.Success

            PackageInstaller.STATUS_FAILURE_ABORTED -> ApkInstallEvent.Cancelled

            PackageInstaller.STATUS_FAILURE_STORAGE -> ApkInstallEvent.Error(
                "Not enough storage space to install this update."
            )

            PackageInstaller.STATUS_FAILURE_CONFLICT -> ApkInstallEvent.Error(
                "Update conflicts with the installed app signature."
            )

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> ApkInstallEvent.Error(
                "This update is not compatible with your device."
            )

            PackageInstaller.STATUS_FAILURE_INVALID -> ApkInstallEvent.Error(
                "The downloaded APK appears invalid or corrupted."
            )

            else -> ApkInstallEvent.Error(
                statusMessage?.takeIf { it.isNotBlank() }
                    ?: "Failed to install the update (error $status)."
            )
        }

        _installEvents.tryEmit(event)
    }
}
