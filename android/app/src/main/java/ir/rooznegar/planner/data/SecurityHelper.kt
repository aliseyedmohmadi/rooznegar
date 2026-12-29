package ir.rooznegar.planner.data

import android.util.Base64
import ir.rooznegar.planner.model.AppData
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 100% compatible with Windows desktop SecurityHelper.cs:
 * PBKDF2-HMAC-SHA256 (100,000 iterations) + AES-256-CBC + HMAC-SHA256 (rooznegar-enc-v1)
 */
object SecurityHelper {
    const val PBKDF2_ITERATIONS = 100_000
    const val ENCRYPTED_FORMAT_TAG = "rooznegar-enc-v1"

    private fun randomBytes(count: Int): ByteArray = ByteArray(count).also { SecureRandom().nextBytes(it) }

    private fun deriveBytes(secret: String, salt: ByteArray, iterations: Int, byteLength: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, byteLength * 8)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun fixedTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun b64Encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun b64Decode(text: String): ByteArray = Base64.decode(text, Base64.DEFAULT)

    fun isAppLockEnabled(data: AppData): Boolean =
        data.getSetting("app_lock_enabled", "0") == "1" &&
            data.getSetting("app_lock_salt", "").isNotBlank() &&
            data.getSetting("app_lock_hash", "").isNotBlank()

    fun setAppLock(data: AppData, pinOrPassphrase: String): AppData {
        require(pinOrPassphrase.length >= 4) { "PIN must be at least 4 characters" }
        val salt = randomBytes(16)
        val hash = deriveBytes(pinOrPassphrase, salt, PBKDF2_ITERATIONS, 32)
        return data.withSettings(
            mapOf(
                "app_lock_salt" to b64Encode(salt),
                "app_lock_hash" to b64Encode(hash),
                "app_lock_enabled" to "1"
            )
        )
    }

    fun clearAppLock(data: AppData): AppData =
        data.withSettings(
            mapOf(
                "app_lock_salt" to "",
                "app_lock_hash" to "",
                "app_lock_enabled" to "0"
            )
        )

    fun verifyAppLock(data: AppData, candidate: String): Boolean {
        if (!isAppLockEnabled(data)) return true
        return try {
            val salt = b64Decode(data.getSetting("app_lock_salt", ""))
            val expected = b64Decode(data.getSetting("app_lock_hash", ""))
            val actual = deriveBytes(candidate, salt, PBKDF2_ITERATIONS, expected.size)
            fixedTimeEquals(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun isEncryptedEnvelope(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("{") && t.contains("\"rooznegar-enc-v1\"") && t.contains("\"ciphertext\"")
    }

    fun encryptBackupPayload(plainJson: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val salt = randomBytes(16)
        val iv = randomBytes(16)
        val keyMat = deriveBytes(passphrase, salt, PBKDF2_ITERATIONS, 64)
        val encKey = keyMat.copyOfRange(0, 32)
        val macKey = keyMat.copyOfRange(32, 64)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val mac = computeHmac(macKey, salt, iv, cipherBytes)
        return JSONObject().apply {
            put("encrypted", true)
            put("format", ENCRYPTED_FORMAT_TAG)
            put("iterations", PBKDF2_ITERATIONS)
            put("salt", b64Encode(salt))
            put("iv", b64Encode(iv))
            put("mac", b64Encode(mac))
            put("ciphertext", b64Encode(cipherBytes))
        }.toString(2)
    }

    fun decryptBackupPayload(envelopeJson: String, passphrase: String): String {
        val map = JSONObject(envelopeJson)
        val iter = map.optInt("iterations", PBKDF2_ITERATIONS).coerceIn(1000, 1_000_000)
        val salt = b64Decode(map.getString("salt"))
        val iv = b64Decode(map.getString("iv"))
        val expectedMac = b64Decode(map.getString("mac"))
        val cipherBytes = b64Decode(map.getString("ciphertext"))

        val keyMat = deriveBytes(passphrase, salt, iter, 64)
        val encKey = keyMat.copyOfRange(0, 32)
        val macKey = keyMat.copyOfRange(32, 64)

        val actualMac = computeHmac(macKey, salt, iv, cipherBytes)
        if (!fixedTimeEquals(expectedMac, actualMac)) {
            throw IllegalArgumentException("Wrong passphrase or corrupted backup")
        }

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun computeHmac(macKey: ByteArray, salt: ByteArray, iv: ByteArray, cipher: ByteArray): ByteArray {
        val hmac = Mac.getInstance("HmacSHA256")
        hmac.init(SecretKeySpec(macKey, "HmacSHA256"))
        hmac.update(salt)
        hmac.update(iv)
        return hmac.doFinal(cipher)
    }
}
