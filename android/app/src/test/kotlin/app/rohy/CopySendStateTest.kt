package app.rohy

import org.junit.Assert.assertEquals
import org.junit.Test

class CopySendStateTest {
    @Test
    fun onOnlyWhenWantedAndTheServiceRuns() {
        assertEquals(CopySendState.On, copySendState(wanted = true, serviceEnabled = true))
    }

    @Test
    fun interruptedWhenWantedButAndroidStoppedTheService() {
        assertEquals(CopySendState.Interrupted, copySendState(wanted = true, serviceEnabled = false))
    }

    @Test
    fun offWhenNotWantedEvenIfTheServiceIsStillOn() {
        assertEquals(CopySendState.Off, copySendState(wanted = false, serviceEnabled = true))
        assertEquals(CopySendState.Off, copySendState(wanted = false, serviceEnabled = false))
    }

    @Test
    fun detailFollowsTheBoard() {
        assertEquals("Coupé par Android : touche pour le réactiver.", CopySendState.Interrupted.detail())
        assertEquals("Actif. Les mots de passe copiés ne partent jamais.", CopySendState.On.detail())
        assertEquals("Copie un texte : il part tout seul vers l'ordinateur.", CopySendState.Off.detail())
    }
}
