package app.noted.client

import android.content.Intent
import android.os.Bundle
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.noted.client.components.SegmentOption
import app.noted.client.components.SharedHeader
import app.noted.client.components.SyncToastPill
import app.noted.client.theme.NotEdTheme
import app.noted.client.theme.ThemeBackground
import app.noted.client.views.AccueilDashboardContent
import app.noted.client.views.CompactGradeSheetRow
import app.noted.client.views.DevoirsScreenContent
import app.noted.client.views.DoubleAuthSheet
import app.noted.client.views.EDT_TOTAL_DAYS
import app.noted.client.views.EdtContent
import app.noted.client.views.EdtHeaderWeekControl
import app.noted.client.views.LoginScreen
import app.noted.client.views.rememberEdtInitialPage
import app.noted.client.views.MessageFolderHeaderButton
import app.noted.client.views.MessagesScreenContent
import app.noted.client.views.NOTES_GENERAL_DETAIL_KEY
import app.noted.client.views.NotesScreenContent
import app.noted.client.views.ProLockedFeatureView
import app.noted.client.views.SettingsSheet
import app.noted.client.views.SimulatorSheet
import app.noted.shared.domain.calculator.AverageCalculator
import app.noted.shared.model.ComputedGrade
import androidx.compose.foundation.isSystemInDarkTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotEdAppRoot()
        }
    }
}

