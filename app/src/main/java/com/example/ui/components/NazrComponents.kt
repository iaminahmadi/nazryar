package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConditionType
import com.example.data.Nazr
import com.example.data.NazrCategory
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.ui.theme.StatusActiveBgDark
import com.example.ui.theme.StatusActiveBgLight
import com.example.ui.theme.StatusActiveFgDark
import com.example.ui.theme.StatusActiveFgLight
import com.example.ui.theme.StatusFulfilledBgDark
import com.example.ui.theme.StatusFulfilledBgLight
import com.example.ui.theme.StatusFulfilledFgDark
import com.example.ui.theme.StatusFulfilledFgLight
import com.example.ui.theme.StatusWaitingBgDark
import com.example.ui.theme.StatusWaitingBgLight
import com.example.ui.theme.StatusWaitingFgDark
import com.example.ui.theme.StatusWaitingFgLight
import com.example.util.formatPersianNumber
import com.example.util.formatPersianTime
import com.example.util.relativeDueLabel

@Composable
fun statusColors(status: NazrStatus): Pair<Color, Color> {
    val dark = isSystemInDarkTheme()
    return when (status) {
        NazrStatus.WAITING -> if (dark) StatusWaitingBgDark to StatusWaitingFgDark else StatusWaitingBgLight to StatusWaitingFgLight
        NazrStatus.ACTIVE -> if (dark) StatusActiveBgDark to StatusActiveFgDark else StatusActiveBgLight to StatusActiveFgLight
        NazrStatus.FULFILLED -> if (dark) StatusFulfilledBgDark to StatusFulfilledFgDark else StatusFulfilledBgLight to StatusFulfilledFgLight
    }
}

@Composable
fun StatusPill(
    status: NazrStatus,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = statusColors(status)
    val animatedBg by animateColorAsState(bg, label = "statusBg")
    Surface(
        color = animatedBg,
        shape = RoundedCornerShape(100.dp),
        modifier = modifier,
    ) {
        Text(
            text = status.labelFa,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun CategoryIconBadge(
    category: NazrCategory,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val containerColor = when (category) {
        NazrCategory.PRAYER -> if (dark) Color(0xFF133E3D) else Color(0xFFD6EEEC)
        NazrCategory.CHARITY -> if (dark) Color(0xFF3E3012) else Color(0xFFFAEDD0)
        NazrCategory.FOOD -> if (dark) Color(0xFF3E261B) else Color(0xFFFCE4D8)
        NazrCategory.FASTING -> if (dark) Color(0xFF282D42) else Color(0xFFE0E5F5)
        NazrCategory.QURAN -> if (dark) Color(0xFF153D2C) else Color(0xFFD5F0E2)
        NazrCategory.CUSTOM -> if (dark) Color(0xFF35283E) else Color(0xFFECE0F5)
    }
    val iconColor = when (category) {
        NazrCategory.PRAYER -> if (dark) Color(0xFF7FD6CD) else Color(0xFF0F5C5C)
        NazrCategory.CHARITY -> if (dark) Color(0xFFECC570) else Color(0xFF9C6911)
        NazrCategory.FOOD -> if (dark) Color(0xFFF0AD8D) else Color(0xFFA04B24)
        NazrCategory.FASTING -> if (dark) Color(0xFFAAB8F0) else Color(0xFF3C4D94)
        NazrCategory.QURAN -> if (dark) Color(0xFF7CD6AB) else Color(0xFF196647)
        NazrCategory.CUSTOM -> if (dark) Color(0xFFD2AEE8) else Color(0xFF6B3E8C)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = category.iconFilled,
            contentDescription = category.labelFa,
            tint = iconColor,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun NazrCard(
    nazr: Nazr,
    onClick: () -> Unit,
    onQuickIncrement: () -> Unit,
    onQuickFulfill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (dueLabel, isUrgent) = relativeDueLabel(nazr.dueDateMillis)
    val animatedProgress by animateFloatAsState(
        targetValue = nazr.progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nazrProgress",
    )
    val isFulfilled = nazr.statusEnum == NazrStatus.FULFILLED

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = if (isFulfilled) 0.dp else 1.dp,
        shadowElevation = if (isFulfilled) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("nazr_card_${nazr.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CategoryIconBadge(category = nazr.categoryEnum)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nazr.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isFulfilled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (nazr.intention.isNotBlank()) {
                        Text(
                            text = "نیت: ${nazr.intention}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "${nazr.categoryEnum.labelFa} • ${nazr.conditionEnum.labelFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                StatusPill(status = nazr.statusEnum)
            }

            if (nazr.targetCount > 1L && !isFulfilled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${formatPersianNumber(nazr.completedCount)} از ${formatPersianNumber(nazr.targetCount)} ${nazr.unitLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${formatPersianNumber((animatedProgress * 100).toLong())}٪",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(100.dp)),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (nazr.dueDateMillis > 0L && !isFulfilled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "سررسید",
                                tint = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = dueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (nazr.conditionEnum == ConditionType.CONDITIONAL && nazr.statusEnum == NazrStatus.WAITING) {
                        Text(
                            text = "مشروط به برآورده شدن حاجت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                        )
                    }

                    if (nazr.reminderEnabled && nazr.frequencyEnum != ReminderFrequency.NONE && !isFulfilled) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "یادآور فعال",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = formatPersianTime(nazr.reminderHour.toInt(), nazr.reminderMinute.toInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }

                if (!isFulfilled) {
                    if (nazr.targetCount > 1L) {
                        FilledTonalIconButton(
                            onClick = onQuickIncrement,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("quick_increment_${nazr.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "افزودن یک واحد به پیشرفت نذر",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else if (nazr.statusEnum == NazrStatus.ACTIVE) {
                        FilledTonalIconButton(
                            onClick = onQuickFulfill,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ),
                            modifier = Modifier.testTag("quick_fulfill_${nazr.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "ثبت ادای نذر",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatMiniCard(
    value: Int,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = formatPersianNumber(value.toLong()),
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EmptyNazrView(
    title: String,
    subtitle: String,
    buttonLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xFFFAF7F2).copy(alpha = 0.9f) else Color(0xFFFAF7F2),
            tonalElevation = 1.dp,
            modifier = Modifier.size(164.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_nazr_1797775494672),
                contentDescription = "تصویر فهرست خالی نذرها",
                contentScale = ContentScale.Crop,
                modifier = Modifier.clip(CircleShape),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (buttonLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun CompletionRing(
    progress: Float,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ringProgress",
    )
    val trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val activeColor = MaterialTheme.colorScheme.tertiary
    val percent = (animated * 100f).toLong()

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animated * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${formatPersianNumber(percent)}٪",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "ادا شده",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
