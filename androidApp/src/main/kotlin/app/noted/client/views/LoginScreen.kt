package app.noted.client.views

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdLogo
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.ThemeBackground
import app.noted.client.theme.buildHandDrawnLoopPath
import app.noted.shared.model.DoubleAuthChallenge

/**
 * Portage fidèle de `LoginView.swift` (Proposition A validée sur iOS).
 */
@Composable
fun LoginScreen(
    themeId: NotEdThemeId,
    isBusy: Boolean,
    errorMessage: String?,
    onLogin: (String, String) -> Unit,
    onStartDemo: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val context = LocalContext.current
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        ThemeBackground(themeId = themeId)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Logo + 5 atouts clés
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    NotEdLogo(themeId = themeId, size = 48.sp)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 30.dp, height = 24.dp)
                                    .rotate(-2.5f)
                                    .drawBehind {
                                        val pad = 2.dp.toPx()
                                        val path = buildHandDrawnLoopPath(size.width + pad * 2, size.height + pad * 2)
                                        path.translate(Offset(-pad, -pad))
                                        drawPath(
                                            path = path,
                                            color = p.accent,
                                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "19",
                                    style = themeId.numberStyle(size = 12.sp, weight = FontWeight.Bold, color = p.accent),
                                )
                            }
                            Text(
                                text = "Tes notes et moyennes, en un coup d’œil.",
                                style = themeId.uiStyle(size = 14.sp, color = p.muted),
                            )
                        }

                        FeatureRow(Icons.AutoMirrored.Rounded.TrendingUp, "Graphiques intuitifs et dynamiques.", themeId)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(modifier = Modifier.size(width = 30.dp, height = 24.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = p.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = buildAnnotatedString {
                                    append("Devoirs suivis et ")
                                    withStyle(SpanStyle(color = p.accent, fontWeight = FontWeight.Bold)) {
                                        append("contrôles repérés")
                                    }
                                    append(".")
                                },
                                style = themeId.uiStyle(size = 14.sp, color = p.muted),
                            )
                        }

                        FeatureRow(Icons.Rounded.CalendarMonth, "Emploi du temps et messages réunis.", themeId)
                        FeatureRow(Icons.Rounded.Palette, "Personnalisation (thèmes, icônes, couleurs).", themeId)
                    }
                }

                // Cartes de saisie sobres (identiques à iOS)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Identifiant EcoleDirecte",
                                style = themeId.uiStyle(size = 12.sp, color = p.muted),
                            )
                            BasicTextField(
                                value = identifier,
                                onValueChange = { identifier = it },
                                singleLine = true,
                                textStyle = themeId.uiStyle(size = 16.sp, color = p.text),
                                cursorBrush = SolidColor(p.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                decorationBox = { inner ->
                                    Box {
                                        if (identifier.isEmpty()) {
                                            Text(
                                                text = "prenom.nom",
                                                style = themeId.uiStyle(size = 16.sp, color = p.muted.copy(alpha = 0.55f)),
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Mot de passe",
                                style = themeId.uiStyle(size = 12.sp, color = p.muted),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BasicTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    singleLine = true,
                                    textStyle = themeId.uiStyle(size = 16.sp, color = p.text),
                                    cursorBrush = SolidColor(p.accent),
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (identifier.isNotBlank() && password.isNotEmpty() && !isBusy) {
                                                onLogin(identifier, password)
                                            }
                                        },
                                    ),
                                    decorationBox = { inner ->
                                        Box {
                                            if (password.isEmpty()) {
                                                Text(
                                                    text = "••••••••",
                                                    style = themeId.uiStyle(size = 16.sp, color = p.muted.copy(alpha = 0.55f)),
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Masquer" else "Afficher",
                                        tint = p.muted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = themeId.uiStyle(size = 13.sp, color = p.accent),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                val canSubmit = identifier.isNotBlank() && password.isNotEmpty() && !isBusy
                Button(
                    onClick = { onLogin(identifier, password) },
                    enabled = canSubmit,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.accent,
                        disabledContainerColor = p.accent,
                        contentColor = p.onAccent,
                        disabledContentColor = p.onAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .alpha(if (identifier.isBlank() || password.isEmpty()) 0.55f else 1f),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = p.onAccent)
                    } else {
                        Text(
                            text = "Se connecter",
                            style = themeId.uiStyle(size = 16.sp, weight = FontWeight.Bold, color = p.onAccent),
                        )
                    }
                }

                // 3 vignettes de confiance (exactement comme LoginView.swift)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrustVignette(
                        icon = Icons.Rounded.Block,
                        title = "Sans pub",
                        subtitle = "Jamais",
                        tint = Color(0xFFDC2626),
                        themeId = themeId,
                        modifier = Modifier.weight(1f),
                    )
                    TrustVignette(
                        icon = Icons.Rounded.Shield,
                        title = "100 % local",
                        subtitle = "Keystore",
                        tint = Color(0xFF16A34A),
                        themeId = themeId,
                        modifier = Modifier.weight(1f),
                    )
                    TrustVignette(
                        icon = Icons.Rounded.Code,
                        title = "Open source",
                        subtitle = "Licence MIT",
                        tint = Color(0xFF1E3A8A),
                        themeId = themeId,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rrigaud/notED"))
                                context.startActivity(intent)
                            },
                    )
                }

                HorizontalDivider(
                    color = p.cardBorder,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )

                Text(
                    text = "Tester avec un profil exemple →",
                    style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.SemiBold, color = p.accent),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onStartDemo)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String, themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(width = 30.dp, height = 24.dp), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, tint = p.accent, modifier = Modifier.size(18.dp))
        }
        Text(text = text, style = themeId.uiStyle(size = 14.sp, color = p.muted))
    }
}

