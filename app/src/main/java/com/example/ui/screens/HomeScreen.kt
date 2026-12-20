package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Nazr
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.data.UiState
import com.example.ui.HomeQuickFilter
import com.example.ui.components.EmptyNazrView
import com.example.ui.components.NazrCard
import com.example.ui.components.StatMiniCard
import com.example.util.formatFullPersianDate
import com.example.util.getPersianGreeting

@Composable
fun HomeScreen(
    uiState: UiState<List<Nazr>>,
    displayName: String,
    activeFilter: HomeQuickFilter,
    onFilterSelected: (HomeQuickFilter) -> Unit,
    onNazrClick: (Nazr) -> Unit,
    onQuickIncrement: (Nazr) -> Unit,
    onQuickFulfill: (Nazr) -> Unit,
    onAddClick: () -> Unit,
    onOpenReminders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayLabel = remember { formatFullPersianDate(System.currentTimeMillis()) }
    val greeting = remember { getPersianGreeting() }
    val shortName = remember(displayName) {
        displayName.trim().split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "همراه عزیز"
    }

    when (uiState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "در حال بارگذاری نذرها...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val allNazrs = uiState.data
            val activeCount = allNazrs.count { it.statusEnum == NazrStatus.ACTIVE }
            val waitingCount = allNazrs.count { it.statusEnum == NazrStatus.WAITING }
            val fulfilledCount = allNazrs.count { it.statusEnum == NazrStatus.FULFILLED }
            val remindedCount = allNazrs.count {
                it.reminderEnabled &&
                    it.frequencyEnum != ReminderFrequency.NONE &&
                    it.statusEnum != NazrStatus.FULFILLED
            }

            val filtered = remember(allNazrs, activeFilter) {
                when (activeFilter) {
                    HomeQuickFilter.ALL -> allNazrs
                    HomeQuickFilter.ACTIVE -> allNazrs.filter { it.statusEnum == NazrStatus.ACTIVE }
                    HomeQuickFilter.WAITING -> allNazrs.filter { it.statusEnum == NazrStatus.WAITING }
                    HomeQuickFilter.REMINDED -> allNazrs.filter {
                        it.reminderEnabled &&
                            it.frequencyEnum != ReminderFrequency.NONE &&
                            it.statusEnum != NazrStatus.FULFILLED
                    }
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Greeting & Stats Card
                item(key = "hero_card") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_nazr_1797775495427),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xDD0B4545),
                                            Color(0xCC0F5C5C),
                                            Color(0xB81E625B),
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$greeting، $shortName",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = todayLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                                if (remindedCount > 0) {
                                    Surface(
                                        onClick = onOpenReminders,
                                        shape = RoundedCornerShape(100.dp),
                                        color = Color(0x33F7E9CE),
                                        modifier = Modifier.testTag("home_reminders_chip"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.NotificationsActive,
                                                contentDescription = "یادآورهای فعال",
                                                tint = Color(0xFFF6D996),
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "یادآورها",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StatMiniCard(
                                    value = activeCount,
                                    label = "در حال انجام",
                                    accentColor = Color(0xFFA7EAE2),
                                    modifier = Modifier.weight(1f),
                                )
                                StatMiniCard(
                                    value = waitingCount,
                                    label = "در انتظار حاجت",
                                    accentColor = Color(0xFFF6D996),
                                    modifier = Modifier.weight(1f),
                                )
                                StatMiniCard(
                                    value = fulfilledCount,
                                    label = "ادا شده",
                                    accentColor = Color(0xFFB4F0D1),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Quick filter chips
                if (allNazrs.isNotEmpty()) {
                    item(key = "quick_filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(HomeQuickFilter.entries, key = { it.name }) { filter ->
                                val selected = filter == activeFilter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onFilterSelected(filter) },
                                    label = {
                                        Text(
                                            text = filter.labelFa,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                if (allNazrs.isEmpty()) {
                    item(key = "empty_all") {
                        EmptyNazrView(
                            title = "هنوز نذری ثبت نکرده‌اید",
                            subtitle = "هر نذری که در دل دارید را با نیت، تعداد و یادآور منظم این‌جا بنویسید تا همیشه در یادتان بماند.",
                            buttonLabel = "ثبت اولین نذر",
                            onAction = onAddClick,
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty_filtered") {
                        EmptyNazrView(
                            title = "نذری در این بخش نیست",
                            subtitle = "فیلتر دیگری را انتخاب کنید یا یک نذر جدید ثبت کنید.",
                            buttonLabel = "نمایش همه نذرها",
                            onAction = { onFilterSelected(HomeQuickFilter.ALL) },
                        )
                    }
                } else {
                    item(key = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when (activeFilter) {
                                    HomeQuickFilter.ALL -> "نذرهای شما"
                                    HomeQuickFilter.ACTIVE -> "نذرهای در حال انجام"
                                    HomeQuickFilter.WAITING -> "در انتظار برآورده شدن حاجت"
                                    HomeQuickFilter.REMINDED -> "نذرهای دارای یادآور"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    items(filtered, key = { it.id }) { nazr ->
                        NazrCard(
                            nazr = nazr,
                            onClick = { onNazrClick(nazr) },
                            onQuickIncrement = { onQuickIncrement(nazr) },
                            onQuickFulfill = { onQuickFulfill(nazr) },
                        )
                    }
                }
            }
        }
    }
}
