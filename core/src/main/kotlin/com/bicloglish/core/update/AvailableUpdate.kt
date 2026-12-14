package com.bicloglish.core.update

/** A newer build published as a GitHub release. */
data class AvailableUpdate(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
    val pageUrl: String,
)

data class ReleaseAsset(val name: String, val downloadUrl: String)

/** A release as the GitHub API describes it, already parsed from JSON by the platform layer. */
data class ReleaseInfo(
    val tag: String,
    val notes: String,
    val pageUrl: String,
    val assets: List<ReleaseAsset>,
)

object UpdatePolicy {
    private val tagPattern = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""")

    /** CI tags releases `v1.0.<run number>` and uses the run number as versionCode. */
    fun versionCodeOf(tag: String): Int? = tagPattern.matchEntire(tag.trim())?.groupValues?.get(3)?.toIntOrNull()

    /**
     * Returns the update to offer, or null if [release] isn't newer than [currentVersionCode]
     * or doesn't carry the APK this build installs from ([assetName]).
     */
    fun evaluate(release: ReleaseInfo, currentVersionCode: Int, assetName: String): AvailableUpdate? {
        val code = versionCodeOf(release.tag) ?: return null
        if (code <= currentVersionCode) return null
        val asset = release.assets.firstOrNull { it.name == assetName } ?: return null
        return AvailableUpdate(
            versionCode = code,
            versionName = release.tag.trim().removePrefix("v"),
            apkUrl = asset.downloadUrl,
            notes = release.notes.trim(),
            pageUrl = release.pageUrl,
        )
    }
}
