package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class MeshForwarderTest {
    @Test fun twoBridgesDeliverOnceAndRejectStaleOrSpoofedHops() {
        val (a,b,c,d) = listOf('a','b','c','d').map { it.toString().repeat(64) }
        val received = mutableListOf<Pair<String,List<Byte>>>()
        val routers = listOf(a,b,c,d).associateWith { id ->
            MeshForwarder(id, { 100 }) { from, data ->
                assertEquals(d, id)
                received.add(from to data.toList())
            }
        }
        val graph = mapOf(a to setOf(b), b to setOf(a,c), c to setOf(b,d), d to setOf(c))
        var last: MeshForwarder.Record? = null
        graph.forEach { (id, peers) -> peers.forEach { peer ->
            routers.getValue(id).attach(peer) { record ->
                if (peer == d) last = record
                assertTrue(routers.getValue(peer).receive(id, record))
            }
        } }
        assertTrue(routers.getValue(a).originate(d,graph,byteArrayOf(7)))
        assertEquals(listOf(a to listOf(7.toByte())), received)
        assertFalse(routers.getValue(d).receive(c,last!!))
        assertFalse(routers.getValue(d).receive(b,last!!))
        val stale = routers.getValue(b).attach(c) { error("old link") }
        routers.getValue(b).attach(c) { record -> assertTrue(routers.getValue(c).receive(b,record)) }
        stale()
        assertTrue(routers.getValue(a).originate(d,graph,byteArrayOf(8)))
    }
}
