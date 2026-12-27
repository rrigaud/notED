package app.noted.client.views

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.EdtWeekParityMode
import app.noted.client.MainUiState
import app.noted.client.MainViewModel
import app.noted.client.components.NotEdSegmentedBar
import app.noted.client.components.SegmentOption
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdSectionTitle
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.SubjectIconCatalog
import app.noted.client.theme.SubjectIconChoice
import app.noted.client.theme.SubjectIconGlyph
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.shared.model.ComputedSubject
import kotlinx.coroutines.launch

private enum class SettingsPage { ROOT, SUBJECTS, PERIODS, BUG_REPORT }

/**
 * Portage fidèle de `SettingsView.swift` :
 * - `AFFICHAGE` : Notes non comptées, Mode pastilles matières, Semaines A/B (`Numéro` / `A = Impair` / `A = Pair`)
 * - `THÈME` : 8 thèmes (`notED`, `Surligneur`, `Néon Bleu`, `Néon Rose`, `iOS (Clair)`, `iOS (Sombre)`, `Shadow`, `Natif (Android)`)
 * - Sous-pages : `Matières` (ordre ↑/↓ + éditeur icône/emoji/couleur), `Périodes`, et **Rapport d'incident anonymisé Google Form en 1 clic**
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: MainUiState,
    vm: MainViewModel,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    var page by remember { mutableStateOf(SettingsPage.ROOT) }
    var editingSubject by remember { mutableStateOf<ComputedSubject?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when (page) {
                        SettingsPage.ROOT -> "Réglages"
                        SettingsPage.SUBJECTS -> "Matières"
                        SettingsPage.PERIODS -> "Périodes"
                        SettingsPage.BUG_REPORT -> "Signaler un problème"
                    },
                    style = themeId.uiStyle(size = 20.sp, weight = FontWeight.Bold, color = p.text),
                )
                if (page != SettingsPage.ROOT) {
                    Text(
                        text = "Retour",
                        style = themeId.uiStyle(size = 14.sp, weight = FontWeight.SemiBold, color = p.accent),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { page = SettingsPage.ROOT }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            when (page) {
                SettingsPage.ROOT -> RootSettingsPage(
                    state = state,
                    vm = vm,
                    onOpenSubjects = { page = SettingsPage.SUBJECTS },
                    onOpenPeriods = { page = SettingsPage.PERIODS },
                    onOpenBugReport = { page = SettingsPage.BUG_REPORT },
                    onLogout = onLogout,
                )
                SettingsPage.SUBJECTS -> SubjectsSettingsPage(
                    state = state,
                    vm = vm,
                    onEdit = { editingSubject = it },
                )
                SettingsPage.PERIODS -> PeriodsSettingsPage(state = state, vm = vm)
                SettingsPage.BUG_REPORT -> BugReportPage(vm = vm, themeId = themeId)
            }
        }
    }

    editingSubject?.let { subject ->
        SubjectStyleEditorSheet(
            subject = subject,
            vm = vm,
            themeId = themeId,
            onDismiss = { editingSubject = null },
        )
    }
}

@Composable
private fun RootSettingsPage(
    state: MainUiState,
    vm: MainViewModel,
    onOpenSubjects: () -> Unit,
    onOpenPeriods: () -> Unit,
    onOpenBugReport: () -> Unit,
    onLogout: () -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())

    NotEdSectionTitle(title = "AFFICHAGE", themeId = themeId)
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Notes non comptées", style = themeId.uiStyle(size = 14.5.sp, color = p.text))
                Switch(
                    checked = state.showNonSignificant,
                    onCheckedChange = vm::setShowNonSignificant,
                    colors = SwitchDefaults.colors(checkedTrackColor = p.accent),
                )
            }
            HorizontalDivider(color = p.cardBorder)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Filtre des matières", style = themeId.uiStyle(size = 14.sp, color = p.text))
                NotEdSegmentedBar(
                    themeId = themeId,
                    options = SubjectPillDisplayMode.entries.map { SegmentOption(it.name, it.shortLabel) },
                    selectedId = state.subjectPillMode.name,
                    onSelect = { name -> vm.setSubjectPillMode(SubjectPillDisplayMode.valueOf(name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HorizontalDivider(color = p.cardBorder)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Semaines A / B (EDT)", style = themeId.uiStyle(size = 14.sp, color = p.text))
                NotEdSegmentedBar(
                    themeId = themeId,
                    options = EdtWeekParityMode.entries.map { SegmentOption(it.name, it.label) },
                    selectedId = state.edtWeekParityMode.name,
                    onSelect = { name -> vm.setEdtWeekParityMode(EdtWeekParityMode.valueOf(name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    NotEdSectionTitle(title = "THÈME", themeId = themeId)
    NotEdThemeId.entries.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { candidate ->
                val selected = candidate == themeId
                val shape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(p.cardFill)
                        .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.cardBorder, shape)
                        .clickable { vm.selectTheme(candidate) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(candidate.swatchColors))
                            .border(1.dp, Color.Black.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (candidate.forcedDark == false) Color.Black else Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = candidate.displayName,
                        style = themeId.uiStyle(size = 12.sp, weight = if (selected) FontWeight.Bold else FontWeight.Medium, color = p.text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
    }

    NotEdSectionTitle(title = "PERSONNALISATION & AIDE", themeId = themeId)
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column {
            SettingsLinkRow("Matières", "Ordre, icônes et couleurs", themeId, onOpenSubjects)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Périodes", "Afficher ou masquer T1/T2/T3", themeId, onOpenPeriods)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Signaler un problème", "Rapport technique anonymisé en 1 clic", themeId, onOpenBugReport)
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Button(
        onClick = onLogout,
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
    ) {
        Text("Se déconnecter", style = themeId.uiStyle(size = 15.sp, weight = FontWeight.Bold, color = p.onAccent))
    }
}

@Composable
private fun SettingsLinkRow(title: String, subtitle: String, themeId: NotEdThemeId, onClick: () -> Unit) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.SemiBold, color = p.text))
            Text(subtitle, style = themeId.uiStyle(size = 11.5.sp, color = p.muted))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.muted)
    }
}

@Composable
private fun SubjectsSettingsPage(
    state: MainUiState,
    vm: MainViewModel,
    onEdit: (ComputedSubject) -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val subjects = remember(state.periodSummary, state.subjectOrder) { vm.sortedSubjects() }

    if (subjects.isEmpty()) {
        Text("Aucune matière chargée.", style = themeId.uiStyle(size = 14.sp, color = p.muted))
        return
    }

    Text(
        text = "Touche une matière ou le crayon pour changer son icône ou sa couleur.",
        style = themeId.uiStyle(size = 12.5.sp, color = p.muted),
        modifier = Modifier.padding(horizontal = 4.dp),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(p.cardFill)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable { vm.sortSubjectsAlphabetically() }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Trier A-Z", style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.SemiBold, color = p.text))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(p.cardFill)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable { vm.sortSubjectsByCoefficientDescending() }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Trier par coefficient", style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.SemiBold, color = p.text))
        }
    }

    subjects.forEachIndexed { idx, subject ->
        val color = vm.subjectColor(subject.code, subject.name).color
        val icon = vm.subjectIcon(subject.code, subject.name)
        NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth().clickable { onEdit(subject) }) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = if (p.isDark) 0.30f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    SubjectIconGlyph(icon = icon, tint = if (p.isDark) Color.White else color, size = 15.dp)
                }
                Text(
                    text = subject.name,
                    style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onEdit(subject) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = p.muted, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { vm.moveSubject(subject.code, -1) },
                    enabled = idx > 0,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Monter", tint = if (idx > 0) p.text else p.muted.copy(alpha = 0.35f), modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { vm.moveSubject(subject.code, 1) },
                    enabled = idx < subjects.lastIndex,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Descendre", tint = if (idx < subjects.lastIndex) p.text else p.muted.copy(alpha = 0.35f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectStyleEditorSheet(
    subject: ComputedSubject,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    var iconMode by remember { mutableStateOf("symbols") }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(subject.name, style = themeId.uiStyle(size = 18.sp, weight = FontWeight.Bold, color = p.text))

            NotEdSectionTitle("COULEUR", themeId)
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().height(170.dp),
            ) {
                items(SubjectIconCatalog.palette, key = { it.id }) { item ->
                    val selected = vm.subjectColor(subject.code, subject.name).id == item.id
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(item.color)
                            .border(if (selected) 3.dp else 0.dp, p.text, CircleShape)
                            .clickable { vm.setSubjectColor(subject.code, item.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            NotEdSegmentedBar(
                themeId = themeId,
                options = listOf(SegmentOption("symbols", "Icônes"), SegmentOption("emojis", "Emojis")),
                selectedId = iconMode,
                onSelect = { iconMode = it },
                modifier = Modifier.fillMaxWidth(),
            )

            if (iconMode == "symbols") {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                ) {
                    items(SubjectIconCatalog.symbols, key = { it.key }) { entry ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.cardFill)
                                .border(1.dp, p.cardBorder, RoundedCornerShape(10.dp))
                                .clickable { vm.setSubjectIcon(subject.code, SubjectIconChoice.Symbol(entry.key)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(entry.vector, contentDescription = entry.label, tint = p.text, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                ) {
                    items(SubjectIconCatalog.emojis) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.cardFill)
                                .border(1.dp, p.cardBorder, RoundedCornerShape(10.dp))
                                .clickable { vm.setSubjectIcon(subject.code, SubjectIconChoice.Emoji(emoji)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 18.sp)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { vm.resetSubjectStyle(subject.code) },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
            ) {
                Text("Réinitialiser par défaut", color = p.muted)
            }
        }
    }
}

@Composable
private fun PeriodsSettingsPage(state: MainUiState, vm: MainViewModel) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column {
            state.periods.forEachIndexed { idx, period ->
                if (idx > 0) HorizontalDivider(color = p.cardBorder)
                val visible = period.codePeriode !in state.hiddenPeriodCodes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(period.periode, style = themeId.uiStyle(size = 14.5.sp, color = p.text))
                    Switch(
                        checked = visible,
                        onCheckedChange = { vm.togglePeriodVisibility(period.codePeriode) },
                        colors = SwitchDefaults.colors(checkedTrackColor = p.accent),
                    )
                }
            }
        }
    }
}

@Composable
private fun BugReportPage(vm: MainViewModel, themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val json = remember(note) { vm.buildBugReportJson(context = "android_settings", userNote = note) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.BugReport, contentDescription = null, tint = p.accent)
        Text("Rapport technique anonymisé", style = themeId.uiStyle(size = 15.sp, weight = FontWeight.Bold, color = p.text))
    }
    Text(
        text = "Envoie uniquement des informations techniques anonymisées : aucun nom, aucune note, aucun devoir, aucun message et aucun mot de passe.",
        style = themeId.uiStyle(size = 12.5.sp, color = p.muted),
    )

    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Détail (facultatif)") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
    )

    Text(
        text = if (showPreview) "▾ Masquer l'aperçu exact" else "▸ Voir exactement ce qui sera envoyé",
        style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.accent),
        modifier = Modifier.clickable { showPreview = !showPreview }.padding(vertical = 2.dp),
    )

    if (showPreview) {
        NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = json,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                color = p.text,
                modifier = Modifier.padding(10.dp),
            )
        }
    }

    statusText?.let { msg ->
        Text(msg, style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.accent))
    }

    Button(
        onClick = {
            if (sending) return@Button
            sending = true
            statusText = null
            scope.launch {
                val res = vm.sendBugReport("android_settings", json)
                sending = false
                statusText = if (res.isSuccess) "Merci ! Le rapport anonymisé a bien été envoyé." else "L'envoi a échoué. Réessaie dans un instant."
            }
        },
        enabled = !sending,
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
    ) {
        if (sending) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = p.onAccent)
        } else {
            Text("Envoyer le rapport", style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.Bold, color = p.onAccent))
        }
    }
}
