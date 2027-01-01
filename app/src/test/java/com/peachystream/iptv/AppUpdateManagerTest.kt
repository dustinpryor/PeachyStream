package com.peachystream.iptv

import com.peachystream.iptv.data.update.AppUpdateManager
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun isNewerVersionHandlesSemanticComparisonsCorrectly() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.0.10", "1.0.9"))
        assertTrue(AppUpdateManager.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(AppUpdateManager.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("V1.2.3-beta", "1.2.2"))

        assertFalse(AppUpdateManager.isNewerVersion("v1.0.9", "1.0.9"))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.8", "1.0.9"))
        assertFalse(AppUpdateManager.isNewerVersion("0.9.9", "1.0.0"))
        assertFalse(AppUpdateManager.isNewerVersion("", "1.0.9"))
    }

    @Test
    fun parseLatestReleaseReturnsUpdateWhenNewerApkExists() {
        val manager = AppUpdateManager(OkHttpClient())
        val payload = """
            {
              "tag_name": "v1.0.11",
              "name": "PeachyStream v1.0.11 (Build 12)",
              "body": "### What's New\n- In-app updater\n- Performance improvements",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/dustinpryor/PeachyStream/releases/tag/v1.0.11",
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/dustinpryor/PeachyStream/releases/download/v1.0.11/notes.txt"
                },
                {
                  "name": "PeachyStream-v1.0.11.apk",
                  "size": 4301000,
                  "browser_download_url": "https://github.com/dustinpryor/PeachyStream/releases/download/v1.0.11/PeachyStream-v1.0.11.apk"
                }
              ]
            }
        """.trimIndent()

        val info = manager.parseLatestRelease(payload, currentVersion = "1.0.10")
        assertNotNull(info)
        assertEquals("1.0.11", info!!.latestVersion)
        assertEquals("v1.0.11", info.tagName)
        assertEquals("PeachyStream-v1.0.11.apk", info.apkName)
        assertEquals(4301000L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl.endsWith("PeachyStream-v1.0.11.apk"))

        // Same or newer installed version returns null
        assertNull(manager.parseLatestRelease(payload, currentVersion = "1.0.11"))
        assertNull(manager.parseLatestRelease(payload, currentVersion = "1.1.0"))
    }

    @Test
    fun parseLatestReleaseIgnoresDraftPrereleaseAndMissingApk() {
        val manager = AppUpdateManager(OkHttpClient())

        val prereleasePayload = """
            {
              "tag_name": "v2.0.0-rc1",
              "draft": false,
              "prerelease": true,
              "assets": [
                { "name": "PeachyStream-v2.0.0.apk", "size": 4000000, "browser_download_url": "https://example.com/app.apk" }
              ]
            }
        """.trimIndent()
        assertNull(manager.parseLatestRelease(prereleasePayload, "1.0.9"))

        val noApkPayload = """
            {
              "tag_name": "v2.0.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                { "name": "checksums.txt", "size": 100, "browser_download_url": "https://example.com/checksums.txt" }
              ]
            }
        """.trimIndent()
        assertNull(manager.parseLatestRelease(noApkPayload, "1.0.9"))
    }
}
