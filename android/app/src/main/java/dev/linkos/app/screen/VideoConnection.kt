package dev.linkos.app.screen

import dev.linkos.app.pairing.PairingClient
import dev.linkos.app.pairing.PhoneKey
import dev.linkos.core.*
import kotlinx.coroutines.withTimeout

/** Same pinned TLS and challenge signature as control; never pairs or replaces its session. */
internal suspend fun openVideo(client:PairingClient,target:PairingTarget,selected:ScreenMediaControl,mirrorAudio:Boolean=false):ScreenVideoConnection {
    val socket=if(mirrorAudio)client.openMirrorAudio(target) else client.openVideo(target)
    try {
        withTimeout(15000) {
            require(PairingProtocol.fingerprint(socket.serverPublicKey)==target.serverId)
            val fields=PairingProtocol.fields(socket.receive())
            require(fields.keys==setOf("v","type","server_id","challenge") && fields["v"]=="1" && fields["type"]=="challenge" && fields["server_id"]==target.serverId)
            val nonce=fields.getValue("challenge");require(PairingProtocol.decode(nonce).size==32)
            val identity=PhoneKey();val auth=AuthMessage(mode="resume",public_key=PairingProtocol.b64(identity.publicKey(true)),name="我的手机",token="")
            socket.send(PairingProtocol.encode(auth.copy(signature=PairingProtocol.b64(identity.sign(PairingProtocol.transcript(target.serverId,nonce,auth))))))
            socket.send(if(mirrorAudio)MirrorProtocol.encode(MirrorMessage("mirror_audio_join",selected.id,selected.binding)) else ScreenVideoController.encode(selected))
            val ready=PairingProtocol.fields(socket.receive())
            require(ready.keys==setOf("v","type","server_id","session_id") && ready["v"]=="1" && ready["type"]=="ready" && ready["server_id"]==target.serverId)
            require(PairingProtocol.decode(ready.getValue("session_id")).size==32)
        }
        return socket
    } catch(e:Exception){socket.close();throw e}
}
