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
    val unseenHw = vm.unseenHomeworkCount()
    val unseenEdt = if (isProUnlocked) vm.unseenEdtChangesCount() else 0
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
    BackHandler(enabled = zoomedGrade != null) {
        zoomedGrade = null
    }
    BackHandler(enabled = state.activeTab != AppTab.HOME && !isInPhoneNotesDetail && zoomedGrade == null) {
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
                                state.activeTab == AppTab.EDT && isProUnlocked -> { mod ->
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
                            onZoomGrade = { grade ->
                                lastZoomedGrade = grade
                                zoomedGrade = grade
                            },
                            onOpenAttachment = openAttachment,
                        )
                        AppTab.HOMEWORK -> DevoirsScreenContent(
                            state = state,
                            vm = vm,
                            mode = devoirsMode,
                            onOpenDocument = openAttachment,
                        )
                        AppTab.EDT -> if (isProUnlocked) {
                            EdtContent(
                                state = state,
                                vm = vm,
                                pagerState = edtPagerState,
                                onLoadWeek = { mon, fri -> vm.loadTimetableWeek(mon, fri, showFeedback = false) },
                                onRefreshWeek = { mon, fri -> vm.loadTimetableWeek(mon, fri, showFeedback = true) },
                            )
                        } else {
                            ProLockedFeatureView(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "Emploi du temps",
                                description = "Retrouve ton emploi du temps, la parité A / B et les badges « New » de changements de cours avec le Pack PRO.",
                                themeId = themeId,
                                onUnlock = vm::openPackProSettings,
                            )
                        }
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
