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
        "copied", "copie", "copiado", "copiato", "kopiert", "skopiowano", "kopyalandi", "gekopieerd",
        "скопировано", "已复制", "已複製", "コピーしました", "복사됨",
    )

    enum class Kind { CopyTap, CopiedNotice }

    /** A tap on a view whose label or id says "Copy" (also "Copier le lien", "Copy link"). */
    fun tap(texts: List<CharSequence?>, contentDescription: CharSequence?, viewId: String?): Boolean {
        val labels = (texts + contentDescription).mapNotNull { it?.toString()?.let(::normalize) }
        if (labels.any { label -> copyWords.any { label == it || label.startsWith("$it ") } }) return true
        val id = viewId?.substringAfter(":id/")?.lowercase(Locale.ROOT) ?: return false
        return id == "copy" || id.startsWith("copy_") || id.endsWith("_copy") || id.contains("action_copy")
    }

    /** A toast, announcement or system window saying the text was copied. */
    fun notice(className: CharSequence?, texts: List<CharSequence?>): Boolean {
        val cls = className?.toString().orEmpty()
        if (cls.contains("ClipboardOverlay", ignoreCase = true)) return true
        val labels = texts.mapNotNull { it?.toString()?.let(::normalize) }
        return labels.any { label -> copiedPatterns.any { it.containsMatchIn(label) } }
    }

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
