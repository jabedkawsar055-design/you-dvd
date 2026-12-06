package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AdCampaignEntity
import com.example.data.local.AdPackageEntity
import com.example.localization.AdPromotionLocalizedStrings
import com.example.localization.AdPromotionUiStrings
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdPackageSelectionCard(
    pkg: AdPackageEntity,
    isSelected: Boolean,
    isBn: Boolean,
    currency: AdCurrencyOption = AdCurrencyOption.BDT,
    onSelect: () -> Unit,
    language: AppLanguage = if (isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH,
    adStrings: AdPromotionUiStrings = AdPromotionLocalizedStrings.forLanguage(language)
) {
    val typeLabel = AdTypeOption.fromCode(pkg.adTypeCode)?.label(language) ?: pkg.adTypeCode
    val skipText = if (pkg.isSkippable) {
        "${adStrings.skippableAfterPrefix} ${pkg.skipAfterSeconds} ${adStrings.secondsUnit}"
    } else {
        "${adStrings.nonSkippableLabel} (${pkg.durationSeconds} ${adStrings.secondsUnit})"
    }
    OutlinedCard(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) AdsCenterPalette.RoyalPurple else AdsCenterPalette.CardBorder
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isSelected) AdsCenterPalette.SoftSurface else AdsCenterPalette.CardWhite
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ad_package_card_${pkg.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) pkg.nameBn.ifBlank { pkg.name } else pkg.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AdsCenterPalette.TextPrimary
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = AdsCenterPalette.RoyalPurple
                    )
                }
                Surface(
                    color = AdsCenterPalette.GoldStart,
                    border = BorderStroke(1.dp, AdsCenterPalette.GoldBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "৳${"%.0f".format(pkg.priceBdt)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = AdsCenterPalette.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                AssistChip(
                    onClick = {},
                    label = { Text("${pkg.durationSeconds} ${adStrings.secondsUnit}", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("${pkg.dailyMinutesLimit}m", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("${pkg.campaignDays} ${adStrings.daysUnit}", style = MaterialTheme.typography.labelSmall) }
                )
            }

            Text(
                text = "$skipText • ${adStrings.targetLabel}: ${pkg.targetImpressions}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = AdsCenterPalette.TextSecondary
            )
            if (currency != AdCurrencyOption.BDT) {
                Text(
                    text = "${adStrings.convertedPricePrefix}: ${currency.formatFromBdt(pkg.priceBdt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AdsCenterPalette.RoyalPurple
                )
            }
            if (pkg.terms.isNotBlank()) {
                Text(
                    text = pkg.terms,
                    style = MaterialTheme.typography.bodySmall,
                    color = AdsCenterPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onSelect,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("select_ad_package_btn_${pkg.id}"),
                colors = if (isSelected) {
                    ButtonDefaults.buttonColors(containerColor = AdsCenterPalette.Emerald, contentColor = Color.White)
                } else {
                    ButtonDefaults.buttonColors(containerColor = AdsCenterPalette.RoyalPurple, contentColor = Color.White)
                }
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.AddShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isSelected) adStrings.packageSelectedLabel else adStrings.selectPackageBtn)
            }
        }
    }
}

