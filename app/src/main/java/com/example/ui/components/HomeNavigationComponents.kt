package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.data.local.UserEntity
import com.example.model.TuboxRoute
import com.example.ui.theme.BrandVibrantPurple

data class HomeBottomNavEntry(
    val route: String,
    val label: String,
    val testTag: String = "bottom_nav_$route"
)

fun resolveUserInitialLetter(user: UserEntity?): String {
    if (user == null) return "U"
    val source = user.displayName.trim()
        .ifBlank { user.email.trim().substringBefore("@") }
        .ifBlank { user.phoneNumber.trim() }
    val firstChar = source.firstOrNull() ?: return "U"
    return if (firstChar.isLetter()) {
        firstChar.uppercaseChar().toString()
    } else {
        firstChar.toString()
    }
}

@Composable
fun YouDvdBottomNavBar(
    items: List<HomeBottomNavEntry>,
    currentRoute: String,
    currentUser: UserEntity?,
    myChannel: ChannelEntity?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePurple = MaterialTheme.colorScheme.primary
    val inactiveSlate = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("you_dvd_bottom_nav_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val labelFontSize = if (maxWidth < 350.dp) 9.5.sp else 11.sp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isUploadTab = item.route == TuboxRoute.VIDEO_UPLOAD.route
                        val isMyChannelTab = item.route == TuboxRoute.MY_CHANNEL.route
                        val selected = currentRoute == item.route ||
                            (isMyChannelTab && currentRoute.startsWith("channel_page"))
                        val tintColor = when {
                            selected -> activePurple
                            else -> inactiveSlate
                        }
                        val labelText = if (isMyChannelTab) "My Channel" else item.label

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onNavigate(item.route) }
                                .padding(horizontal = 2.dp)
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier.size(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when (item.route) {
                                    TuboxRoute.HOME.route -> {
                                        SlimHomeNavIcon(
                                            selected = selected,
                                            color = tintColor,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                    TuboxRoute.SHORTS.route -> {
                                        SlimShortsNavIcon(
                                            selected = selected,
                                            color = tintColor,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                    TuboxRoute.VIDEO_UPLOAD.route -> {
                                        SlimUploadNavIcon(
                                            circleColor = BrandVibrantPurple,
                                            plusColor = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    TuboxRoute.SUBSCRIPTIONS.route -> {
                                        SlimSubsNavIcon(
                                            selected = selected,
                                            color = tintColor,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                    TuboxRoute.MY_CHANNEL.route -> {
                                        MyChannelBottomNavAvatar(
                                            currentUser = currentUser,
                                            myChannel = myChannel,
                                            selected = selected,
                                            inactiveColor = tintColor,
                                            activeColor = activePurple
                                        )
                                    }
                                }
                            }
                            Text(
                                text = labelText,
                                fontSize = labelFontSize,
                                lineHeight = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) activePurple else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(if (selected) activePurple else Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyChannelBottomNavAvatar(
    currentUser: UserEntity?,
    myChannel: ChannelEntity?,
    selected: Boolean,
    inactiveColor: Color,
    activeColor: Color
) {
    val channelLogoUri = myChannel?.avatarUri?.trim().orEmpty()
    val hasChannelLogo = currentUser != null && myChannel != null && channelLogoUri.isNotBlank()

    when {
        currentUser == null -> {
            // Before sign-in: slim profile icon
            SlimProfileGuestIcon(
                selected = selected,
                color = if (selected) activeColor else inactiveColor,
                modifier = Modifier
                    .size(24.dp)
                    .testTag("bottom_nav_my_channel_guest_icon")
            )
        }
        hasChannelLogo -> {
            // After channel creation + uploaded channel logo: display channel's own logo
            var logoLoadFailed by remember(channelLogoUri) { mutableStateOf(false) }
            if (logoLoadFailed) {
                UserInitialCircle(
                    letter = resolveUserInitialLetter(currentUser),
                    bgColor = activeColor,
                    selected = selected
                )
            } else {
                AsyncImage(
                    model = channelLogoUri,
                    contentDescription = myChannel?.name ?: "My Channel",
                    contentScale = ContentScale.Crop,
                    onError = { logoLoadFailed = true },
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.dp else 1.2.dp,
                            color = if (selected) activeColor else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .testTag("bottom_nav_my_channel_logo")
                )
            }
        }
        else -> {
            // Signed in (no channel logo uploaded yet): first letter of registered user's name
            UserInitialCircle(
                letter = resolveUserInitialLetter(currentUser),
                bgColor = BrandVibrantPurple,
                selected = selected
            )
        }
    }
}

@Composable
private fun UserInitialCircle(
    letter: String,
    bgColor: Color,
    selected: Boolean
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, Color.White, CircleShape)
                } else {
                    Modifier
                }
            )
            .testTag("bottom_nav_my_channel_initial"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SlimHomeNavIcon(
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val housePath = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.12f, h * 0.44f)
            lineTo(w * 0.12f, h * 0.88f)
            lineTo(w * 0.39f, h * 0.88f)
            lineTo(w * 0.39f, h * 0.60f)
            lineTo(w * 0.61f, h * 0.60f)
            lineTo(w * 0.61f, h * 0.88f)
            lineTo(w * 0.88f, h * 0.88f)
            lineTo(w * 0.88f, h * 0.44f)
            close()
        }
        if (selected) {
            drawPath(housePath, color = color, style = Fill)
        } else {
            drawPath(housePath, color = color, style = stroke)
        }
    }
}

@Composable
private fun SlimShortsNavIcon(
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        val pad = strokePx
        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
        val topLeft = Offset(pad, pad)
        val ringStroke = Stroke(width = strokePx, cap = StrokeCap.Round)

        // 4 clean slim dashed arc segments
        val sweeps = listOf(58f to 0f, 58f to 90f, 58f to 180f, 58f to 270f)
        sweeps.forEach { (sweep, start) ->
            drawArc(
                color = color,
                startAngle = start - 74f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = ringStroke
            )
        }

        // Crisp slim play triangle inside
        val cx = size.width * 0.52f
        val cy = size.height * 0.50f
        val r = size.minDimension * 0.20f
        val tri = Path().apply {
            moveTo(cx - r * 0.65f, cy - r * 0.90f)
            lineTo(cx + r * 1.05f, cy)
            lineTo(cx - r * 0.65f, cy + r * 0.90f)
            close()
        }
        drawPath(
            path = tri,
            color = color,
            style = if (selected) Fill else Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun SlimUploadNavIcon(
    circleColor: Color,
    plusColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(color = circleColor)
        val strokePx = 2.0.dp.toPx()
        val arm = size.minDimension * 0.24f
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawLine(
            color = plusColor,
            start = Offset(cx - arm, cy),
            end = Offset(cx + arm, cy),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = plusColor,
            start = Offset(cx, cy - arm),
            end = Offset(cx, cy + arm),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SlimSubsNavIcon(
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Two slim stacked top lines
        drawLine(
            color = color,
            start = Offset(w * 0.26f, h * 0.14f),
            end = Offset(w * 0.74f, h * 0.14f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.17f, h * 0.27f),
            end = Offset(w * 0.83f, h * 0.27f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        // Slim rounded video rectangle
        val boxTop = h * 0.39f
        val boxHeight = h * 0.49f
        val boxLeft = w * 0.10f
        val boxWidth = w * 0.80f
        drawRoundRect(
            color = color,
            topLeft = Offset(boxLeft, boxTop),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = stroke
        )

        // Slim play triangle centered inside rectangle
        val cx = w * 0.52f
        val cy = boxTop + boxHeight / 2f
        val r = h * 0.12f
        val tri = Path().apply {
            moveTo(cx - r * 0.65f, cy - r * 0.85f)
            lineTo(cx + r * 1.0f, cy)
            lineTo(cx - r * 0.65f, cy + r * 0.85f)
            close()
        }
        drawPath(
            path = tri,
            color = color,
            style = if (selected) Fill else Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun SlimProfileGuestIcon(
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Outer circle
        drawCircle(
            color = color,
            radius = (size.minDimension / 2f) - strokePx,
            style = stroke
        )
        // Head circle
        drawCircle(
            color = color,
            radius = size.minDimension * 0.145f,
            center = Offset(w * 0.50f, h * 0.38f),
            style = if (selected) Fill else stroke
        )
        // Shoulders arc
        drawArc(
            color = color,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.25f, h * 0.58f),
            size = Size(w * 0.50f, h * 0.34f),
            style = stroke
        )
    }
}
