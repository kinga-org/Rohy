package app.rohy

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Notification
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Html
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Sends on copy (phase 13).
 *
 * Android 10+ lets only the focused app or the keyboard read the clipboard. When the user copies
 * something, this service notices it (CopySignals), then reads the clipboard: 1. directly,
 * 2. from a 1-pixel accessibility overlay that takes the focus for a moment, 3. from an invisible
 * activity (like the tile). Every read goes through [deliverClip], which applies CopySendRules.
 * The copied text is never logged or written to the journal.
 */
class CopyWatchService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var lastTrigger = 0L
    private var overlay: View? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!Storage(this).copySendEnabled) {
            disableSelf()
            return
        }
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val kind = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED ->
                if (CopySignals.tap(event.text, event.contentDescription)) CopySignals.Kind.CopyTap else null
            // A real notification (a chat message saying "copied") is not a copy; toasts carry no Notification.
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED if event.parcelableData is Notification -> null
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED if CopySignals.systemOverlay(
                pkg, event.className, event.text, event.contentChangeTypes, Build.VERSION.SDK_INT,
            ) -> CopySignals.Kind.CopiedNotice
            else -> if (CopySignals.notice(event.className, event.text)) CopySignals.Kind.CopiedNotice else null
        } ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastTrigger < DEBOUNCE_MS) return
        lastTrigger = now
        Log.d(TAG, "copy signal: $kind")
        // The app writes the clipboard in its click handler; give it a moment.
        main.postDelayed({ read() }, READ_DELAY_MS)
    }

    override fun onInterrupt() = Unit

    private fun read() {
        if (!Storage(this).copySendEnabled) return
        // Offline the copy would not be sent anyway: do not read the clipboard or take the focus.
        if (!SyncService.status.value.isConnected) return
        val direct = readClipboard(this)
        if (direct != null) return deliverClip(this, direct)
        readWithOverlay()
    }

    /** A 1-pixel window that can take the focus; reading is allowed while it has it. */
    private fun readWithOverlay() {
        removeOverlay()
        val wm = getSystemService(WindowManager::class.java)
        val view = object : View(this) {
            var done = false
            override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                super.onWindowFocusChanged(hasWindowFocus)
                if (!hasWindowFocus || done) return
                done = true
                val text = try {
                    readClipboard(this@CopyWatchService)
                } finally {
                    removeOverlay()
                }
                if (text != null) deliverClip(this@CopyWatchService, text) else fallbackActivity()
            }
        }
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(view, params) }.isFailure) return fallbackActivity()
        overlay = view
        main.postDelayed({
            if (overlay === view && !view.done) {
                view.done = true
                removeOverlay()
                fallbackActivity()
            }
        }, FOCUS_TIMEOUT_MS)
    }

    private fun removeOverlay() {
        overlay?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        overlay = null
    }

    private fun fallbackActivity() {
        val intent = Intent(this, CopyReadActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        runCatching { startActivity(intent) }.onFailure { Log.d(TAG, "fallback activity failed: ${it.javaClass.simpleName}") }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    /** What was read from the clipboard. */
    class Read(val text: String, val sensitive: Boolean)

    companion object {
        private const val TAG = "RohyCopy"
        private const val DEBOUNCE_MS = 800L
        private const val READ_DELAY_MS = 150L
        private const val FOCUS_TIMEOUT_MS = 400L

        /** Whether the user has switched the service on in Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, CopyWatchService::class.java)
            val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /**
         * Text only: an image or a file (content:// URI) is never sent automatically, and nothing is
         * streamed. Any failure reads as "nothing to send" so it cannot crash the process.
         */
        fun readClipboard(context: Context): Read? = runCatching {
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                ?: return@runCatching null
            val description = clip.description ?: return@runCatching null
            if (!description.hasMimeType("text/*") || clip.itemCount == 0) return@runCatching null
            val item = clip.getItemAt(0)
            val text = (item.text ?: item.htmlText?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY) })
                ?.toString()?.takeIf { it.isNotEmpty() } ?: return@runCatching null
            val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
            Read(text, description.extras?.getBoolean(key) == true)
        }.getOrNull()

        /** The one delivery path: apply the rules, send, and journal (never the text). SyncService remembers it. */
        fun deliverClip(context: Context, read: Read) {
            val decision = CopySendRules.decide(
                text = read.text,
                sensitive = read.sensitive,
                enabled = Storage(context).copySendEnabled,
                connected = SyncService.status.value.isConnected,
                lastSyncedHash = CopySendRules.syncedHashFor(
                    lastSyncedHash = ClipEcho.lastSyncedHash,
                    codeHash = ClipEcho.codeHash,
                    sentAtMillis = ClipEcho.codeSentAtMillis,
                    nowMillis = System.currentTimeMillis(),
                ),
            )
            if (decision == CopyDecision.SendCode) {
                ClipEcho.codeHash = read.text.hashCode()
                ClipEcho.codeSentAtMillis = System.currentTimeMillis()
            }
            if (decision == CopyDecision.Send || decision == CopyDecision.SendCode) {
                runCatching { SyncService.send(context, read.text, sensitive = decision == CopyDecision.SendCode) }
                    .onFailure { Log.d(TAG, "send failed: ${it.javaClass.simpleName}") }
            }
            Log.d(TAG, "decision: $decision")
            CopySendRules.journalLine(decision, read.text.length)?.let { line ->
                runCatching { SyncService.note(context, line) }
                    .onFailure { Log.d(TAG, "note failed: ${it.javaClass.simpleName}") }
            }
        }
    }
}

/** Fallback reader: an invisible activity takes the focus, reads, sends and closes (like the tile). */
class CopyReadActivity : Activity() {
    private var handled = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || handled) return
        handled = true
        CopyWatchService.readClipboard(this)?.let { CopyWatchService.deliverClip(this, it) }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
