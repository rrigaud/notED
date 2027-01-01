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
import androidx.compose.material.icons.rounded.Lightbulb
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

private enum class SettingsPage { ROOT, DISPLAY, THEME, SUBJECTS, PERIODS, ADVANCED, BUG_REPORT, PRO }

/**
 * Paramètres unifiés avec `SettingsView.swift` :
 * - `AFFICHAGE` : Notes non comptées, Mode pastilles matières, Semaines A/B (`Numéro` / `A = Impair` / `A = Pair`)
 * - `PERSONNALISATION & AIDE` : Thème, Matières (ordre ↑/↓ + icône/emoji/couleur + réinitialisation),
 *   Périodes (Afficher/cacher), Réglages avancés (compte, export JSON anonymisé, déconnexion), Signaler un problème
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
    var page by remember { mutableStateOf(if (state.openSettingsOnPro) SettingsPage.PRO else SettingsPage.ROOT) }
    var editingSubject by remember { mutableStateOf<ComputedSubject?>(null) }

    androidx.compose.runtime.LaunchedEffect(state.openSettingsOnPro) {
        if (state.openSettingsOnPro) {
            page = SettingsPage.PRO
            vm.consumeOpenSettingsOnPro()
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
                        SettingsPage.DISPLAY -> "Affichage"
                        SettingsPage.THEME -> "Thème"
                        SettingsPage.SUBJECTS -> "Matières"
                        SettingsPage.PERIODS -> "Périodes (Afficher/cacher)"
                        SettingsPage.ADVANCED -> "Réglages avancés"
                        SettingsPage.BUG_REPORT -> "Bug ou idée"
                        SettingsPage.PRO -> "Pack PRO"
                    },
                    style = themeId.uiStyle(size = 19.sp, weight = FontWeight.Bold, color = p.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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
                    onOpenDisplay = { page = SettingsPage.DISPLAY },
                    onOpenTheme = { page = SettingsPage.THEME },
                    onOpenSubjects = { page = SettingsPage.SUBJECTS },
                    onOpenPeriods = { page = SettingsPage.PERIODS },
                    onOpenAdvanced = { page = SettingsPage.ADVANCED },
                    onOpenBugReport = { page = SettingsPage.BUG_REPORT },
                    onOpenPro = { page = SettingsPage.PRO },
                )
                SettingsPage.DISPLAY -> DisplaySettingsPage(state = state, vm = vm)
                SettingsPage.THEME -> ThemeSettingsPage(state = state, vm = vm)
                SettingsPage.SUBJECTS -> SubjectsSettingsPage(
                    state = state,
                    vm = vm,
                    onEdit = { editingSubject = it },
                )
                SettingsPage.PERIODS -> PeriodsSettingsPage(state = state, vm = vm)
                SettingsPage.ADVANCED -> AdvancedSettingsPage(state = state, vm = vm, onLogout = onLogout)
                SettingsPage.BUG_REPORT -> BugReportPage(vm = vm, themeId = themeId)
                SettingsPage.PRO -> ProSettingsPage(state = state, vm = vm, themeId = themeId)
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
    onOpenDisplay: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenPeriods: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenBugReport: () -> Unit,
    onOpenPro: () -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val visiblePeriodsLabel = remember(state.periods, state.hiddenPeriodCodes) {
        val visible = state.periods.filter { it.codePeriode !in state.hiddenPeriodCodes }
        val active = if (visible.isEmpty()) state.periods else visible
        if (active.isEmpty()) "Afficher ou masquer T1/T2/T3" else active.joinToString(", ") { it.periode }
    }

    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenTheme)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Thème", style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.SemiBold, color = p.text))
                    Text(themeId.displayName, style = themeId.uiStyle(size = 11.5.sp, color = p.muted))
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(themeId.swatchColors))
                        .border(1.dp, Color.Black.copy(alpha = 0.14f), CircleShape),
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.muted)
            }
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Affichage", "Notes non comptées, pastilles, A/B", themeId, onOpenDisplay)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Matières", "Ordre, icônes et couleurs", themeId, onOpenSubjects)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Périodes", visiblePeriodsLabel, themeId, onOpenPeriods)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Réglages avancés", "Compte, export et déconnexion", themeId, onOpenAdvanced)
            HorizontalDivider(color = p.cardBorder)
            SettingsLinkRow("Bug ou idée d'amélioration", "Envoi rapide et 100 % anonyme", themeId, onOpenBugReport)
        }
    }

    val proAccess = state.proAccess
    val proPrice = state.billingDisplayPrice
    val proSubtitle = when (proAccess.state) {
        app.noted.shared.domain.entitlement.ProAccessState.PURCHASED -> "Actif · Débloqué à vie"
        app.noted.shared.domain.entitlement.ProAccessState.DEMO -> "Mode Démo · Tout débloqué"
        app.noted.shared.domain.entitlement.ProAccessState.WELCOME_ACTIVE ->
            if (proAccess.daysRemaining == 1) "Accès offert · 1 jour restant" else "Accès offert · ${proAccess.daysRemaining} jours restants"
        app.noted.shared.domain.entitlement.ProAccessState.EXPIRED -> "Période offerte terminée · Débloquer à vie"
    }
    val proBadge = when (proAccess.state) {
        app.noted.shared.domain.entitlement.ProAccessState.PURCHASED -> "Actif"
        app.noted.shared.domain.entitlement.ProAccessState.DEMO -> "Démo"
        app.noted.shared.domain.entitlement.ProAccessState.WELCOME_ACTIVE -> "J-${proAccess.daysRemaining}"
        app.noted.shared.domain.entitlement.ProAccessState.EXPIRED -> proPrice
    }

    NotEdCard(
        themeId = themeId,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, p.accent.copy(alpha = if (proAccess.isUnlocked) 0.55f else 0.35f), RoundedCornerShape(p.cornerRadius)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPro)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pack PRO", style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.Bold, color = p.text))
                Text(proSubtitle, style = themeId.uiStyle(size = 11.5.sp, color = p.muted))
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(p.accentSoft)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(proBadge, style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.Bold, color = p.accent))
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.muted)
        }
    }
}

@Composable
private fun DisplaySettingsPage(state: MainUiState, vm: MainViewModel) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())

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
}

@Composable
private fun ProSettingsPage(state: MainUiState, vm: MainViewModel, themeId: NotEdThemeId) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val p = themeId.palette(isSystemInDarkTheme())
    val access = state.proAccess
    val isPurchased = state.isPurchasedPro
    val price = state.billingDisplayPrice
    val headline = when (access.state) {
        app.noted.shared.domain.entitlement.ProAccessState.PURCHASED -> "★ Pack PRO actif"
        app.noted.shared.domain.entitlement.ProAccessState.DEMO -> "★ Pack PRO (Mode Démo)"
        app.noted.shared.domain.entitlement.ProAccessState.WELCOME_ACTIVE -> "★ Pack PRO offert (bienvenue)"
        app.noted.shared.domain.entitlement.ProAccessState.EXPIRED -> "★ Pack PRO"
    }
    val badge = when (access.state) {
        app.noted.shared.domain.entitlement.ProAccessState.PURCHASED -> "À vie"
        app.noted.shared.domain.entitlement.ProAccessState.DEMO -> "Démo"
        app.noted.shared.domain.entitlement.ProAccessState.WELCOME_ACTIVE ->
            if (access.daysRemaining == 1) "1 jour restant" else "${access.daysRemaining} jours restants"
        app.noted.shared.domain.entitlement.ProAccessState.EXPIRED -> "$price · À vie"
    }
    val description = when (access.state) {
        app.noted.shared.domain.entitlement.ProAccessState.PURCHASED ->
            "Merci ! L'EDT, les Messages, le simulateur « Et si… » et tous les thèmes créatifs sont débloqués à vie."
        app.noted.shared.domain.entitlement.ProAccessState.DEMO ->
            "En mode Démo, tout est débloqué pour tester. Sur un vrai compte, le Pack PRO est offert pendant 30 jours puis disponible à vie en paiement unique."
        app.noted.shared.domain.entitlement.ProAccessState.WELCOME_ACTIVE ->
            "Profite gratuitement de toute l'app pendant 30 jours à compter de ta première vraie connexion. Ensuite, tu pourras débloquer le Pack PRO à vie."
        app.noted.shared.domain.entitlement.ProAccessState.EXPIRED ->
            "Ta période de bienvenue offerte de 30 jours est terminée. Tes Notes et Devoirs restent gratuits à vie — débloque le Pack PRO en un paiement unique."
    }

    NotEdCard(
        themeId = themeId,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, p.accent.copy(alpha = if (access.isUnlocked) 0.55f else 0.35f), RoundedCornerShape(p.cornerRadius)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(headline, style = themeId.uiStyle(size = 16.5.sp, weight = FontWeight.Bold, color = p.text), modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(badge, style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.accent))
                }
            }
            Text(description, style = themeId.uiStyle(size = 13.sp, color = p.muted))

            HorizontalDivider(color = p.cardBorder)
            Text("INCLUS DANS LE PACK PRO", style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.accent))
            ProBullet("Emploi du temps, parité A / B & alertes « New »", themeId)
            ProBullet("Messages reçus, envoyés, dossiers & filtres", themeId)
            ProBullet("Simulateur & objectifs « Et si… »", themeId)
            ProBullet("4 thèmes créatifs (Surligneur, Shadow, Néon Bleu & Rose)", themeId)

            HorizontalDivider(color = p.cardBorder)
            Text("GRATUIT À VIE", style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.muted))
            ProBullet("Notes, moyennes, courbes d'évolution & radar", themeId)
            ProBullet("Devoirs, contenus de séance & badges « New »", themeId)
            ProBullet("Thèmes notED, Natif (Android) & iOS (Clair / Sombre)", themeId)

            if (!isPurchased) {
                HorizontalDivider(color = p.cardBorder)
                Button(
                    onClick = { activity?.let(vm::purchasePro) },
                    enabled = !state.isBillingPurchasing && activity != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                ) {
                    if (state.isBillingPurchasing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = p.onAccent)
                    } else {
                        Text(
                            text = if (state.isBillingPending) "Paiement en attente…" else "Débloquer à vie · $price",
                            style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Bold, color = p.onAccent),
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = vm::restorePurchases,
                    enabled = !state.isBillingRestoring && !state.isBillingPurchasing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                ) {
                    if (state.isBillingRestoring) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.text)
                    } else {
                        Text(
                            text = "Restaurer mes achats",
                            style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text),
                        )
                    }
                }
            }

            state.billingStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.Medium, color = p.accent),
                )
            }
        }
    }

    if (app.noted.client.BuildConfig.DEBUG) {
        NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DEBUG · SIMULATION BONUS 30 JOURS", style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Bold, color = p.muted))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Simuler l'achat Pack PRO", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.Medium, color = p.text))
                    Switch(
                        checked = state.isPurchasedPro,
                        onCheckedChange = vm::debugSetSimulatedPurchase,
                        colors = SwitchDefaults.colors(checkedTrackColor = p.accent),
                    )
                }
                Button(
                    onClick = vm::debugSimulateThreeDaysLeft,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accentSoft, contentColor = p.accent),
                ) {
                    Text("Simuler J-3 (rappel)", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.accent))
                }
                Button(
                    onClick = vm::debugSimulateWelcomeEnded,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF97316), contentColor = Color.White),
                ) {
                    Text("Simuler J+31 (fin du mois offert)", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = Color.White))
                }
                OutlinedButton(
                    onClick = vm::debugResetWelcomeToDayZero,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                ) {
                    Text("Réinitialiser à J0 (nouvel utilisateur)", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text))
                }
            }
        }
    }
}

@Composable
private fun ProBullet(text: String, themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = p.accent, modifier = Modifier.size(15.dp).padding(top = 2.dp))
        Text(text, style = themeId.uiStyle(size = 12.5.sp, color = p.text))
    }
}

@Composable
private fun ThemeSettingsPage(state: MainUiState, vm: MainViewModel) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())

    NotEdSectionTitle(title = "CHOIX DU THÈME", themeId = themeId)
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
                        text = if (candidate.isPro && !state.proAccess.isUnlocked) "★ ${candidate.displayName}" else candidate.displayName,
                        style = themeId.uiStyle(size = 12.sp, weight = if (selected) FontWeight.Bold else FontWeight.Medium, color = p.text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun AdvancedSettingsPage(
    state: MainUiState,
    vm: MainViewModel,
    onLogout: () -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val context = androidx.compose.ui.platform.LocalContext.current
    val isFamily = state.accountType == "1" || state.accountType == "2"
    val displayAccountName = state.accountName.ifBlank { state.selectedStudent?.fullName.orEmpty().ifBlank { "—" } }
    val syncTimeLabel = remember(state.lastSyncedAtMillis) {
        state.lastSyncedAtMillis?.let { ms ->
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date(ms))
        }
    }

    NotEdSectionTitle(title = "COMPTE & CONNEXION", themeId = themeId)
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Compte connecté", style = themeId.uiStyle(size = 13.5.sp, color = p.text))
                Spacer(modifier = Modifier.weight(1f))
                Text(displayAccountName, style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (isFamily) "Parent" else "Élève",
                        style = themeId.uiStyle(size = 10.sp, weight = FontWeight.SemiBold, color = p.accent),
                    )
                }
            }
            if (isFamily && state.students.isNotEmpty()) {
                HorizontalDivider(color = p.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(if (state.students.size > 1) "Élèves" else "Élève", style = themeId.uiStyle(size = 13.5.sp, color = p.text))
                    Text(
                        state.students.joinToString(", ") { it.fullName },
                        style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text),
                    )
                }
            }
            HorizontalDivider(color = p.cardBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Identifiants & jetons QCM", style = themeId.uiStyle(size = 13.5.sp, color = p.text))
                Text("Stockage chiffré", style = themeId.uiStyle(size = 13.5.sp, color = p.muted))
            }
            if (syncTimeLabel != null) {
                HorizontalDivider(color = p.cardBorder)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dernière synchro", style = themeId.uiStyle(size = 13.5.sp, color = p.text))
                    Text(syncTimeLabel, style = themeId.uiStyle(size = 13.5.sp, color = p.muted))
                }
            }
            HorizontalDivider(color = p.cardBorder)
            Text(
                text = "Se déconnecter",
                style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onLogout)
                    .padding(vertical = 4.dp),
            )
        }
    }

    NotEdSectionTitle(title = "IMPORT / EXPORT", themeId = themeId)
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Exporter le JSON brut anonymisé",
                style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.Medium, color = p.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.prepareAnonymizedExport() }
                    .padding(vertical = 2.dp),
            )
            state.exportedAnonymizedJson?.let { json ->
                OutlinedButton(
                    onClick = {
                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(android.content.Intent.EXTRA_TEXT, json)
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "notED - Export JSON anonymisé")
                        }
                        context.startActivity(android.content.Intent.createChooser(sendIntent, "Partager le JSON anonymisé"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                ) {
                    Text("Partager le JSON anonymisé", color = p.accent)
                }
            }
        }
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
    val visibleCount = remember(state.periods, state.hiddenPeriodCodes) {
        state.periods.count { it.codePeriode !in state.hiddenPeriodCodes }
    }
    NotEdCard(themeId = themeId, modifier = Modifier.fillMaxWidth()) {
        Column {
            state.periods.forEachIndexed { idx, period ->
                if (idx > 0) HorizontalDivider(color = p.cardBorder)
                val visible = period.codePeriode !in state.hiddenPeriodCodes
                val isLastVisible = visible && visibleCount <= 1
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
                        enabled = !isLastVisible,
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
    var selectedCategory by remember { mutableStateOf("bug") } // "bug" | "idea"
    var note by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var sentSuccess by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val isIdea = selectedCategory == "idea"
    val canSubmit = !sending && note.trim().isNotEmpty()
    val json = remember(selectedCategory, note) {
        vm.buildBugReportJson(context = "android_settings", category = selectedCategory, userNote = note)
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = if (isIdea) Icons.Rounded.Lightbulb else Icons.Rounded.BugReport,
            contentDescription = null,
            tint = p.accent,
        )
        Text(
            text = if (isIdea) "Proposer une amélioration" else "Signaler un bug",
            style = themeId.uiStyle(size = 15.sp, weight = FontWeight.Bold, color = p.text),
        )
    }
    Text(
        text = if (isIdea) {
            "Partage une idée pour améliorer notED. Envoi 100 % anonyme : aucun nom, aucune note, aucun devoir, aucun message et aucun journal technique."
        } else {
            "Décris le souci rencontré. Envoie uniquement des informations techniques anonymisées : aucun nom, aucune note, aucun devoir, aucun message et aucun mot de passe."
        },
        style = themeId.uiStyle(size = 12.5.sp, color = p.muted),
    )

    if (!sentSuccess) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(p.barTrack)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("bug" to "Bug", "idea" to "Idée d'amélioration").forEach { (value, label) ->
                val active = selectedCategory == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (active) p.accent else Color.Transparent)
                        .clickable {
                            selectedCategory = value
                            errorText = null
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = themeId.uiStyle(
                            size = 13.sp,
                            weight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) p.onAccent else p.text,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text(if (isIdea) "Ton idée" else "Décris le bug") },
        placeholder = {
            Text(
                if (isIdea) "Ex. : ce serait pratique de pouvoir…"
                else "Ex. : la page Devoirs affiche une erreur…",
            )
        },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth(),
    )

    Text(
        text = "Formulaire anonyme : nous ne pourrons pas te répondre individuellement. Merci de ne saisir aucune donnée personnelle.",
        style = themeId.uiStyle(size = 11.sp, color = p.muted),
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

    if (sentSuccess) {
        val green = Color(0xFF16A34A)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(green.copy(alpha = 0.12f))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isIdea) "Merci ! Ton idée a bien été envoyée." else "Merci ! Ton signalement anonymisé a bien été envoyé.",
                style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = green),
            )
        }
    } else {
        errorText?.let { msg ->
            Text(msg, style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = Color(0xFFF97316)))
        }

        Button(
            onClick = {
                if (!canSubmit) return@Button
                sending = true
                errorText = null
                val resolvedContext = "android_settings_$selectedCategory"
                scope.launch {
                    val res = vm.sendBugReport(resolvedContext, json)
                    sending = false
                    if (res.isSuccess) {
                        sentSuccess = true
                    } else {
                        errorText = "L'envoi a échoué. Réessaie dans un instant."
                    }
                }
            },
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = p.accent,
                contentColor = p.onAccent,
                disabledContainerColor = p.accent.copy(alpha = 0.4f),
                disabledContentColor = p.onAccent.copy(alpha = 0.8f),
            ),
        ) {
            if (sending) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = p.onAccent)
            } else {
                Text(
                    text = if (isIdea) "Envoyer l'idée" else "Envoyer le signalement",
                    style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.Bold, color = p.onAccent),
                )
            }
        }
    }
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
