package id.canwar.minicoin

import id.canwar.minicoin.wallet.Wallet

fun main() {
    val chain = MiniCoin(difficulty = 4, blockReward = 50_0000_0000L)

    val miner = Wallet.create()
    val alice = Wallet.create()
    val bob = Wallet.create()

    chain.registerWallet(miner)
    chain.registerWallet(alice)
    chain.registerWallet(bob)

    // Mine first block to get initial coins
    val b1 = chain.minePendingTransactions(miner.address)
    println("Mined #${b1.height}, miner balance=${chain.getBalance(miner.address)}")
    println()

    println("Miner balance: ${chain.getBalance(miner.address)}")
    println("Alice balance: ${chain.getBalance(alice.address)}")
    println("Bob   balance: ${chain.getBalance(bob.address)}")
    println()

    // Miner sends to Alice
    val tx1 = chain.createTransaction(miner, alice.address, 12_0000_0000L)
    chain.addToMempool(tx1)
    val b2 = chain.minePendingTransactions(miner.address)
    println("Mined #${b2.height}, miner=${chain.getBalance(miner.address)}, alice=${chain.getBalance(alice.address)}")

    // Alice sends to Bob
    val tx2 = chain.createTransaction(alice, bob.address, 3_5000_0000L)
    chain.addToMempool(tx2)
    val b3 = chain.minePendingTransactions(miner.address)
    println("Mined #${b3.height}, alice=${chain.getBalance(alice.address)}, bob=${chain.getBalance(bob.address)}")

    println("Chain valid? ${chain.isValid()}")

    println("Alice UTXOs: ${chain.listUtxos(alice.address)}")
}