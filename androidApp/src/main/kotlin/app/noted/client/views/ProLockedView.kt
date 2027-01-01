package app.noted.client.views

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdThemeId
import app.noted.shared.domain.entitlement.WelcomeBonusManager

/**
 * Écran de verrouillage élégant affiché lorsque le bonus de bienvenue de 30 jours est terminé
 * sur les onglets Pack PRO (`EDT`, `Messages`).
 */
@Composable
fun ProLockedFeatureView(
    icon: ImageVector,
    title: String,
    description: String,
    themeId: NotEdThemeId,
    priceLabel: String = WelcomeBonusManager.DEFAULT_PRICE_LABEL,
    onUnlock: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(bottom = 94.dp),
        contentAlignment = Alignment.Center,
    ) {
        NotEdCard(
            themeId = themeId,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(p.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Text(
                    text = "$title · Pack PRO",
                    style = themeId.uiStyle(size = 19.sp, weight = FontWeight.Bold, color = p.text),
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = description,
                    style = themeId.uiStyle(size = 13.5.sp, color = p.muted),
                    textAlign = TextAlign.Center,
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.barTrack)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "Tes Notes et Devoirs restent gratuits à vie.",
                        style = themeId.uiStyle(size = 12.sp, weight = FontWeight.SemiBold, color = p.text),
                    )
                }

                Button(
                    onClick = onUnlock,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                ) {
                    Text(
                        text = "Débloquer le Pack PRO · $priceLabel",
                        style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Bold, color = p.onAccent),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