@Composable
private fun NotEdAppRoot(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val isDark = state.activeTheme.isDark(systemDark)
    val context = LocalContext.current

    SideEffect {
        val window = (context as? ComponentActivity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        vm.ensureBillingInitialized(context)
    }

    NotEdTheme(themeId = state.activeTheme) {
        state.activeChallenge?.let { challenge ->
            DoubleAuthSheet(
                challenge = challenge,
                themeId = state.activeTheme,
                isBusy = state.isBusy,
                onSubmit = vm::submitDoubleAuth,
                onDismiss = vm::dismissDoubleAuth,
            )
        }

        if (!state.isAuthenticated) {
            LoginScreen(
                themeId = state.activeTheme,
                isBusy = state.isBusy,
                errorMessage = state.errorMessage,
                onLogin = vm::login,
                onStartDemo = vm::startDemo,
            )
        } else {
            AuthenticatedRootShell(state = state, vm = vm)
        }
    }
}

@Composable
private fun AuthenticatedRootShell(state: MainUiState, vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val isProUnlocked = state.proAccess.isUnlocked
    val unseenHw = if (isProUnlocked) vm.unseenHomeworkCount() else 0
    val unseenEdt = vm.unseenEdtChangesCount()
    val unreadMsg = if (isProUnlocked) vm.unreadMessagesCount() else 0

    var devoirsMode by remember { mutableStateOf("homework") }
    var selectedNotesSubjectCode by remember { mutableStateOf<String?>(null) }
    var isSimulatorOpen by remember { mutableStateOf(false) }
    var zoomedGrade by remember { mutableStateOf<ComputedGrade?>(null) }
    var lastZoomedGrade by remember { mutableStateOf<ComputedGrade?>(null) }
    val edtInitialPage = rememberEdtInitialPage()
    val edtPagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = edtInitialPage, pageCount = { EDT_TOTAL_DAYS })

    val devoirsModeOptions = remember {
        listOf(SegmentOption("content", "Contenu"), SegmentOption("homework", "Devoirs"))
    }
    val messageFolderOptions = remember {
        listOf(
            SegmentOption("received", "Reçus"),
            SegmentOption("sent", "Envoyés"),
            SegmentOption("archived", "Arch."),
        )
    }
    val visiblePeriods = remember(state.notesPayload, state.hiddenPeriodCodes) {
        vm.visiblePeriods()
    }
    val periodOptions = remember(visiblePeriods) {
        visiblePeriods.map { SegmentOption(it.codePeriode, AverageCalculator.shortPeriodLabel(it.periode, it.codePeriode)) } +
            SegmentOption(AverageCalculator.ANNUAL_PERIOD_CODE, "Année")
    }

    val openAttachment: (Long, String, String) -> Unit = { fileId, fileType, fileName ->
        if (state.isDemoMode) {
            Toast.makeText(context, "Pièce jointe simulée en mode Démo : $fileName", Toast.LENGTH_SHORT).show()
        } else {
            scope.launch {
                val file = vm.downloadAttachmentToCache(context, fileId, fileType, fileName)
                if (file == null) {
                    Toast.makeText(context, "Impossible de télécharger $fileName", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val ext = file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(intent) }.onFailure {
                    Toast.makeText(context, "Aucune app pour ouvrir $fileName", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val isDark = themeId.isDark(isSystemInDarkTheme())
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 700
    val isInPhoneNotesDetail = !isWideScreen && state.activeTab == AppTab.NOTES && selectedNotesSubjectCode != null

    // Navigation Retour classique Android :
    // - Zoom évaluation ouvert (Accueil ou Notes) : referme le zoom.
    // - Détail Notes ouvert (téléphone) : géré en priorité par NotesScreenContent (retour à la liste Notes).
    // - Onglets secondaires (Devoirs, EDT, Messages, Notes) : retour à l'Accueil.
    // - Tableau de bord Accueil : fermeture / mise en arrière-plan native de l'app.
    BackHandler(enabled = state.showWelcomeOverlay) {
        vm.dismissWelcomeOverlay()
    }
    BackHandler(enabled = state.showWelcomeExpiredOverlay && !state.showWelcomeOverlay) {
        vm.dismissWelcomeExpiredOverlay()
    }
    BackHandler(enabled = state.welcomeReminderDaysRemaining != null && !state.showWelcomeOverlay && !state.showWelcomeExpiredOverlay) {
        vm.dismissWelcomeReminder()
    }
    BackHandler(enabled = zoomedGrade != null && !state.showWelcomeOverlay && !state.showWelcomeExpiredOverlay && state.welcomeReminderDaysRemaining == null) {
        zoomedGrade = null
    }
    BackHandler(enabled = state.activeTab != AppTab.HOME && !isInPhoneNotesDetail && zoomedGrade == null && !state.showWelcomeOverlay && !state.showWelcomeExpiredOverlay && state.welcomeReminderDaysRemaining == null) {
        vm.selectTab(AppTab.HOME)
    }

    val hazeState = rememberHazeState()
    val activeFeedback = when (state.activeTab) {
        AppTab.HOME -> state.homeworkSyncFeedback ?: state.notesSyncFeedback ?: state.messagesSyncFeedback
        AppTab.HOMEWORK -> state.homeworkSyncFeedback
        AppTab.EDT -> state.timetableSyncFeedback
        AppTab.MESSAGES -> state.messagesSyncFeedback
        AppTab.NOTES -> state.notesSyncFeedback
    }
    val hasInlineSyncHeader = state.activeTab == AppTab.HOME
    val glassStyle = remember(isDark) {
        HazeStyle(
            backgroundColor = if (isDark) Color(0xFF141418) else Color(0xFFFFFFFF),
            tints = listOf(
                HazeTint(
                    color = if (isDark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.36f),
                ),
            ),
            blurRadius = 24.dp,
            noiseFactor = 0.03f,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Source floutée en temps réel : fond de thème + contenu des écrans qui passent sous la barre
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
        ) {
            ThemeBackground(themeId = themeId)

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Box(modifier = Modifier.statusBarsPadding()) {
                        SharedHeader(
                            themeId = themeId,
                            students = state.students,
                            selectedStudent = state.selectedStudent,
                            options = when (state.activeTab) {
                                AppTab.HOME, AppTab.EDT -> emptyList()
                                AppTab.HOMEWORK -> devoirsModeOptions
                                AppTab.NOTES -> periodOptions
                                AppTab.MESSAGES -> messageFolderOptions
                            },
                            selectedOptionId = when (state.activeTab) {
                                AppTab.HOME, AppTab.EDT -> null
                                AppTab.HOMEWORK -> devoirsMode
                                AppTab.NOTES -> state.selectedPeriodCode
                                AppTab.MESSAGES -> state.selectedMessageFolderType
                            },
                            onSelectOption = { id ->
                                when (state.activeTab) {
                                    AppTab.HOME, AppTab.EDT -> Unit
                                    AppTab.HOMEWORK -> devoirsMode = id
                                    AppTab.NOTES -> vm.selectPeriod(id)
                                    AppTab.MESSAGES -> vm.selectMessageFolder(id, 0L)
                                }
                            },
                            onSelectStudent = vm::selectStudent,
                            onOpenSettings = { vm.setSettingsOpen(true) },
                            onLogout = vm::logout,
                            customCenterContent = when {
                                state.activeTab == AppTab.MESSAGES && isProUnlocked -> { mod ->
                                    MessageFolderHeaderButton(state = state, vm = vm, themeId = themeId, modifier = mod)
                                }
                                state.activeTab == AppTab.EDT -> { mod ->
                                    EdtHeaderWeekControl(
                                        pagerState = edtPagerState,
                                        initialPage = edtInitialPage,
                                        state = state,
                                        themeId = themeId,
                                        modifier = mod,
                                    )
                                }
                                else -> null
                            },
                            inlineSyncFeedback = if (hasInlineSyncHeader) activeFeedback else null,
                        )
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                ) {
                    when (state.activeTab) {
                        AppTab.HOME -> AccueilDashboardContent(
                            state = state,
                            vm = vm,
                            onOpenNotesOverview = {
                                state.currentPeriodCodeForHome?.let { vm.selectPeriod(it) }
                                selectedNotesSubjectCode = null
                                vm.selectTab(AppTab.NOTES)
                            },
                            onOpenAllNotesAnnual = {
                                vm.selectPeriod(AverageCalculator.ANNUAL_PERIOD_CODE)
                                selectedNotesSubjectCode = NOTES_GENERAL_DETAIL_KEY
                                vm.selectTab(AppTab.NOTES)
                            },
                            onOpenSimulator = { isSimulatorOpen = true },
                            onOpenPackPro = vm::openPackProSettings,
                            onShowExpiredOverlay = vm::openExpiredOverlay,
                            onZoomGrade = { grade ->
                                lastZoomedGrade = grade
                                zoomedGrade = grade
                            },
                            onOpenAttachment = openAttachment,
                        )
                        AppTab.HOMEWORK -> if (isProUnlocked) {
                            DevoirsScreenContent(
                                state = state,
                                vm = vm,
                                mode = devoirsMode,
                                onOpenDocument = openAttachment,
                            )
                        } else {
                            ProLockedFeatureView(
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = "Devoirs",
                                description = "Retrouve tous tes devoirs, les contenus de séance, le suivi fait/non fait et les badges « New » avec le Pack PRO.",
                                themeId = themeId,
                                priceLabel = state.billingDisplayPrice,
                                onUnlock = vm::openPackProSettings,
                            )
                        }
                        AppTab.EDT -> EdtContent(
                            state = state,
                            vm = vm,
                            pagerState = edtPagerState,
                            onLoadWeek = { mon, fri -> vm.loadTimetableWeek(mon, fri, showFeedback = false) },
                            onRefreshWeek = { mon, fri -> vm.loadTimetableWeek(mon, fri, showFeedback = true) },
                        )
                        AppTab.NOTES -> NotesScreenContent(
                            state = state,
                            vm = vm,
                            selectedDetailKey = selectedNotesSubjectCode,
                            onSelectDetailKey = { selectedNotesSubjectCode = it },
                            isWideScreen = isWideScreen,
                            onZoomGrade = { grade ->
                                lastZoomedGrade = grade
                                zoomedGrade = grade
                            },
                        )
                        AppTab.MESSAGES -> if (isProUnlocked) {
                            MessagesScreenContent(
                                state = state,
                                vm = vm,
                                onOpenAttachment = openAttachment,
                            )
                        } else {
                            ProLockedFeatureView(
                                icon = Icons.Rounded.Email,
                                title = "Messages",
                                description = "Consulte tous les messages de l'établissement et des professeurs, filtrés par matière, avec le Pack PRO.",
                                themeId = themeId,
                                priceLabel = state.billingDisplayPrice,
                                onUnlock = vm::openPackProSettings,
                            )
                        }
                    }
                }
            }
        }

        // Capsule flottante en vrai verre dépoli (toujours visible, y compris dans le détail Notes)
        val glassBorder = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f)
        val glassFg = if (isDark) Color.White else Color(0xFF111827)
        val glassMuted = if (isDark) Color.White.copy(alpha = 0.65f) else Color(0xFF4B5563)
        val glassIndicator = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .hazeEffect(state = hazeState, style = glassStyle)
                    .border(BorderStroke(0.9.dp, glassBorder), CircleShape)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    val icon = when (tab) {
                        AppTab.HOME -> Icons.Rounded.GridView
                        AppTab.HOMEWORK -> Icons.AutoMirrored.Rounded.MenuBook
                        AppTab.EDT -> Icons.Rounded.CalendarMonth
                        AppTab.MESSAGES -> Icons.Rounded.Email
                        AppTab.NOTES -> Icons.Rounded.BarChart
                    }
                    val badgeCount = when (tab) {
                        AppTab.HOMEWORK -> unseenHw
                        AppTab.EDT -> unseenEdt
                        AppTab.MESSAGES -> unreadMsg
                        else -> 0
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (tab == AppTab.NOTES) {
                                state.currentPeriodCodeForHome?.let { vm.selectPeriod(it) }
                                selectedNotesSubjectCode = null
                            }
                            vm.selectTab(tab)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = glassFg,
                            selectedTextColor = glassFg,
                            indicatorColor = glassIndicator,
                            unselectedIconColor = glassMuted,
                            unselectedTextColor = glassMuted,
                        ),
                        icon = {
                            if (badgeCount > 0) {
                                BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        // Pilule flottante de retour de synchronisation (uniquement sur les onglets dont la barre du haut est déjà occupée)
        if (!hasInlineSyncHeader) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp),
                contentAlignment = Alignment.Center,
            ) {
                SyncToastPill(feedback = activeFeedback, themeId = themeId)
            }
        }

        // Fenêtre zoomée centrée avec flou temps réel derrière (détail d'une évaluation depuis l'Accueil)
        val zoomBlurStyle = remember(isDark) {
            HazeStyle(
                backgroundColor = if (isDark) Color(0xFF0E0E12) else Color(0xFFF4F4F7),
                tints = listOf(
                    HazeTint(
                        color = if (isDark) Color.Black.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.16f),
                    ),
                ),
                blurRadius = 22.dp,
                noiseFactor = 0.02f,
            )
        }
        AnimatedVisibility(
            visible = zoomedGrade != null,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val displayedGrade = zoomedGrade ?: lastZoomedGrade
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState, style = zoomBlurStyle)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { zoomedGrade = null },
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (displayedGrade != null) {
                    val gColor = vm.subjectColor(displayedGrade.subjectCode, displayedGrade.subjectName).color
                    val gIcon = vm.subjectIcon(displayedGrade.subjectCode, displayedGrade.subjectName)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateEnterExit(
                                enter = scaleIn(
                                    initialScale = 0.88f,
                                    animationSpec = tween(190, easing = FastOutSlowInEasing),
                                ) + fadeIn(animationSpec = tween(160)),
                                exit = scaleOut(
                                    targetScale = 0.90f,
                                    animationSpec = tween(140, easing = FastOutSlowInEasing),
                                ) + fadeOut(animationSpec = tween(130)),
                            )
                            .shadow(elevation = 20.dp, shape = RoundedCornerShape(16.dp), clip = false)
                            .clip(RoundedCornerShape(16.dp))
                            .background(p.solidCardFill)
                            .border(BorderStroke(1.dp, gColor.copy(alpha = 0.40f)), RoundedCornerShape(16.dp)),
                    ) {
                        CompactGradeSheetRow(
                            grade = displayedGrade,
                            themeId = themeId,
                            subjectIcon = gIcon,
                            subjectColor = gColor,
                            isSelected = true,
                            onClick = { zoomedGrade = null },
                        )
                    }
                }
            }
        }

        // Carte de bienvenue affichée une seule fois à la première vraie connexion (sur fond flouté)
        AnimatedVisibility(
            visible = state.showWelcomeOverlay,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState, style = zoomBlurStyle)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = vm::dismissWelcomeOverlay,
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = 0.90f,
                                animationSpec = tween(210, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(170)),
                            exit = scaleOut(
                                targetScale = 0.92f,
                                animationSpec = tween(140, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(130)),
                        )
                        .shadow(elevation = 24.dp, shape = RoundedCornerShape(p.cornerRadius), clip = false)
                        .clip(RoundedCornerShape(p.cornerRadius))
                        .background(p.solidCardFill)
                        .border(BorderStroke(1.2.dp, p.accent.copy(alpha = 0.45f)), RoundedCornerShape(p.cornerRadius))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(p.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = p.accent, modifier = Modifier.size(30.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Bienvenue sur notED !",
                            style = themeId.uiStyle(size = 21.sp, weight = FontWeight.Bold, color = p.text),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Pendant 30 jours, le Pack PRO t'est offert",
                            style = themeId.uiStyle(size = 14.5.sp, weight = FontWeight.SemiBold, color = p.accent),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Sans carte bancaire · sans abonnement",
                            style = themeId.uiStyle(size = 12.sp, color = p.muted),
                        )
                    }
                    ProTierComparisonList(themeId = themeId, priceLabel = state.billingDisplayPrice)
                    Button(
                        onClick = vm::dismissWelcomeOverlay,
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    ) {
                        Text(
                            text = "C'est parti !",
                            style = themeId.uiStyle(size = 15.sp, weight = FontWeight.Bold, color = p.onAccent),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Carte unique affichée lorsque la période offerte de 30 jours vient de se terminer
        AnimatedVisibility(
            visible = !state.showWelcomeOverlay && state.showWelcomeExpiredOverlay,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val price = state.billingDisplayPrice
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState, style = zoomBlurStyle)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = vm::dismissWelcomeExpiredOverlay,
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(160)),
                            exit = scaleOut(
                                targetScale = 0.94f,
                                animationSpec = tween(130, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(120)),
                        )
                        .shadow(elevation = 22.dp, shape = RoundedCornerShape(p.cornerRadius), clip = false)
                        .clip(RoundedCornerShape(p.cornerRadius))
                        .background(p.solidCardFill)
                        .border(BorderStroke(1.2.dp, p.accent.copy(alpha = 0.45f)), RoundedCornerShape(p.cornerRadius))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(p.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = p.accent, modifier = Modifier.size(26.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ta période offerte est terminée",
                            style = themeId.uiStyle(size = 18.5.sp, weight = FontWeight.Bold, color = p.text),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Voici ce que tu conserves et ce qui fait partie du Pack PRO :",
                            style = themeId.uiStyle(size = 12.sp, color = p.muted),
                            textAlign = TextAlign.Center,
                        )
                    }
                    ProTierComparisonList(themeId = themeId, priceLabel = state.billingDisplayPrice)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = vm::dismissWelcomeExpiredOverlay,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.barTrack, contentColor = p.text),
                        ) {
                            Text("Continuer gratuit", style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.SemiBold, color = p.text), maxLines = 1)
                        }
                        Button(
                            onClick = vm::openPackProFromExpired,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        ) {
                            Text("Débloquer · $price", style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.Bold, color = p.onAccent), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Rappel compact aux paliers J-7, J-3 et J-1 avant la fin du bonus de bienvenue
        val reminderDays = state.welcomeReminderDaysRemaining
        AnimatedVisibility(
            visible = !state.showWelcomeOverlay && !state.showWelcomeExpiredOverlay && reminderDays != null,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val days = reminderDays ?: 3
            val title = if (days <= 1) "Dernier jour de Pack PRO offert" else "Plus que $days jours de Pack PRO offert"
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState, style = zoomBlurStyle)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = vm::dismissWelcomeReminder,
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(200, easing = FastOutSlowInEasing),
                            ) + fadeIn(animationSpec = tween(160)),
                            exit = scaleOut(
                                targetScale = 0.94f,
                                animationSpec = tween(130, easing = FastOutSlowInEasing),
                            ) + fadeOut(animationSpec = tween(120)),
                        )
                        .shadow(elevation = 22.dp, shape = RoundedCornerShape(p.cornerRadius), clip = false)
                        .clip(RoundedCornerShape(p.cornerRadius))
                        .background(p.solidCardFill)
                        .border(BorderStroke(1.2.dp, p.accent.copy(alpha = 0.45f)), RoundedCornerShape(p.cornerRadius))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(p.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = p.accent, modifier = Modifier.size(26.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = title,
                            style = themeId.uiStyle(size = 18.5.sp, weight = FontWeight.Bold, color = p.text),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Paiement unique, sans abonnement",
                            style = themeId.uiStyle(size = 12.sp, color = p.muted),
                            textAlign = TextAlign.Center,
                        )
                    }
                    ProTierComparisonList(themeId = themeId, priceLabel = state.billingDisplayPrice)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = vm::dismissWelcomeReminder,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.barTrack, contentColor = p.text),
                        ) {
                            Text("Plus tard", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.SemiBold, color = p.text))
                        }
                        Button(
                            onClick = vm::openPackProFromReminder,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        ) {
                            Text("Voir le Pack PRO", style = themeId.uiStyle(size = 13.5.sp, weight = FontWeight.Bold, color = p.onAccent), maxLines = 1)
                        }
                    }
                }
            }
        }

        if (isSimulatorOpen) {
            SimulatorSheet(
                state = state,
                vm = vm,
                onOpenPackPro = {
                    isSimulatorOpen = false
                    vm.openPackProSettings()
                },
                onDismiss = { isSimulatorOpen = false },
            )
        }

        if (state.isSettingsOpen) {
            SettingsSheet(
                state = state,
                vm = vm,
                onLogout = {
                    vm.setSettingsOpen(false)
                    vm.logout()
                },
                onDismiss = { vm.setSettingsOpen(false) },
            )
        }
    }
}

