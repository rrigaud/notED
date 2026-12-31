package app.noted.client.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noted.client.theme.NotEdLogo
import app.noted.client.theme.NotEdThemeId
import app.noted.shared.model.StudentSummary

data class SegmentOption(
    val id: String,
    val label: String,
)

/**
 * Portage fidèle de `SharedHeaderView.swift` :
 * - Étroit (< 600 dp) : barre de périodes/segments + pilule élève (prénom seul)
 * - Large (≥ 600 dp) : logo `notED` + barre centrée + pilule élève (prénom · classe)
 * - Sans barre : logo `notED` + pilule élève
 */
@Composable
fun SharedHeader(
    themeId: NotEdThemeId,
    students: List<StudentSummary>,
    selectedStudent: StudentSummary?,
    options: List<SegmentOption>,
    selectedOptionId: String?,
    onSelectOption: (String) -> Unit,
    onSelectStudent: (StudentSummary) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    customCenterContent: (@Composable (Modifier) -> Unit)? = null,
    inlineSyncFeedback: SyncFeedback? = null,
) {
    val hasCenter = customCenterContent != null || options.isNotEmpty()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val isWide = maxWidth >= 600.dp

        when {
            isWide -> {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (hasCenter) {
                        if (customCenterContent != null) {
                            customCenterContent(Modifier.widthIn(max = 320.dp))
                        } else {
                            NotEdSegmentedBar(
                                themeId = themeId,
                                options = options,
                                selectedId = selectedOptionId,
                                onSelect = onSelectOption,
                                modifier = Modifier.widthIn(max = 320.dp),
                            )
                        }
                    } else {
                        SyncToastPill(
                            feedback = inlineSyncFeedback,
                            themeId = themeId,
                            compact = true,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NotEdLogo(themeId = themeId, size = 22.sp)
                        Spacer(modifier = Modifier.weight(1f))
                        StudentMenuChip(
                            themeId = themeId,
                            students = students,
                            selected = selectedStudent,
                            includeClass = true,
                            onSelectStudent = onSelectStudent,
                            onOpenSettings = onOpenSettings,
                            onLogout = onLogout,
                        )
                    }
                }
            }
            hasCenter -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (customCenterContent != null) {
                        customCenterContent(Modifier.weight(1f))
                    } else {
                        NotEdSegmentedBar(
                            themeId = themeId,
                            options = options,
                            selectedId = selectedOptionId,
                            onSelect = onSelectOption,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    StudentMenuChip(
                        themeId = themeId,
                        students = students,
                        selected = selectedStudent,
                        includeClass = false,
                        onSelectStudent = onSelectStudent,
                        onOpenSettings = onOpenSettings,
                        onLogout = onLogout,
                    )
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NotEdLogo(themeId = themeId, size = 22.sp)
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        SyncToastPill(
                            feedback = inlineSyncFeedback,
                            themeId = themeId,
                            compact = true,
                        )
                    }
                    StudentMenuChip(
                        themeId = themeId,
                        students = students,
                        selected = selectedStudent,
                        includeClass = false,
                        onSelectStudent = onSelectStudent,
                        onOpenSettings = onOpenSettings,
                        onLogout = onLogout,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotEdSegmentedBar(
    themeId: NotEdThemeId,
    options: List<SegmentOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    labelSize: TextUnit = 12.5.sp,
) {
    val p = themeId.palette(isSystemInDarkTheme())
    SingleChoiceSegmentedButtonRow(modifier = modifier.height(36.dp)) {
        options.forEachIndexed { index, option ->
            val selected = option.id == selectedId
            SegmentedButton(
                selected = selected,
                onClick = { onSelect(option.id) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {},
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = p.accentSoft,
                    activeContentColor = p.text,
                    activeBorderColor = p.accent.copy(alpha = 0.65f),
                    inactiveContainerColor = p.solidCardFill,
                    inactiveContentColor = p.muted,
                    inactiveBorderColor = p.cardBorder,
                ),
                label = {
                    Text(
                        text = option.label,
                        style = themeId.uiStyle(
                            size = labelSize,
                            weight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun StudentMenuChip(
    themeId: NotEdThemeId,
    students: List<StudentSummary>,
    selected: StudentSummary?,
    includeClass: Boolean,
    onSelectStudent: (StudentSummary) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val student = selected ?: return
    val p = themeId.palette(isSystemInDarkTheme())
    var expanded by remember { mutableStateOf(false) }

    val shortClass = shortClassLabel(student)
    val chipText = if (includeClass && shortClass.isNotEmpty()) "${student.firstName} · $shortClass" else student.firstName

    Box {
        FilledTonalButton(
            onClick = { expanded = true },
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
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.size(5.dp))
            Text(
                text = chipText,
                style = themeId.uiStyle(size = 13.sp, weight = FontWeight.SemiBold, color = p.text),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.size(3.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = p.muted,
                modifier = Modifier.size(16.dp),
            )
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
            students.forEach { child ->
                val cls = shortClassLabel(child)
                val label = if (cls.isEmpty()) child.fullName else "${child.fullName} · $cls"
                val isCurrent = child.id == student.id
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            style = themeId.uiStyle(
                                size = 14.sp,
                                weight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = p.text,
                            ),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (isCurrent) p.accent else p.muted,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectStudent(child)
                    },
                )
            }
            HorizontalDivider(color = p.cardBorder.copy(alpha = 0.7f))
            DropdownMenuItem(
                text = { Text("Réglages", style = themeId.uiStyle(size = 14.sp, weight = FontWeight.Medium, color = p.text)) },
                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = p.text) },
                onClick = {
                    expanded = false
                    onOpenSettings()
                },
            )
            DropdownMenuItem(
                text = { Text("Se déconnecter", style = themeId.uiStyle(size = 14.sp, weight = FontWeight.SemiBold, color = p.accent)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = p.accent) },
                onClick = {
                    expanded = false
                    onLogout()
                },
            )
        }
    }
}

private fun shortClassLabel(student: StudentSummary): String {
    val code = student.classCode.trim()
    if (code.isNotEmpty()) return code
    return student.className
        .replace("Sixième", "6e")
        .replace("Cinquième", "5e")
        .replace("Quatrième", "4e")
        .replace("Troisième", "3e")
        .replace("Seconde", "2nde")
        .replace("Première", "1re")
        .replace("Terminale", "Tle")
        .replace("ème", "e")
        .replace("ère", "re")
        .trim()
}