@Composable
fun AdPriceSummaryCard(
    pricing: AdPricingBreakdown,
    adStrings: AdPromotionUiStrings,
    lockedPackage: AdPackageEntity? = null,
    currency: AdCurrencyOption = AdCurrencyOption.BDT,
    isBn: Boolean = false
) {
    val payableBdt = lockedPackage?.priceBdt ?: pricing.totalBdt
    val usdApprox = payableBdt / AdCurrencyOption.USD.bdtPerUnit
    val inrApprox = payableBdt / AdCurrencyOption.INR.bdtPerUnit

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AdsCenterPalette.CardWhite),
        border = BorderStroke(1.5.dp, AdsCenterPalette.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ad_price_summary_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AdsPurpleGradient)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Calculate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = adStrings.priceSummaryTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoneyBagBadgeGraphic()

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (lockedPackage != null) {
                        PriceRow(
                            adStrings.selectedPackageRowLabel,
                            if (isBn) lockedPackage.nameBn.ifBlank { lockedPackage.name } else lockedPackage.name
                        )
                        PriceRow(adStrings.targetImpressionsRowLabel, "${lockedPackage.targetImpressions}")
                        PriceRow(adStrings.dailyLimitDaysRowLabel, "${lockedPackage.dailyMinutesLimit}m • ${lockedPackage.campaignDays}${adStrings.daysUnit}")
                        PriceRow(adStrings.overageRateRowLabel, "৳${"%.0f".format(lockedPackage.extraChargePer1kBdt)}")
                    } else {
                        PriceRow(adStrings.durationCostLabel, "৳${"%.2f".format(pricing.durationCostBdt)}")
                        PriceRow(adStrings.dailyHoursCostLabel, "৳${"%.2f".format(pricing.dailyHoursCostBdt)}")
                        PriceRow(adStrings.countryCostLabel, "৳${"%.2f".format(pricing.countrySurchargeBdt)}")
                        PriceRow(
                            adStrings.extraDaysChargeLabel,
                            "৳${"%.2f".format(pricing.campaignDaysCostBdt + pricing.specialPackageBdt)}"
                        )
                    }
                }
            }

            // Glowing Yellow Total Payable Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(AdsCenterPalette.GoldStart, AdsCenterPalette.GoldEnd))
                    )
                    .border(1.5.dp, AdsCenterPalette.GoldBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(AdsCenterPalette.DeepCosmicPurple)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = adStrings.totalPayableLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (currency != AdCurrencyOption.BDT) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = currency.formatFromBdt(payableBdt),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AdsCenterPalette.DeepCosmicPurple
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "৳${"%.2f".format(payableBdt)}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AdsCenterPalette.TextPrimary,
                            modifier = Modifier.testTag("ad_total_price_text")
                        )
                        Text(
                            text = "($${"%.2f".format(usdApprox)} / ₹${"%.2f".format(inrApprox)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AdsCenterPalette.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoneyBagBadgeGraphic() {
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AdsCenterPalette.SoftSurface)
            .border(1.dp, AdsCenterPalette.CardBorder, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(44.dp)) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFEF08A), Color(0xFFEAB308), Color(0xFFCA8A04))),
                radius = w * 0.36f,
                center = Offset(w * 0.50f, h * 0.62f)
            )
            val neck = Path().apply {
                moveTo(w * 0.34f, h * 0.16f)
                lineTo(w * 0.66f, h * 0.16f)
                lineTo(w * 0.56f, h * 0.34f)
                lineTo(w * 0.44f, h * 0.34f)
                close()
            }
            drawPath(neck, color = Color(0xFFFACC15))
            drawRoundRect(
                color = Color(0xFF6D28D9),
                topLeft = Offset(w * 0.36f, h * 0.30f),
                size = Size(w * 0.28f, h * 0.08f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
        Text(
            text = "$",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF78350F),
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun PriceRow(label: String, rawAmount: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AdsCenterPalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        )
        Text(
            text = rawAmount,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = AdsCenterPalette.TextPrimary,
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun AdvertiserCampaignCard(
    campaign: AdCampaignEntity,
    lang: AppLanguage,
    adStrings: AdPromotionUiStrings,
    onResubmit: (campaignId: String, newVideoUri: String, newTxnRef: String) -> Unit
) {
    var editVideoUri by remember(campaign.id, campaign.adVideoUri) { mutableStateOf(campaign.adVideoUri) }
    var editTxnRef by remember(campaign.id, campaign.paymentTransactionRef) { mutableStateOf(campaign.paymentTransactionRef) }

    val statusColor = when (campaign.status) {
        AdCampaignStatus.RUNNING, AdCampaignStatus.APPROVED, AdCampaignStatus.COMPLETED -> AdsCenterPalette.Emerald
        AdCampaignStatus.REJECTED -> TuboxCrimson
        AdCampaignStatus.PAUSED -> AdsCenterPalette.RoyalPurple
        AdCampaignStatus.NEEDS_REVISION, AdCampaignStatus.PAYMENT_VERIFYING, AdCampaignStatus.AD_REVIEWING -> TuboxAmber
        AdCampaignStatus.SUBMITTED -> AdsCenterPalette.VividPurple
    }

    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val countriesLabel = remember(campaign.targetCountriesCsv, lang) {
        AdCountryOption.parseCsv(campaign.targetCountriesCsv).joinToString(", ") { it.displayName(lang) }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = AdsCenterPalette.CardWhite),
        border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advertiser_campaign_card_${campaign.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = campaign.companyName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AdsCenterPalette.TextPrimary
                    )
                    if (campaign.packageNameSnapshot.isNotBlank()) {
                        Text(
                            text = campaign.packageNameSnapshot,
                            style = MaterialTheme.typography.labelSmall,
                            color = AdsCenterPalette.RoyalPurple
                        )
                    }
                }
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = campaign.status.label(lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${campaign.adVideoTitle} • ${campaign.adTypeCode} • ${campaign.durationSeconds} ${adStrings.secondsUnit} • ${campaign.dailyMinutesLimit}m • ${campaign.campaignDays} ${adStrings.daysUnit}",
                style = MaterialTheme.typography.bodySmall,
                color = AdsCenterPalette.TextPrimary
            )
            Text(
                text = "৳${"%.2f".format(campaign.totalPriceBdt)} (${campaign.paymentCurrencyCode}) • ${campaign.paymentMethodCode} • ${campaign.paymentTransactionRef.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = AdsCenterPalette.RoyalPurple
            )
            Text(
                text = "$countriesLabel • ${campaign.targetChannelName}",
                style = MaterialTheme.typography.labelSmall,
                color = AdsCenterPalette.TextSecondary
            )

            Surface(
                color = AdsCenterPalette.SoftSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AdsCenterPalette.CardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${adStrings.statImpShort}: ${campaign.impressionsServed}/${campaign.targetImpressions}", style = MaterialTheme.typography.labelSmall)
                    Text("${adStrings.statCompleteShort}: ${campaign.completedViews}", style = MaterialTheme.typography.labelSmall, color = AdsCenterPalette.Emerald)
                    Text("${adStrings.statSkipsShort}: ${campaign.skipsCount}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                    Text("${adStrings.statRemShort}: ৳${"%.0f".format(campaign.remainingBudgetBdt)}", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            if (campaign.paymentVerified) adStrings.paymentVerifiedLabel else adStrings.paymentPendingLabel,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (campaign.paymentVerified) Icons.Filled.CheckCircle else Icons.Filled.HourglassBottom,
                            contentDescription = null,
                            tint = if (campaign.paymentVerified) AdsCenterPalette.Emerald else TuboxAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            if (campaign.videoReviewedByOwner) adStrings.videoVerifiedLabel else adStrings.videoPendingLabel,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (campaign.videoReviewedByOwner) Icons.Filled.Verified else Icons.Filled.VideoFile,
                            contentDescription = null,
                            tint = if (campaign.videoReviewedByOwner) AdsCenterPalette.Emerald else TuboxAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            if (campaign.startDateMs != null && campaign.endDateMs != null) {
                Text(
                    text = "${fmt.format(Date(campaign.startDateMs))} → ${fmt.format(Date(campaign.endDateMs))} • ${campaign.displayedSecondsTotal / 60}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = AdsCenterPalette.Emerald
                )
            }

            if (campaign.adminNote.isNotBlank()) {
                Text(
                    text = campaign.adminNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = AdsCenterPalette.TextSecondary
                )
            }

            if (campaign.status == AdCampaignStatus.NEEDS_REVISION || campaign.status == AdCampaignStatus.SUBMITTED) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = AdsCenterPalette.CardBorder)
                OutlinedTextField(
                    value = editVideoUri,
                    onValueChange = { editVideoUri = it },
                    label = { Text(adStrings.selectedVideoLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editTxnRef,
                    onValueChange = { editTxnRef = it },
                    label = { Text(adStrings.transactionRefLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onResubmit(campaign.id, editVideoUri, editTxnRef) },
                    colors = ButtonDefaults.buttonColors(containerColor = AdsCenterPalette.RoyalPurple, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(adStrings.updateRevisionBtn)
                }
            }
        }
    }
}
