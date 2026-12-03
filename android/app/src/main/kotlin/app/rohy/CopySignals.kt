package app.rohy

import java.text.Normalizer
import java.util.Locale

/**
 * Recognises copy actions: decides whether an accessibility event means "the user just copied something".
 * Two kinds of signals: a tap on a "Copy" button or menu item, and the "Copied" confirmation that
 * Android (Android 13+ overlay) or the phone maker (Samsung toast) shows afterwards.
 */
object CopySignals {
    /** "Copy" in the languages of the test phones and the most common others. */
    private val copyWords = setOf(
        "copy", "copier", "copiar", "copiare", "kopieren", "kopiuj", "kopyala", "kopieer",
        "копировать", "复制", "複製", "コピー", "복사", "salino",
    )

    private val copiedWords = listOf(
        "copied", "copie", "copiado", "copiato", "kopiert", "skopiowano", "kopyalandi", "kopyalandı", "gekopieerd",
        "скопировано", "已复制", "已複製", "コピーしました", "복사됨",
    )

    enum class Kind { CopyTap, CopiedNotice }

    /**
     * A tap on a view whose label says "Copy" (also "Copier le lien", "Copy link"). The view id is not
     * used: the service does not retrieve window content (privacy), so the event carries no source view.
     */
    fun tap(texts: List<CharSequence?>, contentDescription: CharSequence?): Boolean {
        val labels = (texts + contentDescription).mapNotNull { it?.toString()?.let(::normalize) }
        return labels.any { label -> copyWords.any { label == it || label.startsWith("$it ") } }
    }

    /** A toast, announcement or system window saying the text was copied. */
    fun notice(className: CharSequence?, texts: List<CharSequence?>): Boolean {
        val cls = className?.toString().orEmpty()
        if (cls.contains("ClipboardOverlay", ignoreCase = true)) return true
        val labels = texts.mapNotNull { it?.toString()?.let(::normalize) }
        return labels.any { label -> copiedPatterns.any { it.containsMatchIn(label) } }
    }

    /**
     * The Android 13+ clipboard overlay as some phones report it (Pixel, Android 14): a new System UI
     * window whose only text is a preview of what was copied, with neither "ClipboardOverlay" in its
     * class name nor a "Copied" word. Other System UI windows (shade, lock screen) carry several texts
     * or arrive as a content change. The preview text itself is never kept or logged.
     */
    fun systemOverlay(pkg: String, className: CharSequence?, texts: List<CharSequence?>, contentChangeTypes: Int, sdk: Int): Boolean =
        sdk >= 33 &&
            pkg == SYSTEM_UI &&
            className?.toString() == "android.widget.FrameLayout" &&
            contentChangeTypes == 0 &&
            texts.size == 1 &&
            !texts[0].isNullOrBlank()

    private const val SYSTEM_UI = "com.android.systemui"

    /** Whole words for Latin scripts ("copie" must not match "copier"), plain substring otherwise. */
    private val copiedPatterns = copiedWords.map { word ->
        if (word.all { it in 'a'..'z' }) Regex("(^|[^a-z])$word([^a-z]|$)") else Regex(Regex.escape(word))
    }

    /** Lowercase, no accents, no trailing punctuation: "Copié !" -> "copie". */
    internal fun normalize(text: String): String {
        val plain = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return plain.lowercase(Locale.ROOT).trim().trimEnd('.', '!', '…', ' ')
    }
}
