package com.kingzcheung.xime.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 双行候选栏相对空闲单行的高度增量（避免挤占按键区）。 */
class CandidateBarHeightTest {

    @Test
    fun `空闲无内联建议不显示内容行`() {
        assertFalse(candidateBarShowsContentRow(CandidateBarState.Idle, hasInlineSuggestions = false))
    }

    @Test
    fun `空闲但有内联建议仍显示内容行`() {
        assertTrue(candidateBarShowsContentRow(CandidateBarState.Idle, hasInlineSuggestions = true))
    }

    @Test
    fun `中文候选显示内容行`() {
        val state = CandidateBarState.ChineseCandidates(
            candidates = listOf("的"),
            inputText = "d",
        )
        assertTrue(candidateBarShowsContentRow(state, hasInlineSuggestions = false))
    }

    @Test
    fun `非语音常驻时无论有无内容行都预留 44dp`() {
        assertEquals(44, candidateBarExtraHeightDp(showContentRow = false, isVoiceSticky = false))
        assertEquals(44, candidateBarExtraHeightDp(showContentRow = true, isVoiceSticky = false))
        assertEquals(0, candidateBarExtraHeightDp(showContentRow = true, isVoiceSticky = true))
        assertEquals(40, candidateBarExtraHeightDp(showContentRow = false, isVoiceSticky = false, rowHeightDp = 40))
    }
}
