package id.canwar.minicoin.transaction

import id.canwar.minicoin.utils.CryptoUtils
import java.time.Instant

data class UtxoTransaction(
    val inputs: List<TxIn>,
    val outputs: List<TxOut>,
    val timestamp: Long = Instant.now().epochSecond
) {
    /** txid sederhana: hash dari inputs+outputs+timestamp. */
    fun txId(): String {
        val inStr = inputs.joinToString("|") { "${it.prevTxId}:${it.prevOutIndex}" }
        val outStr = outputs.joinToString("|") { "${it.amount}:${it.address}" }
        return CryptoUtils.sha256("$inStr->$outStr@$timestamp")
    }

    fun isCoinbase(): Boolean = inputs.isEmpty()
}