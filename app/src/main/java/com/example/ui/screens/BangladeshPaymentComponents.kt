package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentAuditLogEntity
import com.example.model.*
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxLiveCyan
import com.example.ui.theme.TuboxViolet
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MfsBrandLogoBadge(
    provider: BangladeshMfsProvider,
    size: Dp = 44.dp
) {
    Surface(
        color = Color(provider.brandHex),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = provider.shortBadge,
                color = Color(provider.accentHex),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BankBrandLogoBadge(
    bank: BangladeshBankInfo,
    size: Dp = 42.dp
) {
    val bgColor = if (bank.isPrimaryTwelve) {
        Color(bank.badgeColorHex)
    } else {
        when (bank.category) {
            BankCategory.STATE_OWNED_COMMERCIAL -> Color(0xFF0F5132)
            BankCategory.SPECIALIZED -> Color(0xFF1B4332)
            BankCategory.PRIVATE_AND_ISLAMIC -> Color(0xFF1E3A8A)
            BankCategory.FOREIGN_COMMERCIAL -> Color(0xFF4C1D95)
        }
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(11.dp),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(2.dp)) {
            Text(
                text = bank.shortCode.take(4),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun IntlGatewayLogoBadge(
    gateway: InternationalPaymentGateway,
    size: Dp = 42.dp
) {
    Surface(
        color = Color(gateway.brandHex),
        shape = RoundedCornerShape(11.dp),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(2.dp)) {
            Text(
                text = gateway.shortBadge,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PaymentToggleStatusBox(
    enabled: Boolean,
    interactive: Boolean,
    testTagValue: String,
    onToggle: (() -> Unit)? = null
) {
    val bg = if (enabled) TuboxEmerald.copy(alpha = 0.14f) else TuboxCrimson.copy(alpha = 0.14f)
    val border = if (enabled) TuboxEmerald else TuboxCrimson
    val fg = if (enabled) TuboxEmerald else TuboxCrimson

    Surface(
        color = bg,
        border = BorderStroke(1.2.dp, border),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 84.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .let { mod ->
                if (interactive && onToggle != null) mod.clickable(onClick = onToggle) else mod
            }
            .testTag(testTagValue)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                contentDescription = if (enabled) "চালু" else "বন্ধ",
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (enabled) "চালু" else "বন্ধ",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun VerificationStatusPill(status: PaymentAccountVerificationStatus) {
    val color = when (status) {
        PaymentAccountVerificationStatus.APPROVED -> TuboxEmerald
        PaymentAccountVerificationStatus.REJECTED -> TuboxCrimson
        PaymentAccountVerificationStatus.UNDER_REVIEW -> TuboxLiveCyan
        PaymentAccountVerificationStatus.PENDING_VERIFICATION -> TuboxAmber
    }
    Surface(
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.bilingualLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PayoutStatusPill(status: CreatorPayoutStatus) {
    val color = when (status) {
        CreatorPayoutStatus.PENDING -> TuboxAmber
        CreatorPayoutStatus.UNDER_REVIEW -> TuboxLiveCyan
        CreatorPayoutStatus.APPROVED -> TuboxViolet
        CreatorPayoutStatus.PAID -> TuboxEmerald
        CreatorPayoutStatus.FAILED -> TuboxCrimson
        CreatorPayoutStatus.REJECTED -> TuboxCrimson
    }
    Surface(
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.bilingualLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ComplaintStatusPill(status: PaymentComplaintStatus) {
    val color = when (status) {
        PaymentComplaintStatus.OPEN -> TuboxAmber
        PaymentComplaintStatus.UNDER_REVIEW -> TuboxLiveCyan
        PaymentComplaintStatus.RESOLVED -> TuboxEmerald
        PaymentComplaintStatus.REJECTED -> TuboxCrimson
    }
    Surface(
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.bilingualLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SecurityPolicyNoticeCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = "নিরাপত্তা নীতি", tint = TuboxEmerald)
                Text(
                    text = "নিরাপত্তা ও মাসিক পেমেন্ট নীতিমালা",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "• কোনো ব্যাংক PIN, ব্যাংকিং Password বা OTP কখনোই সংগ্রহ বা সংরক্ষণ করা হয় না।",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "• নিজস্ব টাকা উত্তোলন (Self-Withdraw) বন্ধ — অ্যাপ মালিক নির্ধারিত মাসিক তারিখে অনুমোদিত অ্যাকাউন্টে পেমেন্ট প্রক্রিয়া করেন।",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "• অনুমোদিত অ্যাকাউন্ট পরিবর্তন করতে চাইলে তা Owner-এর অনুমোদনের জন্য অপেক্ষমাণ থাকবে।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun OwnerBangladeshPaymentSettingsContent(vm: TuboxViewModel) {
    OwnerCreatorPaymentManagementScreen(vm = vm)
}

@Composable
fun PaymentAuditLogCard(log: PaymentAuditLogEntity) {
    val dateStr = remember(log.timestamp) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(log.timestamp))
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${log.actorRole} • ${log.actionType}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(log.details, style = MaterialTheme.typography.bodySmall)
        }
    }
}
