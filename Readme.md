# MiniCoin

MiniCoin adalah implementasi sederhana block + cryptocurrency menggunakan Kotlin.

Project ini dibuat untuk memahami konsep fundamental di balik Bitcoin dan block modern, seperti:
- Blockchain structure
- Proof of Work (PoW)
- Wallet (public/private key)
- Digital signature 
- Mempool 
- Mining reward 
- Merkle root 
- Transaction validation 
- Account-based ledger

> ⚠️ Ini adalah project edukasi. Tidak aman untuk production.

## Arsitektur Saat Ini (Account-Based Model)

### Blockchain

Block memiliki:
- index
- timestamp
- previousHash
- nonce
- merkleRoot
- hash
- list transaksi
- Menggunakan SHA-256
- Proof-of-Work sederhana (leading zero difficulty)

### Wallet

- Menggunakan Elliptic Curve Cryptography (EC)
- Curve: secp256r1 (P-256)
- Menghasilkan:
  - Private key 
  - Public key 
  - Address (hash dari public key)
- Bisa menandatangani transaksi

### Transaction

- fromAddress
- toAddress
- amount
- timestamp
- signature
- publicKey

Validasi:

- Signature valid
- Public key cocok dengan address 
- Saldo cukup

### Mining

- Miner memanggil minePendingTransactions()
- Block baru berisi:
  - Coinbase transaction (reward)
  - Semua transaksi dari mempool 
- Mining menggunakan Proof-of-Work 
- Reward ditambahkan ke miner

### Ledger Model (Saat Ini)

Model yang digunakan sekarang adalah:

```
Account-Based Ledger
```

Saldo dihitung dari:

```
Total received - Total sent
```

Saldo dihitung dengan membaca seluruh block.

## Fitur yang Sudah Ada

- [x] Blockchain 
- [x] Block validation 
- [x] Merkle root 
- [x] Wallet (keypair + signature)
- [x] Mempool 
- [x] Mining reward 
- [x] Proof-of-Work 
- [x] Transaction signature verification 
- [x] Temporary ledger simulation (anti double-spend per block)

## Limitasi Saat Ini

- ❌ Tidak menggunakan UTXO model 
- ❌ Tidak ada transaction fee 
- ❌ Tidak ada block size limit 
- ❌ Tidak ada difficulty adjustment 
- ❌ Tidak ada supply cap / halving 
- ❌ Tidak ada persistence (data hilang saat restart)
- ❌ Tidak ada P2P network 
- ❌ Tidak ada fork handling

## Roadmap Berikutnya

Project akan dikembangkan ke arah:

### Phase 2 – UTXO Model

- Replace account model dengan UTXO set
- Input referencing previous outputs 
- Double-spend prevention via UTXO removal

### Phase 3 – Monetary Policy

- Halving mechanism 
- Supply cap 
- Fee system

### Phase 4 – Realistic Mining

- Block size limit 
- Mempool prioritization by fee
- Difficulty adjustment

### Phase 5 – Distributed Node

- P2P networking 
- Longest chain rule 
- Fork resolution

## Struktur Project (Simplified)

```
MiniCoin
 ├── block
 ├── transaction
 ├── wallet
 └── utils
 ```

