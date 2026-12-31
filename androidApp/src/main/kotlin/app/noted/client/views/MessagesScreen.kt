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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import app.noted.client.theme.NotEdCard
import app.noted.client.theme.NotEdPillSurface
import app.noted.client.theme.NotEdThemeId
import app.noted.client.theme.SubjectPillDisplayMode
import app.noted.client.theme.highlighterActiveForeground
import app.noted.client.theme.highlighterPastelForeground
import app.noted.client.theme.highlighterPillBackground
import app.noted.shared.model.MailMessage
import app.noted.shared.model.MessageDetail
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val OTHER_FILTER_KEY = "__OTHER__"

/**
 * Portage fidèle ligne à ligne de `MessagesView.swift` :
 * - Bouton dossiers (avec compteurs + dossiers personnalisés ED)
 * - Ruban `TOUS` figé + `OtherSenderBadge` + pastilles matières résolues depuis les professeurs
 * - `MessageCardView` exacte (point non lu + pastille matière/Autre + expéditeur + date `EEE d MMM` + PJ flottante bas-droite)
 * - `MessageDetailSheet` avec **`MessageBodyView`** (barres verticales de citation + séparateurs `Message précédent` / `Message transféré`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreenContent(
    state: MainUiState,
    vm: MainViewModel,
    onOpenAttachment: (fileId: Long, fileType: String, fileName: String) -> Unit,
) {
    val themeId = state.activeTheme
    val p = themeId.palette(isSystemInDarkTheme())
    val payload = state.messagesPayload
    val allMessages = payload?.messages.orEmpty()
    var selectedFilterKey by remember(state.selectedMessageFolderType, state.selectedMessageFolderId) { mutableStateOf<String?>(null) }
    var openedMessage by remember { mutableStateOf<MailMessage?>(null) }

    val (filterSubjects, hasOther) = remember(allMessages, state.notesPayload, state.homeworkPayload) {
        val seen = mutableSetOf<String>()
        val list = mutableListOf<Pair<String, String>>()
        var other = false
        allMessages.forEach { msg ->
            val resolved = vm.resolveSubject(msg.senderName)
            if (resolved != null) {
                if (seen.add(resolved.first)) list += resolved
            } else {
                other = true
            }
        }
        list.sortBy { it.second.lowercase() }
        list to other
    }

    val filteredMessages = remember(allMessages, selectedFilterKey) {
        when (selectedFilterKey) {
            null -> allMessages
            OTHER_FILTER_KEY -> allMessages.filter { vm.resolveSubject(it.senderName) == null }
            else -> allMessages.filter { vm.resolveSubject(it.senderName)?.first == selectedFilterKey }
        }
    }

    val customFolders = payload?.folders.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        // Ruban TOUS figé + Autre + pastilles matières
        if (filterSubjects.isNotEmpty() || hasOther) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val isAll = selectedFilterKey == null
                NotEdPillSurface(
                    themeId = themeId,
                    color = if (isAll) p.accent else p.cardFill,
                    isActive = isAll,
                    strokeColor = if (p.isHighlighter || isAll) null else p.cardBorder,
                    modifier = Modifier.clickable { selectedFilterKey = null },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val fgAll = if (isAll) (if (p.isHighlighter) p.accent.highlighterActiveForeground else p.onAccent) else p.text
                        Icon(Icons.Rounded.GridView, contentDescription = null, tint = fgAll, modifier = Modifier.size(13.dp))
                        Text("TOUS", style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Bold, color = fgAll))
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasOther) {
                        item(key = OTHER_FILTER_KEY) {
                            OtherSenderBadge(
                                label = "Autre",
                                color = p.muted,
                                themeId = themeId,
                                isSelected = selectedFilterKey == OTHER_FILTER_KEY,
                                compact = false,
                                modifier = Modifier.clickable {
                                    selectedFilterKey = if (selectedFilterKey == OTHER_FILTER_KEY) null else OTHER_FILTER_KEY
                                },
                            )
                        }
                    }
                    items(filterSubjects, key = { it.first }) { (code, name) ->
                        val isSel = selectedFilterKey == code
                        val color = vm.subjectColor(code, name).color
                        val icon = vm.subjectIcon(code, name)
                        SubjectPillBadge(
                            label = code.ifBlank { name.take(4) }.uppercase(),
                            icon = icon,
                            color = color,
                            pillMode = state.subjectPillMode,
                            themeId = themeId,
                            isSelected = isSel,
                            compact = false,
                            modifier = Modifier.clickable {
                                selectedFilterKey = if (isSel) null else code
                            },
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isLoadingMessages,
            onRefresh = vm::refreshMessages,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoadingMessages && allMessages.isEmpty() -> {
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
                                text = "Téléchargement des messages…",
                                style = themeId.uiStyle(size = 13.5.sp, color = p.muted),
                            )
                        }
                    }
                }
                filteredMessages.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (selectedFilterKey != null) "Aucun message pour ce filtre." else "Aucun message dans ce dossier.",
                            style = themeId.uiStyle(size = 14.sp, color = p.muted),
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val readIds = state.locallyReadMessageIds
                        items(filteredMessages, key = { it.id }) { msg ->
                            val isRead = msg.isRead || msg.id in readIds
                            MessageCard(
                                message = msg,
                                isRead = isRead,
                                resolved = vm.resolveSubject(msg.senderName),
                                vm = vm,
                                themeId = themeId,
                                onClick = {
                                    vm.markMessageReadLocally(msg)
                                    openedMessage = msg
                                },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(104.dp)) }
                    }
                }
            }
        }
    }

    openedMessage?.let { msg ->
        MessageDetailSheet(
            message = msg,
            vm = vm,
            themeId = themeId,
            loadDetail = { vm.loadMessageDetail(msg) },
            onOpenAttachment = onOpenAttachment,
            onDismiss = { openedMessage = null },
        )
    }
}

@Composable
private fun MessageCard(
    message: MailMessage,
    isRead: Boolean,
    resolved: Pair<String, String>?,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    onClick: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val isUnread = !isRead
    val shape = RoundedCornerShape(p.cornerRadius)

    NotEdCard(
        themeId = themeId,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isUnread) Modifier.border(1.2.dp, p.accent.copy(alpha = if (p.isDark) 0.55f else 0.40f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Ligne 1 : point non lu + pastille matière/Autre + expéditeur · date compacte
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isUnread) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(p.accent),
                    )
                }
                if (resolved != null) {
                    val color = vm.subjectColor(resolved.first, resolved.second).color
                    val icon = vm.subjectIcon(resolved.first, resolved.second)
                    SubjectPillBadge(
                        label = resolved.second,
                        icon = icon,
                        color = color,
                        pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                        themeId = themeId,
                        compact = true,
                    )
                } else {
                    OtherSenderBadge(
                        label = otherSenderLabel(message),
                        color = p.muted,
                        themeId = themeId,
                        compact = true,
                    )
                }
                if (message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = themeId.uiStyle(
                            size = 12.sp,
                            weight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isUnread) p.text else p.muted,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                val dateLabel = formatCompactMessageDate(message.date)
                if (dateLabel.isNotEmpty()) {
                    Text(
                        text = dateLabel,
                        style = themeId.uiStyle(
                            size = 11.5.sp,
                            weight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isUnread) p.text else p.muted,
                        ),
                        maxLines = 1,
                    )
                }
            }

            // Ligne 2 : objet + pastille PJ flottante bas-droite
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = message.subject.ifBlank { "(Sans objet)" },
                    style = themeId.uiStyle(
                        size = 14.sp,
                        weight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                        color = p.text,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (message.attachments.isNotEmpty()) 28.dp else 0.dp),
                )
                if (message.attachments.isNotEmpty()) {
                    val count = message.attachments.size
                    val label = if (count == 1) "1 pièce jointe" else "$count pièces jointes"
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .then(
                                if (p.isHighlighter) {
                                    Modifier.highlighterPillBackground(color = p.barTrack, isActive = false, rotationDeg = -0.8f)
                                } else {
                                    Modifier
                                        .clip(CircleShape)
                                        .background(p.cardFill)
                                        .border(0.9.dp, p.cardBorder, CircleShape)
                                },
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = p.muted, modifier = Modifier.size(11.dp))
                        Text(label, style = themeId.uiStyle(size = 11.sp, weight = FontWeight.Medium, color = p.muted), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun OtherSenderBadge(
    label: String,
    color: Color,
    themeId: NotEdThemeId,
    isSelected: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val fg = when {
        p.isHighlighter && isSelected -> color.highlighterActiveForeground
        p.isHighlighter -> if (p.isDark) Color.White.copy(alpha = 0.92f) else color.highlighterPastelForeground
        isSelected -> Color.White
        p.isDark -> Color.White.copy(alpha = 0.92f)
        else -> color
    }
    Row(
        modifier = modifier
            .then(
                if (p.isHighlighter) {
                    Modifier.highlighterPillBackground(
                        color = color,
                        isActive = isSelected,
                        isDark = p.isDark,
                        rotationDeg = if (compact) -0.9f else -1.1f,
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(if (isSelected) color else color.copy(alpha = if (p.isDark) 0.28f else 0.14f))
                        .border(if (isSelected) 1.4.dp else 0.9.dp, color.copy(alpha = if (isSelected) 0.95f else 0.36f), CircleShape)
                },
            )
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 3.5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
    ) {
        Icon(Icons.Rounded.Person, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 11.dp else 13.dp))
        Text(
            text = label,
            style = themeId.uiStyle(size = if (compact) 11.sp else 12.5.sp, weight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold, color = fg),
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageDetailSheet(
    message: MailMessage,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    loadDetail: suspend () -> MessageDetail?,
    onOpenAttachment: (Long, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    var detail by remember(message.id) { mutableStateOf<MessageDetail?>(null) }
    var isLoading by remember(message.id) { mutableStateOf(true) }

    LaunchedEffect(message.id) {
        isLoading = true
        detail = loadDetail()
        isLoading = false
    }

    val bodyText = detail?.contentText?.ifBlank { message.contentText } ?: message.contentText
    val attachments = detail?.attachments?.ifEmpty { message.attachments } ?: message.attachments
    val resolved = vm.resolveSubject(message.senderName)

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (resolved != null) {
                    SubjectPillBadge(
                        label = resolved.second,
                        icon = vm.subjectIcon(resolved.first, resolved.second),
                        color = vm.subjectColor(resolved.first, resolved.second).color,
                        pillMode = SubjectPillDisplayMode.ICON_AND_TEXT,
                        themeId = themeId,
                        compact = true,
                    )
                } else {
                    OtherSenderBadge(label = otherSenderLabel(message), color = p.muted, themeId = themeId, compact = true)
                }
                if (message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = themeId.uiStyle(size = 12.5.sp, weight = FontWeight.SemiBold, color = p.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = message.subject.ifBlank { "(Sans objet)" },
                    style = themeId.uiStyle(size = 17.sp, weight = FontWeight.Bold, color = p.text),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatCompactMessageDate(message.date),
                    style = themeId.uiStyle(size = 11.5.sp, color = p.muted),
                )
            }

            if (attachments.isNotEmpty()) {
                HorizontalDivider(color = p.cardBorder)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    attachments.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.9.dp, p.cardBorder, CircleShape)
                                .clickable {
                                    onOpenAttachment(doc.id, doc.type.ifBlank { "PIECE_JOINTE" }, doc.libelle)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = p.muted, modifier = Modifier.size(13.dp))
                            Text(
                                text = doc.libelle.ifBlank { "Pièce jointe" },
                                style = themeId.uiStyle(size = 12.sp, weight = FontWeight.Medium, color = p.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = p.cardBorder)
            if (isLoading && bodyText.isBlank()) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = p.accent, modifier = Modifier.size(24.dp))
                }
            } else if (bodyText.isBlank()) {
                Text("Aucun contenu texte disponible pour ce message.", style = themeId.uiStyle(size = 13.5.sp, color = p.muted))
            } else {
                MessageBodyView(text = bodyText, themeId = themeId)
            }
        }
    }
}

private sealed interface MessageSegment {
    data class Plain(val text: String) : MessageSegment
    data class Quote(val level: Int, val text: String) : MessageSegment
    data class Divider(val label: String, val isForward: Boolean) : MessageSegment
}

@Composable
private fun MessageBodyView(text: String, themeId: NotEdThemeId) {
    val p = themeId.palette(isSystemInDarkTheme())
    val segments = remember(text) { parseMessageSegments(text) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is MessageSegment.Plain -> Text(
                    text = seg.text,
                    style = themeId.uiStyle(size = 14.sp, color = p.text),
                )
                is MessageSegment.Divider -> Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = p.cardBorder)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.muted.copy(alpha = if (p.isDark) 0.18f else 0.10f))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (seg.isForward) Icons.AutoMirrored.Rounded.Forward else Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            tint = p.muted,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(seg.label, style = themeId.uiStyle(size = 11.sp, weight = FontWeight.SemiBold, color = p.muted))
                    }
                    HorizontalDivider(modifier = Modifier.weight(1f), color = p.cardBorder)
                }
                is MessageSegment.Quote -> {
                    val bars = seg.level.coerceIn(1, 3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            repeat(bars) { idx ->
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (idx == 0) p.accent.copy(alpha = if (p.isDark) 0.55f else 0.45f) else p.muted.copy(alpha = 0.42f)),
                                )
                            }
                        }
                        Text(
                            text = seg.text,
                            style = themeId.uiStyle(size = 13.sp, color = p.muted),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private val EdDateLineRegex = Regex("""^\(\s*le\s+[^)\n]*?\d{4}\s+(?:a|à)\s+\d{1,2}[:h]\d{2}(?::\d{2})?\s*\)\s*:?$""", RegexOption.IGNORE_CASE)
private val EdSingleLineRegex = Regex("""^de\s+[^\n(]{2,120}\s*\(\s*le\s+[^)\n]*?\d{4}\s+(?:a|à)\s+\d{1,2}[:h]\d{2}(?::\d{2})?\s*\)\s*:?$""", RegexOption.IGNORE_CASE)

private fun foldFr(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

private fun parseMessageSegments(raw: String): List<MessageSegment> {
    val lines = raw.split("\n")
    val segments = mutableListOf<MessageSegment>()
    val buffer = mutableListOf<String>()
    var currentQuoteLevel: Int? = null
    var cascadeDepth = 0

    fun flush() {
        val joined = buffer.joinToString("\n").trim()
        buffer.clear()
        if (joined.isEmpty()) return
        val lvl = currentQuoteLevel
        segments += if (lvl != null) MessageSegment.Quote(lvl, joined) else MessageSegment.Plain(joined)
    }

    lines.forEachIndexed { idx, line ->
        val trimmed = line.trim()
        val folded = foldFr(trimmed).trim('-', '=', '_', '*', ' ', '\t')

        if (folded.contains("message transfere") || folded.contains("forwarded message")) {
            flush(); cascadeDepth++
            segments += MessageSegment.Divider("Message transféré", isForward = true)
            currentQuoteLevel = cascadeDepth
            return@forEachIndexed
        }
        if (folded.contains("message d'origine") || folded.contains("message d’origine") || folded.contains("original message") || folded == "message precedent") {
            flush(); cascadeDepth++
            segments += MessageSegment.Divider("Message précédent", isForward = false)
            currentQuoteLevel = cascadeDepth
            return@forEachIndexed
        }
        val nextNonEmpty = lines.drop(idx + 1).take(2).firstOrNull { it.trim().isNotEmpty() }?.trim()
        val isEdReply = EdSingleLineRegex.matches(trimmed) ||
            ((folded.startsWith("de ") || folded.startsWith("de:")) && nextNonEmpty != null && EdDateLineRegex.matches(nextNonEmpty))
        val isReplyLine = (folded.startsWith("le ") && folded.contains("a ecrit") && folded.endsWith(":")) ||
            (folded.startsWith("on ") && folded.contains("wrote:"))
        if (isEdReply || isReplyLine) {
            flush(); cascadeDepth++
            segments += MessageSegment.Divider("Message précédent", isForward = false)
            currentQuoteLevel = cascadeDepth
            buffer += trimmed
            return@forEachIndexed
        }

        var quoteCount = 0
        var pos = 0
        while (pos < trimmed.length && (trimmed[pos] == '>' || trimmed[pos] == ' ' || trimmed[pos] == '\t')) {
            if (trimmed[pos] == '>') quoteCount++
            pos++
        }
        if (quoteCount > 0) {
            val effective = cascadeDepth + quoteCount
            if (currentQuoteLevel != effective) {
                flush()
                currentQuoteLevel = effective
            }
            buffer += trimmed.substring(pos).trim()
        } else {
            if (cascadeDepth == 0 && currentQuoteLevel != null) {
                flush(); currentQuoteLevel = null
            } else if (cascadeDepth > 0 && currentQuoteLevel != cascadeDepth) {
                flush(); currentQuoteLevel = cascadeDepth
            }
            buffer += line
        }
    }
    flush()
    return segments.ifEmpty { listOf(MessageSegment.Plain(raw)) }
}

private fun otherSenderLabel(message: MailMessage): String {
    val fn = message.senderFunction.trim()
    if (fn.isNotEmpty()) return fn
    return when (message.senderRole.trim().uppercase()) {
        "P" -> "Professeur"
        "A" -> "Établissement"
        "E" -> "Élève"
        "1", "2" -> "Famille"
        else -> "Autre"
    }
}

internal fun shortOtherSenderLabel(message: MailMessage): String {
    val full = otherSenderLabel(message)
    val lower = java.text.Normalizer.normalize(full, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(java.util.Locale.FRANCE)
    if (lower.contains("vie scolaire")) return "Vie scol."
    if (lower.contains("direction") || lower.contains("chef d") || lower.contains("principal") || lower.contains("directeur") || lower.contains("proviseur")) return "Dir."
    if (lower.contains("secretar")) return "Secr."
    if (lower.contains("infirm")) return "Infirm."
    if (lower.contains("intend") || lower.contains("comptab") || lower.contains("gestion")) return "Intend."
    if (lower.contains("documental") || lower == "cdi") return "CDI"
    if (lower.contains("professeur")) return "Prof."
    if (lower.contains("etablissement")) return "Établ."
    if (full.length <= 9) return full
    return full.take(8) + "…"
}

/** Sélecteur de dossier messagerie logé dans `SharedHeader` (1:1 avec `MessagesView.swift`). */
@Composable
fun MessageFolderHeaderButton(
    state: MainUiState,
    vm: MainViewModel,
    themeId: NotEdThemeId,
    modifier: Modifier = Modifier,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    val payload = state.messagesPayload
    val customFolders = payload?.folders.orEmpty()
    var expanded by remember { mutableStateOf(false) }

    val activeLabel = when {
        state.selectedMessageFolderId != 0L -> customFolders.firstOrNull { it.id == state.selectedMessageFolderId }?.name ?: "Dossier"
        state.selectedMessageFolderType == "sent" -> "Envoyés"
        state.selectedMessageFolderType == "draft" -> "Brouillons"
        state.selectedMessageFolderType == "archived" -> "Archivés"
        else -> "Boîte de réception"
    }

    Box(modifier = modifier) {
        FilledTonalButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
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
            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = activeLabel,
                style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = p.muted, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, 6.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = p.solidCardFill,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, p.cardBorder),
        ) {
            val builtins = listOf(
                Triple("received", "Reçus", payload?.receivedCount),
                Triple("sent", "Envoyés", payload?.sentCount),
                Triple("draft", "Brouillons", payload?.draftCount),
                Triple("archived", "Archivés", payload?.archivedCount),
            )
            builtins.forEach { (type, label, count) ->
                val isCur = state.selectedMessageFolderId == 0L && state.selectedMessageFolderType == type
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (count != null) "$label ($count)" else label,
                            style = themeId.uiStyle(
                                size = 14.sp,
                                weight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCur) p.accent else p.text,
                            ),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isCur) Icons.Rounded.Check else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (isCur) p.accent else p.muted,
                        )
                    },
                    onClick = {
                        expanded = false
                        vm.selectMessageFolder(type, 0L)
                    },
                )
            }
            if (customFolders.isNotEmpty()) {
                HorizontalDivider(color = p.cardBorder.copy(alpha = 0.7f))
                customFolders.forEach { folder ->
                    val isCur = state.selectedMessageFolderId == folder.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = folder.name,
                                style = themeId.uiStyle(
                                    size = 14.sp,
                                    weight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCur) p.accent else p.text,
                                ),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCur) Icons.Rounded.Check else Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = if (isCur) p.accent else p.muted,
                            )
                        },
                        onClick = {
                            expanded = false
                            vm.selectMessageFolder("received", folder.id)
                        },
                    )
                }
            }
        }
    }
}

private fun formatCompactMessageDate(raw: String): String = runCatching {
    val d = LocalDate.parse(raw.trim().take(10))
    d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }
}.getOrDefault(raw.take(10))
