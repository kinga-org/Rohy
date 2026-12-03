package app.rohy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopySignalsTest {
    @Test
    fun `taps on Copy buttons and menu items`() {
        assertTrue(CopySignals.tap(listOf("Copier"), null))
        assertTrue(CopySignals.tap(listOf("Copy"), null))
        assertTrue(CopySignals.tap(listOf("Copier le lien"), null))
        assertTrue(CopySignals.tap(emptyList(), "Copy link"))
    }

    @Test
    fun `other taps are ignored`() {
        assertFalse(CopySignals.tap(listOf("Copyright 2026"), null))
        assertFalse(CopySignals.tap(listOf("Coller"), null))
        assertFalse(CopySignals.tap(listOf("Partager"), "Share"))
        assertFalse(CopySignals.tap(emptyList(), null))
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
    fun `Pixel clipboard overlay, a System UI window that only shows the copied text`() {
        // Android 14 on a Pixel 4a 5G: no "ClipboardOverlay" class name, no "Copied" word.
        assertTrue(CopySignals.systemOverlay("com.android.systemui", "android.widget.FrameLayout", listOf("bonjour test"), 0, 34))
        assertTrue(CopySignals.systemOverlay("com.android.systemui", "android.widget.FrameLayout", listOf("bonjour test"), 0, 33))
    }

    @Test
    fun `other System UI windows are not a copy`() {
        // Notification shade: many texts.
        assertFalse(
            CopySignals.systemOverlay(
                "com.android.systemui", "android.widget.FrameLayout",
                listOf("Volet des notifications", "Internet", "Bluetooth"), 0, 34,
            ),
        )
        // Lock screen: a content change, not a new window.
        assertFalse(CopySignals.systemOverlay("com.android.systemui", "android.widget.FrameLayout", listOf("Écran de verrouillage"), 32, 34))
        // Another app, another class, an empty window, or Android 12 (no clipboard overlay).
        assertFalse(CopySignals.systemOverlay("com.android.chrome", "android.widget.FrameLayout", listOf("x"), 0, 34))
        assertFalse(CopySignals.systemOverlay("com.android.systemui", "android.widget.TextView", listOf("x"), 0, 34))
        assertFalse(CopySignals.systemOverlay("com.android.systemui", "android.widget.FrameLayout", emptyList(), 0, 34))
        assertFalse(CopySignals.systemOverlay("com.android.systemui", "android.widget.FrameLayout", listOf("x"), 0, 32))
    }

    @Test
    fun `Turkish copied notice with dotless i`() {
        assertTrue(CopySignals.notice("android.widget.Toast\$TN", listOf("Panoya kopyalandı")))
    }

    @Test
    fun `normalize drops case, accents and trailing punctuation`() {
        assertTrue(CopySignals.normalize("Copié !") == "copie")
    }
}
