package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Nazr
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.data.UiState
import com.example.reminder.NazrReminderScheduler
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyNazrView
import com.example.util.formatPersianTime

@Composable
fun RemindersScreen(
    uiState: UiState<List<Nazr>>,
    onToggleReminder: (Nazr, Boolean) -> Unit,
    onNazrClick: (Nazr) -> Unit,
    onAddClick: () -> Unit,
    onTestNotificationSent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(NazrReminderScheduler.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
    }

    when (uiState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(uiState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val openNazrs = uiState.data.filter { it.statusEnum != NazrStatus.FULFILLED }
            val activeReminders = openNazrs.filter {
                it.reminderEnabled && it.frequencyEnum != ReminderFrequency.NONE
            }
            val unremindedNazrs = openNazrs.filter {
                !it.reminderEnabled || it.frequencyEnum == ReminderFrequency.NONE
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Permission Banner
                if (!hasPermission) {
                    item(key = "perm_banner") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = "اجازه نمایش اعلان‌ها غیرفعال است",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Text(
                                    text = "برای اینکه نذریار بتواند زمان ادای نذرها را به شما یادآوری کند، مجوز اعلان‌ها را فعال نمایید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Button(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("enable_notifications_button"),
                                ) {
                                    Text("فعال‌سازی اعلان‌ها")
                                }
                            }
                        }
                    }
                } else {
                    item(key = "test_notif_card") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "اعلان‌های یادآوری فعال است",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "یادآورها حتی پس از راه‌اندازی مجدد گوشی حفظ می‌شوند.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        NazrReminderScheduler.showTestNotification(context)
                                        onTestNotificationSent()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("test_notification_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تست")
                                }
                            }
                        }
                    }
                }

                if (openNazrs.isEmpty()) {
                    item(key = "empty_reminders") {
                        EmptyNazrView(
                            title = "نذر فعالی برای یادآوری ندارید",
                            subtitle = "وقتی نذری ثبت کنید و یادآور آن را روشن بگذارید، این‌جا نمایش داده می‌شود.",
                            buttonLabel = "ثبت نذر جدید",
                            onAction = onAddClick,
                        )
                    }
                } else {
                    if (activeReminders.isNotEmpty()) {
                        item(key = "header_active") {
                            Text(
                                text = "یادآورهای فعال",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        items(activeReminders, key = { "active_${it.id}" }) { nazr ->
                            ReminderRowCard(
                                nazr = nazr,
                                onToggle = { enabled ->
                                    if (enabled && !hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    onToggleReminder(nazr, enabled)
                                },
                                onClick = { onNazrClick(nazr) },
                            )
                        }
                    }

                    if (unremindedNazrs.isNotEmpty()) {
                        item(key = "header_inactive") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "سایر نذرهای بدون یادآور",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        items(unremindedNazrs, key = { "inactive_${it.id}" }) { nazr ->
                            ReminderRowCard(
                                nazr = nazr,
                                onToggle = { enabled ->
                                    if (enabled && !hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    onToggleReminder(nazr, enabled)
                                },
                                onClick = { onNazrClick(nazr) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRowCard(
    nazr: Nazr,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val active = nazr.reminderEnabled && nazr.frequencyEnum != ReminderFrequency.NONE
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = if (active) 2.dp else 0.dp,
        shadowElevation = if (active) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryIconBadge(category = nazr.categoryEnum, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nazr.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (active) {
                            "${nazr.frequencyEnum.labelFa} • ساعت ${formatPersianTime(nazr.reminderHour.toInt(), nazr.reminderMinute.toInt())}"
                        } else {
                            "یادآور خاموش است"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = active,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("reminder_switch_${nazr.id}"),
            )
        }
    }
}
