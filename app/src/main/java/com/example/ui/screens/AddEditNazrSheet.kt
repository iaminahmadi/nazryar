package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ConditionType
import com.example.data.Nazr
import com.example.data.NazrCategory
import com.example.data.NazrDraft
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.data.defaultNazrTemplates
import com.example.reminder.NazrReminderScheduler
import com.example.util.addDaysToToday
import com.example.util.epochMillisToJalali
import com.example.util.formatPersianTime
import com.example.util.toEnglishDigits

private val unitPresets = listOf("صلوات", "بار", "روز", "پرس", "تومان", "صفحه", "جزء")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditNazrSheet(
    existing: Nazr?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (NazrDraft) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var intention by remember(existing) { mutableStateOf(existing?.intention ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum ?: NazrCategory.PRAYER) }
    var conditionType by remember(existing) { mutableStateOf(existing?.conditionEnum ?: ConditionType.UNCONDITIONAL) }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum ?: NazrStatus.ACTIVE) }
    var targetText by remember(existing) { mutableStateOf((existing?.targetCount ?: 1L).toString()) }
    var unitLabel by remember(existing) { mutableStateOf(existing?.unitLabel ?: category.defaultUnit) }
    var dueDateMillis by remember(existing) { mutableLongStateOf(existing?.dueDateMillis ?: 0L) }
    var reminderEnabled by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: true) }
    var reminderFrequency by remember(existing) {
        mutableStateOf(
            if (existing != null) existing.frequencyEnum.let { if (it == ReminderFrequency.NONE) ReminderFrequency.DAILY else it }
            else ReminderFrequency.DAILY
        )
    }
    var reminderHour by remember(existing) { mutableIntStateOf((existing?.reminderHour ?: 9L).toInt()) }
    var reminderMinute by remember(existing) { mutableIntStateOf((existing?.reminderMinute ?: 0L).toInt()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var showTitleError by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (existing == null) "ثبت نذر جدید" else "ویرایش نذر",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "بستن")
                }
            }

            // Quick templates when creating
            if (existing == null) {
                Text(
                    text = "پیشنهادهای پرکاربرد",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(defaultNazrTemplates, key = { it.title }) { template ->
                        FilterChip(
                            selected = title == template.title,
                            onClick = {
                                title = template.title
                                category = template.category
                                targetText = template.targetCount.toString()
                                unitLabel = template.unitLabel
                                conditionType = template.conditionType
                                status = if (template.conditionType == ConditionType.CONDITIONAL) {
                                    NazrStatus.WAITING
                                } else {
                                    NazrStatus.ACTIVE
                                }
                                reminderFrequency = template.defaultFrequency
                                showTitleError = false
                            },
                            label = { Text(template.title) },
                        )
                    }
                }
            }

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 120) {
                        title = it
                        if (showTitleError && it.isNotBlank()) showTitleError = false
                    }
                },
                label = { Text("عنوان نذر *") },
                placeholder = { Text("مثلاً: ختم صلوات، پخش غذا، پرداخت صدقه...") },
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text("لطفاً عنوان نذر را وارد کنید") }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nazr_title_input"),
            )

            // Intention input
            OutlinedTextField(
                value = intention,
                onValueChange = { if (it.length <= 300) intention = it },
                label = { Text("نیت / حاجت (اختیاری)") },
                placeholder = { Text("مثلاً: سلامتی خانواده، قبولی در آزمون...") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nazr_intention_input"),
            )

            // Category selector
            Text(
                text = "دسته‌بندی نذر",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NazrCategory.entries, key = { it.name }) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            if (existing == null && unitLabel in unitPresets) {
                                unitLabel = cat.defaultUnit
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.iconFilled,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(cat.labelFa) },
                    )
                }
            }

            // Condition Type
            Text(
                text = "نوع نذر",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ConditionType.entries.forEach { cond ->
                    val selected = conditionType == cond
                    Surface(
                        onClick = {
                            conditionType = cond
                            if (existing == null) {
                                status = if (cond == ConditionType.CONDITIONAL) NazrStatus.WAITING else NazrStatus.ACTIVE
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = cond.labelFa,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = cond.descFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Status
            Text(
                text = "وضعیت فعلی",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = if (existing == null) {
                    listOf(NazrStatus.ACTIVE, NazrStatus.WAITING)
                } else {
                    NazrStatus.entries
                }
                items(options, key = { it.name }) { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.labelFa) },
                    )
                }
            }

            // Target Count & Unit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("تعداد / مقدار") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { if (it.length <= 30) unitLabel = it },
                    label = { Text("واحد") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(unitPresets, key = { it }) { preset ->
                    FilterChip(
                        selected = unitLabel == preset,
                        onClick = { unitLabel = preset },
                        label = { Text(preset) },
                    )
                }
            }

            // Due Date Quick Selection
            Text(
                text = "سررسید انجام (اختیاری)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            val dateOptions = listOf(
                0L to "بدون سررسید",
                addDaysToToday(1) to "فردا",
                addDaysToToday(7) to "هفته آینده",
                addDaysToToday(30) to "یک ماه آینده",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dateOptions, key = { it.second }) { (millis, label) ->
                    val isSelected = (millis == 0L && dueDateMillis == 0L) ||
                        (millis > 0L && dueDateMillis > 0L &&
                            epochMillisToJalali(millis) == epochMillisToJalali(dueDateMillis))
                    FilterChip(
                        selected = isSelected,
                        onClick = { dueDateMillis = millis },
                        label = { Text(label) },
                    )
                }
            }
            if (dueDateMillis > 0L) {
                Text(
                    text = "تاریخ انتخاب‌شده: ${epochMillisToJalali(dueDateMillis).formattedLong()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Reminder Configuration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "یادآور منظم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "ارسال اعلان در زمان دلخواه تا نذر فراموش نشود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { enabled ->
                        reminderEnabled = enabled
                        if (enabled &&
                            !NazrReminderScheduler.hasNotificationPermission(context) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier.testTag("sheet_reminder_switch"),
                )
            }

            if (reminderEnabled) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val freqs = listOf(ReminderFrequency.DAILY, ReminderFrequency.WEEKLY, ReminderFrequency.MONTHLY)
                    items(freqs, key = { it.name }) { freq ->
                        FilterChip(
                            selected = reminderFrequency == freq,
                            onClick = { reminderFrequency = freq },
                            label = { Text(freq.labelFa) },
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_reminder_time_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ساعت یادآوری: ${formatPersianTime(reminderHour, reminderMinute)}")
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 600) notes = it },
                label = { Text("یادداشت تکمیلی (اختیاری)") },
                placeholder = { Text("جزئیات مکان، نحوه ادا یا هر نکته دیگری...") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        showTitleError = true
                        return@Button
                    }
                    val target = (toEnglishDigits(targetText).trim().toLongOrNull() ?: 1L)
                        .coerceIn(1L, 1_000_000_000L)
                    val completed = when {
                        status == NazrStatus.FULFILLED -> target
                        existing != null -> existing.completedCount.coerceIn(0L, target)
                        else -> 0L
                    }
                    val draft = NazrDraft(
                        title = trimmed,
                        intention = intention.trim(),
                        category = category,
                        status = status,
                        conditionType = conditionType,
                        targetCount = target,
                        completedCount = completed,
                        unitLabel = unitLabel.trim().ifEmpty { "بار" },
                        reminderEnabled = reminderEnabled,
                        reminderFrequency = if (reminderEnabled) reminderFrequency else ReminderFrequency.NONE,
                        reminderHour = reminderHour,
                        reminderMinute = reminderMinute,
                        dueDateMillis = dueDateMillis,
                        vowDateMillis = existing?.vowDateMillis?.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        notes = notes.trim(),
                    )
                    onSave(draft)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_nazr_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (existing == null) "ثبت نذر" else "ذخیره تغییرات",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("انتخاب ساعت یادآوری") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reminderHour = timePickerState.hour
                        reminderMinute = timePickerState.minute
                        showTimePicker = false
                    }
                ) {
                    Text("تأیید")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("انصراف")
                }
            },
        )
    }
}
