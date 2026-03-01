package id.canwar.minicoin.block

import id.canwar.minicoin.transaction.Transaction
import id.canwar.minicoin.utils.CryptoUtils
import java.time.Instant

data class Block(
    val index: Int,
    val timestamp: Long,
    val previousHash: String,
    val nonce: Long,
    val transactions: List<Transaction>,
    val merkleRoot: String,
    val hash: String
) {
    companion object {
        fun genesis(): Block {
            val index = 0
            val timestamp = Instant.now().epochSecond
            val previousHash = "0".repeat(64)
            val txs = listOf<Transaction>()
            val merkle = merkleRoot(txs)
            val nonce = 0L
            val hash = calculateHash(index, timestamp, previousHash, nonce, merkle)
            return Block(index, timestamp, previousHash, nonce, txs, merkle, hash)
        }

        fun merkleRoot(txs: List<Transaction>): String {
            if (txs.isEmpty()) return CryptoUtils.sha256("EMPTY")
            var level = txs.map { it.txId() }

            while (level.size > 1) {
                val next = mutableListOf<String>()
                var i = 0
                while (i < level.size) {
                    val left = level[i]
                    val right = if (i + 1 < level.size) level[i + 1] else left // duplicate last
                    next.add(CryptoUtils.sha256(left + right))
                    i += 2
                }
                level = next
            }
            return level.first()
        }

        fun calculateHash(
            index: Int,
            timestamp: Long,
            previousHash: String,
            nonce: Long,
            merkleRoot: String
        ): String {
            val payload = "$index|$timestamp|$previousHash|$nonce|$merkleRoot"
            return CryptoUtils.sha256(payload)
        }
    }
}