package dev.tlong.biodex.ui.identify

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensHandoffTest {
    @Test
    fun automaticLaunchRequiresASharedPhotoAndEnabledSetting() {
        assertTrue(LensHandoff(SavedStateHandle(), sharedPhoto = true, autoOpenEnabled = true).shouldAutoOpen)
        assertFalse(LensHandoff(SavedStateHandle(), sharedPhoto = false, autoOpenEnabled = true).shouldAutoOpen)
        assertFalse(LensHandoff(SavedStateHandle(), sharedPhoto = true, autoOpenEnabled = false).shouldAutoOpen)
    }

    @Test
    fun automaticLaunchIsConsumedEvenWhenLensCouldNotOpen() {
        val state = SavedStateHandle()
        LensHandoff(state, sharedPhoto = true, autoOpenEnabled = true).skipAutoOpen()
        val recreated = LensHandoff(state, sharedPhoto = true, autoOpenEnabled = true)
        assertFalse(recreated.shouldAutoOpen)
        assertNull(recreated.onReturn({ error("No launch") }, { error("No launch") }))
    }

    @Test
    fun freshCopyFillsIdentifyOnceAfterLaunch() {
        val state = SavedStateHandle()
        val handoff = LensHandoff(state, sharedPhoto = true, autoOpenEnabled = true)
        handoff.skipAutoOpen()
        handoff.onLaunch(100L, prompt = null)

        val recreated = LensHandoff(state, sharedPhoto = true, autoOpenEnabled = true)
        assertFalse(recreated.shouldAutoOpen)
        assertEquals("Ringed Kingfisher", recreated.onReturn({ 101L }, { "Ringed Kingfisher\nSpecies" }))
        assertNull(recreated.onReturn({ error("Already read") }, { error("Already read") }))
    }

    @Test
    fun returningWithoutACopyLeavesIdentifyReadyForManualEntry() {
        val handoff = LensHandoff(SavedStateHandle(), sharedPhoto = true, autoOpenEnabled = true)
        handoff.skipAutoOpen()
        handoff.onLaunch(100L, prompt = null)
        assertNull(handoff.onReturn({ null }, { error("No clipboard text") }))
        assertNull(handoff.onReturn({ error("Already returned") }, { error("Already returned") }))
        assertFalse(handoff.shouldAutoOpen)
    }

    @Test
    fun staleClipboardTextAndTheLocationPromptAreIgnored() {
        val handoff = LensHandoff(SavedStateHandle(), sharedPhoto = false, autoOpenEnabled = true)
        val prompt = "What species is this? Photographed near Iguazú."
        handoff.onLaunch(100L, prompt = prompt)
        assertNull(handoff.onReturn({ 99L }, { error("Stale clipboard text") }))
        handoff.onLaunch(102L, prompt = prompt)
        assertNull(handoff.onReturn({ 103L }, { prompt }))
        handoff.onLaunch(104L, prompt = prompt)
        assertEquals("Ringed Kingfisher", handoff.onReturn({ 105L }, { "Ringed Kingfisher" }))
    }
}
