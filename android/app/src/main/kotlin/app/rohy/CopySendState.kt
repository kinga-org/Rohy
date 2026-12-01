package app.rohy

/** What the home screen shows for "send on copy". */
enum class CopySendState { Off, On, Interrupted }

/**
 * [wanted] is the user's switch; [serviceEnabled] whether Android runs the accessibility service.
 * Wanted but not running means Android stopped it (update, "restricted setting", user in settings).
 */
fun copySendState(wanted: Boolean, serviceEnabled: Boolean): CopySendState = when {
    wanted && serviceEnabled -> CopySendState.On
    wanted -> CopySendState.Interrupted
    else -> CopySendState.Off
}

fun CopySendState.detail(): String = when (this) {
    CopySendState.Off -> "Copie un texte : il part tout seul vers l'ordinateur."
    CopySendState.On -> "Actif. Les mots de passe copiés ne partent jamais."
    CopySendState.Interrupted -> "Coupé par Android : touche pour le réactiver."
}
