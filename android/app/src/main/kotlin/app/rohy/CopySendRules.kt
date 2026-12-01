package app.rohy

enum class CopyDecision { Send, Disabled, Offline, Sensitive, FromComputer, Repeat }

/** Pure rule deciding whether a copy made on the phone goes to the computer. */
object CopySendRules {
    fun decide(
        text: String,
        sensitive: Boolean,
        enabled: Boolean,
        connected: Boolean,
        lastSentHash: Int?,
        lastReceivedHash: Int?,
    ): CopyDecision {
        val hash = text.hashCode()
        return when {
            !enabled -> CopyDecision.Disabled
            !connected -> CopyDecision.Offline
            sensitive -> CopyDecision.Sensitive
            hash == lastReceivedHash -> CopyDecision.FromComputer
            hash == lastSentHash -> CopyDecision.Repeat
            else -> CopyDecision.Send
        }
    }

    /** Journal line for a decision; never contains the text. Null means stay quiet. */
    fun journalLine(decision: CopyDecision, length: Int): String? = when (decision) {
        CopyDecision.Send -> "Envoi automatique ($length caractères)"
        CopyDecision.Sensitive -> "Copie marquée secrète : pas envoyée"
        else -> null
    }
}

/** Remembers the last text written by the computer so it is not sent straight back. */
object ClipEcho {
    @Volatile
    var lastReceivedHash: Int? = null
}
