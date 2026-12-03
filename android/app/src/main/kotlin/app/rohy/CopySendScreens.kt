package app.rohy

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Send on copy (boards: CopyActivate, CopyRestricted).

private val ScreenHeading = RohyText.cardTitle.copy(fontSize = 22.sp, lineHeight = 28.sp)

/** Explains "send on copy" before Android's Accessibility settings (board: CopyActivate). */
@Composable
fun CopySendActivateScreen(onOpenSettings: () -> Unit, onLater: () -> Unit, onRestrictedHelp: () -> Unit) {
    val c = rohyColors
    Page {
        BackBar("Envoyer dès la copie", onLater)
        CopyDemo()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tu copies, c'est déjà sur ton ordinateur", style = ScreenHeading, color = c.ink, modifier = Modifier.semantics { heading() })
            Text(
                "Touche « Copier » dans n'importe quelle app, même un jeu : le texte part tout seul, sans tuile ni poignée.",
                style = RohyText.body, color = c.muted,
            )
        }
        Card {
            Guarantee(RohyIcons.Eye, "Rohy ne lit le presse-papiers que juste après une copie. Il ne lit pas ce que tu tapes ni ce qui est à l'écran.")
            Divider()
            Guarantee(RohyIcons.Lock, "Les mots de passe ne partent jamais seuls. Un code de vérification part, puis s'efface de l'ordinateur au bout d'une minute.")
            Divider()
            Guarantee(RohyIcons.Power, "Coupe-le quand tu veux avec l'interrupteur de l'accueil.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Dans Accessibilité, ouvre « Applications installées » (ou « téléchargées »), touche « Rohy : envoyer dès la copie », puis active-le.",
                style = RohyText.small, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton("Ouvrir les réglages d'accessibilité", icon = null, onClick = onOpenSettings)
            // Only Android 13 and later restrict accessibility for apps installed outside a store.
            if (Build.VERSION.SDK_INT >= 33) {
                TextButton(onClick = onRestrictedHelp, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Android affiche « Paramètre restreint » ?", style = RohyText.chip, color = c.accentText, textAlign = TextAlign.Center)
                }
            }
            TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Plus tard", style = RohyText.button, color = c.accentText)
            }
        }
    }
}

/** A phone copying a code, an arrow, and the computer that already has it (board: CopyActivate illustration). */
@Composable
private fun CopyDemo() {
    val c = rohyColors
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(32.dp)).background(c.heroCard).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        // Drawn at its board size, then shrunk on narrow screens.
        val designWidth = 318.dp
        val scale = ((maxWidth - 24.dp) / designWidth).coerceAtMost(1f)
        Row(
            Modifier.requiredWidth(designWidth).graphicsLayer { scaleX = scale; scaleY = scale },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                Modifier.width(124.dp).height(168.dp).clip(RoundedCornerShape(22.dp)).background(c.heroDevice)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Placeholder(0.7f)
                Text(
                    "Code 4F7K-92QX", style = RohyText.chip.copy(fontSize = 12.sp), color = c.onSunSoft, maxLines = 1, softWrap = false,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(c.sunSoft).padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Placeholder(0.85f)
                // Android's text-selection toolbar, "Copier" being touched.
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(c.ink).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val chip = RohyText.chip.copy(fontSize = 11.sp)
                    Text(
                        "Copier", style = chip, color = c.onPrimary, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(c.primary).padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                    Text("Coller", style = chip, color = c.surface, maxLines = 1, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                }
                Placeholder(0.6f)
            }
            Canvas(Modifier.size(width = 40.dp, height = 24.dp)) {
                val k = size.width / 40f
                val stroke = 3f * k
                val y = 12f * k
                drawLine(
                    c.primary, Offset(3f * k, y), Offset(35f * k, y), strokeWidth = stroke, cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f * k, 7f * k)),
                )
                drawLine(c.primary, Offset(28f * k, 5f * k), Offset(35f * k, y), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(c.primary, Offset(35f * k, y), Offset(28f * k, 19f * k), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.width(112.dp).height(82.dp).clip(RoundedCornerShape(14.dp)).background(c.heroDevice),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Text("Presse-papiers", style = RohyText.small.copy(fontSize = 11.sp, lineHeight = 14.sp), color = c.muted, maxLines = 1)
                    Text(
                        "4F7K-92QX", maxLines = 1, color = c.ink,
                        style = RohyText.chip.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.06.em),
                    )
                }
                Box(Modifier.width(126.dp).height(10.dp).clip(CircleShape).background(c.heroDevice))
                Row(
                    Modifier.height(26.dp).clip(CircleShape).background(c.heroDevice).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Dot(c.success, size = 7.dp)
                    Text("Arrivé", style = RohyText.chip.copy(fontSize = 12.sp), color = c.successText, maxLines = 1)
                }
            }
        }
    }
}

/** A gray line standing for text in the drawn phone. */
@Composable
private fun Placeholder(fraction: Float) {
    Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(RoundedCornerShape(4.dp)).background(rohyColors.line))
}

/** How to lift Android 13's "Paramètre restreint" for an app installed from its site (board: CopyRestricted). */
@Composable
fun RestrictedSettingsScreen(onOpenAppInfo: () -> Unit, onRetry: () -> Unit, onBack: () -> Unit) {
    val c = rohyColors
    Page {
        BackBar("Envoyer dès la copie", onBack)
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(RohyIcons.Shield, c.warningSoft, c.warning, size = 56.dp, radius = 20.dp, iconSize = 26.dp)
            Text("Android affiche « Paramètre restreint » ?", style = ScreenHeading, color = c.ink, modifier = Modifier.semantics { heading() })
            Text(
                "Rohy est installé depuis son site, pas depuis le Play Store. Android 13 et plus demande alors une autorisation en plus, une seule fois.",
                style = RohyText.body, color = c.muted,
            )
        }
        Card {
            listOf(
                "Touche « Ouvrir les infos de Rohy » ci-dessous.",
                "Touche les trois points ⋮ en haut à droite.",
                "Choisis « Autoriser les paramètres restreints » et confirme.",
                "Reviens ici et touche « Réessayer ».",
            ).forEachIndexed { index, step ->
                if (index > 0) Divider()
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", style = RohyText.chip, color = c.onPrimary)
                    }
                    Text(step, style = RohyText.body, color = c.ink, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Ouvrir les infos de Rohy", icon = null, onClick = onOpenAppInfo)
            // Tonal, as on the board: a second step, not a way out.
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = c.accentSoft, contentColor = c.onAccentSoft),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) { Text("Réessayer", style = RohyText.button.copy(fontSize = 15.sp)) }
        }
    }
}
