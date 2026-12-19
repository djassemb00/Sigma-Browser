package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocklistUpdateTest {

    private val goodSha = "a".repeat(64)

    // ---- transport rules ------------------------------------------------

    @Test
    fun `only https urls are accepted`() {
        assertTrue(BlocklistUpdate.isHttps("https://lists.example.test/blocklist/manifest.json"))
        listOf(
            "http://lists.example.test/manifest.json",
            "https://",
            "https://",
            "ftp://lists.example.test/manifest.json",
            "lists.example.test/manifest.json",
            "https://lists.example.test/has space.json",
        ).forEach { url ->
            assertFalse("expected rejection for '$url'", BlocklistUpdate.isHttps(url))
        }
    }

    @Test
    fun `credentials in the url are rejected`() {
        assertFalse(BlocklistUpdate.isHttps("https://user:pass@lists.example.test/manifest.json"))
    }

    // ---- checksums ------------------------------------------------------

    @Test
    fun `a sha256 is normalised to lower case`() {
        assertEquals("abcdef0123".padEnd(64, 'f'), BlocklistUpdate.normalizeSha256("ABCDEF0123".padEnd(64, 'F')))
    }

    @Test
    fun `strings that are not sha256 are refused`() {
        listOf("", "abc", "a".repeat(63), "a".repeat(65), "g".repeat(64)).forEach { value ->
            assertNull("expected null for '$value'", BlocklistUpdate.normalizeSha256(value))
        }
    }

    @Test
    fun `checksum comparison ignores case but not content`() {
        assertTrue(BlocklistUpdate.checksumMatches(goodSha, goodSha.uppercase()))
        assertFalse(BlocklistUpdate.checksumMatches(goodSha, "b".repeat(64)))
        assertFalse(BlocklistUpdate.checksumMatches(goodSha, ""))
        assertFalse(BlocklistUpdate.checksumMatches("nonsense", goodSha))
    }

    // ---- what may be installed -----------------------------------------

    @Test
    fun `a newer manifest is acceptable`() {
        val manifest = BlocklistManifest(version = 12, listSha256 = goodSha, listBytes = 1024)
        assertTrue(BlocklistUpdate.isAcceptable(manifest, installedVersion = 11))
        assertTrue(BlocklistUpdate.isAcceptable(manifest, installedVersion = null))
    }

    @Test
    fun `the same or an older version is not an update, so a replay changes nothing`() {
        val manifest = BlocklistManifest(version = 12, listSha256 = goodSha, listBytes = 1024)
        assertFalse(BlocklistUpdate.isAcceptable(manifest, installedVersion = 12))
        assertFalse(BlocklistUpdate.isAcceptable(manifest, installedVersion = 13))
    }

    @Test
    fun `a malformed manifest is not acceptable even when it is newer`() {
        assertFalse(
            BlocklistUpdate.isAcceptable(
                BlocklistManifest(version = 0, listSha256 = goodSha, listBytes = 1024),
                installedVersion = null,
            ),
        )
        assertFalse(
            BlocklistUpdate.isAcceptable(
                BlocklistManifest(version = 5, listSha256 = "short", listBytes = 1024),
                installedVersion = null,
            ),
        )
        assertFalse(
            BlocklistUpdate.isAcceptable(
                BlocklistManifest(version = 5, listSha256 = goodSha, listBytes = 0),
                installedVersion = null,
            ),
        )
        assertFalse(
            BlocklistUpdate.isAcceptable(
                BlocklistManifest(version = 5, listSha256 = goodSha, listBytes = BlocklistUpdate.MAX_LIST_BYTES + 1),
                installedVersion = null,
            ),
        )
    }

    @Test
    fun `the declared size must be the size that arrived`() {
        val manifest = BlocklistManifest(version = 5, listSha256 = goodSha, listBytes = 2048)
        assertTrue(BlocklistUpdate.listSizeIsValid(manifest, 2048))
        assertFalse(BlocklistUpdate.listSizeIsValid(manifest, 2047))
        assertFalse(BlocklistUpdate.listSizeIsValid(manifest, 0))
        assertFalse(BlocklistUpdate.listSizeIsValid(manifest, BlocklistUpdate.MAX_LIST_BYTES + 1))
    }

    // ---- when to try ----------------------------------------------------

    @Test
    fun `a device that never checked is due`() {
        assertTrue(BlocklistUpdate.shouldCheck(null, nowMillis = 1_000L))
        assertTrue(BlocklistUpdate.shouldCheck(0L, nowMillis = 1_000L))
    }

    @Test
    fun `checking once a day is the floor`() {
        val now = 10_000_000_000L
        assertFalse(BlocklistUpdate.shouldCheck(now - 60_000L, now))
        assertTrue(BlocklistUpdate.shouldCheck(now - BlocklistUpdate.MIN_CHECK_INTERVAL_MS, now))
        assertTrue(BlocklistUpdate.shouldCheck(now - BlocklistUpdate.MIN_CHECK_INTERVAL_MS - 1, now))
    }

    @Test
    fun `a clock that jumped backwards does not block updates forever`() {
        assertTrue(BlocklistUpdate.shouldCheck(lastCheckedAtMillis = 9_000L, nowMillis = 1_000L))
    }

    @Test
    fun `the caps are the ones the documentation states`() {
        assertEquals(4 * 1024 * 1024, BlocklistUpdate.MAX_LIST_BYTES)
        assertEquals(64 * 1024, BlocklistUpdate.MAX_MANIFEST_BYTES)
        assertEquals(24L * 60L * 60L * 1000L, BlocklistUpdate.MIN_CHECK_INTERVAL_MS)
    }
}
