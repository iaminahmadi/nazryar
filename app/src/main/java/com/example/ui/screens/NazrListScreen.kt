package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Nazr
import com.example.data.NazrCategory
import com.example.data.NazrStatus
import com.example.data.UiState
import com.example.ui.ListFilterState
import com.example.ui.NazrSortOption
import com.example.ui.components.EmptyNazrView
import com.example.ui.components.NazrCard
import com.example.util.formatPersianNumber

@Composable
fun NazrListScreen(
    uiState: UiState<List<Nazr>>,
    filterState: ListFilterState,
    onSearchChange: (String) -> Unit,
    onStatusSelect: (NazrStatus?) -> Unit,
    onCategorySelect: (NazrCategory?) -> Unit,
    onSortChange: (NazrSortOption) -> Unit,
    onClearFilters: () -> Unit,
    onNazrClick: (Nazr) -> Unit,
    onQuickIncrement: (Nazr) -> Unit,
    onQuickFulfill: (Nazr) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "جستجو در عنوان، نیت یا یادداشت...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "جستجو",
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "پاک کردن جستجو",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_nazr_input"),
                )

                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("sort_nazr_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "مرتب‌سازی",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        NazrSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (option == filterState.sortOption) "✓ ${option.labelFa}" else option.labelFa,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                onClick = {
                                    onSortChange(option)
                                    sortMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            // Status filter row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "status_all") {
                    FilterChip(
                        selected = filterState.selectedStatus == null,
                        onClick = { onStatusSelect(null) },
                        label = { Text("همه وضعیت‌ها") },
                    )
                }
                items(NazrStatus.entries, key = { it.name }) { status ->
                    FilterChip(
                        selected = filterState.selectedStatus == status,
                        onClick = {
                            onStatusSelect(if (filterState.selectedStatus == status) null else status)
                        },
                        label = { Text(status.labelFa) },
                    )
                }
            }

            // Category filter row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "cat_all") {
                    FilterChip(
                        selected = filterState.selectedCategory == null,
                        onClick = { onCategorySelect(null) },
                        label = { Text("همه دسته‌ها") },
                    )
                }
                items(NazrCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = filterState.selectedCategory == category,
                        onClick = {
                            onCategorySelect(if (filterState.selectedCategory == category) null else category)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = category.iconOutlined,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(category.labelFa) },
                    )
                }
            }
        }

        when (uiState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(uiState.data, filterState) {
                    val q = filterState.searchQuery.trim()
                    val base = uiState.data.filter { nazr ->
                        val matchesQuery = q.isEmpty() ||
                            nazr.title.contains(q, ignoreCase = true) ||
                            nazr.intention.contains(q, ignoreCase = true) ||
                            nazr.notes.contains(q, ignoreCase = true)
                        val matchesStatus = filterState.selectedStatus == null ||
                            nazr.statusEnum == filterState.selectedStatus
                        val matchesCat = filterState.selectedCategory == null ||
                            nazr.categoryEnum == filterState.selectedCategory
                        matchesQuery && matchesStatus && matchesCat
                    }
                    when (filterState.sortOption) {
                        NazrSortOption.NEWEST -> base
                        NazrSortOption.DUE_SOON -> base.sortedBy {
                            if (it.dueDateMillis > 0L) it.dueDateMillis else Long.MAX_VALUE
                        }
                        NazrSortOption.PROGRESS -> base.sortedByDescending { it.progressFraction }
                    }
                }

                if (uiState.data.isEmpty()) {
                    EmptyNazrView(
                        title = "فهرست نذرها خالی است",
                        subtitle = "با ثبت نذرهای خود، هر زمان می‌توانید آن‌ها را جستجو، دسته‌بندی و پیگیری کنید.",
                        buttonLabel = "افزودن نذر جدید",
                        onAction = onAddClick,
                    )
                } else if (filtered.isEmpty()) {
                    EmptyNazrView(
                        title = "موردی یافت نشد",
                        subtitle = "با فیلترها یا عبارت جستجوی فعلی نذری پیدا نشد.",
                        buttonLabel = "پاک کردن فیلترها",
                        onAction = onClearFilters,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "count_label") {
                            Text(
                                text = "${formatPersianNumber(filtered.size.toLong())} نذر یافت شد • مرتب‌سازی: ${filterState.sortOption.labelFa}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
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
}
