package app.rohy

enum class CopyDecision { Send, SendCode, Disabled, Offline, AlreadySynced, Sensitive }

/** Pure rule deciding whether a copy made on the phone goes to the computer. */
object CopySendRules {
    /**
     * [lastSyncedHash] is the hash of the last text that crossed between the phone and the computer,
     * either way: a text equal to it is already on both sides (or was just received), so it is not sent.
     */
    fun decide(
        text: String,
        sensitive: Boolean,
        enabled: Boolean,
        connected: Boolean,
        lastSyncedHash: Int?,
    ): CopyDecision = when {
        !enabled -> CopyDecision.Disabled
        !connected -> CopyDecision.Offline
        text.hashCode() == lastSyncedHash -> CopyDecision.AlreadySynced
        sensitive && VerificationCode.looksLike(text) -> CopyDecision.SendCode
        sensitive -> CopyDecision.Sensitive
        else -> CopyDecision.Send
    }

    /** Journal line for a decision; never contains the text. Null means stay quiet. */
    fun journalLine(decision: CopyDecision, length: Int): String? = when (decision) {
        CopyDecision.Send -> "Envoi automatique ($length caractères)"
        CopyDecision.SendCode -> "Code de vérification envoyé"
        CopyDecision.Sensitive -> "Copie marquée secrète : pas envoyée"
        else -> null
    }
}

/**
 * Short numeric codes (4 to 8 digits, optionally split in two by a space or a dash). A digit-only secret
 * such as a PIN is indistinguishable from a code and is treated as one (owner's choice).
 */
object VerificationCode {
    private val shape = Regex("""\d{4,8}|\d{2,4}[ -]\d{2,4}""")

    fun looksLike(text: String): Boolean = shape.matches(text.trim())
}

/** Remembers the last text synced either way (received from or sent to the computer). */
object ClipEcho {
    @Volatile
    var lastSyncedHash: Int? = null
}
