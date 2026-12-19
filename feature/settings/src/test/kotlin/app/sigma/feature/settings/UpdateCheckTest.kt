package app.sigma.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {

    // ---- version parsing ------------------------------------------------

    @Test
    fun `plain dotted version parses`() {
        assertEquals(listOf(0, 36, 0), UpdateCheck.parseVersion("0.36.0"))
    }

    @Test
    fun `the release tag prefix is ignored`() {
        assertEquals(
            UpdateCheck.parseVersion("0.36.0"),
            UpdateCheck.parseVersion("v0.36.0"),
        )
    }

    @Test
    fun `the lite flavor suffix is ignored`() {
        // Gradle appends "-lite" through versionNameSuffix, so the running
        // build reports 0.36.0-lite and must compare equal to 0.36.0.
        assertEquals(
            UpdateCheck.parseVersion("0.36.0"),
            UpdateCheck.parseVersion("0.36.0-lite"),
        )
    }

    @Test
    fun `build metadata is ignored`() {
        assertEquals(listOf(0, 36, 0), UpdateCheck.parseVersion("0.36.0+37"))
    }

    @Test
    fun `a two segment version is allowed`() {
        assertEquals(listOf(1, 2), UpdateCheck.parseVersion("1.2"))
    }

    @Test
    fun `unreadable versions return null instead of a number`() {
        listOf("", "   ", "v", "abc", "1.2.x", "1..2", "1.2.3.4.5", "-1.2", "١.٢").forEach { raw ->
            assertNull("expected null for '$raw'", UpdateCheck.parseVersion(raw))
        }
    }

    // ---- comparison -----------------------------------------------------

    @Test
    fun `the sign is left minus right, so a newer release compares negative`() {
        // compare("0.35.0", "v0.36.0") answers "is what I run older than the
        // release", and -1 is the only answer that makes the update row offer
        // the new build. This test exists because the first version of the
        // suite asserted the opposite and CI caught it.
        assertEquals(-1, UpdateCheck.compare("0.35.0", "v0.36.0"))
        assertEquals(1, UpdateCheck.compare("0.36.0", "0.35.0"))
    }

    @Test
    fun `the same version compares equal`() {
        assertEquals(0, UpdateCheck.compare("0.36.0", "0.36.0"))
    }

    @Test
    fun `missing segments count as zero`() {
        assertEquals(0, UpdateCheck.compare("0.36", "0.36.0"))
        assertEquals(-1, UpdateCheck.compare("0.36", "0.36.1"))
    }

    @Test
    fun `comparison against garbage is null, not a guess`() {
        assertNull(UpdateCheck.compare("0.36.0", "latest"))
        assertNull(UpdateCheck.compare("nightly", "0.36.0"))
    }

    // ---- APK selection --------------------------------------------------

    @Test
    fun `the lite build is offered the lite apk`() {
        val assets = mapOf(
            "sigma-lite.apk" to "https://example.test/lite",
            "sigma-gecko-arm64-v8a.apk" to "https://example.test/arm64",
        )
        assertEquals(
            "sigma-lite.apk",
            UpdateCheck.downloadAsset(isLite = true, deviceAbis = listOf("arm64-v8a"), assets = assets.keys),
        )
    }

    @Test
    fun `the gecko build follows the device abi order`() {
        val assets = listOf(
            "sigma-lite.apk",
            "sigma-gecko-armeabi-v7a.apk",
            "sigma-gecko-arm64-v8a.apk",
        )
        assertEquals(
            "sigma-gecko-arm64-v8a.apk",
            UpdateCheck.downloadAsset(
                isLite = false,
                deviceAbis = listOf("arm64-v8a", "armeabi-v7a"),
                assets = assets,
            ),
        )
    }

    @Test
    fun `an apk for another cpu is not an update`() {
        // 32-bit only phone, release ships 64-bit only: sending it that file
        // would be a failed install, so the answer is "no file".
        assertNull(
            UpdateCheck.downloadAsset(
                isLite = false,
                deviceAbis = listOf("armeabi-v7a"),
                assets = listOf("sigma-gecko-arm64-v8a.apk"),
            ),
        )
    }

    @Test
    fun `the lite build never receives a gecko apk`() {
        assertNull(
            UpdateCheck.downloadAsset(
                isLite = true,
                deviceAbis = listOf("arm64-v8a"),
                assets = listOf("sigma-gecko-arm64-v8a.apk"),
            ),
        )
    }

    // ---- the decision ---------------------------------------------------

    @Test
    fun `same version means up to date`() {
        val status = UpdateCheck.evaluate(
            current = "0.36.0-lite",
            latestTag = "v0.36.0",
            assetUrls = mapOf("sigma-lite.apk" to "https://example.test/lite"),
            isLite = true,
            deviceAbis = listOf("arm64-v8a"),
        )
        assertEquals(UpdateStatus.UpToDate("0.36.0-lite"), status)
    }

    @Test
    fun `a running build newer than the release is not an update`() {
        val status = UpdateCheck.evaluate(
            current = "0.37.0",
            latestTag = "v0.36.0",
            assetUrls = emptyMap(),
            isLite = false,
            deviceAbis = listOf("arm64-v8a"),
        )
        assertEquals(UpdateStatus.UpToDate("0.37.0"), status)
    }

    @Test
    fun `a newer release carries its own apk url`() {
        val status = UpdateCheck.evaluate(
            current = "0.36.0",
            latestTag = "v0.37.0",
            assetUrls = mapOf(
                "sigma-gecko-arm64-v8a.apk" to "https://example.test/arm64.apk",
                "sigma-lite.apk" to "https://example.test/lite.apk",
            ),
            isLite = false,
            deviceAbis = listOf("arm64-v8a"),
        )
        val available = status as UpdateStatus.Available
        assertEquals("0.36.0", available.current)
        assertEquals("0.37.0", available.latest)
        assertEquals("https://example.test/arm64.apk", available.apkUrl)
    }

    @Test
    fun `a newer release without a matching apk falls back to the release page`() {
        val status = UpdateCheck.evaluate(
            current = "0.36.0",
            latestTag = "v0.37.0",
            assetUrls = emptyMap(),
            isLite = false,
            deviceAbis = listOf("x86"),
        )
        val available = status as UpdateStatus.Available
        assertNull(available.apkUrl)
        assertEquals(UpdateCheck.RELEASES_LATEST_PAGE, available.releasePageUrl)
    }

    @Test
    fun `an unreadable tag is reported, never treated as up to date`() {
        val status = UpdateCheck.evaluate(
            current = "0.36.0",
            latestTag = "nightly-build",
            assetUrls = emptyMap(),
            isLite = false,
            deviceAbis = listOf("arm64-v8a"),
        )
        assertEquals(
            UpdateStatus.Unknown(UpdateStatus.Reason.UNREADABLE_VERSION),
            status,
        )
    }

    @Test
    fun `the check points at this repository`() {
        assertTrue(UpdateCheck.RELEASES_LATEST_API.startsWith("https://api.github.com/repos/"))
        assertTrue(UpdateCheck.RELEASES_LATEST_API.endsWith("/releases/latest"))
        assertNotNull(UpdateCheck.RELEASES_LATEST_PAGE)
        assertTrue(UpdateCheck.RELEASES_LATEST_PAGE.startsWith("https://github.com/"))
    }
}
