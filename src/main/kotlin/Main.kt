package id.canwar.minicoin

import id.canwar.minicoin.transaction.Transaction
import id.canwar.minicoin.utils.CryptoUtils
import id.canwar.minicoin.wallet.Wallet
import java.time.Instant

fun main() {

    // N8n Automation code review
    val chain = MiniCoin(difficulty = 4, miningReward = 50_0000_0000L)

    val alice = Wallet.create()
    val bob = Wallet.create()
    val miner = Wallet.create()

    chain.registerWallet(alice)
    chain.registerWallet(bob)
    chain.registerWallet(miner)

    // 1) Miner mining dulu supaya ada uang (reward)
    val b1 = chain.minePendingTransactions(miner.address)
    println("Mined #${b1.index} hash=${b1.hash.take(16)}.. reward to miner")

    println("Miner balance: ${chain.getBalance(miner.address)}")
    println("Alice balance: ${chain.getBalance(alice.address)}")
    println("Bob   balance: ${chain.getBalance(bob.address)}")
    println()

    // 2) Miner kirim ke Alice
    val tx1 = createSignedTransaction(miner, alice.address, 12_0000_0000L) // 12 coin
    chain.addToMempool(tx1)
    val b2 = chain.minePendingTransactions(miner.address)
    println("Mined #${b2.index} includes txs=${b2.transactions.size} (coinbase + mempool)")
    println("Miner balance: ${chain.getBalance(miner.address)}")
    println("Alice balance: ${chain.getBalance(alice.address)}")
    println()

    // 3) Alice kirim ke Bob
    val tx2 = createSignedTransaction(alice, bob.address, 3_5000_0000L) // 3.5 coin
    chain.addToMempool(tx2)
    val b3 = chain.minePendingTransactions(miner.address)
    println("Mined #${b3.index}")
    println("Alice balance: ${chain.getBalance(alice.address)}")
    println("Bob   balance: ${chain.getBalance(bob.address)}")
    println("Miner balance: ${chain.getBalance(miner.address)}")
    println()

    println("Chain valid? ${chain.isValid()}")
}

fun createSignedTransaction(from: Wallet, toAddress: String, amount: Long): Transaction {
    val timestamp = Instant.now().epochSecond
    val temp = Transaction(
        fromAddress = from.address,
        toAddress = toAddress,
        amount = amount,
        timestamp = timestamp,
        publicKeyB64 = CryptoUtils.b64(from.keyPair.public.encoded),
        signatureB64 = null
    )
    val sig = from.sign(temp.messageToSign())
    return temp.copy(signatureB64 = sig)
}