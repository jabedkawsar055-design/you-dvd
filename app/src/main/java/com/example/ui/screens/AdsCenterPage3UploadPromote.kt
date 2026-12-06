package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AdCampaignEntity
import com.example.data.local.AdPackageEntity
import com.example.data.local.AdPlatformConfigEntity
import com.example.data.local.AdTypeConfigEntity
import com.example.localization.AdPromotionUiStrings
import com.example.model.*
import com.example.ui.components.MetricStatCard
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdsCenterUploadPromotePage(
    language: AppLanguage,
    adStrings: AdPromotionUiStrings,
    adConfig: AdPlatformConfigEntity,
    lockedPackage: AdPackageEntity?,
    onClearPackage: () -> Unit,
    enabledTypes: List<AdTypeConfigEntity>,
    selectedAdTypeCode: String,
    onSelectAdType: (AdTypeConfigEntity) -> Unit,
    isBannerAd: Boolean,
    onPickMediaClick: () -> Unit,
    adVideoUri: String,
    onAdVideoUriChange: (String) -> Unit,
    adVideoTitle: String,
    onAdVideoTitleChange: (String) -> Unit,
    preferredStartDate: String,
    onPreferredStartDateChange: (String) -> Unit,
    durationOptions: List<Int>,
    selectedDuration: Int,
    onSelectDuration: (Int) -> Unit,
    showVideoPreview: Boolean,
    onToggleVideoPreview: () -> Unit,
    enabledCurrencies: List<AdCurrencyOption>,
    selectedCurrency: AdCurrencyOption,
    onSelectCurrency: (AdCurrencyOption) -> Unit,
    paymentRegion: AdPaymentRegion,
    onSelectPaymentRegion: (AdPaymentRegion) -> Unit,
    enabledBdMethods: List<AdBangladeshPaymentMethod>,
    enabledIntlMethods: List<AdInternationalPaymentMethod>,
    selectedPaymentMethodCode: String,
    onSelectPaymentMethodCode: (String) -> Unit,
    paymentAccountDetails: String,
    payableBdt: Double,
    paymentTxnRef: String,
    onPaymentTxnRefChange: (String) -> Unit,
    onPickPaymentProofClick: () -> Unit,
    paymentProofUri: String,
    onPaymentProofUriChange: (String) -> Unit,
    submitValidationError: String?,
    onSubmitClick: () -> Unit,
    myCampaigns: List<AdCampaignEntity>,
    dashboardSummary: AdvertiserDashboardSummary,
    reportPeriod: AdReportPeriod,
    onSelectReportPeriod: (AdReportPeriod) -> Unit,
    onResubmitCampaign: (campaignId: String, newVideoUri: String, newTxnRef: String) -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        onPreferredStartDateChange(fmt.format(Date(millis)))
                    }
                    showDatePicker = false
                }) {
                    Text(adStrings.confirmDateBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(adStrings.cancelDateBtn)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("ads_page_3_upload_promote"),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (lockedPackage != null) {
                item {
                    Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                        LockedPackageNoticeBanner(
                            lockedPackage = lockedPackage,
                            isBn = isBn,
                            adStrings = adStrings,
                            onClearPackage = onClearPackage
                        )
                    }
                }
            }

            if (lockedPackage == null) {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdsSectionBannerHeader(
                            icon = Icons.Filled.Campaign,
                            title = adStrings.adTypeTitle
                        )
                        AdsWhiteSectionCard {
                            if (enabledTypes.isEmpty()) {
                                Text(
                                    text = adStrings.noAdTypesEnabledMsg,
                                    color = TuboxCrimson,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(enabledTypes, key = { it.code }) { t ->
                                        val label = AdTypeOption.fromCode(t.code)?.label(language)
                                            ?: if (isBn) t.nameBn.ifBlank { t.nameEn } else t.nameEn
                                        AdsSelectablePillChip(
                                            selected = selectedAdTypeCode == t.code,
                                            label = label,
                                            onClick = { onSelectAdType(t) },
                                            modifier = Modifier.testTag("ad_type_chip_${t.code}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdsSectionBannerHeader(
                        icon = Icons.Filled.CloudUpload,
                        title = adStrings.adVideoSectionTitle
                    )

                    AdsWhiteSectionCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(AdsCenterPalette.SoftSurface)
                                .drawBehind {
                                    drawRoundRect(
                                        color = AdsCenterPalette.VividPurple.copy(alpha = 0.65f),
                                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                        style = Stroke(
                                            width = 2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                                        )
                                    )
                                }
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(AdsPurpleGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudUpload,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    text = adStrings.uploadDropzoneTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AdsCenterPalette.TextPrimary
                                )
                                Text(
                                    text = adStrings.uploadDropzoneFormats,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AdsCenterPalette.TextSecondary
                                )
                                AdsPurpleGradientCtaButton(
                                    text = adStrings.pickFileBtn,
                                    icon = if (isBannerAd) Icons.Filled.Image else Icons.Filled.FolderOpen,
                                    onClick = onPickMediaClick,
                                    modifier = Modifier.testTag(if (isBannerAd) "ad_pick_banner_btn" else "ad_pick_video_btn")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = adVideoUri,
                            onValueChange = onAdVideoUriChange,
                            label = { Text(adStrings.selectedVideoLabel) },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_video_uri_input")
                        )

                        OutlinedTextField(
                            value = adVideoTitle,
                            onValueChange = onAdVideoTitleChange,
                            label = { Text(adStrings.videoTitleLabel) },
                            leadingIcon = { Icon(Icons.Filled.Title, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_video_title_input")
                        )

                        OutlinedTextField(
                            value = preferredStartDate,
                            onValueChange = onPreferredStartDateChange,
                            label = { Text(adStrings.preferredStartLabel) },
                            leadingIcon = {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DateRange,
                                        contentDescription = adStrings.selectStartDateCd,
                                        tint = AdsCenterPalette.RoyalPurple
                                    )
                                }
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.size(48.dp).testTag("ad_open_date_picker_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.CalendarMonth,
                                        contentDescription = adStrings.selectStartDateCd,
                                        tint = AdsCenterPalette.RoyalPurple
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_preferred_start_input")
                        )

                        if (lockedPackage == null) {
                            Text(
                                text = adStrings.videoDurationTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AdsCenterPalette.TextPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(durationOptions) { sec ->
                                    AdsSelectablePillChip(
                                        selected = selectedDuration == sec,
                                        label = "$sec ${adStrings.secondsUnit}",
                                        onClick = { onSelectDuration(sec) },
                                        modifier = Modifier.testTag("ad_page3_duration_chip_$sec")
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, AdsCenterPalette.CardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(AdsCenterPalette.SoftBlueTint, AdsCenterPalette.HeroLavender)
                                        )
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 96.dp, height = 66.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(AdsPurpleGradient)
                                        .clickable(enabled = adVideoUri.isNotBlank(), onClick = onToggleVideoPreview),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayCircleFilled,
                                        contentDescription = adStrings.previewMediaBtn,
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = adVideoUri.isNotBlank(), onClick = onToggleVideoPreview)
                                            .testTag("ad_preview_toggle_row")
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = AdsCenterPalette.Emerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (showVideoPreview) adStrings.hidePreviewBtn else adStrings.previewMediaBtn,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = AdsCenterPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = AdsCenterPalette.Emerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = adStrings.safePromotionBullet,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AdsCenterPalette.TextPrimary
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                scope.launch { listState.animateScrollToItem(3) }
                                            }
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = AdsCenterPalette.Emerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = adStrings.accurateReportBullet,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AdsCenterPalette.TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        if (showVideoPreview && adVideoUri.isNotBlank()) {
                            if (isBannerAd) {
                                AsyncImage(
                                    model = adVideoUri,
                                    contentDescription = adVideoTitle.ifBlank { adStrings.previewMediaBtn },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                TuboxMedia3Player(
                                    mediaUri = adVideoUri,
                                    autoPlay = false,
                                    modifier = Modifier.fillMaxWidth().height(190.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdsWhiteSectionCard(modifier = Modifier.testTag("ad_payment_section")) {
                        AdsSectionCardTitleRow(Icons.Filled.Payments, adStrings.paymentSectionTitle)

                        Text(
                            text = adStrings.paymentCurrencyTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = AdsCenterPalette.TextPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(enabledCurrencies, key = { "pay_curr_${it.code}" }) { curr ->
                                AdsSelectablePillChip(
                                    selected = selectedCurrency == curr,
                                    label = "${curr.symbol} ${curr.code}",
                                    onClick = { onSelectCurrency(curr) },
                                    modifier = Modifier.testTag("ad_currency_chip_${curr.code}")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdsSelectablePillChip(
                                selected = paymentRegion == AdPaymentRegion.BANGLADESH,
                                label = adStrings.paymentRegionBd,
                                onClick = { onSelectPaymentRegion(AdPaymentRegion.BANGLADESH) },
                                modifier = Modifier.weight(1f).testTag("ad_region_bd")
                            )
                            AdsSelectablePillChip(
                                selected = paymentRegion == AdPaymentRegion.INTERNATIONAL,
                                label = adStrings.paymentRegionIntl,
                                onClick = { onSelectPaymentRegion(AdPaymentRegion.INTERNATIONAL) },
                                modifier = Modifier.weight(1f).testTag("ad_region_intl")
                            )
                        }

                        if (paymentRegion == AdPaymentRegion.BANGLADESH) {
                            if (enabledBdMethods.isEmpty()) {
                                Text(adStrings.noBdPaymentAvailable, color = TuboxCrimson, style = MaterialTheme.typography.bodySmall)
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(enabledBdMethods, key = { it.code }) { m ->
                                        AdsSelectablePillChip(
                                            selected = selectedPaymentMethodCode == m.code,
                                            label = m.label(language),
                                            onClick = { onSelectPaymentMethodCode(m.code) },
                                            modifier = Modifier.testTag("ad_pay_method_${m.code}")
                                        )
                                    }
                                }
                            }
                        } else {
                            if (enabledIntlMethods.isEmpty()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = TuboxCrimson.copy(alpha = 0.08f)),
                                    border = BorderStroke(1.dp, TuboxCrimson),
                                    modifier = Modifier.testTag("ad_no_intl_payment_notice")
                                ) {
                                    Text(
                                        text = adStrings.noIntlPaymentAvailable,
                                        color = TuboxCrimson,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(enabledIntlMethods, key = { it.code }) { m ->
                                        AdsSelectablePillChip(
                                            selected = selectedPaymentMethodCode == m.code,
                                            label = m.brandName,
                                            onClick = { onSelectPaymentMethodCode(m.code) },
                                            modifier = Modifier.testTag("ad_pay_method_${m.code}")
                                        )
                                    }
                                }
                            }
                        }

                        if (paymentAccountDetails.isNotBlank()) {
                            Surface(
                                color = AdsCenterPalette.SoftSurface,
                                border = BorderStroke(1.dp, AdsCenterPalette.CardBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = adStrings.paymentInstructionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AdsCenterPalette.TextSecondary
                                    )
                                    Text(
                                        text = paymentAccountDetails,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AdsCenterPalette.TextPrimary
                                    )
                                    Text(
                                        text = "${adStrings.amountDueLabel}: ${selectedCurrency.formatFromBdt(payableBdt)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AdsCenterPalette.Emerald,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = paymentTxnRef,
                            onValueChange = onPaymentTxnRefChange,
                            label = { Text(adStrings.transactionRefLabel) },
                            leadingIcon = { Icon(Icons.Filled.Receipt, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_txn_ref_input")
                        )

                        FilledTonalButton(
                            onClick = onPickPaymentProofClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ad_pick_proof_btn")
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(adStrings.paymentProofBtn)
                        }

                        OutlinedTextField(
                            value = paymentProofUri,
                            onValueChange = onPaymentProofUriChange,
                            label = { Text(adStrings.paymentProofLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_proof_uri_input")
                        )

                        if (paymentProofUri.isNotBlank()) {
                            AsyncImage(
                                model = paymentProofUri,
                                contentDescription = adStrings.paymentProofLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }

                        if (!submitValidationError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TuboxCrimson.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, TuboxCrimson),
                                modifier = Modifier.testTag("ad_page3_error_banner")
                            ) {
                                Text(
                                    text = submitValidationError,
                                    color = TuboxCrimson,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        AdsPurpleGradientCtaButton(
                            text = adStrings.submitAndPromoteCta,
                            icon = Icons.AutoMirrored.Filled.Send,
                            enabled = selectedPaymentMethodCode.isNotBlank(),
                            onClick = onSubmitClick,
                            modifier = Modifier.testTag("ad_submit_btn")
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxWidth()
                        .testTag("advertiser_dashboard_tab"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdsSectionBannerHeader(
                        icon = Icons.Filled.Assessment,
                        title = "${adStrings.myCampaignsDashboardTitle} (${myCampaigns.size})"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard(
                                adStrings.metricImpressions,
                                "${dashboardSummary.totalImpressions}",
                                icon = Icons.Filled.Visibility,
                                accentColor = AdsCenterPalette.RoyalPurple,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                adStrings.metricCompleted,
                                "${dashboardSummary.completedViews}",
                                icon = Icons.Filled.CheckCircle,
                                accentColor = AdsCenterPalette.Emerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard(
                                adStrings.metricSkips,
                                "${dashboardSummary.skipsCount}",
                                icon = Icons.Filled.FastForward,
                                accentColor = TuboxAmber,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                adStrings.metricClicks,
                                "${dashboardSummary.clicksCount}",
                                icon = Icons.Filled.TouchApp,
                                accentColor = TuboxLiveCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard(
                                adStrings.metricActiveDaysMin,
                                "${dashboardSummary.activeDaysTotal} ${adStrings.daysUnit} • ${"%.1f".format(dashboardSummary.totalDisplayedMinutes)}m",
                                icon = Icons.Filled.Timer,
                                accentColor = AdsCenterPalette.VividPurple,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                adStrings.metricSpendRemaining,
                                "৳${"%.0f".format(dashboardSummary.totalSpendBdt)} / ৳${"%.0f".format(dashboardSummary.remainingBudgetBdt)}",
                                icon = Icons.Filled.AccountBalanceWallet,
                                accentColor = AdsCenterPalette.Emerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdReportPeriod.entries.forEach { p ->
                            AdsSelectablePillChip(
                                selected = reportPeriod == p,
                                label = p.label(language),
                                onClick = { onSelectReportPeriod(p) },
                                modifier = Modifier.testTag("ad_dash_period_${p.code}")
                            )
                        }
                    }

                    if (dashboardSummary.periodBreakdown.isNotEmpty()) {
                        AdsWhiteSectionCard {
                            Text(
                                text = "${reportPeriod.label(language)} ${adStrings.performanceReportSuffix}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AdsCenterPalette.TextPrimary
                            )
                            dashboardSummary.periodBreakdown.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.periodLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${adStrings.statImpShort}: ${row.impressions} • ${adStrings.statCompleteShort}: ${row.completedViews} • ${adStrings.statSkipsShort}: ${row.skips} • ${adStrings.statClickShort}: ${row.clicks}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AdsCenterPalette.TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "৳${"%.0f".format(row.revenueBdt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AdsCenterPalette.Emerald
                                    )
                                }
                            }
                        }
                    }

                    if (myCampaigns.isNotEmpty()) {
                        val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
                        AdsWhiteSectionCard {
                            Text(
                                text = adStrings.paymentHistoryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AdsCenterPalette.TextPrimary
                            )
                            myCampaigns.forEach { camp ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${camp.adVideoTitle} (${camp.paymentMethodCode})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${camp.paymentTransactionRef.ifBlank { "-" }} • ${fmt.format(Date(camp.createdAt))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AdsCenterPalette.TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("৳${"%.0f".format(camp.totalPriceBdt)} (${camp.paymentCurrencyCode})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (camp.paymentVerified) adStrings.paymentVerifiedLabel else adStrings.paymentPendingLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (camp.paymentVerified) AdsCenterPalette.Emerald else TuboxAmber
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (myCampaigns.isEmpty()) {
                        AdsWhiteSectionCard {
                            Text(
                                text = adStrings.noCampaignsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AdsCenterPalette.TextSecondary
                            )
                        }
                    } else {
                        myCampaigns.forEach { camp ->
                            AdvertiserCampaignCard(
                                campaign = camp,
                                lang = language,
                                adStrings = adStrings,
                                onResubmit = onResubmitCampaign
                            )
                        }
                    }
                }
            }
        }
    }
}
