package com.halstar.practice.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun comparesSemanticVersions() {
        assertTrue(UpdateChecker.isNewer("v1.0.1", "1.0.1-beta.2"))
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("v1.0.0", "1.0.1-beta.2"))
        assertFalse(UpdateChecker.isNewer("v1.0.1-beta.2", "1.0.1-beta.2"))
        assertTrue(UpdateChecker.isNewer("1.0.1-beta.3", "1.0.1-beta.2"))
        assertTrue(UpdateChecker.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun parsesReleaseJsonAndApkAsset() {
        val json = """
            {
              "tag_name": "v1.0.1",
              "name": "环星刷题 v1.0.1",
              "body": "修复若干问题",
              "html_url": "https://github.com/AuraStar2022/practice-app/releases/tag/v1.0.1",
              "assets": [
                {"name": "hspractice-1.0.1-release.apk", "browser_download_url": "https://example.com/a.apk", "content_type": "application/vnd.android.package-archive"}
              ]
            }
        """.trimIndent()
        val release = UpdateChecker.parseRelease(json)
        assertEquals("v1.0.1", release.tagName)
        assertEquals("环星刷题 v1.0.1", release.name)
        assertEquals("https://example.com/a.apk", release.apkUrl)
        assertTrue(release.notes.contains("修复"))
    }

    @Test
    fun releaseWithoutAssetsHasNullApkUrl() {
        val json = """{"tag_name":"v1.0.1","html_url":"https://example.com"}"""
        val release = UpdateChecker.parseRelease(json)
        assertNull(release.apkUrl)
    }
}
