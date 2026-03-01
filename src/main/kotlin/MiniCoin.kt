package id.canwar.minicoin

import id.canwar.minicoin.block.Block
import id.canwar.minicoin.transaction.Transaction
import id.canwar.minicoin.utils.CryptoUtils
import id.canwar.minicoin.wallet.Wallet
import java.security.PublicKey
import java.time.Instant

class MiniCoin(
    private val difficulty: Int = 4,
    private val miningReward: Long = 50_0000_0000L // 50 coin in "satoshi-like" units (contoh)
) {
    private val chain: MutableList<Block> = mutableListOf(Block.genesis())
    private val mempool: MutableList<Transaction> = mutableListOf()

    // Registry sederhana: address -> publicKey
    // Supaya node bisa verify signature dari address yang klaim mengirim.
    private val addressBook: MutableMap<String, PublicKey> = mutableMapOf()

    fun registerWallet(wallet: Wallet) {
        addressBook[wallet.address] = wallet.keyPair.public
    }

    fun latestBlock(): Block = chain.last()
    fun allBlocks(): List<Block> = chain.toList()

    fun addToMempool(tx: Transaction) {
        require(tx.amount > 0) { "Amount must be > 0" }
        require(!tx.isCoinbase()) { "Coinbase tx can't be submitted to mempool directly" }

        // Signature & public key must exist
        require(tx.publicKeyB64 != null && tx.signatureB64 != null) {
            "publicKeyB64 and signatureB64 are required"
        }

        // Verify pubkey matches fromAddress
        val pub = decodePublicKey(tx.publicKeyB64)
        val derivedAddr = CryptoUtils.pubKeyToAddress(pub)
        require(derivedAddr == tx.fromAddress) {
            "Public key does not match fromAddress"
        }

        // Verify signature
        require(CryptoUtils.verify(pub, tx.messageToSign(), tx.signatureB64)) {
            "Invalid signature"
        }

        // Cek saldo cukup (pakai ledger account-based sederhana)
        val bal = getBalance(tx.fromAddress!!)
        require(bal >= tx.amount) {
            "Insufficient balance. Have=$bal need=${tx.amount}"
        }

        mempool.add(tx)
    }

    fun minePendingTransactions(minerAddress: String): Block {
        require(addressBook.containsKey(minerAddress)) { "Miner address not registered" }

        // Coinbase tx (reward)
        val coinbase = Transaction(
            fromAddress = null,
            toAddress = minerAddress,
            amount = miningReward,
            publicKeyB64 = null,
            signatureB64 = null
        )

        // Ambil transaksi dari mempool (sederhana: ambil semua)
        val txs = listOf(coinbase) + mempool.toList()

        // Validasi semua tx sebelum mining (antisipasi double-spend sederhana)
        // Karena kita pakai account-balance, kita simulasi apply ke "temp ledger".
        require(validateTransactionsAgainstTempLedger(txs)) { "Transactions invalid for this block" }

        val prev = latestBlock()
        val index = prev.index + 1
        val timestamp = Instant.now().epochSecond
        val previousHash = prev.hash
        val merkle = Block.merkleRoot(txs)

        val targetPrefix = "0".repeat(difficulty)
        var nonce = 0L
        while (true) {
            val hash = Block.calculateHash(index, timestamp, previousHash, nonce, merkle)
            if (hash.startsWith(targetPrefix)) {
                val block = Block(index, timestamp, previousHash, nonce, txs, merkle, hash)
                chain.add(block)
                mempool.clear()
                return block
            }
            nonce++
        }
    }

    fun isValid(): Boolean {
        if (chain.isEmpty()) return false
        if (chain.first().previousHash != "0".repeat(64)) return false

        for (i in 1 until chain.size) {
            val cur = chain[i]
            val prev = chain[i - 1]

            if (cur.previousHash != prev.hash) return false

            val merkle = Block.merkleRoot(cur.transactions)
            if (merkle != cur.merkleRoot) return false

            val recalculated = Block.calculateHash(cur.index, cur.timestamp, cur.previousHash, cur.nonce, cur.merkleRoot)
            if (recalculated != cur.hash) return false

            if (!cur.hash.startsWith("0".repeat(difficulty))) return false

            // Validate tx signatures + balances per block
            if (!validateBlockTransactions(cur.transactions)) return false
        }
        return true
    }

    fun getBalance(address: String): Long {
        // Account-based ledger: hitung dari seluruh chain:
        // + semua tx masuk ke address
        // - semua tx keluar dari address
        var bal = 0L
        for (b in chain) {
            for (tx in b.transactions) {
                if (tx.toAddress == address) bal += tx.amount
                if (tx.fromAddress == address) bal -= tx.amount
            }
        }
        return bal
    }

    // -------------------- Internal validation --------------------

    private fun validateBlockTransactions(txs: List<Transaction>): Boolean {
        // 1) Coinbase hanya boleh 1 dan harus di awal (aturan sederhana)
        if (txs.isNotEmpty()) {
            val coinbases = txs.count { it.isCoinbase() }
            if (coinbases != 1) return false
            if (!txs.first().isCoinbase()) return false
        }

        // 2) Verify semua tx normal signature + pubkey match + amount > 0
        for (tx in txs) {
            if (tx.isCoinbase()) continue
            if (tx.amount <= 0) return false
            if (tx.fromAddress == null || tx.publicKeyB64 == null || tx.signatureB64 == null) return false

            val pub = decodePublicKey(tx.publicKeyB64)
            val derivedAddr = CryptoUtils.pubKeyToAddress(pub)
            if (derivedAddr != tx.fromAddress) return false
            if (!CryptoUtils.verify(pub, tx.messageToSign(), tx.signatureB64)) return false
        }

        // 3) Validate balances with temp ledger apply
        return validateTransactionsAgainstTempLedger(txs)
    }

    private fun validateTransactionsAgainstTempLedger(txs: List<Transaction>): Boolean {
        // Ledger sementara: mulai dari balances chain saat ini
        val temp = mutableMapOf<String, Long>()

        fun bal(addr: String): Long = temp.getOrPut(addr) { getBalance(addr) }
        fun add(addr: String, delta: Long) { temp[addr] = bal(addr) + delta }

        for (tx in txs) {
            if (tx.isCoinbase()) {
                add(tx.toAddress, tx.amount)
                continue
            }

            val from = tx.fromAddress!!
            val to = tx.toAddress
            val amt = tx.amount

            if (bal(from) < amt) return false
            add(from, -amt)
            add(to, +amt)
        }
        return true
    }

    private fun decodePublicKey(publicKeyB64: String): PublicKey {
        val bytes = CryptoUtils.b64ToBytes(publicKeyB64)
        val kf = java.security.KeyFactory.getInstance("EC")
        return kf.generatePublic(java.security.spec.X509EncodedKeySpec(bytes))
    }
}