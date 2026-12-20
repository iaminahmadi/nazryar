package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Nazr
import com.example.data.NazrRepository
import com.example.data.ReminderFrequency
import com.example.data.UiState
import com.example.reminder.NazrReminderScheduler
import com.example.ui.NazrViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.AddEditNazrSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NazrDetailScreen
import com.example.ui.screens.NazrListScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.theme.NazrYarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NazrReminderScheduler.ensureNotificationChannel(this)
        setContent {
            NazrYarTheme {
                AppRoot()
            }
        }
    }
}

private enum class MainTab(
    val titleFa: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("خانه", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    LIST("نذرها", Icons.Rounded.ListAlt, Icons.Outlined.ListAlt, "nav_list"),
    REMINDERS("یادآورها", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_reminders"),
    PROFILE("پروفایل", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

@Composable
private fun AppRoot() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedNazrApp(
                currentUserId = uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedNazrApp(
    currentUserId: String,
    displayName: String,
    email: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NazrViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NazrViewModel(NazrRepository(db), currentUserId)
            }
        },
    )

    val nazrsState by viewModel.nazrsState.collectAsStateWithLifecycle()
    val homeFilter by viewModel.homeFilter.collectAsStateWithLifecycle()
    val listFilter by viewModel.listFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var selectedNazrId by remember { mutableStateOf<String?>(null) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingNazr by remember { mutableStateOf<Nazr?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Keep local AlarmManager reminders synchronized with latest Firestore snapshot
    LaunchedEffect(nazrsState) {
        val data = (nazrsState as? UiState.Success)?.data ?: return@LaunchedEffect
        NazrReminderScheduler.syncReminders(context, data)
    }

    val selectedNazr = remember(nazrsState, selectedNazrId) {
        val id = selectedNazrId ?: return@remember null
        (nazrsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
    }

    // If the currently viewed Nazr was deleted remotely, return to tab list
    LaunchedEffect(selectedNazrId, nazrsState) {
        if (selectedNazrId != null && nazrsState is UiState.Success && selectedNazr == null) {
            selectedNazrId = null
        }
    }

    if (selectedNazr != null) {
        NazrDetailScreen(
            nazr = selectedNazr,
            onBack = { selectedNazrId = null },
            onEdit = {
                editingNazr = selectedNazr
                showAddEditSheet = true
            },
            onDelete = {
                val idToDelete = selectedNazr.id
                viewModel.deleteNazr(idToDelete) {
                    NazrReminderScheduler.cancelReminder(context, idToDelete)
                    selectedNazrId = null
                }
            },
            onIncrement = { delta ->
                viewModel.incrementProgress(selectedNazr, delta) { updated ->
                    NazrReminderScheduler.scheduleNazr(context, updated)
                }
            },
            onSetExactCount = { count ->
                viewModel.setExactProgress(selectedNazr, count) { updated ->
                    NazrReminderScheduler.scheduleNazr(context, updated)
                }
            },
            onMarkFulfilled = {
                viewModel.markFulfilled(selectedNazr) { updated ->
                    NazrReminderScheduler.cancelReminder(context, updated.id)
                }
            },
            onActivateConditional = {
                viewModel.activateConditionalNazr(selectedNazr) { updated ->
                    NazrReminderScheduler.scheduleNazr(context, updated)
                }
            },
            onReopen = {
                viewModel.reopenNazr(selectedNazr) { updated ->
                    NazrReminderScheduler.scheduleNazr(context, updated)
                }
            },
            onToggleReminder = { enabled ->
                val freq = if (enabled && selectedNazr.frequencyEnum == ReminderFrequency.NONE) {
                    ReminderFrequency.DAILY
                } else {
                    selectedNazr.frequencyEnum
                }
                viewModel.updateReminder(
                    nazr = selectedNazr,
                    enabled = enabled,
                    frequency = freq,
                    hour = selectedNazr.reminderHour.toInt(),
                    minute = selectedNazr.reminderMinute.toInt(),
                ) { updated ->
                    NazrReminderScheduler.scheduleNazr(context, updated)
                }
            },
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = when (activeTab) {
                                    MainTab.HOME -> stringResource(R.string.app_name)
                                    MainTab.LIST -> "فهرست نذرها"
                                    MainTab.REMINDERS -> "مدیریت یادآورها"
                                    MainTab.PROFILE -> "پروفایل و گزارش"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (activeTab == MainTab.HOME || activeTab == MainTab.LIST) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingNazr = null
                                showAddEditSheet = true
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "افزودن نذر جدید",
                                )
                            },
                            text = { Text(stringResource(R.string.action_add_nazr)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("add_nazr_fab"),
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.titleFa,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.titleFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            MainTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.titleFa,
                                        )
                                    },
                                    label = { Text(tab.titleFa) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    when (activeTab) {
                        MainTab.HOME -> HomeScreen(
                            uiState = nazrsState,
                            displayName = displayName,
                            activeFilter = homeFilter,
                            onFilterSelected = viewModel::setHomeFilter,
                            onNazrClick = { selectedNazrId = it.id },
                            onQuickIncrement = { nazr ->
                                viewModel.incrementProgress(nazr, 1L) { updated ->
                                    NazrReminderScheduler.scheduleNazr(context, updated)
                                }
                            },
                            onQuickFulfill = { nazr ->
                                viewModel.markFulfilled(nazr) { updated ->
                                    NazrReminderScheduler.cancelReminder(context, updated.id)
                                }
                            },
                            onAddClick = {
                                editingNazr = null
                                showAddEditSheet = true
                            },
                            onOpenReminders = { activeTab = MainTab.REMINDERS },
                        )

                        MainTab.LIST -> NazrListScreen(
                            uiState = nazrsState,
                            filterState = listFilter,
                            onSearchChange = viewModel::updateSearchQuery,
                            onStatusSelect = viewModel::selectStatusFilter,
                            onCategorySelect = viewModel::selectCategoryFilter,
                            onSortChange = viewModel::setSortOption,
                            onClearFilters = viewModel::clearListFilters,
                            onNazrClick = { selectedNazrId = it.id },
                            onQuickIncrement = { nazr ->
                                viewModel.incrementProgress(nazr, 1L) { updated ->
                                    NazrReminderScheduler.scheduleNazr(context, updated)
                                }
                            },
                            onQuickFulfill = { nazr ->
                                viewModel.markFulfilled(nazr) { updated ->
                                    NazrReminderScheduler.cancelReminder(context, updated.id)
                                }
                            },
                            onAddClick = {
                                editingNazr = null
                                showAddEditSheet = true
                            },
                        )

                        MainTab.REMINDERS -> RemindersScreen(
                            uiState = nazrsState,
                            onToggleReminder = { nazr, enabled ->
                                val freq = if (enabled && nazr.frequencyEnum == ReminderFrequency.NONE) {
                                    ReminderFrequency.DAILY
                                } else {
                                    nazr.frequencyEnum
                                }
                                viewModel.updateReminder(
                                    nazr = nazr,
                                    enabled = enabled,
                                    frequency = freq,
                                    hour = nazr.reminderHour.toInt(),
                                    minute = nazr.reminderMinute.toInt(),
                                ) { updated ->
                                    NazrReminderScheduler.scheduleNazr(context, updated)
                                }
                            },
                            onNazrClick = { selectedNazrId = it.id },
                            onAddClick = {
                                editingNazr = null
                                showAddEditSheet = true
                            },
                            onTestNotificationSent = {
                                // Handled gracefully by the notification shade
                            },
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            displayName = displayName,
                            email = email,
                            uiState = nazrsState,
                            onSignOutClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = {
                                        NazrReminderScheduler.cancelAllReminders(context)
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddEditSheet) {
        AddEditNazrSheet(
            existing = editingNazr,
            isSaving = isSaving,
            onDismiss = {
                showAddEditSheet = false
                editingNazr = null
            },
            onSave = { draft ->
                viewModel.saveNazr(
                    existing = editingNazr,
                    draft = draft,
                    onSaved = { saved ->
                        NazrReminderScheduler.scheduleNazr(context, saved)
                        showAddEditSheet = false
                        editingNazr = null
                    },
                )
            },
        )
    }
}
