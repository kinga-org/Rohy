package app.rohy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopySignalsTest {
    @Test
    fun `taps on Copy buttons and menu items`() {
        assertTrue(CopySignals.tap(listOf("Copier"), null, null))
        assertTrue(CopySignals.tap(listOf("Copy"), null, null))
        assertTrue(CopySignals.tap(listOf("Copier le lien"), null, null))
        assertTrue(CopySignals.tap(emptyList(), "Copy link", null))
        assertTrue(CopySignals.tap(emptyList(), null, "com.whatsapp:id/menuitem_copy"))
        assertTrue(CopySignals.tap(emptyList(), null, "android:id/copy"))
    }

    @Test
    fun `other taps are ignored`() {
        assertFalse(CopySignals.tap(listOf("Copyright 2026"), null, null))
        assertFalse(CopySignals.tap(listOf("Coller"), null, "android:id/paste"))
        assertFalse(CopySignals.tap(listOf("Partager"), "Share", "com.app:id/share"))
        assertFalse(CopySignals.tap(emptyList(), null, null))
    }

    @Test
    fun `copied notices from Android and Samsung`() {
        assertTrue(CopySignals.notice("android.widget.Toast\$TN", listOf("Copié dans le presse-papiers")))
        assertTrue(CopySignals.notice(null, listOf("Copied to clipboard.")))
        assertTrue(CopySignals.notice("com.android.systemui.clipboardoverlay.ClipboardOverlayWindow", emptyList()))
        assertTrue(CopySignals.notice("com.android.systemui.clipboardoverlay.ClipboardOverlayView", emptyList()))
        assertFalse(CopySignals.notice("android.widget.Toast\$TN", listOf("Message envoyé")))
        // A menu that merely offers "Copier" is not a confirmation.
        assertFalse(CopySignals.notice("android.widget.PopupWindow", listOf("Copier", "Coller")))
    }

    @Test
    fun `normalize drops case, accents and trailing punctuation`() {
        assertTrue(CopySignals.normalize("Copié !") == "copie")
    }
}
