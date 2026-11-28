package com.hhkungfu.tvapp.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Semantic version from a git tag such as "v1.2.3" (the release workflow builds versionName from the tag). */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    /** Must match versionCode in app/build.gradle.kts so Android accepts the update as newer. */
    val versionCode: Int get() = major * 10_000 + minor * 100 + patch

    override fun compareTo(other: AppVersion): Int = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })

    override fun toString() = "$major.$minor.$patch"

    companion object {
        private val pattern = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?$""")

        fun parse(text: String): AppVersion? {
            val m = pattern.matchEntire(text.trim()) ?: return null
            return AppVersion(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].ifEmpty { "0" }.toInt())
        }
    }
}

data class ReleaseInfo(
    val tag: String,
    val version: AppVersion,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
) {
    /** True only when this release is strictly newer than [currentVersionName]; unknown versions never prompt. */
    fun isNewerThan(currentVersionName: String): Boolean {
        val current = AppVersion.parse(currentVersionName) ?: return false
        return version > current
    }
}

@Serializable
private data class GhAsset(
    val name: String = "",
    val size: Long = 0,
    @SerialName("browser_download_url") val url: String = "",
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GhAsset> = emptyList(),
)

private val json = Json { ignoreUnknownKeys = true }

/** Parses GitHub's `GET /repos/{owner}/{repo}/releases/latest`; null unless it is a release carrying an APK. */
fun parseLatestRelease(body: String): ReleaseInfo? {
    val r = runCatching { json.decodeFromString(GhRelease.serializer(), body) }.getOrNull() ?: return null
    if (r.draft || r.prerelease) return null
    val version = AppVersion.parse(r.tag) ?: return null
    val apk = r.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.url.startsWith("https://") }
        ?: return null
    return ReleaseInfo(r.tag, version, r.body.orEmpty().trim(), apk.url, apk.size)
}
