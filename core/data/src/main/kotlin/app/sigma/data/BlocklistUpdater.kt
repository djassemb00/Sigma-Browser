package app.sigma.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Downloads a signed blocklist and installs it only if every check passes.
 *
 * Protocol (documented in `docs/BLOCKLIST_AR.md`):
 *  - `GET <sourceUrl>` returns the manifest JSON, at most 64 KiB.
 *  - `GET <sourceUrl>.sig` returns a base64 RSA (`SHA256withRSA`) signature over
 *    the **exact manifest bytes**, at most 1 KiB.
 *  - `GET <directory>/rules.txt` returns the list, its size and SHA-256 must
 *    match the manifest, at most 4 MiB.
 *
 * Failures are values, never exceptions: the settings row has to be able to say
 * *why* nothing was updated. Nothing here runs on its own — the caller decides
 * when, and the default policy is at most once a day.
 */
class BlocklistUpdater(
    context: Context,
    private val sourceUrl: String,
    private val publicKeyBase64: String,
) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val directory = File(context.applicationContext.filesDir, DIRECTORY_NAME)
    private val listFile = File(directory, LIST_FILE_NAME)
    private val manifestFile = File(directory, MANIFEST_FILE_NAME)

    /** False in every build that did not compile in both a URL and a key. */
    val isConfigured: Boolean
        get() = sourceUrl.isNotBlank() &&
            publicKeyBase64.isNotBlank() &&
            BlocklistUpdate.isHttps(sourceUrl)

    /** Version of the list actually installed, or null when only the bundled one exists. */
    fun installedVersion(): Int? {
        if (!listFile.isFile) return null
        return readInstalledManifest()?.version
    }

    fun installedRuleCount(): Int? {
        if (!listFile.isFile) return null
        return runCatching { countRules(listFile.readText()) }.getOrNull()?.takeIf { it > 0 }
    }

    /**
     * Host rules from the installed list, or empty when only the bundled list
     * exists. Blocking on an I/O error would be worse than using bundled rules,
     * so a failure degrades to "no downloaded rules".
     */
    fun installedHosts(maxRules: Int = BlocklistUpdate.MAX_HOST_RULES): List<String> {
        if (!listFile.isFile) return emptyList()
        return runCatching { BlocklistUpdate.parseHosts(listFile.readText(), maxRules) }
            .getOrDefault(emptyList())
    }

    fun lastCheckedAt(): Long? = prefs.getLong(KEY_LAST_CHECK, 0L).takeIf { it > 0L }

    sealed interface UpdateResult {
        /** This build has no source URL or no signing key. */
        data object NotConfigured : UpdateResult

        /** The server has nothing newer than what is installed. */
        data object UpToDate : UpdateResult

        data class Updated(val version: Int, val rules: Int) : UpdateResult

        data class Failed(val reason: Reason) : UpdateResult
    }

    enum class Reason {
        NOT_HTTPS,
        NETWORK,
        BAD_MANIFEST,
        BAD_SIGNATURE,
        BAD_CHECKSUM,
        TOO_LARGE,
    }

    suspend fun check(force: Boolean = false): UpdateResult = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext UpdateResult.NotConfigured
        if (!BlocklistUpdate.isHttps(sourceUrl)) {
            return@withContext UpdateResult.Failed(Reason.NOT_HTTPS)
        }

        val now = System.currentTimeMillis()
        if (!force && !BlocklistUpdate.shouldCheck(lastCheckedAt(), now)) {
            return@withContext UpdateResult.UpToDate
        }

        val manifestBytes = fetch(sourceUrl, BlocklistUpdate.MAX_MANIFEST_BYTES)
            ?: return@withContext UpdateResult.Failed(Reason.NETWORK)
        if (manifestBytes.size > BlocklistUpdate.MAX_MANIFEST_BYTES) {
            return@withContext UpdateResult.Failed(Reason.TOO_LARGE)
        }
        val signatureBytes = fetch("${sourceUrl.trimEnd('/')}.sig", BlocklistUpdate.MAX_SIGNATURE_BYTES)
            ?: return@withContext UpdateResult.Failed(Reason.NETWORK)
        if (!signatureIsValid(manifestBytes, signatureBytes)) {
            // Deliberately before parsing: nothing unsigned is even interpreted.
            return@withContext UpdateResult.Failed(Reason.BAD_SIGNATURE)
        }

        val manifest = parseManifest(manifestBytes)
            ?: return@withContext UpdateResult.Failed(Reason.BAD_MANIFEST)
        if (BlocklistUpdate.normalizeSha256(manifest.listSha256) == null ||
            manifest.listBytes !in 1..BlocklistUpdate.MAX_LIST_BYTES
        ) {
            return@withContext UpdateResult.Failed(Reason.BAD_MANIFEST)
        }
        if (!BlocklistUpdate.isAcceptable(manifest, installedVersion())) {
            // A signed but older release: record the attempt and move on.
            prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
            return@withContext UpdateResult.UpToDate
        }

        val listBytes = fetch(listUrlFor(sourceUrl), BlocklistUpdate.MAX_LIST_BYTES + 1)
            ?: return@withContext UpdateResult.Failed(Reason.NETWORK)
        if (listBytes.size > BlocklistUpdate.MAX_LIST_BYTES) {
            return@withContext UpdateResult.Failed(Reason.TOO_LARGE)
        }
        if (!BlocklistUpdate.listSizeIsValid(manifest, listBytes.size)) {
            return@withContext UpdateResult.Failed(Reason.BAD_MANIFEST)
        }
        if (!BlocklistUpdate.checksumMatches(manifest.listSha256, sha256Hex(listBytes))) {
            return@withContext UpdateResult.Failed(Reason.BAD_CHECKSUM)
        }

        val rules = countRules(String(listBytes, Charsets.UTF_8))
        if (rules <= 0) return@withContext UpdateResult.Failed(Reason.BAD_MANIFEST)
        if (!store(listBytes, manifestBytes)) {
            return@withContext UpdateResult.Failed(Reason.NETWORK)
        }
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
        UpdateResult.Updated(version = manifest.version, rules = rules)
    }

    // ---- network -------------------------------------------------------

    /** One GET, hard-capped, HTTPS only, no redirects. Null on any failure. */
    private fun fetch(url: String, maxBytes: Int): ByteArray? {
        if (!BlocklistUpdate.isHttps(url)) return null
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return null
        }
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // A redirect could move a signed first hop to an unsigned host.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    if (output.size() > maxBytes) return null
                }
            }
            output.toByteArray()
        } catch (e: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun signatureIsValid(manifest: ByteArray, signatureResponse: ByteArray): Boolean = try {
        // The signature file is base64 text (tools/blocklist_publish.py writes it
        // that way, and an ASCII-only artifact survives static hosting intact).
        val signature = Base64.decode(
            String(signatureResponse, Charsets.UTF_8).trim(),
            Base64.DEFAULT,
        )
        val keyBytes = Base64.decode(publicKeyBase64, Base64.DEFAULT)
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
        Signature.getInstance("SHA256withRSA").run {
            initVerify(key)
            update(manifest)
            verify(signature)
        }
    } catch (e: Exception) {
        // A malformed key or signature is a failed verification, not a crash.
        false
    }

    // ---- parsing and storage -------------------------------------------

    private fun parseManifest(bytes: ByteArray): BlocklistManifest? = try {
        val json = JSONObject(String(bytes, Charsets.UTF_8))
        val version = json.optInt("version", 0)
        if (version < 1) {
            null
        } else {
            BlocklistManifest(
                version = version,
                listSha256 = json.optString("list_sha256", ""),
                listBytes = json.optInt("list_bytes", -1),
            )
        }
    } catch (e: Exception) {
        null
    }

    private fun readInstalledManifest(): BlocklistManifest? =
        runCatching { parseManifest(manifestFile.readBytes()) }.getOrNull()

    /** Write both files through temporary names so a reader never sees half a list. */
    private fun store(list: ByteArray, manifest: ByteArray): Boolean {
        return try {
            if (!directory.isDirectory && !directory.mkdirs()) {
                false
            } else {
                val tempList = File(directory, "$LIST_FILE_NAME.tmp")
                tempList.writeBytes(list)
                if (!tempList.renameTo(listFile)) {
                    tempList.delete()
                    false
                } else {
                    val tempManifest = File(directory, "$MANIFEST_FILE_NAME.tmp")
                    tempManifest.writeBytes(manifest)
                    if (!tempManifest.renameTo(manifestFile)) {
                        tempManifest.delete()
                        false
                    } else {
                        true
                    }
                }
            }
        } catch (e: IOException) {
            false
        }
    }

    /** `<dir>/rules.txt` next to the manifest. A bare host gets `/rules.txt`. */
    private fun listUrlFor(base: String): String {
        val trimmed = base.trimEnd('/')
        val schemeEnd = trimmed.indexOf("://") + 3
        val lastSlash = trimmed.lastIndexOf('/')
        val parent = if (lastSlash > schemeEnd) trimmed.substring(0, lastSlash) else trimmed
        return "$parent/$LIST_FILE_NAME"
    }

    private fun countRules(text: String): Int = text.lineSequence()
        .map { it.trim() }
        .count { line -> line.isNotEmpty() && !line.startsWith("#") && !line.startsWith("!") }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val builder = StringBuilder(digest.size * 2)
        digest.forEach { byte ->
            val value = byte.toInt()
            builder.append(HEX[(value shr 4) and 0x0F]).append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    private companion object {
        const val PREFS_NAME = "blocklist"
        const val KEY_LAST_CHECK = "last_check"
        const val DIRECTORY_NAME = "blocklist"
        const val LIST_FILE_NAME = "rules.txt"
        const val MANIFEST_FILE_NAME = "manifest.json"
        const val TIMEOUT_MS = 10_000
        const val USER_AGENT = "SigmaWeb-Blocklist/1"
        val HEX = "0123456789abcdef".toCharArray()
    }
}
