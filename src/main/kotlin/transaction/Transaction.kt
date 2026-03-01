package id.canwar.minicoin.transaction

import id.canwar.minicoin.utils.CryptoUtils
import java.time.Instant

data class Transaction(
    val fromAddress: String?,           // null = coinbase (reward miner)
    val toAddress: String,
    val amount: Long,                   // pakai satuan "satoshi" versi kita (integer)
    val timestamp: Long = Instant.now().epochSecond,
    val publicKeyB64: String? = null,   // buat verifikasi signature (untuk tx normal)
    val signatureB64: String? = null    // tanda tangan pengirim
) {
    fun isCoinbase(): Boolean = fromAddress == null

    fun messageToSign(): String {
        // Harus konsisten dan mencakup field penting
        return "${fromAddress ?: "COINBASE"}|$toAddress|$amount|$timestamp"
    }

    fun txId(): String = CryptoUtils.sha256(messageToSign() + "|" + (signatureB64 ?: ""))
}