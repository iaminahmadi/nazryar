package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brightness3
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class NazrCategory(
    val labelFa: String,
    val defaultUnit: String,
    val iconFilled: ImageVector,
    val iconOutlined: ImageVector,
) {
    PRAYER("دعا و ذکر", "صلوات", Icons.Rounded.SelfImprovement, Icons.Outlined.SelfImprovement),
    CHARITY("صدقه و کمک", "تومان", Icons.Rounded.VolunteerActivism, Icons.Outlined.VolunteerActivism),
    FOOD("اطعام و خوراکی", "پرس", Icons.Rounded.Restaurant, Icons.Outlined.Restaurant),
    FASTING("روزه", "روز", Icons.Rounded.Brightness3, Icons.Outlined.Brightness3),
    QURAN("قرآن و زیارت", "صفحه", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    CUSTOM("سایر نذرها", "بار", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome);

    companion object {
        fun fromRaw(raw: String): NazrCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class NazrStatus(val labelFa: String) {
    WAITING("در انتظار حاجت"),
    ACTIVE("در حال انجام"),
    FULFILLED("ادا شده");

    companion object {
        fun fromRaw(raw: String): NazrStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ConditionType(val labelFa: String, val descFa: String) {
    UNCONDITIONAL("مطلق", "بدون شرط؛ برای قربت و شکرگزاری"),
    CONDITIONAL("مشروط", "در صورت برآورده شدن حاجت ادا می‌شود");

    companion object {
        fun fromRaw(raw: String): ConditionType =
            entries.firstOrNull { it.name == raw } ?: UNCONDITIONAL
    }
}

enum class ReminderFrequency(val labelFa: String) {
    NONE("بدون یادآوری"),
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه");

    companion object {
        fun fromRaw(raw: String): ReminderFrequency =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class Nazr(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val intention: String = "",
    val category: String = NazrCategory.PRAYER.name,
    val status: String = NazrStatus.ACTIVE.name,
    val conditionType: String = ConditionType.UNCONDITIONAL.name,
    val targetCount: Long = 1L,
    val completedCount: Long = 0L,
    val unitLabel: String = "بار",
    val reminderEnabled: Boolean = false,
    val reminderFrequency: String = ReminderFrequency.NONE.name,
    val reminderHour: Long = 9L,
    val reminderMinute: Long = 0L,
    val dueDateMillis: Long = 0L,
    val vowDateMillis: Long = 0L,
    val fulfilledDateMillis: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: NazrCategory get() = NazrCategory.fromRaw(category)
    val statusEnum: NazrStatus get() = NazrStatus.fromRaw(status)
    val conditionEnum: ConditionType get() = ConditionType.fromRaw(conditionType)
    val frequencyEnum: ReminderFrequency get() = ReminderFrequency.fromRaw(reminderFrequency)

    val progressFraction: Float
        get() = if (targetCount <= 0L) 0f else (completedCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)

    val remainingCount: Long
        get() = (targetCount - completedCount).coerceAtLeast(0L)
}

data class NazrTemplate(
    val title: String,
    val category: NazrCategory,
    val targetCount: Long,
    val unitLabel: String,
    val conditionType: ConditionType = ConditionType.UNCONDITIONAL,
    val defaultFrequency: ReminderFrequency = ReminderFrequency.DAILY,
)

val defaultNazrTemplates = listOf(
    NazrTemplate("ختم صلوات", NazrCategory.PRAYER, 1000L, "صلوات", ConditionType.UNCONDITIONAL, ReminderFrequency.DAILY),
    NazrTemplate("پرداخت صدقه", NazrCategory.CHARITY, 1L, "بار", ConditionType.UNCONDITIONAL, ReminderFrequency.WEEKLY),
    NazrTemplate("روزه مستحبی", NazrCategory.FASTING, 3L, "روز", ConditionType.CONDITIONAL, ReminderFrequency.WEEKLY),
    NazrTemplate("پخش غذای نذری", NazrCategory.FOOD, 20L, "پرس", ConditionType.CONDITIONAL, ReminderFrequency.MONTHLY),
    NazrTemplate("تلاوت قرآن کریم", NazrCategory.QURAN, 30L, "جزء", ConditionType.UNCONDITIONAL, ReminderFrequency.DAILY),
    NazrTemplate("زیارت عاشورا", NazrCategory.PRAYER, 40L, "روز", ConditionType.UNCONDITIONAL, ReminderFrequency.DAILY),
)
