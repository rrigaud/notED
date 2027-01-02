package app.noted.client.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.components.NotEdSegmentedBar
import app.noted.client.components.SegmentOption
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.domain.calculator.TargetGradeCalculator
import app.noted.shared.model.SimulatedGrade
import kotlin.math.roundToInt

private val SimGreen = Color(0xFF16A34A)
private val SimRed = Color(0xFFDC2626)

private val CoefOptions = listOf(
    SegmentOption("0.2", "0,2"),
    SegmentOption("0.25", "0,25"),
    SegmentOption("0.5", "0,5"),
    SegmentOption("1", "1"),
    SegmentOption("2", "2"),
)

/**
 * Page « Et si… » (UX v3 — Proposition A : encarts gauche / droite + flèche directionnelle + curseurs intégrés) :
 * - Haut : Matière, Barème (`/ 5`, `/ 10`, `/ 20`), Coefficient (`0,2 · 0,25 · 0,5 · 1 · 2`, défaut `1`)
 * - Sélecteur : `Si j'ai…` | `Si je veux…`
 * - Gauche : Note de la matière · Flèche `→` / `←` · Droite : Moyenne matière (haut) / Moyenne générale (bas)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorSheet(
    state: MainUiState,
    vm: MainViewModel,
    onOpenPackPro: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val isLocked = !state.proAccess.isUnlocked
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val payload = state.notesPayload
    val summary = state.periodSummary
    val subjects = remember(summary, state.subjectOrder) { vm.sortedSubjects(summary?.subjects.orEmpty()) }

    var mode by remember { mutableStateOf("have") } // "have" | "want"
    var targetScope by remember { mutableStateOf("subject") } // "subject" | "general"
    var selectedSubjectCode by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.code.orEmpty()) }
    var outOf by remember { mutableDoubleStateOf(20.0) }
    var simValue by remember { mutableDoubleStateOf(16.0) }
    var coefId by remember { mutableStateOf("1") }
    var targetAvg by remember { mutableDoubleStateOf(15.0) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    val selectedCoef = coefId.toDoubleOrNull() ?: 1.0
    val selectedSubject = subjects.firstOrNull { it.code == selectedSubjectCode }
    val subjectLabel = selectedSubject?.name?.takeIf { it.isNotBlank() } ?: "Matière"

    val comparison = remember(payload, summary, selectedSubjectCode, simValue, outOf, selectedCoef) {
        if (payload == null || summary == null || selectedSubjectCode.isEmpty()) null
        else {
            AverageCalculator.compareWithSimulation(
                payload = payload,
                periodCode = summary.periodCode,
                simulatedGrades = listOf(
                    SimulatedGrade(
                        id = "sim-preview",
                        subjectCode = selectedSubjectCode,
                        value = simValue,
                        outOf = outOf,
                        coefficient = selectedCoef,
                    ),
                ),
            )
        }
    }

    val targetResult = remember(summary, selectedSubject, targetScope, targetAvg, selectedCoef, outOf) {
        if (summary == null || selectedSubject == null) null
        else if (targetScope == "general") {
            TargetGradeCalculator.calculateRequiredGradeForGeneralAverage(
                periodSummary = summary,
                subjectCode = selectedSubject.code,
                targetGeneralAverageOn20 = targetAvg,
                nextCoefficient = selectedCoef,
                outOf = outOf,
            )
        } else {
            TargetGradeCalculator.calculateRequiredGrade(
                subject = selectedSubject,
                targetAverageOn20 = targetAvg,
                nextCoefficient = selectedCoef,
                outOf = outOf,
            )
        }
    }

    val isHaveMode = mode == "have"
    val cardShape = RoundedCornerShape(p.cornerRadius)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Et si…",
                style = themeId.uiStyle(size = 21.sp, weight = FontWeight.Bold, color = p.text),
                modifier = Modifier.padding(horizontal = 2.dp),
            )

            if (subjects.isEmpty()) {
                Text("Aucune matière disponible pour simuler.", style = themeId.uiStyle(size = 14.sp, color = p.muted))
            } else {
                if (isLocked) {
                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Simulateur · Pack PRO", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.Bold, color = p.text))
                                Text("Bonus de bienvenue de 30 jours terminé.", style = themeId.uiStyle(size = 11.5.sp, color = p.muted))
                            }
                            FilledTonalButton(
                                onClick = onOpenPackPro,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = p.accent, contentColor = p.onAccent),
                            ) {
                                Text("Débloquer · ${state.billingDisplayPrice}", style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Bold, color = p.onAccent))
                            }
                        }
                    }
                }
                // 1. Encart Matière, Barème, Coefficient (boutons segmentés, défaut 1)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isLocked) 0.55f else 1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                SimHelpBubble(
                    text = "Choisis la matière, le barème et le coefficient.",
                    themeId = themeId,
                )
                NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Matière
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Matière", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text))
                            Box {
                                FilledTonalButton(
                                    onClick = { subjectMenuExpanded = true },
                                    modifier = Modifier.height(34.dp),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = p.solidCardFill,
                                        contentColor = p.text,
                                    ),
                                    elevation = ButtonDefaults.filledTonalButtonElevation(
                                        defaultElevation = 2.dp,
                                        pressedElevation = 1.dp,
                                    ),
                                ) {
                                    Text(
                                        text = selectedSubject?.name ?: "—",
                                        style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.text),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = p.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = subjectMenuExpanded,
                                    onDismissRequest = { subjectMenuExpanded = false },
                                    offset = DpOffset(0.dp, 6.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = p.solidCardFill,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 10.dp,
                                    border = BorderStroke(1.dp, p.cardBorder),
                                ) {
                                    subjects.forEach { s ->
                                        val isCur = s.code == selectedSubject?.code
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = s.name,
                                                    style = themeId.uiStyle(
                                                        size = 14.sp,
                                                        weight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isCur) p.accent else p.text,
                                                    ),
                                                )
                                            },
                                            onClick = {
                                                selectedSubjectCode = s.code
                                                subjectMenuExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // Barème
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Barème", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text))
                            NotEdSegmentedBar(
                                themeId = themeId,
                                options = listOf(
                                    SegmentOption("5", "/ 5"),
                                    SegmentOption("10", "/ 10"),
                                    SegmentOption("20", "/ 20"),
                                ),
                                selectedId = outOf.toInt().toString(),
                                onSelect = { newScale ->
                                    val scale = newScale.toDouble()
                                    val scaled = (simValue / outOf) * scale
                                    simValue = ((scaled * 2.0).roundToInt() / 2.0).coerceIn(0.0, scale)
                                    outOf = scale
                                },
                                modifier = Modifier.fillMaxWidth(0.66f),
                            )
                        }

                        // Coefficient en select buttons : 0,2 · 0,25 · 0,5 · 1 · 2
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Coefficient", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text))
                            NotEdSegmentedBar(
                                themeId = themeId,
                                options = CoefOptions,
                                selectedId = coefId,
                                onSelect = { coefId = it },
                                modifier = Modifier.fillMaxWidth(),
                                labelSize = 11.5.sp,
                            )
                        }
                    }
                }

                // 2. Sélecteur de mode : « Si j'ai… » / « Si je veux… »
                SimHelpBubble(
                    text = if (isHaveMode) {
                        "Indique ta note imaginée à gauche pour voir les nouvelles moyennes à droite."
                    } else {
                        "Indique la moyenne visée à droite pour voir la note à obtenir à gauche."
                    },
                    themeId = themeId,
                )
                NotEdSegmentedBar(
                    themeId = themeId,
                    options = listOf(
                        SegmentOption("have", "Si j'ai…"),
                        SegmentOption("want", "Si je veux…"),
                    ),
                    selectedId = mode,
                    onSelect = { nextMode ->
                        mode = nextMode
                        if (nextMode == "want") {
                            targetAvg = (if (targetScope == "general") {
                                summary?.generalAverage
                            } else {
                                selectedSubject?.average
                            } ?: 14.0).let { (it * 10.0).roundToInt() / 10.0 }.coerceIn(0.0, 20.0)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // 3. Deux encarts côte à côte reliés par une flèche directionnelle (Gauche: Note · Droite: Moy. matière / Moy. générale)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Encart GAUCHE : Note de la matière
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight()
                            .clip(cardShape)
                            .background(if (isHaveMode) p.accentSoft.copy(alpha = if (p.isDark) 0.45f else 0.55f) else p.cardFill)
                            .border(
                                width = if (isHaveMode) 1.5.dp else 1.dp,
                                color = if (isHaveMode) p.accent.copy(alpha = 0.75f) else p.cardBorder,
                                shape = cardShape,
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (isHaveMode) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Note imaginée",
                                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.SemiBold, color = p.muted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = NumberFormatters.french(simValue, 1),
                                        style = themeId.numberStyle(size = 24.sp, weight = FontWeight.Bold, color = p.text),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "/${NumberFormatters.french(outOf, 0)}",
                                        style = themeId.numberStyle(size = 12.sp, weight = FontWeight.Medium, color = p.muted),
                                        modifier = Modifier.padding(bottom = 3.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Slider(
                                value = simValue.toFloat(),
                                onValueChange = { simValue = ((it * 2f).roundToInt() / 2.0).coerceIn(0.0, outOf) },
                                valueRange = 0f..outOf.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = p.accent,
                                    activeTrackColor = p.accent,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            val res = targetResult
                            val statusColor = when {
                                res == null -> p.muted
                                res.isAlreadyGuaranteed || res.isAchievable -> SimGreen
                                else -> SimRed
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Note à obtenir",
                                    style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.SemiBold, color = p.muted),
                                    maxLines = 1,
                                )
                                when {
                                    res == null -> {
                                        Text("—", style = themeId.numberStyle(size = 24.sp, weight = FontWeight.Bold, color = p.muted))
                                    }
                                    res.isAlreadyGuaranteed -> {
                                        Text(
                                            text = "Déjà fait",
                                            style = themeId.uiStyle(size = 20.sp, weight = FontWeight.Bold, color = SimGreen),
                                            maxLines = 1,
                                        )
                                    }
                                    else -> {
                                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = NumberFormatters.french(res.requiredGrade, 1),
                                                style = themeId.numberStyle(size = 24.sp, weight = FontWeight.Bold, color = statusColor),
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "/${NumberFormatters.french(res.outOf, 0)}",
                                                style = themeId.numberStyle(size = 12.sp, weight = FontWeight.Medium, color = p.muted),
                                                modifier = Modifier.padding(bottom = 3.dp),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                            if (res != null) {
                                val badgeLabel = when {
                                    res.isAlreadyGuaranteed -> "Même avec 0"
                                    res.isAchievable -> "Atteignable"
                                    else -> "Hors barème"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(statusColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.Bold, color = statusColor),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Flèche cause -> conséquence
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(p.solidCardFill)
                            .border(1.dp, p.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isHaveMode) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = p.accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    // Encart DROIT : Moyenne matière (haut) / Moyenne générale (bas)
                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight()
                            .clip(cardShape)
                            .background(if (!isHaveMode) p.accentSoft.copy(alpha = if (p.isDark) 0.45f else 0.55f) else p.cardFill)
                            .border(
                                width = if (!isHaveMode) 1.5.dp else 1.dp,
                                color = if (!isHaveMode) p.accent.copy(alpha = 0.75f) else p.cardBorder,
                                shape = cardShape,
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isHaveMode) {
                            val simSub = comparison?.simulated?.subjects?.firstOrNull { it.code == selectedSubjectCode }
                            val subDelta = comparison?.subjectDeltas?.get(selectedSubjectCode) ?: 0.0
                            val genAvg = comparison?.simulated?.generalAverage
                            val genDelta = comparison?.generalAverageDelta ?: 0.0

                            AvgDeltaBlock(
                                label = "Moy. $subjectLabel",
                                value = simSub?.average,
                                delta = subDelta,
                                themeId = themeId,
                            )
                            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.75f))
                            AvgDeltaBlock(
                                label = "Moy. générale",
                                value = genAvg,
                                delta = genDelta,
                                themeId = themeId,
                            )
                        } else {
                            val isSubjTarget = targetScope == "subject"
                            GoalSliderBlock(
                                label = "Moy. $subjectLabel",
                                value = if (isSubjTarget) targetAvg else (selectedSubject?.average ?: targetAvg),
                                isActive = isSubjTarget,
                                themeId = themeId,
                                onSelect = {
                                    targetScope = "subject"
                                    selectedSubject?.average?.let {
                                        targetAvg = ((it * 10.0).roundToInt() / 10.0).coerceIn(0.0, 20.0)
                                    }
                                },
                                onValueChange = { targetAvg = ((it * 10f).roundToInt() / 10.0).coerceIn(0.0, 20.0) },
                            )
                            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.75f))
                            GoalSliderBlock(
                                label = "Moy. générale",
                                value = if (!isSubjTarget) targetAvg else (summary?.generalAverage ?: targetAvg),
                                isActive = !isSubjTarget,
                                themeId = themeId,
                                onSelect = {
                                    targetScope = "general"
                                    summary?.generalAverage?.let {
                                        targetAvg = ((it * 10.0).roundToInt() / 10.0).coerceIn(0.0, 20.0)
                                    }
                                },
                                onValueChange = { targetAvg = ((it * 10f).roundToInt() / 10.0).coerceIn(0.0, 20.0) },
                            )
                        }
                    }
                }

                // 4. Bandeau de synthèse concise
                if (isHaveMode && comparison != null) {
                    val simSubAvg = comparison.simulated.subjects.firstOrNull { it.code == selectedSubjectCode }?.average
                    val genDelta = comparison.generalAverageDelta ?: 0.0
                    val deltaColor = when {
                        genDelta > 0.004 -> SimGreen
                        genDelta < -0.004 -> SimRed
                        else -> p.muted
                    }
                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Avec ${NumberFormatters.french(simValue, 1)}/${NumberFormatters.french(outOf, 0)} (coef ${NumberFormatters.coef(selectedCoef)}), $subjectLabel passe à ${simSubAvg?.let { NumberFormatters.french2(it) } ?: "—"}.",
                                style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Medium, color = p.text),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${NumberFormatters.signedGap(genDelta)} gén.",
                                style = themeId.numberStyle(size = 12.sp, weight = FontWeight.Bold, color = deltaColor),
                                maxLines = 1,
                            )
                        }
                    }
                } else if (!isHaveMode && targetResult != null) {
                    val color = when {
                        targetResult.isAlreadyGuaranteed || targetResult.isAchievable -> SimGreen
                        else -> SimRed
                    }
                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = targetResult.message,
                            style = themeId.uiStyle(size = 12.sp, weight = FontWeight.SemiBold, color = color),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                    }
                    if (isLocked) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = onOpenPackPro,
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimHelpBubble(
    text: String,
    themeId: NotEdThemeId,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.accentSoft.copy(alpha = if (p.isDark) 0.45f else 0.7f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = p.accent,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Medium, color = p.text),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AvgDeltaBlock(
    label: String,
    value: Double?,
    delta: Double,
    themeId: NotEdThemeId,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val deltaColor = when {
        delta > 0.004 -> SimGreen
        delta < -0.004 -> SimRed
        else -> p.muted
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = p.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = value?.let { NumberFormatters.french2(it) } ?: "—",
                style = themeId.numberStyle(size = 18.sp, weight = FontWeight.Bold, color = p.text),
                maxLines = 1,
            )
            Text(
                text = NumberFormatters.signedGap(delta),
                style = themeId.numberStyle(size = 11.5.sp, weight = FontWeight.Bold, color = deltaColor),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GoalSliderBlock(
    label: String,
    value: Double,
    isActive: Boolean,
    themeId: NotEdThemeId,
    onSelect: () -> Unit,
    onValueChange: (Float) -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .alpha(if (isActive) 1f else 0.65f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${if (isActive) "●" else "○"} $label",
                style = themeId.uiStyle(
                    size = 11.sp,
                    weight = FontWeight.SemiBold,
                    color = if (isActive) p.accent else p.muted,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = NumberFormatters.french(value, 1),
                style = themeId.numberStyle(size = 15.5.sp, weight = FontWeight.Bold, color = p.text),
                maxLines = 1,
            )
        }
        if (isActive) {
            Slider(
                value = value.toFloat().coerceIn(0f, 20f),
                onValueChange = onValueChange,
                valueRange = 0f..20f,
                colors = SliderDefaults.colors(
                    thumbColor = p.accent,
                    activeTrackColor = p.accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
