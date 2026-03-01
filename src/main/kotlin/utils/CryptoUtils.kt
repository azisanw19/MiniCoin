package id.canwar.minicoin.utils

import java.security.*
import java.security.spec.X509EncodedKeySpec
import java.util.*

object CryptoUtils {

    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun b64ToBytes(s: String): ByteArray = Base64.getDecoder().decode(s)

    fun pubKeyToAddress(pub: PublicKey): String {
        // Address sederhana: SHA-256(pubKeyEncoded) ambil 20 byte terakhir
        val hash = MessageDigest.getInstance("SHA-256").digest(pub.encoded)
        val last20 = hash.copyOfRange(hash.size - 20, hash.size)
        return last20.joinToString("") { "%02x".format(it) }
    }

    fun sign(privateKey: PrivateKey, message: String): String {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privateKey)
        sig.update(message.toByteArray())
        return b64(sig.sign())
    }

    fun verify(publicKey: PublicKey, message: String, signatureB64: String): Boolean {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initVerify(publicKey)
        sig.update(message.toByteArray())
        return sig.verify(b64ToBytes(signatureB64))
    }

    fun decodePublicKey(publicKeyB64: String): PublicKey {
        val bytes = b64ToBytes(publicKeyB64)
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePublic(X509EncodedKeySpec(bytes))
    }

}