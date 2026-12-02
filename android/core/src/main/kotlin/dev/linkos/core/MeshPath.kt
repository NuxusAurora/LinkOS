package dev.linkos.core

/** Returns the shortest live path. Each entry lists authenticated neighbours
 * advertised by its key. Transit requires reciprocal reachability.
 */
internal fun meshPath(
    local: String,
    destination: String,
    neighbours: Map<String, Set<String>>
): List<String>? {
    if (local == destination) return null
    val previous = mutableMapOf(local to local)
    var frontier = listOf(local)
    repeat(8) {
        val next = mutableListOf<String>()
        for (node in frontier) {
            for (peer in neighbours[node].orEmpty().sorted()) {
                if (peer in previous || node !in neighbours[peer].orEmpty()) continue
                previous[peer] = node
                if (peer == destination) {
                    val path = mutableListOf(peer)
                    while (path.last() != local) path.add(previous.getValue(path.last()))
                    return path.asReversed()
                }
                next.add(peer)
            }
        }
        if (next.isEmpty()) return null
        frontier = next
    }
    return null
}
