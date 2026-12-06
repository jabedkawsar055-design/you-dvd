package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.StudioInboxMessageEntity
import com.example.inbox.*

internal val InboxBgSurface = Color(0xFFF4F6FC)
internal val InboxCardWhite = Color(0xFFFFFFFF)
internal val InboxSidebarNavy = Color(0xFF121842)
internal val InboxTopBarNavy = Color(0xFF101748)
internal val InboxTextDark = Color(0xFF1E293B)
internal val InboxTextMuted = Color(0xFF64748B)
internal val InboxPurpleStart = Color(0xFF4F2CD9)
internal val InboxPurpleEnd = Color(0xFF7B4AF5)
internal val InboxPurplePill = Color(0xFF682AE8)
internal val InboxGreenAction = Color(0xFF19B556)
internal val InboxBlueInfo = Color(0xFF1A7DF0)
internal val InboxRedAlert = Color(0xFFE52538)
internal val InboxBorderLight = Color(0xFFD6DFF5)

@Composable
fun StudioMessageListItemCard(
    message: StudioInboxMessageEntity,
    selected: Boolean,
    isBn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val msgType = StudioInboxMessageType.fromCode(message.messageType)
    val bucket = StudioInboxCategoryBucket.fromCode(message.categoryBucket)
    val (badgeColor, badgeIcon) = badgeVisualForMessage(message, msgType, bucket)

    val title = if (isBn) message.titleBn.ifBlank { message.titleEn } else message.titleEn.ifBlank { message.titleBn }
    val sender = if (isBn) message.senderNameBn.ifBlank { message.senderNameEn } else message.senderNameEn.ifBlank { message.senderNameBn }

    val bg = when {
        selected -> Color(0xFFE7EEFF)
        !message.isRead -> Color(0xFFF6F8FF)
        else -> InboxCardWhite
    }
    val border = if (selected) BorderStroke(1.5.dp, InboxBlueInfo) else BorderStroke(1.dp, Color(0xFFE2E8F6))

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("studio_inbox_item_${message.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = msgType.label(isBn),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!message.isRead) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(InboxBlueInfo)
                        )
                    }
                    Text(
                        text = title,
                        color = InboxTextDark,
                        fontSize = 13.sp,
                        fontWeight = if (!message.isRead) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (message.isImportant) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Important",
                            tint = Color(0xFF9333EA),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = sender,
                    color = InboxTextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = StudioInboxLocalization.formatShortTimestamp(message.createdAtMs),
                    color = InboxTextMuted,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = InboxTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun StudioMessageDetailCard(
    message: StudioInboxMessageEntity?,
    strings: StudioInboxStrings,
    isBn: Boolean,
    showBackButton: Boolean,
    onBackToList: () -> Unit,
    onToggleRead: (StudioInboxMessageEntity, Boolean) -> Unit,
    onToggleImportant: (StudioInboxMessageEntity, Boolean) -> Unit,
    onToggleArchived: (StudioInboxMessageEntity, Boolean) -> Unit,
    onDelete: (StudioInboxMessageEntity) -> Unit,
    onFixProblem: (StudioInboxFixTarget, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = InboxCardWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, InboxPurpleEnd.copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        if (message == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MarkEmailRead,
                    contentDescription = null,
                    tint = InboxPurpleStart,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = strings.selectMessagePromptTitle,
                    color = InboxTextDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = strings.selectMessagePromptSubtitle,
                    color = InboxTextMuted,
                    fontSize = 13.sp
                )
            }
            return@Surface
        }

        val sender = if (isBn) message.senderNameBn.ifBlank { message.senderNameEn } else message.senderNameEn.ifBlank { message.senderNameBn }
        val title = if (isBn) message.titleBn.ifBlank { message.titleEn } else message.titleEn.ifBlank { message.titleBn }
        val body = if (isBn) message.bodyBn.ifBlank { message.bodyEn } else message.bodyEn.ifBlank { message.bodyBn }
        val msgType = StudioInboxMessageType.fromCode(message.messageType)
        val fixTarget = StudioInboxFixTarget.fromCode(message.fixActionTarget)

        val problemName = if (isBn) message.problemNameBn.ifBlank { message.problemNameEn } else message.problemNameEn.ifBlank { message.problemNameBn }
        val problemDetails = if (isBn) message.problemDetailsBn.ifBlank { message.problemDetailsEn } else message.problemDetailsEn.ifBlank { message.problemDetailsBn }
        val probableCause = if (isBn) message.probableCauseBn.ifBlank { message.probableCauseEn } else message.probableCauseEn.ifBlank { message.probableCauseBn }
        val deadline = if (isBn) message.resolutionDeadlineBn.ifBlank { message.resolutionDeadlineEn } else message.resolutionDeadlineEn.ifBlank { message.resolutionDeadlineBn }
        val consequence = if (isBn) message.consequenceIfUnresolvedBn.ifBlank { message.consequenceIfUnresolvedEn } else message.consequenceIfUnresolvedEn.ifBlank { message.consequenceIfUnresolvedBn }
        val stepsRaw = if (isBn) message.solutionStepsBn.ifBlank { message.solutionStepsEn } else message.solutionStepsEn.ifBlank { message.solutionStepsBn }
        val stepsList = stepsRaw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Purple Header Strip matching mockup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(InboxPurpleStart, InboxPurpleEnd)))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackToList,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("studio_inbox_detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.goBackBtn,
                            tint = Color.White
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = strings.viewDetailsHeader,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (message.isLockedFromDeletion || message.isImportant) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text(
                                text = strings.importantLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Action Chips Row (Read/Unread, Important, Archive, Delete)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { onToggleRead(message, !message.isRead) },
                        label = { Text(if (message.isRead) strings.markUnreadBtn else strings.markReadBtn, fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(
                                if (message.isRead) Icons.Filled.MarkEmailUnread else Icons.Filled.MarkEmailRead,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("detail_toggle_read_btn")
                    )
                    if (!message.isLockedFromDeletion) {
                        AssistChip(
                            onClick = { onToggleImportant(message, !message.isImportant) },
                            label = { Text(if (message.isImportant) strings.unmarkImportantBtn else strings.markImportantBtn, fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(
                                    if (message.isImportant) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = null,
                                    tint = Color(0xFF9333EA),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("detail_toggle_important_btn")
                        )
                    }
                    AssistChip(
                        onClick = { onToggleArchived(message, !message.isArchived) },
                        label = { Text(if (message.isArchived) strings.unarchiveBtn else strings.archiveBtn, fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(
                                if (message.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("detail_toggle_archive_btn")
                    )
                    if (!message.isImportant && !message.isLockedFromDeletion) {
                        AssistChip(
                            onClick = { onDelete(message) },
                            label = { Text(strings.deleteBtn, fontSize = 11.sp, color = InboxRedAlert) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = InboxRedAlert,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("detail_delete_btn")
                        )
                    }
                }

                // Metadata Section (Sender, Subject, Date, Type)
                DetailMetaRow(
                    label = strings.senderLabel,
                    value = sender,
                    verified = message.senderVerified,
                    boldValue = true
                )
                DetailMetaRow(
                    label = strings.subjectLabel,
                    value = title,
                    boldValue = true
                )
                DetailMetaRow(
                    label = strings.dateLabel,
                    value = StudioInboxLocalization.formatTimestamp(message.createdAtMs)
                )
                DetailMetaRow(
                    label = strings.messageTypeLabel,
                    value = msgType.label(isBn)
                )

                HorizontalDivider(color = Color(0xFFE5EAF6))

                // Body Message
                Text(
                    text = body,
                    color = InboxTextDark,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )

                // Smart Problem Solving Details (Name, Details, Cause, Deadline)
                if (problemName.isNotBlank() || problemDetails.isNotBlank() || probableCause.isNotBlank()) {
                    Surface(
                        color = Color(0xFFF8FAFF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFD8E2FA))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = InboxPurpleStart, modifier = Modifier.size(17.dp))
                                Text(
                                    text = strings.smartProblemSectionTitle,
                                    color = InboxPurpleStart,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (problemName.isNotBlank()) {
                                SmartFieldLine(label = strings.problemNameLabel, value = problemName)
                            }
                            if (problemDetails.isNotBlank()) {
                                SmartFieldLine(label = strings.problemDetailsLabel, value = problemDetails)
                            }
                            if (probableCause.isNotBlank()) {
                                SmartFieldLine(label = strings.probableCauseLabel, value = probableCause)
                            }
                            if (deadline.isNotBlank()) {
                                SmartFieldLine(label = strings.deadlineLabel, value = deadline, highlightColor = InboxRedAlert)
                            }
                        }
                    }
                }

                // Red Warning Consequence Box matching mockup
                if (consequence.isNotBlank()) {
                    Surface(
                        color = Color(0xFFFFF1F2),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFFDA4AF))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(InboxRedAlert),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = strings.warningActionBannerTitle,
                                    color = InboxRedAlert,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                            Text(
                                text = consequence,
                                color = Color(0xFF7F1D1D),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                // Green Checklist Box matching mockup ("আপনি যা করতে পারেন")
                if (stepsList.isNotEmpty()) {
                    Surface(
                        color = Color(0xFFECFDF5),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF86EFAC))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(InboxGreenAction),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = strings.whatYouCanDoTitle,
                                    color = Color(0xFF14532D),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                            stepsList.forEach { step ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(InboxGreenAction),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                    }
                                    Text(
                                        text = step,
                                        color = Color(0xFF1E3A2F),
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Direct Problem Fixing Button ("সমস্যা সমাধান করুন / Fix This Problem")
                if (fixTarget != StudioInboxFixTarget.NONE) {
                    Button(
                        onClick = { onFixProblem(fixTarget, message.fixTargetEntityId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InboxPurpleStart,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("studio_inbox_fix_problem_btn")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.fixThisProblemBtn} • ${fixTarget.label(isBn)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }

                // Signature matching mockup
                Text(
                    text = if (isBn) "ধন্যবাদ,\n$sender" else "Thank you,\n$sender",
                    color = InboxTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    label: String,
    value: String,
    verified: Boolean = false,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label  :",
            color = InboxTextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(82.dp)
        )
        Text(
            text = value,
            color = InboxTextDark,
            fontSize = 13.sp,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (verified) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Verified sender",
                tint = InboxBlueInfo,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SmartFieldLine(
    label: String,
    value: String,
    highlightColor: Color = InboxTextDark
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = InboxTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = highlightColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 17.sp
        )
    }
}

private fun badgeVisualForMessage(
    message: StudioInboxMessageEntity,
    type: StudioInboxMessageType,
    bucket: StudioInboxCategoryBucket
): Pair<Color, ImageVector> {
    if (message.titleEn.contains("Reactivated", ignoreCase = true) || message.titleBn.contains("সক্রিয় হয়েছে")) {
        return InboxGreenAction to Icons.Filled.Check
    }
    return when {
        bucket == StudioInboxCategoryBucket.WARNING ||
            type == StudioInboxMessageType.INACTIVITY_WARNING ||
            type == StudioInboxMessageType.COPYRIGHT_POLICY_WARNING ||
            type == StudioInboxMessageType.CHANNEL_ISSUE -> InboxRedAlert to Icons.Filled.PriorityHigh
        type == StudioInboxMessageType.FEATURE_UPDATE -> InboxGreenAction to Icons.Filled.CardGiftcard
        bucket == StudioInboxCategoryBucket.IMPORTANT || message.isImportant -> Color(0xFF9333EA) to Icons.Filled.Star
        else -> InboxBlueInfo to Icons.Filled.Info
    }
}
