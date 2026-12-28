package com.soumit.technovision.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.soumit.technovision.data.model.AppUpdateInfo
import com.soumit.technovision.data.model.DownloadStatus
import com.soumit.technovision.data.model.GitHubReleaseDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

interface AppUpdateRepository {
    val latestUpdateInfo: StateFlow<AppUpdateInfo?>
    val downloadStatus: StateFlow<DownloadStatus>
    suspend fun checkForUpdate(): Result<AppUpdateInfo?>
    fun downloadApk(downloadUrl: String, apkName: String): Flow<DownloadStatus>
    fun startDownload(updateInfo: AppUpdateInfo) {
        // Default no-op for test fakes that only implement downloadApk
    }
    fun cancelDownload() {}
}

@Singleton
class GitHubAppUpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : AppUpdateRepository {

    private val _latestUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    override val latestUpdateInfo: StateFlow<AppUpdateInfo?> = _latestUpdateInfo.asStateFlow()

    private val _downloadStatus = MutableStateFlow<DownloadStatus>(DownloadStatus.Idle)
    override val downloadStatus: StateFlow<DownloadStatus> = _downloadStatus.asStateFlow()

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadLock = Any()
    @Volatile
    private var downloadJob: Job? = null
    @Volatile
    private var activeConnection: HttpURLConnection? = null
    @Volatile
    private var downloadGeneration: Long = 0L

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val githubReleasesUrl = "https://api.github.com/repos/IamSoumitDas/TechnoVision/releases/latest"

