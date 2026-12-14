package com.bicloglish.core

import com.bicloglish.core.update.ReleaseAsset
import com.bicloglish.core.update.ReleaseInfo
import com.bicloglish.core.update.UpdatePolicy

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class UpdatePolicyTest {
    private val release = ReleaseInfo(
        tag = "v1.0.9",
        notes = " notes ",
        pageUrl = "page",
        assets = listOf(ReleaseAsset("BicLogLish.apk", "rel"), ReleaseAsset("BicLogLish-debug.apk", "dbg")),
    )

    @Test fun parsesTags() {
        assertEquals(9, UpdatePolicy.versionCodeOf("v1.0.9"))
        assertEquals(12, UpdatePolicy.versionCodeOf("1.0.12"))
        assertNull(UpdatePolicy.versionCodeOf("nightly"))
    }

    @Test fun offersNewerBuildWithMatchingAsset() {
        val update = UpdatePolicy.evaluate(release, currentVersionCode = 7, assetName = "BicLogLish-debug.apk")!!
        assertEquals(9, update.versionCode)
        assertEquals("1.0.9", update.versionName)
        assertEquals("dbg", update.apkUrl)
        assertEquals("notes", update.notes)
    }

    @Test fun ignoresSameOrOlderOrMissingAsset() {
        assertNull(UpdatePolicy.evaluate(release, 9, "BicLogLish.apk"))
        assertNull(UpdatePolicy.evaluate(release, 10, "BicLogLish.apk"))
        assertNull(UpdatePolicy.evaluate(release, 1, "Other.apk"))
    }
}