@Composable
private fun TrustVignette(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val corner = minOf(14.dp, p.cornerRadius)
    val shape = RoundedCornerShape(corner)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.cardFill)
            .border(BorderStroke(1.dp, p.cardBorder), shape)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (p.isDark) 0.30f else 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (p.isDark) Color.White else tint,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = title,
            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Bold, color = p.text),
            maxLines = 1,
        )
        Text(
            text = subtitle,
            style = themeId.uiStyle(size = 10.sp, color = p.muted),
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoubleAuthSheet(
    challenge: DoubleAuthChallenge,
    themeId: NotEdThemeId,
    isBusy: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(p.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text("?", color = p.onAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Petite vérification EcoleDirecte",
                style = themeId.uiStyle(size = 17.sp, weight = FontWeight.Bold, color = p.text),
                textAlign = TextAlign.Center,
            )
            Text(
                text = challenge.question,
                style = themeId.uiStyle(size = 14.5.sp, color = p.muted),
                textAlign = TextAlign.Center,
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                itemsIndexed(challenge.propositions) { index, label ->
                    val selected = selectedIndex == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) p.accentSoft else p.cardFill)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) p.accent else p.cardBorder,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { selectedIndex = index }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = themeId.uiStyle(
                                size = 13.5.sp,
                                weight = FontWeight.SemiBold,
                                color = if (selected) p.accent else p.text,
                            ),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Text(
                text = "Demandé une seule fois : cet appareil sera ensuite mémorisé.",
                style = themeId.uiStyle(size = 11.5.sp, color = p.muted),
                textAlign = TextAlign.Center,
            )

            Button(
                onClick = {
                    val idx = selectedIndex ?: return@Button
                    val raw = challenge.rawPropositions.getOrNull(idx) ?: challenge.propositions[idx]
                    onSubmit(raw)
                },
                enabled = selectedIndex != null && !isBusy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Valider", style = themeId.uiStyle(size = 16.sp, weight = FontWeight.Bold, color = p.onAccent))
            }
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = p.muted)
            }
        }
    }
}
