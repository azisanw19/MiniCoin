package id.canwar.minicoin.transaction

data class TxIn(
    val prevTxId: String,
    val prevOutIndex: Int,
    val signatureB64: String,
    val publicKeyB64: String
) {
    fun outpoint(): OutPoint = OutPoint(prevTxId, prevOutIndex)

    /** Message yang di-sign (sederhana). */
    fun messageToSign(): String = "$prevTxId:$prevOutIndex"
}