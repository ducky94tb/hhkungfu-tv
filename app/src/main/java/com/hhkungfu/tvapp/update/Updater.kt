package com.hhkungfu.tvapp.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** What the update flow needs from the platform; [Updater] is the real one. */
interface UpdateSource {
    suspend fun latest(): ReleaseInfo?
    suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File
    fun canInstall(): Boolean
    fun openInstallPermissionSettings(): Boolean
    fun install(apk: File)
}

/** Checks GitHub Releases of [repo] ("owner/name"), downloads the APK and hands it to the system installer. */
class Updater(
    private val context: Context,
    private val repo: String,
    private val currentVersion: String,
) : UpdateSource {
    // A plain client: GitHub must not receive the site's Referer/UA that the scraping client adds.
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", "HHKungfuTV/$currentVersion").build())
        }
        .build()

    private val dir get() = File(context.cacheDir, "updates")

    /** The latest published release, or null when there is none (or it carries no APK). */
    override suspend fun latest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(req).execute().use { res ->
            if (res.code == 404) return@use null
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            parseLatestRelease(res.body?.string().orEmpty())
        }
    }

    /** Downloads the release APK into the cache (replacing older downloads); [onProgress] gets 0..1. */
    override suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "HHKungfuTV-${release.tag}.apk")
        val part = File(dir, target.name + ".part")
        client.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { res ->
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            val body = res.body ?: throw IOException("empty body")
            val total = body.contentLength().takeIf { it > 0 } ?: release.apkSize
            var done = 0L
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (release.apkSize > 0 && done != release.apkSize) throw IOException("incomplete download")
        }
        if (!part.renameTo(target)) throw IOException("cannot save update")
        target
    }

    /** Android 8+ requires the user to allow this app to install apps. */
    override fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens the "install unknown apps" setting for this app; false if the device has no such screen. */
    override fun openInstallPermissionSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
        return intents.any { intent ->
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
            } catch (e: ActivityNotFoundException) {
                false
            }
        }
    }

    /** Hands the downloaded APK to the system package installer (the user confirms there). */
    override fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
