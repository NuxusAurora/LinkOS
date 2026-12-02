package dev.linkos.core

/** A router sees only the path and the endpoint-encrypted record. All callbacks run
 * on the session owner's dispatcher. Delivery must authenticate the original sender.
 */
internal class MeshForwarder(
    private val local: String,
    private val clockMillis: () -> Long,
    private val deliver: (String, ByteArray) -> Unit
) {
    data class Record(val id: String, val path: List<String>, val ciphertext: ByteArray)

    private val neighbours = mutableMapOf<String, (Record) -> Unit>()
    private val seen = LinkedHashMap<Pair<String,String>, Long>()

    fun attach(peer: String, send: (Record) -> Unit): () -> Unit {
        require(peer != local && PairingProtocol.validId(peer))
        neighbours[peer] = send
        return { if (neighbours[peer] === send) neighbours.remove(peer) }
    }

    fun originate(destination: String, graph: Map<String, Set<String>>, ciphertext: ByteArray): Boolean {
        val path = meshPath(local, destination, graph + (local to neighbours.keys.toSet())) ?: return false
        val record = Record(PeerPairingTicket.nonce(), path, ciphertext.copyOf())
        return forward(record, null)
    }

    fun receive(previous: String, record: Record): Boolean =
        previous in neighbours && forward(record, previous)

    private fun forward(record: Record, previous: String?): Boolean {
        val path = record.path
        if (path.size !in 2..9 || path.any { !PairingProtocol.validId(it) } ||
            path.toSet().size != path.size || record.ciphertext.size !in 1..65536 ||
            record.id.length != 44 || runCatching { PairingProtocol.decode(record.id).size }.getOrNull() != 32) return false
        val index = path.indexOf(local)
        if (index < 0 || path.getOrNull(index - 1) != previous) return false
        val now = clockMillis()
        seen.entries.removeIf { now - it.value >= 120_000 }
        val key = path.first() to record.id
        if (key in seen || seen.size >= 4096) return false
        val next = path.getOrNull(index + 1)
        val send = next?.let { neighbours[it] ?: return false }
        seen[key] = now
        if (send != null) send(record) else deliver(path.first(), record.ciphertext)
        return true
    }
}
