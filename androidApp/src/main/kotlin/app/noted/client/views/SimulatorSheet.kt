package app.noted.client.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

private val CoefSteps = listOf(0.25, 0.5, 0.75, 1.0, 2.0, 3.0, 4.0)

/**
 * Portage fidèle de `SimulatorView.swift` (« Et si… ») :
 * - Modes `Simuler` et `Atteindre` (`Matière` / `Générale`)
 * - Barème `/ 5`, `/ 10`, `/ 20`
 * - Coefficient discret `[0,25, 0,5, 0,75, 1, 2, 3, 4]`
 * - Calcul en temps réel via `AverageCalculator.compareWithSimulation` et `TargetGradeCalculator`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorSheet(
    state: MainUiState,
    vm: MainViewModel,
    onDismiss: () -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val payload = state.notesPayload
    val summary = state.periodSummary
    val subjects = remember(summary, state.subjectOrder) { vm.sortedSubjects(summary?.subjects.orEmpty()) }

    var mode by remember { mutableStateOf("simulate") }
    var targetScope by remember { mutableStateOf("subject") }
    var selectedSubjectCode by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.code.orEmpty()) }
    var outOf by remember { mutableDoubleStateOf(20.0) }
    var simValue by remember { mutableDoubleStateOf(16.0) }
    var coefIndex by remember { mutableIntStateOf(3) } // 1.0
    var targetAvg by remember { mutableDoubleStateOf(15.0) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    val selectedCoef = CoefSteps[coefIndex]
    val selectedSubject = subjects.firstOrNull { it.code == selectedSubjectCode }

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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Et si…",
                style = themeId.uiStyle(size = 22.sp, weight = FontWeight.Bold, color = p.text),
            )

            NotEdSegmentedBar(
                themeId = themeId,
                options = listOf(
                    SegmentOption("simulate", "Simuler"),
                    SegmentOption("goal", "Atteindre"),
                ),
                selectedId = mode,
                onSelect = { mode = it },
                modifier = Modifier.fillMaxWidth(),
            )

            if (subjects.isEmpty()) {
                Text("Aucune matière disponible pour simuler.", style = themeId.uiStyle(size = 14.sp, color = p.muted))
            } else {
                // Sélecteur de matière
                NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Matière", style = themeId.uiStyle(size = 14.sp, color = p.text))
                            Box {
                                FilledTonalButton(
                                    onClick = { subjectMenuExpanded = true },
                                    modifier = Modifier.height(36.dp),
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
                                        style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text),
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

                        // Barème / 5, / 10, / 20
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Barème", style = themeId.uiStyle(size = 14.sp, color = p.text))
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
                                modifier = Modifier.fillMaxWidth(0.62f),
                            )
                        }

                        // Coefficient discret [0.25 .. 4]
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Coefficient", style = themeId.uiStyle(size = 14.sp, color = p.text))
                                Text(
                                    text = NumberFormatters.coef(selectedCoef),
                                    style = themeId.numberStyle(size = 15.sp, weight = FontWeight.Bold, color = p.accent),
                                )
                            }
                            Slider(
                                value = coefIndex.toFloat(),
                                onValueChange = { coefIndex = it.roundToInt().coerceIn(0, CoefSteps.lastIndex) },
                                valueRange = 0f..CoefSteps.lastIndex.toFloat(),
                                steps = CoefSteps.size - 2,
                                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                            )
                        }

                        if (mode == "simulate") {
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Note imaginée", style = themeId.uiStyle(size = 14.sp, color = p.text))
                                    Text(
                                        text = "${NumberFormatters.french(simValue, 1)} / ${NumberFormatters.french(outOf, 0)}",
                                        style = themeId.numberStyle(size = 16.sp, weight = FontWeight.Bold, color = p.accent),
                                    )
                                }
                                Slider(
                                    value = simValue.toFloat(),
                                    onValueChange = { simValue = ((it * 2f).roundToInt() / 2.0).coerceIn(0.0, outOf) },
                                    valueRange = 0f..outOf.toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                                )
                            }
                        } else {
                            NotEdSegmentedBar(
                                themeId = themeId,
                                options = listOf(
                                    SegmentOption("subject", "Matière"),
                                    SegmentOption("general", "Générale"),
                                ),
                                selectedId = targetScope,
                                onSelect = { targetScope = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Moyenne visée", style = themeId.uiStyle(size = 14.sp, color = p.text))
                                    Text(
                                        text = "${NumberFormatters.french(targetAvg, 1)} / 20",
                                        style = themeId.numberStyle(size = 16.sp, weight = FontWeight.Bold, color = p.accent),
                                    )
                                }
                                Slider(
                                    value = targetAvg.toFloat(),
                                    onValueChange = { targetAvg = ((it * 2f).roundToInt() / 2.0).coerceIn(0.0, 20.0) },
                                    valueRange = 0f..20f,
                                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                                )
                            }
                        }
                    }
                }

                // Carte résultat
                if (mode == "simulate" && comparison != null) {
                    val simSub = comparison.simulated.subjects.firstOrNull { it.code == selectedSubjectCode }
                    val subDelta = comparison.subjectDeltas[selectedSubjectCode] ?: 0.0
                    val genDelta = comparison.generalAverageDelta ?: 0.0
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimResultTile(
                            title = simSub?.name ?: "Matière",
                            value = simSub?.average,
                            delta = subDelta,
                            highlighted = true,
                            themeId = themeId,
                            modifier = Modifier.weight(1f),
                        )
                        SimResultTile(
                            title = "Générale",
                            value = comparison.simulated.generalAverage,
                            delta = genDelta,
                            highlighted = false,
                            themeId = themeId,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else if (mode == "goal" && targetResult != null) {
                    val okColor = if (targetResult.isAchievable) Color(0xFF16A34A) else Color(0xFFDC2626)
                    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.accentSoft)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (targetScope == "subject") {
                                    "Objectif ${NumberFormatters.french2(targetAvg)} en ${selectedSubject?.name ?: "Matière"}"
                                } else {
                                    "Objectif ${NumberFormatters.french2(targetAvg)} de générale via ${selectedSubject?.name ?: "Matière"}"
                                },
                                style = themeId.uiStyle(size = 12.sp, color = p.muted),
                            )
                            Text(
                                text = when {
                                    targetResult.isAlreadyGuaranteed -> "Déjà garanti 🎉"
                                    targetResult.isAchievable -> "${NumberFormatters.french(targetResult.requiredGrade, 2)} / ${NumberFormatters.french(targetResult.outOf, 0)}"
                                    else -> "Hors barème"
                                },
                                style = themeId.numberStyle(size = 26.sp, weight = FontWeight.Bold, color = okColor),
                            )
                            Text(
                                text = targetResult.message,
                                style = themeId.uiStyle(size = 12.5.sp, color = p.text),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimResultTile(
    title: String,
    value: Double?,
    delta: Double,
    highlighted: Boolean,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val deltaColor = when {
        delta > 0.004 -> Color(0xFF16A34A)
        delta < -0.004 -> Color(0xFFDC2626)
        else -> p.muted
    }
    val shape = RoundedCornerShape(p.cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted) p.accentSoft else p.cardFill)
            .border(1.dp, if (highlighted) p.accent.copy(alpha = 0.55f) else p.cardBorder, shape)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = themeId.uiStyle(size = 12.sp, weight = FontWeight.SemiBold, color = p.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value?.let { NumberFormatters.french2(it) } ?: "—",
            style = themeId.numberStyle(size = 24.sp, weight = FontWeight.Bold, color = p.text),
        )
        Text(
            text = "${NumberFormatters.signedGap(delta)} pt",
            style = themeId.numberStyle(size = 12.5.sp, weight = FontWeight.Bold, color = deltaColor),
        )
    }
}
