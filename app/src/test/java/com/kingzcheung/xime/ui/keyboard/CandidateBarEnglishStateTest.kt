package com.kingzcheung.xime.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateBarEnglishStateTest {

    private fun stateOf(pendingEnglish: String, associations: List<String> = emptyList()) =
        CandidateBarState.from(
            candidates = emptyList(),
            candidateComments = emptyList(),
            inputText = "",
            isComposing = false,
            associationCandidates = associations,
            isShowingRecentClipboard = false,
            hasNextPage = false,
            pendingEnglishText = pendingEnglish,
        )

    @Test
    fun `英文单词未结束且无联想时不回到空闲态`() {
        val state = stateOf("hel")
        assertTrue(state is CandidateBarState.EnglishCandidates)
        assertEquals("hel", (state as CandidateBarState.EnglishCandidates).pendingText)
    }

    @Test
    fun `英文单词有联想时走联想态`() {
        assertTrue(stateOf("hel", listOf("hello")) is CandidateBarState.AssociationOnly)
    }

    @Test
    fun `单词结束后回到空闲态`() {
        assertEquals(CandidateBarState.Idle, stateOf(""))
    }
}
