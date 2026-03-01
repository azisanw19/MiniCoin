package id.canwar.minicoin

import id.canwar.minicoin.block.Block
import id.canwar.minicoin.transaction.*
import id.canwar.minicoin.utils.CryptoUtils
import id.canwar.minicoin.wallet.Wallet
import java.security.PublicKey
import java.time.Instant

class MiniCoin(
    private val difficulty: Int = 4,
    private val blockReward: Long = 50_0000_0000L
) {
    private val chain: MutableList<Block> = mutableListOf(Block.genesis())
    private val mempool: MutableList<UtxoTransaction> = mutableListOf()
    private val utxoSet: MutableMap<OutPoint, TxOut> = mutableMapOf()

    // (Optional) registry biar gampang debug / verify address known (sebenarnya gak wajib)
    private val addressBook: MutableMap<String, PublicKey> = mutableMapOf()

    fun registerWallet(wallet: Wallet) {
        addressBook[wallet.address] = wallet.keyPair.public
    }

    fun latestBlock(): Block = chain.last()
    fun allBlocks(): List<Block> = chain.toList()

    // ---------- Public API ----------

    /** Tambahkan tx ke mempool (dicek valid terhadap utxoSet saat ini + mempool double-spend). */
    fun addToMempool(tx: UtxoTransaction) {
        require(!tx.isCoinbase()) { "Coinbase tx should be created by miner, not added to mempool." }
        require(tx.outputs.isNotEmpty()) { "Transaction must have outputs." }
        require(tx.outputs.all { it.amount > 0 }) { "All outputs must be > 0." }

        // Cegah double-spend di mempool: outpoint yang sudah dipakai tx lain di mempool tidak boleh dipakai lagi
        val alreadySpent = mempool.flatMap { it.inputs }.map { it.outpoint() }.toSet()
        if (tx.inputs.any { it.outpoint() in alreadySpent }) {
            throw IllegalArgumentException("Double-spend detected in mempool (same UTXO referenced).")
        }

        // Validasi signatures + totalInput >= totalOutput terhadap utxoSet saat ini
        validateTxAgainstUtxoSet(tx, utxoSet)

        mempool.add(tx)
    }

    /** Mine 1 block: coinbase + beberapa tx dari mempool (saat ini: ambil semua). */
    fun minePendingTransactions(minerAddress: String): Block {
        // Coinbase: reward ke miner
        val coinbase = UtxoTransaction(
            inputs = emptyList(),
            outputs = listOf(TxOut(blockReward, minerAddress))
        )

        // Candidate txs: coinbase + semua mempool
        val candidate = listOf(coinbase) + mempool.toList()

        // Apply ke UTXO temp dulu (biar atomic: kalau ada 1 tx gagal, block dibatalkan)
        val tempUtxo = utxoSet.toMutableMap()
        for (tx in candidate) {
            applyTxToUtxoSet(tx, tempUtxo) // will throw jika invalid
        }

        // PoW
        val prev = latestBlock()
        val height = prev.height + 1
        val timestamp = Instant.now().epochSecond
        val prevHash = prev.hash
        val merkle = Block.merkleRoot(candidate)

        val targetPrefix = "0".repeat(difficulty)
        var nonce = 0L
        while (true) {
            val hash = Block.calculateHash(height, timestamp, prevHash, nonce, merkle)
            if (hash.startsWith(targetPrefix)) {
                // Commit state
                val block = Block(height, timestamp, prevHash, nonce, merkle, hash, candidate)
                chain.add(block)

                utxoSet.clear()
                utxoSet.putAll(tempUtxo)

                mempool.clear()
                return block
            }
            nonce++
        }
    }

    /** Balance = jumlah semua UTXO milik address. */
    fun getBalance(address: String): Long {
        return utxoSet.values
            .filter { it.address == address }
            .sumOf { it.amount }
    }

    /** List UTXO untuk address (buat wallet selection / debug). */
    fun listUtxos(address: String): List<Pair<OutPoint, TxOut>> {
        return utxoSet.entries
            .filter { it.value.address == address }
            .map { it.key to it.value }
    }

    /** Buat transaksi dari wallet dengan memilih UTXO, bikin change output, dan sign inputs. */
    fun createTransaction(from: Wallet, toAddress: String, amount: Long): UtxoTransaction {
        require(amount > 0) { "Amount must be > 0" }

        // Select UTXO (simple: ambil dari yang kecil ke besar biar cepat cukup)
        val available = listUtxos(from.address).sortedBy { it.second.amount }

        var collected = 0L
        val selected = mutableListOf<Pair<OutPoint, TxOut>>()
        for (p in available) {
            selected.add(p)
            collected += p.second.amount
            if (collected >= amount) break
        }
        if (collected < amount) throw IllegalStateException("Insufficient funds: have=$collected need=$amount")

        // Build inputs (sign each outpoint)
        val inputs = selected.map { (outpoint, _) ->
            val msg = "${outpoint.txId}:${outpoint.index}"
            TxIn(
                prevTxId = outpoint.txId,
                prevOutIndex = outpoint.index,
                signatureB64 = from.sign(msg),
                publicKeyB64 = CryptoUtils.b64(from.keyPair.public.encoded)
            )
        }

        // Outputs: recipient + change
        val outputs = mutableListOf<TxOut>()
        outputs.add(TxOut(amount, toAddress))

        val change = collected - amount
        if (change > 0) outputs.add(TxOut(change, from.address))

        return UtxoTransaction(inputs, outputs)
    }

    /** Verifikasi chain + PoW + merkle + rebuild UTXO dari genesis. */
    fun isValid(): Boolean {
        if (chain.isEmpty()) return false
        if (chain.first().previousHash != "0".repeat(64)) return false

        // Validate blocks linking + pow + merkle
        for (i in 1 until chain.size) {
            val cur = chain[i]
            val prev = chain[i - 1]

            if (cur.previousHash != prev.hash) return false
            if (!cur.hash.startsWith("0".repeat(difficulty))) return false

            val mr = Block.merkleRoot(cur.transactions)
            if (mr != cur.merkleRoot) return false

            val recalculated = Block.calculateHash(cur.height, cur.timestamp, cur.previousHash, cur.nonce, cur.merkleRoot)
            if (recalculated != cur.hash) return false
        }

        // Rebuild UTXO from scratch and compare (optional heavy check)
        val rebuilt = mutableMapOf<OutPoint, TxOut>()
        for (i in 1 until chain.size) {
            val blk = chain[i]
            // Rule sederhana: coinbase harus 1 dan harus pertama
            if (blk.transactions.isNotEmpty()) {
                val coinbases = blk.transactions.count { it.isCoinbase() }
                if (coinbases != 1) return false
                if (!blk.transactions.first().isCoinbase()) return false
            }
            for (tx in blk.transactions) {
                try {
                    applyTxToUtxoSet(tx, rebuilt)
                } catch (_: Exception) {
                    return false
                }
            }
        }

        // Compare with current utxoSet
        return rebuilt == utxoSet
    }

    // ---------- Internal validation / apply ----------

    private fun validateTxAgainstUtxoSet(tx: UtxoTransaction, utxos: Map<OutPoint, TxOut>) {
        require(tx.inputs.isNotEmpty()) { "Non-coinbase tx must have inputs." }

        // No duplicate inputs inside tx
        val inOutpoints = tx.inputs.map { it.outpoint() }
        if (inOutpoints.size != inOutpoints.toSet().size) {
            throw IllegalArgumentException("Transaction has duplicate inputs (same UTXO referenced twice).")
        }

        var totalIn = 0L
        var totalOut = tx.outputs.sumOf { it.amount }
        if (totalOut <= 0) throw IllegalArgumentException("Total output must be > 0")

        for (input in tx.inputs) {
            val out = utxos[input.outpoint()] ?: throw IllegalArgumentException("Referenced UTXO not found (spent or never existed).")

            val pub = CryptoUtils.decodePublicKey(input.publicKeyB64)
            val addr = CryptoUtils.pubKeyToAddress(pub)

            if (addr != out.address) throw IllegalArgumentException("Public key does not match UTXO owner address.")

            // verify signature
            if (!CryptoUtils.verify(pub, input.messageToSign(), input.signatureB64)) {
                throw IllegalArgumentException("Invalid signature for input ${input.outpoint()}.")
            }

            totalIn += out.amount
        }

        if (totalIn < totalOut) throw IllegalArgumentException("Inputs < outputs (creating money). in=$totalIn out=$totalOut")
        // fee = totalIn - totalOut (boleh 0 untuk sekarang)
    }

    private fun applyTxToUtxoSet(tx: UtxoTransaction, utxos: MutableMap<OutPoint, TxOut>) {
        require(tx.outputs.isNotEmpty()) { "Transaction must have outputs." }
        require(tx.outputs.all { it.amount > 0 }) { "All outputs must be > 0." }

        if (!tx.isCoinbase()) {
            validateTxAgainstUtxoSet(tx, utxos)

            // Remove spent
            for (input in tx.inputs) {
                utxos.remove(input.outpoint())
            }
        }
        // Add new UTXO
        val id = tx.txId()
        tx.outputs.forEachIndexed { idx, out ->
            utxos[OutPoint(id, idx)] = out
        }
    }
}