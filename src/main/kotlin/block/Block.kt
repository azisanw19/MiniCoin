package id.canwar.minicoin.block

import id.canwar.minicoin.transaction.Transaction
import id.canwar.minicoin.transaction.UtxoTransaction
import id.canwar.minicoin.utils.CryptoUtils
import java.time.Instant

data class Block(
    val height: Int,
    val timestamp: Long,
    val previousHash: String,
    val nonce: Long,
    val merkleRoot: String,
    val hash: String,
    val transactions: List<UtxoTransaction>
) {
    companion object {
        fun merkleRoot(txs: List<UtxoTransaction>): String {
            if (txs.isEmpty()) return CryptoUtils.sha256("EMPTY")
            var level = txs.map { it.txId() }
            while (level.size > 1) {
                val next = mutableListOf<String>()
                var i = 0
                while (i < level.size) {
                    val left = level[i]
                    val right = if (i + 1 < level.size) level[i + 1] else left
                    next.add(CryptoUtils.sha256(left + right))
                    i += 2
                }
                level = next
            }
            return level.first()
        }

        fun calculateHash(height: Int, timestamp: Long, previousHash: String, nonce: Long, merkleRoot: String): String {
            return CryptoUtils.sha256("$height|$timestamp|$previousHash|$nonce|$merkleRoot")
        }

        fun genesis(): Block {
            val height = 0
            val timestamp = Instant.now().epochSecond
            val prev = "0".repeat(64)
            val txs = emptyList<UtxoTransaction>()
            val mr = merkleRoot(txs)
            val nonce = 0L
            val hash = calculateHash(height, timestamp, prev, nonce, mr)
            return Block(height, timestamp, prev, nonce, mr, hash, txs)
        }
    }
}