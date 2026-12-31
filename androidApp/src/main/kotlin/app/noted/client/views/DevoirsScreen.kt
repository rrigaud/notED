package app.noted.client.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.School
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.theme.HighlighterEvalInk
import app.noted.client.theme.HighlighterEvalYellow
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdPillSurface
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.NumberFormatters
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterDarkened
import app.noted.client.theme.highlighterPastelForeground
import app.noted.client.theme.highlighterPillBackground
import app.noted.shared.domain.EvaluationKeywordDetector
import app.noted.shared.domain.EvaluationTextMatch
import app.noted.shared.model.HomeworkDay
import app.noted.shared.model.HomeworkEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DoneGreenHw = Color(0xFF16A34A)
private val TodayRedHw = Color(0xFFD92626)

/**
 * Portage fidèle ligne à ligne de `DevoirsView.swift` (`HomeworkEntryCard` + `TodayDividerView`) :
 * - Ruban `TOUS` figé à gauche + pastilles matières respectant `subjectPillMode`
 * - Carte `Devoirs` exacte : ligne 1 (`SubjectPillBadge` + `! Évaluation` + `Donné le …`),
 *   ligne 2 (texte avec mots-clés surlignés + PJ + gros bouton Style B2 `Fait ?` / `Fait`,
 *   rond 40 dp ou carré incliné 36 dp sur `Surligneur`), hachures diagonales quand fait
 * - Carte `Contenu` exacte : `SubjectPillBadge` + prof + pastilles de devoirs liés cliquables
 * - Séparateur rouge pointillé `Aujourd’hui`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevoirsScreenContent(
    state: MainUiState,
    vm: MainViewModel,
    mode: String,
    onOpenDocument: (fileId: Long, fileType: String, fileName: String) -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    var selectedSubjectCode by remember(mode) { mutableStateOf<String?>(null) }
    var openedLinkedHomework by remember { mutableStateOf<HomeworkEntry?>(null) }

    val sourceDays: List<HomeworkDay> = remember(state.homeworkPayload, state.pastContentDays, mode) {
        if (mode == "content") {
            val fromPayload = state.homeworkPayload?.days.orEmpty().mapNotNull { day ->
                val items = day.entries.filter { it.hasSessionContent }
                if (items.isEmpty()) null else HomeworkDay(day.date, items)
            }
            val merged = (state.pastContentDays + fromPayload).associateBy { it.date }
            merged.values.sortedByDescending { it.date }
        } else {
            state.homeworkPayload?.days.orEmpty().mapNotNull { day ->
                val items = day.entries.filter { it.hasHomework }
                if (items.isEmpty()) null else HomeworkDay(day.date, items)
            }.sortedBy { it.date }
        }
    }

    val allHomeworkEntries = remember(state.homeworkPayload) {
        state.homeworkPayload?.days.orEmpty()
            .flatMap { it.entries }
            .filter { it.hasHomework }
    }

    val subjects = remember(sourceDays) {
        sourceDays.flatMap { it.entries }
            .distinctBy { it.subjectCode.ifBlank { it.subjectName } }
            .sortedBy { it.subjectName }
    }

    val filteredDays = remember(sourceDays, selectedSubjectCode) {
        if (selectedSubjectCode == null) sourceDays
        else sourceDays.mapNotNull { day ->
            val items = day.entries.filter { it.subjectCode.ifBlank { it.subjectName } == selectedSubjectCode }
            if (items.isEmpty()) null else HomeworkDay(day.date, items)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (subjects.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val active = selectedSubjectCode == null
                NotEdPillSurface(
                    themeId = themeId,
                    color = if (active) p.accent else p.cardFill,
                    isActive = active,
                    strokeColor = if (p.isHighlighter || active) null else p.cardBorder,
                    modifier = Modifier.clickable { selectedSubjectCode = null },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val fgAll = if (active) (if (p.isHighlighter) p.accent.highlighterActiveForeground else p.onAccent) else p.text
                        Icon(Icons.Rounded.GridView, contentDescription = null, tint = fgAll, modifier = Modifier.size(13.dp))
                        Text("TOUS", style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Bold, color = fgAll))
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(subjects, key = { it.subjectCode.ifBlank { it.subjectName } }) { sample ->
                        val key = sample.subjectCode.ifBlank { sample.subjectName }
                        val isSel = selectedSubjectCode == key
                        val color = vm.subjectColor(sample.subjectCode, sample.subjectName).color
                        val icon = vm.subjectIcon(sample.subjectCode, sample.subjectName)
                        SubjectPillBadge(
                            label = sample.subjectCode.ifBlank { sample.subjectName.take(4) }.uppercase(),
                            icon = icon,
                            color = color,
                            pillMode = state.subjectPillMode,
                            themeId = themeId,
                            isSelected = isSel,
                            compact = false,
                            modifier = Modifier.clickable { selectedSubjectCode = if (isSel) null else key },
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isLoadingHomework,
            onRefresh = vm::refreshHomework,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoadingHomework && filteredDays.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = p.accent)
                            Text(
                                text = if (mode == "content") "Chargement du contenu…" else "Téléchargement des devoirs…",
                                style = themeId.uiStyle(size = 13.5.sp, color = p.muted),
                            )
                        }
                    }
                }
                filteredDays.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (mode == "content") "Aucun contenu de séance." else "Aucun devoir à venir 🎉",
                            style = themeId.uiStyle(size = 14.sp, color = p.muted),
                        )
                    }
                }
                else -> {
                    val todayIso = remember { LocalDate.now().toString() }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        filteredDays.forEachIndexed { idx, day ->
                            if (mode == "content" && idx > 0 && filteredDays[idx - 1].date > todayIso && day.date <= todayIso) {
                                item(key = "today_div") {
                                    TodayDivider(themeId = themeId)
                                }
                            }
                            item(key = "${mode}_hdr_${day.date}") {
                                Text(
                                    text = formatDayHeader(day.date),
                                    style = themeId.uiStyle(size = 17.sp, weight = FontWeight.Bold, color = p.text),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            items(day.entries, key = { "${mode}_${it.id}" }) { entry ->
                                val linked = if (mode == "content") {
                                    allHomeworkEntries.filter { hw ->
                                        hw.assignedDate == entry.date &&
                                            hw.subjectCode.equals(entry.subjectCode, ignoreCase = true)
                                    }
                                } else emptyList()

                                HomeworkEntryCard(
                                    entry = entry,
                                    mode = mode,
                                    isDone = state.localDoneOverrides[entry.id] ?: entry.isDone,
                                    isNew = mode == "homework" && entry.id !in state.seenHomeworkIds,
                                    vm = vm,
                                    themeId = themeId,
                                    linkedHomeworks = linked,
                                    onToggleDone = { vm.toggleHomeworkDone(entry) },
                                    onOpenDocument = onOpenDocument,
                                    onTapLinkedHomework = { openedLinkedHomework = it },
                                )
                            }
                        }

                        if (mode == "content" && !state.isDemoMode) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Button(
                                        onClick = vm::loadMoreContentDays,
                                        enabled = !state.isLoadingContent,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = p.accentSoft, contentColor = p.accent),
                                    ) {
                                        if (state.isLoadingContent) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.accent)
                                        } else {
                                            Text("Charger les séances précédentes", style = themeId.uiStyle(size = 13.sp, weight = FontWeight.Bold, color = p.accent))
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(104.dp)) }
                    }
                }
            }
        }
    }

    openedLinkedHomework?.let { hw ->
        LinkedHomeworkSheet(
            entry = hw,
            isDone = state.localDoneOverrides[hw.id] ?: hw.isDone,
            vm = vm,
            themeId = themeId,
            onToggle = { vm.toggleHomeworkDone(hw) },
            onOpenDocument = onOpenDocument,
            onDismiss = { openedLinkedHomework = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeworkEntryCard(
    entry: HomeworkEntry,
    mode: String,
    isDone: Boolean,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    linkedHomeworks: List<HomeworkEntry>,
    onToggleDone: () -> Unit,
    onOpenDocument: (Long, String, String) -> Unit,
    onTapLinkedHomework: (HomeworkEntry) -> Unit,
    isNew: Boolean = false,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val subjectColor = vm.subjectColor(entry.subjectCode, entry.subjectName).color
    val icon = vm.subjectIcon(entry.subjectCode, entry.subjectName)
    val isHomework = mode == "homework"
    val text = if (isHomework) entry.homeworkText else entry.sessionText
    val docs = if (isHomework) entry.homeworkDocuments else entry.sessionDocuments
    val showDoneStyle = isHomework && isDone
    val evalMatches = remember(text, isHomework) {
        if (isHomework) EvaluationKeywordDetector.findMatches(text) else emptyList()
    }
    val isEval = isHomework && (entry.isEvaluation || evalMatches.isNotEmpty())
    val shape = RoundedCornerShape(p.cornerRadius)

    NotEdCard(
        themeId = themeId,
        isNonCounted = showDoneStyle,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (showDoneStyle) 0.82f else 1f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isEval && !showDoneStyle) {
                        Modifier
                            .background(subjectColor.copy(alpha = if (p.isDark) 0.16f else 0.09f))
                            .border(BorderStroke(2.2.dp, subjectColor.copy(alpha = if (p.isDark) 0.90f else 0.80f)), shape)
                    } else if (!showDoneStyle) {
                        Modifier.border(BorderStroke(1.1.dp, subjectColor.copy(alpha = if (p.isDark) 0.50f else 0.42f)), shape)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Ligne 1 : [pastille matière + badge Évaluation] occupant tout l'espace · « Donné le … » / prof collé à droite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SubjectPillBadge(
                            label = entry.subjectName.ifBlank { entry.subjectCode },
                            icon = icon,
                            color = subjectColor,
                            pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                            themeId = themeId,
                            isSelected = false,
                            compact = true,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .alpha(if (showDoneStyle) 0.65f else 1f),
                        )
                        if (isNew && !showDoneStyle) {
                            NewBadge(themeId = themeId)
                        }
                        if (isEval) {
                            Row(
                                modifier = Modifier
                                    .then(
                                        if (p.isHighlighter) {
                                            Modifier
                                                .highlighterPillBackground(
                                                    color = HighlighterEvalYellow,
                                                    isActive = false,
                                                    isDark = p.isDark,
                                                    rotationDeg = -1.1f,
                                                )
                                                .padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .alpha(if (showDoneStyle) 0.55f else 1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                val badgeFg = if (p.isHighlighter) HighlighterEvalInk else subjectColor
                                Icon(Icons.Rounded.School, contentDescription = null, tint = badgeFg, modifier = Modifier.size(13.dp))
                                Text("Évaluation", style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = badgeFg), maxLines = 1)
                            }
                        }
                    }
                    if (isHomework && entry.assignedDate.isNotBlank()) {
                        Text(
                            text = "Donné le ${NumberFormatters.shortDate(entry.assignedDate)}",
                            style = themeId.uiStyle(size = 11.5.sp, color = p.muted),
                            maxLines = 1,
                        )
                    } else if (!isHomework && entry.teacherName.isNotBlank()) {
                        Text(
                            text = entry.teacherName,
                            style = themeId.uiStyle(size = 11.5.sp, color = p.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Ligne 2 : texte surligné + PJ / devoirs liés à gauche · gros bouton Style B2 à droite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (text.isNotBlank()) {
                            val styledText = remember(text, evalMatches, themeId, showDoneStyle, p.isDark) {
                                buildHighlightedEvalText(
                                    text = text,
                                    matches = evalMatches,
                                    isHighlighter = p.isHighlighter,
                                    accentColor = subjectColor,
                                    isDark = p.isDark,
                                    showDoneStyle = showDoneStyle,
                                )
                            }
                            Text(
                                text = styledText,
                                style = themeId.uiStyle(size = 13.5.sp, color = if (showDoneStyle) p.muted else p.text),
                            )
                        }

                        if (docs.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                docs.forEach { doc ->
                                    Row(
                                        modifier = Modifier
                                            .then(
                                                if (p.isHighlighter) {
                                                    Modifier.highlighterPillBackground(color = p.barTrack, isActive = false, rotationDeg = -0.7f)
                                                } else {
                                                    Modifier
                                                        .clip(CircleShape)
                                                        .border(0.9.dp, p.cardBorder, CircleShape)
                                                },
                                            )
                                            .clickable {
                                                onOpenDocument(doc.id, doc.type.ifBlank { "FICHIER_CDT" }, doc.libelle)
                                            }
                                            .alpha(if (showDoneStyle) 0.65f else 1f)
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = p.muted, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = doc.libelle.ifBlank { "Pièce jointe" },
                                            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Medium, color = p.muted),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        if (!isHomework && linkedHomeworks.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                linkedHomeworks.forEach { hw ->
                                    val hwDone = vm.isHomeworkDone(hw)
                                    val tint = if (hwDone) DoneGreenHw else subjectColor
                                    val fg = if (p.isHighlighter) tint.highlighterPastelForeground else tint
                                    Row(
                                        modifier = Modifier
                                            .then(
                                                if (p.isHighlighter) {
                                                    Modifier.highlighterPillBackground(
                                                        color = tint,
                                                        isActive = false,
                                                        isDark = p.isDark,
                                                        rotationDeg = -0.9f,
                                                    )
                                                } else {
                                                    Modifier
                                                        .clip(CircleShape)
                                                        .background(tint.copy(alpha = if (p.isDark) 0.22f else 0.13f))
                                                        .border(1.dp, tint.copy(alpha = 0.45f), CircleShape)
                                                },
                                            )
                                            .clickable { onTapLinkedHomework(hw) }
                                            .padding(horizontal = 9.dp, vertical = 4.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (hwDone) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.MenuBook,
                                            contentDescription = null,
                                            tint = fg,
                                            modifier = Modifier.size(11.dp),
                                        )
                                        Text(
                                            text = formatCompactDueDate(hw.date),
                                            style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = fg),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Style B2 exact : gros rond coche fantôme (ou carré incliné sur Surligneur) + « Fait ? » / « Fait »
                    if (isHomework) {
                        Column(
                            modifier = Modifier
                                .clickable(onClick = onToggleDone)
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (p.isHighlighter) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .rotate(-1.8f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDone) p.accent.copy(alpha = 0.75f) else p.cardFill)
                                        .border(
                                            2.dp,
                                            if (isDone) p.accent.highlighterDarkened(0.56f) else p.classStroke.copy(alpha = 0.45f),
                                            RoundedCornerShape(8.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = if (isDone) "Fait" else "Fait ?",
                                        tint = if (isDone) p.onAccent else p.classStroke.copy(alpha = 0.32f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) DoneGreenHw else p.cardFill)
                                        .border(
                                            2.dp,
                                            if (isDone) DoneGreenHw else p.muted.copy(alpha = 0.42f),
                                            CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = if (isDone) "Fait" else "Fait ?",
                                        tint = if (isDone) Color.White else p.muted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (isDone) "Fait" else "Fait ?",
                                style = themeId.uiStyle(
                                    size = 10.5.sp,
                                    weight = FontWeight.SemiBold,
                                    color = if (isDone) DoneGreenHw else p.muted,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NewBadge(themeId: NotEdThemeId, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFFF59E0B))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "New",
            style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.Bold, color = Color.White),
            maxLines = 1,
        )
    }
}

@Composable
private fun TodayDivider(themeId: NotEdThemeId) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RedDashedLine(modifier = Modifier.weight(1f))
        Text(
            text = "Aujourd’hui",
            style = themeId.uiStyle(size = 11.5.sp, weight = FontWeight.Bold, color = TodayRedHw),
            modifier = Modifier
                .border(
                    BorderStroke(1.dp, TodayRedHw.copy(alpha = 0.75f)),
                    CircleShape,
                )
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
        RedDashedLine(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun RedDashedLine(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.height(1.dp)) {
        drawLine(
            color = TodayRedHw.copy(alpha = 0.6f),
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkedHomeworkSheet(
    entry: HomeworkEntry,
    isDone: Boolean,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onToggle: () -> Unit,
    onOpenDocument: (Long, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.solidCardFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Pour le ${formatDayHeader(entry.date)}",
                style = themeId.uiStyle(size = 16.sp, weight = FontWeight.Bold, color = p.text),
            )
            HomeworkEntryCard(
                entry = entry,
                mode = "homework",
                isDone = isDone,
                vm = vm,
                themeId = themeId,
                linkedHomeworks = emptyList(),
                onToggleDone = onToggle,
                onOpenDocument = onOpenDocument,
                onTapLinkedHomework = {},
            )
        }
    }
}

private fun buildHighlightedEvalText(
    text: String,
    matches: List<EvaluationTextMatch>,
    isHighlighter: Boolean,
    accentColor: Color,
    isDark: Boolean,
    showDoneStyle: Boolean,
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (showDoneStyle || matches.isEmpty()) return@buildAnnotatedString
    matches.forEach { m ->
        val start = m.startIndex.coerceIn(0, text.length)
        val end = m.endIndex.coerceIn(start, text.length)
        if (end > start) {
            addStyle(
                style = SpanStyle(
                    color = if (isHighlighter) HighlighterEvalInk else accentColor,
                    background = if (isHighlighter) HighlighterEvalYellow.copy(alpha = 0.85f)
                    else accentColor.copy(alpha = if (isDark) 0.28f else 0.16f),
                    fontWeight = FontWeight.Bold,
                ),
                start = start,
                end = end,
            )
        }
    }
}

private fun formatDayHeader(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    val today = LocalDate.now()
    when (d) {
        today -> "Aujourd’hui"
        today.plusDays(1) -> "Demain"
        today.minusDays(1) -> "Hier"
        else -> d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }
    }
}.getOrDefault(NumberFormatters.shortDate(iso))

private fun formatCompactDueDate(iso: String): String = runCatching {
    val d = LocalDate.parse(iso)
    d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }
}.getOrDefault(NumberFormatters.shortDate(iso))
