package com.capstone.nik.mixology.ui.ada

import com.capstone.nik.mixology.Network.ChatStreamEvent
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CoalesceDeltasTest {

    @Test
    fun deltasThatArriveTogetherBecomeOne_andOtherEventsKeepTheirPlace() = runTest {
        val events = flowOf(
            ChatStreamEvent.Delta("A "),
            ChatStreamEvent.Delta("good "),
            ChatStreamEvent.Delta("fit."),
            ChatStreamEvent.Recommendations(emptyList()),
            ChatStreamEvent.Delta(" More."),
            ChatStreamEvent.Done("A good fit. More."),
        ).coalesceDeltas().toList()

        assertEquals(
            listOf(
                ChatStreamEvent.Delta("A good fit."),
                ChatStreamEvent.Recommendations(emptyList()),
                ChatStreamEvent.Delta(" More."),
                ChatStreamEvent.Done("A good fit. More."),
            ),
            events,
        )
    }

    @Test
    fun aFailureUpstreamIsThrownAfterWhatCameBefore() = runTest {
        val seen = mutableListOf<ChatStreamEvent>()
        val failure = runCatching {
            flow {
                emit(ChatStreamEvent.Delta("Half"))
                throw IOException("Connection reset")
            }.coalesceDeltas().collect { seen += it }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(listOf(ChatStreamEvent.Delta("Half")), seen)
    }
}