    override suspend fun checkForUpdate(): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val url = URL(githubReleasesUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "TechnoVision-App")
            }

            try {
                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    _latestUpdateInfo.value = null
                    return@withContext Result.success(null)
                }
                if (responseCode !in 200..299) {
                    throw IllegalStateException("GitHub API returned HTTP $responseCode")
                }

                val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
                val release = json.decodeFromString<GitHubReleaseDto>(responseBody)

                val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }

                val currentVersionName = packageInfo.versionName ?: "1.0.0"
                val currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)

                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?: run {
                        _latestUpdateInfo.value = null
                        return@withContext Result.success(null)
                    }

                // Prioritize GitHub release tag, fallback to version extracted from APK asset name
                val candidateVersion = release.tagName.takeIf { it.isNotBlank() }
                    ?: extractVersionFromApkName(apkAsset.name)
                    ?: "1.0.0"

                val isNewer = isNewerVersion(
                    remoteTag = candidateVersion,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode
                )

                if (!isNewer) {
                    _latestUpdateInfo.value = null
                    return@withContext Result.success(null)
                }

                val updateInfo = AppUpdateInfo(
                    versionName = candidateVersion.removePrefix("v").removePrefix("V"),
                    changelog = release.body.orEmpty().ifBlank { "Performance improvements and bug fixes." },
                    downloadUrl = apkAsset.downloadUrl,
                    apkName = apkAsset.name,
                    sizeBytes = apkAsset.size
                )
                _latestUpdateInfo.value = updateInfo

                // Reuse already-downloaded valid APK if present and not actively downloading
                if (synchronized(downloadLock) { downloadJob?.isActive != true }) {
                    val cachedFile = findValidCachedApk(updateInfo.apkName, updateInfo.sizeBytes)
                    if (cachedFile != null) {
                        _downloadStatus.value = DownloadStatus.Completed(cachedFile)
                    } else if (_downloadStatus.value is DownloadStatus.Completed) {
                        _downloadStatus.value = DownloadStatus.Idle
                    }
                }

                Result.success(updateInfo)
            } finally {
                connection.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun startDownload(updateInfo: AppUpdateInfo) {
        synchronized(downloadLock) {
            if (downloadJob?.isActive == true) return

            val cachedFile = findValidCachedApk(updateInfo.apkName, updateInfo.sizeBytes)
            if (cachedFile != null) {
                _downloadStatus.value = DownloadStatus.Completed(cachedFile)
                return
            }

            val generation = ++downloadGeneration
            downloadJob = repoScope.launch {
                performDownload(
                    downloadUrl = updateInfo.downloadUrl,
                    apkName = updateInfo.apkName,
                    expectedSizeBytes = updateInfo.sizeBytes,
                    generation = generation
                ) {}
            }
        }
    }

    override fun cancelDownload() {
        val jobToCancel: Job?
        val connToDisconnect: HttpURLConnection?
        synchronized(downloadLock) {
            downloadGeneration++
            jobToCancel = downloadJob
            downloadJob = null
            connToDisconnect = activeConnection
            activeConnection = null
        }
        jobToCancel?.cancel()
        try {
            connToDisconnect?.disconnect()
        } catch (_: Exception) {
        }
        if (_downloadStatus.value is DownloadStatus.Progress) {
            _downloadStatus.value = DownloadStatus.Idle
        }
    }

    override fun downloadApk(downloadUrl: String, apkName: String): Flow<DownloadStatus> = flow {
        val expectedSize = _latestUpdateInfo.value
            ?.takeIf { it.apkName == apkName }
            ?.sizeBytes ?: -1L
        val generation = synchronized(downloadLock) { ++downloadGeneration }
        performDownload(downloadUrl, apkName, expectedSize, generation) { status ->
            emit(status)
        }
    }.flowOn(Dispatchers.IO)

    private fun isCurrentDownload(generation: Long): Boolean =
        synchronized(downloadLock) { downloadGeneration == generation }

    private fun findValidCachedApk(apkName: String, expectedSizeBytes: Long): File? {
        val updatesDir = File(context.cacheDir, "updates")
        val file = File(updatesDir, apkName)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        if (expectedSizeBytes > 0L && file.length() != expectedSizeBytes) return null
        return file
    }

    private suspend fun performDownload(
        downloadUrl: String,
        apkName: String,
        expectedSizeBytes: Long,
        generation: Long,
        onStatus: suspend (DownloadStatus) -> Unit
    ) = withContext(Dispatchers.IO) {
        val cachedFile = findValidCachedApk(apkName, expectedSizeBytes)
        if (cachedFile != null) {
            val completed = DownloadStatus.Completed(cachedFile)
            if (isCurrentDownload(generation)) {
                _downloadStatus.value = completed
            }
            onStatus(completed)
            return@withContext
        }

        val initialStatus = DownloadStatus.Progress(downloadedBytes = 0L, totalBytes = expectedSizeBytes, progress = 0f)
        if (isCurrentDownload(generation)) {
            _downloadStatus.value = initialStatus
        }
        onStatus(initialStatus)

        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) {
            updatesDir.mkdirs()
        }
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".apk") && file.name != apkName) {
                file.delete()
            }
        }

        val outputFile = File(updatesDir, apkName)
        val tempFile = File(updatesDir, "${apkName}.${generation}.tmp")
        if (tempFile.exists()) tempFile.delete()

        var currentUrl = downloadUrl
        var connection: HttpURLConnection? = null
        var redirects = 0
        val maxRedirects = 5

        try {
            while (redirects < maxRedirects) {
                currentCoroutineContext().ensureActive()
                val url = URL(currentUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "TechnoVision-App")
                }
                synchronized(downloadLock) {
                    if (downloadGeneration != generation) {
                        conn.disconnect()
                        throw CancellationException("Download cancelled")
                    }
                    activeConnection = conn
                }
                val responseCode = try {
                    conn.responseCode
                } catch (e: Exception) {
                    conn.disconnect()
                    synchronized(downloadLock) {
                        if (activeConnection === conn) activeConnection = null
                    }
                    throw e
                }
                if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == 307 || responseCode == 308
                ) {
                    val newUrl = conn.getHeaderField("Location")
                    conn.disconnect()
                    synchronized(downloadLock) {
                        if (activeConnection === conn) activeConnection = null
                    }
                    if (newUrl != null) {
                        currentUrl = URL(url, newUrl).toString()
                        redirects++
                        continue
                    }
                }
                connection = conn
                break
            }

            val conn = connection ?: throw IllegalStateException("Failed to establish connection")
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}: ${conn.responseMessage}")
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSizeBytes
            var downloadedBytes = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var lastEmittedTime = 0L

                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (!isCurrentDownload(generation)) {
                            throw CancellationException("Download cancelled")
                        }
                        bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        val now = System.currentTimeMillis()
                        if (now - lastEmittedTime > 100 || downloadedBytes == totalBytes) {
                            val progress = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
                            val status = DownloadStatus.Progress(downloadedBytes, totalBytes, progress)
                            if (isCurrentDownload(generation)) {
                                _downloadStatus.value = status
                            }
                            onStatus(status)
                            lastEmittedTime = now
                        }
                    }
                    output.flush()
                }
            }

            currentCoroutineContext().ensureActive()
            if (!isCurrentDownload(generation)) {
                throw CancellationException("Download cancelled")
            }

            if (downloadedBytes <= 0L || (totalBytes > 0L && downloadedBytes != totalBytes)) {
                throw IllegalStateException("Download incomplete. Please try again.")
            }

            if (outputFile.exists()) outputFile.delete()
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
            }

            val completed = DownloadStatus.Completed(outputFile)
            if (isCurrentDownload(generation)) {
                _downloadStatus.value = completed
            }
            onStatus(completed)
        } catch (e: CancellationException) {
            if (tempFile.exists()) tempFile.delete()
            if (isCurrentDownload(generation)) {
                _downloadStatus.value = DownloadStatus.Idle
            }
            throw e
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            if (!isCurrentDownload(generation)) {
                return@withContext
            }
            val failed = DownloadStatus.Failed(e.message ?: "Failed to download update")
            _downloadStatus.value = failed
            onStatus(failed)
        } finally {
            if (tempFile.exists()) tempFile.delete()
            synchronized(downloadLock) {
                if (activeConnection === connection) {
                    activeConnection = null
                }
            }
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    internal fun isNewerVersion(
        remoteTag: String,
        currentVersionName: String,
        currentVersionCode: Long
    ): Boolean {
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersionName.trim().removePrefix("v").removePrefix("V")

        if (cleanRemote.equals(cleanCurrent, ignoreCase = true)) return false

        val remoteNumeric = cleanRemote.toLongOrNull()
        if (remoteNumeric != null && currentVersionCode > 0) {
            return remoteNumeric > currentVersionCode
        }

        val remoteMainAndPre = cleanRemote.split("-", limit = 2)
        val currentMainAndPre = cleanCurrent.split("-", limit = 2)
        val remoteParts = remoteMainAndPre[0].split(".", "_").mapNotNull { it.toIntOrNull() }
        val currentParts = currentMainAndPre[0].split(".", "_").mapNotNull { it.toIntOrNull() }

        if (remoteParts.isNotEmpty() && currentParts.isNotEmpty()) {
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            val remotePre = remoteMainAndPre.getOrNull(1)
            val currentPre = currentMainAndPre.getOrNull(1)
            return when {
                remotePre == null && currentPre != null -> true
                remotePre != null && currentPre == null -> false
                remotePre != null && currentPre != null -> comparePreRelease(remotePre, currentPre) > 0
                else -> false
            }
        }

        return cleanRemote.compareTo(cleanCurrent) > 0
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val partsA = a.split(".")
        val partsB = b.split(".")
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val pa = partsA.getOrNull(i) ?: return -1
            val pb = partsB.getOrNull(i) ?: return 1
            val na = pa.toLongOrNull()
            val nb = pb.toLongOrNull()
            val cmp = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1
                nb != null -> 1
                else -> pa.compareTo(pb, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    internal fun extractVersionFromApkName(apkName: String): String? {
        val regex = Regex("""[vV]?(\d+(\.\d+)+)""")
        val match = regex.find(apkName)
        return match?.groupValues?.getOrNull(1)
    }
}
