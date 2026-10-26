package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class GameRoomTest {
    private val code="linkos-game://join?v=1&game=sky-island&host=192.168.1.2&port=45000&room=${"a".repeat(32)}&key=${"b".repeat(64)}&pin=${"c".repeat(64)}"
    @Test fun strict_game_code_and_trust_qr_are_disjoint() {
        val target=GameRoomAddress.parse(code);assertEquals(45000,target.port);assertFalse(target.toString().contains(target.key))
        assertTrue(runCatching{PairingProtocol.parseQr(code,0)}.isFailure)
        val binding="""{"v":1,"name":"PC","server_id":"${"a".repeat(64)}","endpoint":"wss://192.168.1.2:4000/linkos","token":"${PairingProtocol.b64(ByteArray(32))}","expires":100}"""
        assertNotNull(PairingProtocol.parseQr(binding,0));assertTrue(runCatching{GameRoomAddress.parse(binding)}.isFailure)
        for(bad in listOf(code+"&host=192.168.1.2",code+"&path=x",code.replace("192.168.1.2","8.8.8.8"),code.replace("192.168.1.2","localhost"),code.replace("192.168.1.2","192.168.01.2"),code.replace("45000","65536"),code.replace("45000","0"),code.replace("pin=","pin=%"),code.replace("join?","join/path?"),code+"#extra"))assertTrue(bad.substringBefore("&key"),runCatching{GameRoomAddress.parse(bad)}.isFailure)
    }
    @Test fun selecting_and_cancelling_is_memory_only_and_instances_are_independent() {
        val a=GameRoomClient();val b=GameRoomClient();assertFalse(a.selected)
        a.select(GameRoomAddress.parse(code));assertTrue(a.selected);assertFalse(b.selected);assertEquals("idle",a.state.value.phase)
        a.close();assertTrue(a.state.value.id.isEmpty());assertTrue(a.selected)
        a.forget();assertFalse(a.selected);assertFalse(a.state.value.available)
    }
}
