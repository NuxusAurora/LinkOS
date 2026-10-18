package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class AutomaticAudioPolicyTest {
    private val ready=AudioShareState(peer="trusted",wifi=true,automatic=true,route="a".repeat(32),computerHeadphones=true,computerCapture=true)
    @Test fun localHeadphonesWinAndStopDoesNotRestart(){val p=AutomaticAudioPolicy();assertEquals(AutomaticAudioPolicy.Action.PHONE_HEADPHONES,p.decide(ready,7,true,false));assertEquals(AutomaticAudioPolicy.Action.NONE,p.decide(ready.copy(phase="stopped"),7,true,false));assertEquals(AutomaticAudioPolicy.Action.PHONE_HEADPHONES,p.decide(ready.copy(route="b".repeat(32)),7,true,false))}
    @Test fun neverCaptureWithoutSystemConsent(){val p=AutomaticAudioPolicy();assertEquals(AutomaticAudioPolicy.Action.COMPUTER_CONSENT,p.decide(ready,-1,true,false));assertEquals(AutomaticAudioPolicy.Action.NONE,p.decide(ready,-1,true,false))}
    @Test fun unknownOldBluetoothDisabledAndBusyDoNotStart(){for(s in listOf(ready.copy(automatic=false),ready.copy(wifi=false),ready.copy(peer=null),ready.copy(route=""))){assertEquals(AutomaticAudioPolicy.Action.NONE,AutomaticAudioPolicy().decide(s,1,true,false))};val p=AutomaticAudioPolicy();assertEquals(AutomaticAudioPolicy.Action.NONE,p.decide(ready,1,false,false));p.reset();assertEquals(AutomaticAudioPolicy.Action.PHONE_HEADPHONES,p.decide(ready,1,true,false));assertEquals(AutomaticAudioPolicy.Action.NONE,AutomaticAudioPolicy().decide(ready,-1,true,true))}
    @Test fun manualSessionAndMissingRoutesAreRespected(){val p=AutomaticAudioPolicy();assertEquals(AutomaticAudioPolicy.Action.NONE,p.decide(ready.copy(phase="streaming"),1,true,false));assertEquals(AutomaticAudioPolicy.Action.NONE,p.decide(ready,1,true,false));assertEquals(AutomaticAudioPolicy.Action.NONE,AutomaticAudioPolicy().decide(ready.copy(computerCapture=false),1,true,false))}
}
