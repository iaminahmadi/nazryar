package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Nazr
import com.example.data.NazrCategory
import com.example.data.NazrDraft
import com.example.data.NazrRepository
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.data.UiState
import com.example.data.userFriendlyFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeQuickFilter(val labelFa: String) {
    ALL("همه"),
    ACTIVE("در حال انجام"),
    WAITING("در انتظار حاجت"),
    REMINDED("یادآور دار"),
}

enum class NazrSortOption(val labelFa: String) {
    NEWEST("جدیدترین"),
    DUE_SOON("نزدیک‌ترین سررسید"),
    PROGRESS("بیشترین پیشرفت"),
}

data class ListFilterState(
    val searchQuery: String = "",
    val selectedStatus: NazrStatus? = null,
    val selectedCategory: NazrCategory? = null,
    val sortOption: NazrSortOption = NazrSortOption.NEWEST,
)

class NazrViewModel(
    private val repository: NazrRepository,
    private val currentUserId: String,
) : ViewModel() {

    val nazrsState: StateFlow<UiState<List<Nazr>>> = repository.observeNazrs(currentUserId)
        .map<List<Nazr>, UiState<List<Nazr>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing nazrs", rootError)
            emit(UiState.Error(userFriendlyFirestoreError(rootError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _homeFilter = MutableStateFlow(HomeQuickFilter.ALL)
    val homeFilter: StateFlow<HomeQuickFilter> = _homeFilter.asStateFlow()

    private val _listFilter = MutableStateFlow(ListFilterState())
    val listFilter: StateFlow<ListFilterState> = _listFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setHomeFilter(filter: HomeQuickFilter) {
        _homeFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        _listFilter.value = _listFilter.value.copy(searchQuery = query)
    }

    fun selectStatusFilter(status: NazrStatus?) {
        _listFilter.value = _listFilter.value.copy(selectedStatus = status)
    }

    fun selectCategoryFilter(category: NazrCategory?) {
        _listFilter.value = _listFilter.value.copy(selectedCategory = category)
    }

    fun setSortOption(option: NazrSortOption) {
        _listFilter.value = _listFilter.value.copy(sortOption = option)
    }

    fun clearListFilters() {
        _listFilter.value = ListFilterState()
    }

    fun saveNazr(
        existing: Nazr?,
        draft: NazrDraft,
        onSaved: (Nazr) -> Unit = {},
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val result = if (existing == null) {
                repository.createNazr(draft)
            } else {
                repository.updateNazr(existing, draft)
            }
            _isSaving.value = false
            result.onSuccess { saved ->
                _messages.tryEmit(
                    if (existing == null) "نذر جدید با موفقیت ثبت شد" else "تغییرات نذر ذخیره شد"
                )
                onSaved(saved)
            }.onFailure { err ->
                _messages.tryEmit(userFriendlyFirestoreError(err))
            }
        }
    }

    fun incrementProgress(nazr: Nazr, delta: Long = 1L, onUpdated: (Nazr) -> Unit = {}) {
        val target = nazr.targetCount.coerceAtLeast(1L)
        val nextCount = (nazr.completedCount + delta).coerceIn(0L, target)
        val nextStatus = if (nextCount >= target) NazrStatus.FULFILLED else {
            if (nazr.statusEnum == NazrStatus.WAITING) NazrStatus.ACTIVE else NazrStatus.ACTIVE
        }
        viewModelScope.launch {
            repository.updateProgressAndStatus(nazr, nextCount, nextStatus)
                .onSuccess { updated ->
                    if (nextStatus == NazrStatus.FULFILLED && nazr.statusEnum != NazrStatus.FULFILLED) {
                        _messages.tryEmit("قبول باشد! نذر «${nazr.title}» کامل ادا شد.")
                    }
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _messages.tryEmit(userFriendlyFirestoreError(err))
                }
        }
    }

    fun setExactProgress(nazr: Nazr, count: Long, onUpdated: (Nazr) -> Unit = {}) {
        val target = nazr.targetCount.coerceAtLeast(1L)
        val safeCount = count.coerceIn(0L, target)
        val nextStatus = when {
            safeCount >= target -> NazrStatus.FULFILLED
            nazr.statusEnum == NazrStatus.FULFILLED -> NazrStatus.ACTIVE
            else -> nazr.statusEnum
        }
        viewModelScope.launch {
            repository.updateProgressAndStatus(nazr, safeCount, nextStatus)
                .onSuccess { updated ->
                    _messages.tryEmit(
                        if (nextStatus == NazrStatus.FULFILLED && nazr.statusEnum != NazrStatus.FULFILLED) {
                            "قبول باشد! این نذر کامل ادا شد."
                        } else {
                            "پیشرفت نذر به‌روزرسانی شد."
                        }
                    )
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _messages.tryEmit(userFriendlyFirestoreError(err))
                }
        }
    }

    fun markFulfilled(nazr: Nazr, onUpdated: (Nazr) -> Unit = {}) {
        viewModelScope.launch {
            repository.updateProgressAndStatus(
                nazr = nazr,
                newCompletedCount = nazr.targetCount.coerceAtLeast(1L),
                newStatus = NazrStatus.FULFILLED,
            ).onSuccess { updated ->
                _messages.tryEmit("قبول باشد! نذر «${nazr.title}» به عنوان ادا شده ثبت شد.")
                onUpdated(updated)
            }.onFailure { err ->
                _messages.tryEmit(userFriendlyFirestoreError(err))
            }
        }
    }

    fun activateConditionalNazr(nazr: Nazr, onUpdated: (Nazr) -> Unit = {}) {
        viewModelScope.launch {
            repository.updateProgressAndStatus(
                nazr = nazr,
                newCompletedCount = nazr.completedCount,
                newStatus = NazrStatus.ACTIVE,
            ).onSuccess { updated ->
                _messages.tryEmit("حاجت روا! نذر «${nazr.title}» به بخش در حال انجام منتقل شد.")
                onUpdated(updated)
            }.onFailure { err ->
                _messages.tryEmit(userFriendlyFirestoreError(err))
            }
        }
    }

    fun reopenNazr(nazr: Nazr, onUpdated: (Nazr) -> Unit = {}) {
        val adjustedCount = if (nazr.completedCount >= nazr.targetCount && nazr.targetCount > 1L) {
            nazr.completedCount - 1L
        } else {
            0L
        }
        viewModelScope.launch {
            repository.updateProgressAndStatus(
                nazr = nazr,
                newCompletedCount = adjustedCount,
                newStatus = NazrStatus.ACTIVE,
            ).onSuccess { updated ->
                _messages.tryEmit("نذر دوباره به حالت در حال انجام بازگشت.")
                onUpdated(updated)
            }.onFailure { err ->
                _messages.tryEmit(userFriendlyFirestoreError(err))
            }
        }
    }

    fun updateReminder(
        nazr: Nazr,
        enabled: Boolean,
        frequency: ReminderFrequency,
        hour: Int,
        minute: Int,
        onUpdated: (Nazr) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateReminder(nazr, enabled, frequency, hour, minute)
                .onSuccess { updated ->
                    _messages.tryEmit(
                        if (enabled) "یادآور برای «${nazr.title}» فعال شد" else "یادآور غیرفعال شد"
                    )
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _messages.tryEmit(userFriendlyFirestoreError(err))
                }
        }
    }

    fun deleteNazr(nazrId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNazr(nazrId)
                .onSuccess {
                    _messages.tryEmit("نذر از فهرست حذف شد")
                    onDeleted()
                }
                .onFailure { err ->
                    _messages.tryEmit(userFriendlyFirestoreError(err))
                }
        }
    }

    private companion object {
        const val TAG = "NazrVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
