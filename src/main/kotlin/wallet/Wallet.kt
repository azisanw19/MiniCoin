package id.canwar.minicoin.wallet

import id.canwar.minicoin.utils.CryptoUtils
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

class Wallet private constructor(
    val keyPair: KeyPair
) {
    val address: String = CryptoUtils.pubKeyToAddress(keyPair.public)

    fun sign(message: String): String = CryptoUtils.sign(keyPair.private, message)

    companion object {
        fun create(): Wallet {
            val kpg = KeyPairGenerator.getInstance("EC")
            // P-256 (secp256r1). Bitcoin asli pakai secp256k1.
            kpg.initialize(ECGenParameterSpec("secp256r1"))
            return Wallet(kpg.generateKeyPair())
        }
    }
}