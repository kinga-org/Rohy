package app.rohy

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Copy-detection POC (debug builds only).
 *
 * Android 10+ lets only the focused app or the keyboard read the clipboard. When the user copies
 * something, this service notices it (CopySignals), then tries to read the clipboard:
 * 1. directly (expected to be refused), 2. from a 1-pixel accessibility overlay that takes the
 * focus for a moment, 3. from an invisible activity (like the tile). Every attempt is written to
 * the connection journal so the results can be read on the phone.
 */
class CopyWatchService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var lastTrigger = 0L
    private var overlay: View? = null

    override fun onServiceConnected() {
        note("Service d'accessibilité activé")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val kind = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val node = event.source
                val id = node?.viewIdResourceName
                val hit = CopySignals.tap(event.text, event.contentDescription, id)
                if (hit) CopySignals.Kind.CopyTap else null
            }
            else -> if (CopySignals.notice(event.className, event.text)) CopySignals.Kind.CopiedNotice else null
        } ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastTrigger < DEBOUNCE_MS) return
        lastTrigger = now
        val signal = if (kind == CopySignals.Kind.CopyTap) "bouton Copier" else "message « copié »"
        note("Copie repérée : $signal dans $pkg")
        // The app writes the clipboard in its click handler; give it a moment.
        main.postDelayed({ read(pkg) }, READ_DELAY_MS)
    }

    override fun onInterrupt() = Unit

    private fun read(source: String) {
        val direct = readClipboard(this)
        if (direct != null) return deliver(direct, "lecture directe", source)
        note("Lecture directe refusée, essai par fenêtre au premier plan")
        readWithOverlay(source)
    }

    /** A 1-pixel window that can take the focus; reading is allowed while it has it. */
    private fun readWithOverlay(source: String) {
        removeOverlay()
        val wm = getSystemService(WindowManager::class.java)
        val view = object : View(this) {
            var done = false
            override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                super.onWindowFocusChanged(hasWindowFocus)
                if (!hasWindowFocus || done) return
                done = true
                val text = readClipboard(this@CopyWatchService)
                removeOverlay()
                if (text != null) deliver(text, "fenêtre au premier plan", source)
                else fallbackActivity(source, "fenêtre focalisée mais lecture refusée")
            }
        }
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        val added = runCatching { wm.addView(view, params) }
        if (added.isFailure) return fallbackActivity(source, "fenêtre impossible : ${added.exceptionOrNull()?.javaClass?.simpleName}")
        overlay = view
        main.postDelayed({
            if (overlay === view && !view.done) {
                view.done = true
                removeOverlay()
                fallbackActivity(source, "la fenêtre n'a pas reçu le focus")
            }
        }, FOCUS_TIMEOUT_MS)
    }

    private fun removeOverlay() {
        overlay?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        overlay = null
    }

    private fun fallbackActivity(source: String, why: String) {
        note("Essai par activité invisible ($why)")
        val intent = Intent(this, PocReadActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(PocReadActivity.EXTRA_SOURCE, source)
        runCatching { startActivity(intent) }.onFailure { note("Activité impossible : ${it.javaClass.simpleName}") }
    }

    private fun deliver(read: Read, how: String, source: String) = deliverClip(this, read, how, source)

    override fun onDestroy() {
        removeOverlay()
        note("Service d'accessibilité arrêté")
        super.onDestroy()
    }

    /** What was read from the clipboard. */
    class Read(val text: String, val sensitive: Boolean)

    companion object {
        private const val TAG = "RohyCopyPoc"
        private const val DEBOUNCE_MS = 800L
        private const val READ_DELAY_MS = 150L
        private const val FOCUS_TIMEOUT_MS = 400L
        private var lastSentHash = 0

        fun readClipboard(context: Context): Read? {
            val clip = runCatching { context.getSystemService(ClipboardManager::class.java).primaryClip }.getOrNull()
                ?: return null
            val text = clip.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val extras = clip.description?.extras
            val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
            return Read(text, extras?.getBoolean(key) == true)
        }

        fun deliverClip(context: Context, read: Read, how: String, source: String) {
            when {
                read.sensitive -> note(context, "Lu par $how, marqué sensible : pas envoyé")
                read.text.hashCode() == lastSentHash -> note(context, "Lu par $how, même texte que le dernier envoi : ignoré")
                else -> {
                    lastSentHash = read.text.hashCode()
                    note(context, "Lu par $how (${read.text.length} caractères, depuis $source) : envoyé")
                    SyncService.send(context, read.text)
                }
            }
        }

        fun note(context: Context, message: String) {
            Log.i(TAG, message)
            runCatching { SyncService.note(context, "POC copie : $message") }
        }
    }

    private fun note(message: String) = note(this, message)
}

/** Fallback reader: an invisible activity takes the focus, reads, sends and closes (like the tile). */
class PocReadActivity : Activity() {
    private var handled = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || handled) return
        handled = true
        val source = intent?.getStringExtra(EXTRA_SOURCE).orEmpty()
        val read = CopyWatchService.readClipboard(this)
        if (read != null) CopyWatchService.deliverClip(this, read, "activité invisible", source)
        else CopyWatchService.note(this, "Activité invisible : presse-papiers vide ou refusé")
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_SOURCE = "source"
    }
}
