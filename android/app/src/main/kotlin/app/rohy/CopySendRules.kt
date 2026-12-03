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

    /** A code sent at [sentAtMillis] has been cleared from the computer by [nowMillis] (60 s, like the computers). */
    fun isStale(sentAtMillis: Long, nowMillis: Long): Boolean = nowMillis - sentAtMillis >= 60_000

    /**
     * The hash to pass to [decide] as `lastSyncedHash`: forgotten (null) when it is still the last code sent
     * and that code is stale, so copying the same code again after the computer cleared it sends it again.
     */
    fun syncedHashFor(lastSyncedHash: Int?, codeHash: Int?, sentAtMillis: Long?, nowMillis: Long): Int? =
        if (lastSyncedHash != null && lastSyncedHash == codeHash && sentAtMillis != null &&
            isStale(sentAtMillis, nowMillis)
        ) null else lastSyncedHash

    /** Journal line for a decision; never contains the text. Null means stay quiet. */
    fun journalLine(decision: CopyDecision, length: Int): String? = when (decision) {
        CopyDecision.Send -> "Envoi automatique ($length caractères)"
        CopyDecision.SendCode -> "Code de vérification envoyé"
        CopyDecision.Sensitive -> "Copie marquée secrète : pas envoyée"
        else -> null
    }
}

/**
 * Short numeric codes, as the spec says: at most 12 characters, only ASCII digits, spaces and dashes, with
 * 4 to 8 digits. Checked on the text as copied (not trimmed). A digit-only secret such as a PIN is
 * indistinguishable from a code and is treated as one (owner's choice).
 */
object VerificationCode {
    fun looksLike(text: String): Boolean =
        text.length <= 12 &&
            text.all { it in '0'..'9' || it == ' ' || it == '-' } &&
            text.count { it in '0'..'9' } in 4..8
}

/** Remembers the last text synced either way (received from or sent to the computer). */
object ClipEcho {
    @Volatile
    var lastSyncedHash: Int? = null

    /** Hash and send time of the last verification code sent: see [CopySendRules.syncedHashFor]. */
    @Volatile
    var codeHash: Int? = null

    @Volatile
    var codeSentAtMillis: Long? = null
}
