package dev.linkos.core

import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SessionOwnersTest {
    @Test fun activityHandoffAndCaptureAreIndependentOfChatBackground()=runTest {
        val events=mutableListOf<Boolean>();val owners=SessionOwners(this,250){events.add(it)}
        val main=Any();val tools=Any();val capture=Any();val chat=Any()
        owners.set(main,true);owners.set(main,false);advanceTimeBy(100);owners.set(tools,true)
        advanceTimeBy(300);assertEquals(listOf(true),events)
        owners.set(capture,true);owners.set(chat,true);owners.set(chat,false);owners.set(tools,false)
        advanceTimeBy(300);assertEquals(listOf(true),events)
        owners.set(capture,false);advanceTimeBy(251);assertEquals(listOf(true,false),events)
    }
    @Test fun oldActivityReleaseCannotRemoveNewActivityOwner()=runTest {
        val events=mutableListOf<Boolean>();val owners=SessionOwners(this){events.add(it)}
        val old=Any();val replacement=Any()
        owners.set(old,true);owners.set(replacement,true);owners.set(old,false);owners.set(old,false)
        advanceTimeBy(500);assertEquals(listOf(true),events)
        owners.set(replacement,false);advanceTimeBy(251);assertEquals(listOf(true,false),events)
    }
}
