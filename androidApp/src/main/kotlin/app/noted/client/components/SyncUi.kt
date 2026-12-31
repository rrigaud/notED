package app.noted.client.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdThemeId

/** États de retour visuel de synchronisation (portage exact des `SyncFeedback` iOS). */
sealed interface SyncFeedback {
    data object Sending : SyncFeedback
    data object SavedRemote : SyncFeedback
    data object SavedLocalOnly : SyncFeedback
    data class Refreshed(val time: String) : SyncFeedback
    data object RefreshFailed : SyncFeedback
}

private val SyncGreen = Color(0xFF16A34A)
private val SyncOrange = Color(0xFFF97316)

/**
 * Pilule flottante de retour de synchronisation (portage fidèle de `NotesSyncToastView`,
 * `HomeworkSyncToastView`, `TimetableSyncToastView`, `MessagesSyncToastView`).
 */
@Composable
fun SyncToastPill(
    feedback: SyncFeedback?,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val fontSize = if (compact) 11.sp else 12.sp
    val iconSize = if (compact) 12.5.dp else 14.dp

    AnimatedVisibility(
        visible = feedback != null,
        enter = if (compact) scaleIn(initialScale = 0.92f) + fadeIn() else slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = if (compact) scaleOut(targetScale = 0.92f) + fadeOut() else slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        val current = feedback ?: return@AnimatedVisibility
        Row(
            modifier = Modifier
                .then(if (compact) Modifier else Modifier.shadow(elevation = 8.dp, shape = CircleShape, clip = false))
                .clip(CircleShape)
                .background(p.solidCardFill.copy(alpha = 0.96f))
                .border(0.9.dp, p.cardBorder, CircleShape)
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        ) {
            when (current) {
                SyncFeedback.Sending -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(if (compact) 11.5.dp else 13.dp),
                        strokeWidth = 2.dp,
                        color = p.accent,
                    )
                    Text(
                        text = "Envoi…",
                        style = themeId.uiStyle(size = fontSize, weight = FontWeight.SemiBold, color = p.text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SyncFeedback.SavedRemote -> {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = SyncGreen, modifier = Modifier.size(iconSize))
                    Text(
                        text = if (compact) "Enregistré" else "Enregistré sur ED",
                        style = themeId.uiStyle(size = fontSize, weight = FontWeight.SemiBold, color = SyncGreen),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SyncFeedback.SavedLocalOnly -> {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = SyncOrange, modifier = Modifier.size(iconSize))
                    Text(
                        text = if (compact) "Local" else "Local uniquement",
                        style = themeId.uiStyle(size = fontSize, weight = FontWeight.SemiBold, color = SyncOrange),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                is SyncFeedback.Refreshed -> {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SyncGreen, modifier = Modifier.size(iconSize))
                    Text(
                        text = if (compact) "À jour · ${current.time}" else "À jour - ${current.time}",
                        style = themeId.uiStyle(size = fontSize, weight = FontWeight.SemiBold, color = SyncGreen),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SyncFeedback.RefreshFailed -> {
                    Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = SyncOrange, modifier = Modifier.size(iconSize))
                    Text(
                        text = "Hors ligne",
                        style = themeId.uiStyle(size = fontSize, weight = FontWeight.SemiBold, color = SyncOrange),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Superposition de mise à jour / erreur sur un widget (portage fidèle de `WidgetRefreshOverlay` iOS).
 */
@Composable
fun WidgetRefreshOverlay(
    isLoading: Boolean,
    loadingLabel: String,
    errorMessage: String?,
    cornerRadius: Dp,
    themeId: NotEdThemeId,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val shape = RoundedCornerShape(cornerRadius)

    AnimatedVisibility(
        visible = isLoading || errorMessage != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(p.solidCardFill.copy(alpha = 0.92f))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.4.dp,
                        color = p.accent,
                    )
                    Text(
                        text = loadingLabel,
                        style = themeId.uiStyle(size = 12.sp, weight = FontWeight.SemiBold, color = p.text),
                        maxLines = 1,
                    )
                }
            } else if (errorMessage != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = SyncOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = errorMessage,
                        style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Medium, color = p.text),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Réessayer",
                        style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.SemiBold, color = p.accent),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.accentSoft)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