@Composable
private fun ProTierComparisonList(
    themeId: app.noted.client.theme.NotEdThemeId,
    priceLabel: String = app.noted.shared.domain.entitlement.WelcomeBonusManager.DEFAULT_PRICE_LABEL,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val freeGreen = Color(0xFF16A34A)
    val price = priceLabel

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("GRATUIT À VIE", style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.Bold, color = freeGreen))
        WelcomeComparisonRow(Icons.Rounded.BarChart, "Notes, moyennes, courbes & radar", freeGreen, "Gratuit", themeId)
        WelcomeComparisonRow(Icons.Rounded.CalendarMonth, "EdT, parité A / B & alertes « New »", freeGreen, "Gratuit", themeId)
        WelcomeComparisonRow(Icons.Rounded.GridView, "Thèmes notED, Natif & iOS (Clair / Sombre)", freeGreen, "Gratuit", themeId)

        androidx.compose.material3.HorizontalDivider(color = p.cardBorder, modifier = Modifier.padding(vertical = 2.dp))

        Text("PACK PRO · $price À VIE", style = themeId.uiStyle(size = 10.5.sp, weight = FontWeight.Bold, color = p.accent))
        WelcomeComparisonRow(Icons.AutoMirrored.Rounded.MenuBook, "Devoirs, contenus & badges « New »", p.accent, "PRO", themeId)
        WelcomeComparisonRow(Icons.Rounded.Email, "Messages filtrés par matière", p.accent, "PRO", themeId)
        WelcomeComparisonRow(Icons.Rounded.Tune, "Simulateur & objectifs « Et si… »", p.accent, "PRO", themeId)
        WelcomeComparisonRow(Icons.Rounded.Palette, "4 thèmes (Surligneur, Shadow, Néon Bleu & Rose)", p.accent, "PRO", themeId)
    }
}

@Composable
private fun WelcomeComparisonRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    badge: String,
    themeId: app.noted.client.theme.NotEdThemeId,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        }
        Text(
            text = text,
            style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.Medium, color = p.text),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = badge,
                style = themeId.uiStyle(size = 9.5.sp, weight = FontWeight.Bold, color = tint),
            )
        }
    }
}
