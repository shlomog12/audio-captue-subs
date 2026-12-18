package com.audiocapture.subs.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import com.audiocapture.subs.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: AppUpdate) : UpdateState

    /** Android must be told this app may install updates before it can do so. */
    data class NeedsInstallPermission(val update: AppUpdate) : UpdateState
    data class Downloading(val update: AppUpdate, val progress: Float) : UpdateState
    data class Installing(val update: AppUpdate) : UpdateState
    data class Failed(val update: AppUpdate?, val message: String) : UpdateState
}

/**
 * Checks the update channel, downloads new builds and hands them to Android's
 * package installer. One instance per process, shared by the UI and the background check.
 */
object UpdateManager {

    private const val TAG = "UpdateManager"
    private const val UPDATES_DIR = "updates"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val repository = UpdateRepository(BuildConfig.UPDATE_REPOSITORY, client)
    private var job: Job? = null

    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = mutableState.asStateFlow()

    val currentVersionCode: Int get() = BuildConfig.VERSION_CODE
    val currentVersionName: String get() = BuildConfig.VERSION_NAME

    /** Fetches the latest build; returns it when newer than the installed one. */
    suspend fun fetchNewerUpdate(): AppUpdate? =
        repository.fetchLatest()?.takeIf { it.versionCode > currentVersionCode }

    fun check() {
        if (isBusy()) return
        job = scope.launch {
            mutableState.value = UpdateState.Checking
            mutableState.value = try {
                fetchNewerUpdate()?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
            } catch (e: IOException) {
                Log.w(TAG, "Update check failed", e)
                UpdateState.Failed(null, e.message.orEmpty())
            }
        }
    }

    fun downloadAndInstall(context: Context, update: AppUpdate) {
        if (isBusy()) return
        val appContext = context.applicationContext
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            mutableState.value = UpdateState.NeedsInstallPermission(update)
            return
        }
        job = scope.launch {
            try {
                val apk = download(appContext, update)
                mutableState.value = UpdateState.Installing(update)
                withContext(Dispatchers.IO) { install(appContext, apk, update) }
            } catch (e: IOException) {
                Log.w(TAG, "Update download failed", e)
                mutableState.value = UpdateState.Failed(update, e.message.orEmpty())
            }
        }
    }

    /** Called by [InstallResultReceiver] when the installer reports a failure or cancellation. */
    fun onInstallFailed(message: String?) {
        val update = when (val current = state.value) {
            is UpdateState.Installing -> current.update
            is UpdateState.Downloading -> current.update
            else -> null
        }
        mutableState.value = if (update != null) UpdateState.Available(update) else UpdateState.Idle
        if (!message.isNullOrBlank()) Log.w(TAG, "Install failed: $message")
    }

    /** After the user returns from granting the install permission. */
    fun onInstallPermissionResult(context: Context) {
        val current = state.value as? UpdateState.NeedsInstallPermission ?: return
        if (context.packageManager.canRequestPackageInstalls()) {
            mutableState.value = UpdateState.Available(current.update)
            downloadAndInstall(context, current.update)
        }
    }

    private fun isBusy() = state.value is UpdateState.Checking ||
        state.value is UpdateState.Downloading ||
        state.value is UpdateState.Installing

    private suspend fun download(context: Context, update: AppUpdate): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATES_DIR).apply {
            deleteRecursively()
            mkdirs()
        }
        val target = File(dir, "live-subs-${update.versionCode}.apk")
        mutableState.value = UpdateState.Downloading(update, 0f)
        val request = Request.Builder().url(update.downloadUrl).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty download")
            val total = body.contentLength().takeIf { it > 0 } ?: update.sizeBytes
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    var lastReported = 0f
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0) {
                            val progress = copied.toFloat() / total
                            if (progress - lastReported >= 0.01f) {
                                lastReported = progress
                                mutableState.value = UpdateState.Downloading(update, progress)
                            }
                        }
                    }
                }
            }
            if (update.sizeBytes > 0 && target.length() != update.sizeBytes) {
                throw IOException("Incomplete download")
            }
        }
        target
    }

    private fun install(context: Context, apk: File, update: AppUpdate) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Lets Android skip the confirmation once this app is its own installer of record.
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { output ->
                apk.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val callback = PendingIntent.getBroadcast(
                context,
                update.versionCode,
                Intent(context, InstallResultReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or mutability,
            )
            session.commit(callback.intentSender)
        }
    }
}
