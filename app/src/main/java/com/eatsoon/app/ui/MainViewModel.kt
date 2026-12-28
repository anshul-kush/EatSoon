package com.eatsoon.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eatsoon.app.EatSoonApp
import com.eatsoon.app.data.backup.ImportMode
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.data.preferences.ExpiryInputMode
import com.eatsoon.app.data.preferences.HeaderLayoutMode
import com.eatsoon.app.data.preferences.UserSettings
import com.eatsoon.app.data.repository.UndoAction
import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.notifications.ScheduleManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

enum class MainNavDestination { PANTRY, HISTORY, SETTINGS }

data class EntrySheetState(
    val isOpen: Boolean = false,
    val editId: String? = null,
    val name: String = "",
    val mmYyText: String = "",
    val mmYyError: String? = null,
    val pickerYear: Int = YearMonth.now().year,
    val pickerMonth: Int = YearMonth.now().monthValue,
    val storageTag: String = "Pantry",
    val quantity: Int = 1,
    val notes: String = "",
    val savedFlash: String? = null,
    val suggestions: List<ProductEntity> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EatSoonApp
    private val repository = app.repository
    private val settingsStore = app.settingsStore
    private val backupManager = app.backupManager

    val activeItems: StateFlow<List<InventoryItemWithProduct>> =
        repository.activeItemsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val historyItems: StateFlow<List<InventoryItemWithProduct>> =
        repository.historyItemsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val products: StateFlow<List<ProductEntity>> =
        repository.productsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<UserSettings> =
        settingsStore.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val _currentNav = MutableStateFlow(MainNavDestination.PANTRY)
    val currentNav: StateFlow<MainNavDestination> = _currentNav.asStateFlow()

    private val _selectedBucket = MutableStateFlow(ExpiryBucket.THIS_MONTH)
    val selectedBucket: StateFlow<ExpiryBucket> = _selectedBucket.asStateFlow()

    private val _storageFilter = MutableStateFlow("All")
    val storageFilter: StateFlow<String> = _storageFilter.asStateFlow()

    private val _entrySheet = MutableStateFlow(EntrySheetState())
    val entrySheet: StateFlow<EntrySheetState> = _entrySheet.asStateFlow()

    private val _isScannerOpen = MutableStateFlow(false)
    val isScannerOpen: StateFlow<Boolean> = _isScannerOpen.asStateFlow()

    private val _undoAction = MutableStateFlow<UndoAction?>(null)
    val undoAction: StateFlow<UndoAction?> = _undoAction.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var undoTimerJob: Job? = null
    private var bannerTimerJob: Job? = null
    private var hasAutoSelectedInitialBucket = false

    init {
        viewModelScope.launch {
            activeItems.collect { items ->
                if (!hasAutoSelectedInitialBucket && items.isNotEmpty()) {
                    hasAutoSelectedInitialBucket = true
                    val now = YearMonth.now()
                    val buckets = items.map { ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, now) }.toSet()
                    _selectedBucket.value = when {
                        ExpiryBucket.THIS_MONTH in buckets -> ExpiryBucket.THIS_MONTH
                        ExpiryBucket.NEXT_MONTH in buckets -> ExpiryBucket.NEXT_MONTH
                        ExpiryBucket.EXPIRED in buckets -> ExpiryBucket.EXPIRED
                        else -> ExpiryBucket.SAFE
                    }
                }
            }
        }
    }

    fun selectNav(dest: MainNavDestination) {
        _currentNav.value = dest
    }

    fun selectBucket(bucket: ExpiryBucket) {
        _selectedBucket.value = bucket
    }

    fun openFromNotification(bucketName: String?) {
        val bucket = bucketName?.let { runCatching { ExpiryBucket.valueOf(it) }.getOrNull() } ?: return
        hasAutoSelectedInitialBucket = true
        _currentNav.value = MainNavDestination.PANTRY
        _selectedBucket.value = bucket
    }

    fun selectStorageFilter(storage: String) {
        _storageFilter.value = storage
    }

    fun openAddSheet(prefillName: String = "", prefillStorage: String? = null) {
        val defaultMonth = YearMonth.now().plusMonths(1)
        val keepStorage = prefillStorage ?: _entrySheet.value.storageTag.ifBlank { "Pantry" }
        _entrySheet.value = EntrySheetState(
            isOpen = true,
            name = prefillName,
            pickerYear = defaultMonth.year,
            pickerMonth = defaultMonth.monthValue,
            mmYyText = "",
            storageTag = keepStorage,
            quantity = 1,
            notes = ""
        )
    }

    fun openEditSheet(item: InventoryItemWithProduct) {
        _entrySheet.value = EntrySheetState(
            isOpen = true,
            editId = item.id,
            name = item.displayName,
            pickerYear = item.expiryYear,
            pickerMonth = item.expiryMonth,
            mmYyText = ExpiryCalculator.formatMMYY(item.expiryYear, item.expiryMonth),
            storageTag = item.storageTag ?: "None",
            quantity = item.quantity,
            notes = item.notes
        )
    }

    fun closeEntrySheet() {
        _entrySheet.value = _entrySheet.value.copy(isOpen = false, savedFlash = null, mmYyError = null)
    }

    fun updateEntryName(raw: String) {
        _entrySheet.value = _entrySheet.value.copy(name = raw, savedFlash = null)
        viewModelScope.launch {
            val matches = if (raw.trim().length >= 1) {
                repository.searchProductSuggestions(raw).filter {
                    !it.displayName.equals(raw.trim(), ignoreCase = true)
                }
            } else {
                emptyList()
            }
            _entrySheet.value = _entrySheet.value.copy(suggestions = matches)
        }
    }

    fun applySuggestion(product: ProductEntity) {
        _entrySheet.value = _entrySheet.value.copy(
            name = product.displayName,
            storageTag = product.defaultStorage ?: _entrySheet.value.storageTag,
            suggestions = emptyList()
        )
    }

    fun updateEntryMmYy(raw: String) {
        val masked = ExpiryCalculator.formatMmYyInputMask(raw)
        val parsed = if (masked.length == 5) ExpiryCalculator.parseMMYY(masked) else null
        val error = if (masked.length == 5 && parsed == null) {
            "Enter a valid month between 01 and 12."
        } else {
            null
        }
        _entrySheet.value = _entrySheet.value.copy(
            mmYyText = masked,
            mmYyError = error,
            pickerYear = parsed?.first ?: _entrySheet.value.pickerYear,
            pickerMonth = parsed?.second ?: _entrySheet.value.pickerMonth
        )
    }

    fun updateEntryPicker(year: Int, month: Int) {
        _entrySheet.value = _entrySheet.value.copy(
            pickerYear = year,
            pickerMonth = month,
            mmYyText = ExpiryCalculator.formatMMYY(year, month),
            mmYyError = null
        )
    }

    fun toggleExpiryInputMode() {
        val currentMode = settings.value.expiryInputMode
        val sh = _entrySheet.value
        val nextMode = if (currentMode == ExpiryInputMode.KEYBOARD) {
            val parsed = ExpiryCalculator.parseMMYY(sh.mmYyText)
            if (parsed != null) {
                _entrySheet.value = sh.copy(pickerYear = parsed.first, pickerMonth = parsed.second, mmYyError = null)
            }
            ExpiryInputMode.PICKER
        } else {
            _entrySheet.value = sh.copy(
                mmYyText = ExpiryCalculator.formatMMYY(sh.pickerYear, sh.pickerMonth),
                mmYyError = null
            )
            ExpiryInputMode.KEYBOARD
        }
        viewModelScope.launch { settingsStore.setExpiryInputMode(nextMode) }
    }

    fun setPreferredExpiryInputMode(mode: ExpiryInputMode) {
        viewModelScope.launch { settingsStore.setExpiryInputMode(mode) }
    }

    fun setHeaderLayoutMode(mode: HeaderLayoutMode) {
        viewModelScope.launch { settingsStore.setHeaderLayoutMode(mode) }
    }

    fun updateEntryStorage(tag: String) {
        _entrySheet.value = _entrySheet.value.copy(storageTag = tag)
    }

    fun incrementEntryQty() {
        _entrySheet.value = _entrySheet.value.copy(quantity = _entrySheet.value.quantity + 1)
    }

    fun decrementEntryQty() {
        val q = _entrySheet.value.quantity
        if (q > 1) _entrySheet.value = _entrySheet.value.copy(quantity = q - 1)
    }

    fun updateEntryNotes(notes: String) {
        _entrySheet.value = _entrySheet.value.copy(notes = notes)
    }

    fun openScanner() {
        _isScannerOpen.value = true
    }

    fun closeScanner() {
        _isScannerOpen.value = false
    }

    fun applyScannedDate(year: Int, month: Int) {
        _entrySheet.value = _entrySheet.value.copy(
            pickerYear = year,
            pickerMonth = month,
            mmYyText = ExpiryCalculator.formatMMYY(year, month),
            mmYyError = null
        )
        _isScannerOpen.value = false
    }

    fun saveEntry(addAnother: Boolean) {
        val sh = _entrySheet.value
        val name = sh.name.trim()
        if (name.isEmpty()) {
            _entrySheet.value = sh.copy(mmYyError = "Enter a product name.")
            return
        }

        val mode = settings.value.expiryInputMode
        val (year, month) = if (mode == ExpiryInputMode.KEYBOARD) {
            ExpiryCalculator.parseMMYY(sh.mmYyText) ?: run {
                _entrySheet.value = sh.copy(mmYyError = "Enter expiry as MM/YY (month 01–12).")
                return
            }
        } else {
            sh.pickerYear to sh.pickerMonth
        }

        viewModelScope.launch {
            repository.saveItem(
                editId = sh.editId,
                rawName = name,
                expiryYear = year,
                expiryMonth = month,
                quantity = sh.quantity,
                storageTag = sh.storageTag,
                notes = sh.notes
            )
            val targetBucket = ExpiryCalculator.classify(year, month)
            _selectedBucket.value = targetBucket
            _currentNav.value = MainNavDestination.PANTRY

            if (addAnother) {
                val formatted = ExpiryCalculator.formatMMYY(year, month)
                _entrySheet.value = sh.copy(
                    editId = null,
                    name = "",
                    mmYyText = "",
                    mmYyError = null,
                    quantity = 1,
                    notes = "",
                    suggestions = emptyList(),
                    savedFlash = "Saved $name ($formatted) — add next item"
                )
            } else {
                closeEntrySheet()
            }
        }
    }

    fun consumeOne(item: InventoryItemWithProduct) {
        viewModelScope.launch {
            val undo = repository.consumeOne(item.id, item.displayName)
            if (undo != null) showUndo(undo)
        }
    }

    fun consumeAll(itemId: String, displayName: String) {
        viewModelScope.launch {
            val undo = repository.consumeAll(itemId, displayName)
            if (undo != null) showUndo(undo)
            if (_entrySheet.value.editId == itemId) closeEntrySheet()
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteItem(itemId)
            if (_entrySheet.value.editId == itemId) closeEntrySheet()
            showBanner("Item deleted")
        }
    }

    fun undoLastAction() {
        val action = _undoAction.value ?: return
        _undoAction.value = null
        undoTimerJob?.cancel()
        viewModelScope.launch {
            repository.restore(action.previousState)
        }
    }

    fun toggleWeeklyDigest(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setWeeklyDigestEnabled(enabled)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
        }
    }

    fun updateWeeklyDigestSchedule(dayOfWeek: Int, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setWeeklyDigestSchedule(dayOfWeek, hour, minute)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
        }
    }

    fun toggleSameMonthEscalation(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setSameMonthEscalationEnabled(enabled)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
        }
    }

    fun updateEscalationDay(dayOfWeek: Int) {
        viewModelScope.launch {
            settingsStore.setEscalationDay(dayOfWeek)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
        }
    }

    fun renameProduct(productId: String, newName: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            repository.renameProduct(productId, newName)
                .onFailure { onError(it.message ?: "Could not rename product.") }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch { repository.deleteProduct(productId) }
    }

    suspend fun exportBackupJson(): String = backupManager.exportToJson()

    fun importBackupJson(rawJson: String, mode: ImportMode) {
        viewModelScope.launch {
            runCatching { backupManager.importFromJson(rawJson, mode) }
                .onSuccess { summary ->
                    ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
                    showBanner("Imported ${summary.itemsImported} items & ${summary.productsImported} products")
                }
                .onFailure { e ->
                    showBanner("Import failed: ${e.message ?: "Invalid JSON"}")
                }
        }
    }

    fun showBanner(message: String) {
        _bannerMessage.value = message
        bannerTimerJob?.cancel()
        bannerTimerJob = viewModelScope.launch {
            delay(3_200L)
            _bannerMessage.value = null
        }
    }

    private fun showUndo(action: UndoAction) {
        _undoAction.value = action
        undoTimerJob?.cancel()
        undoTimerJob = viewModelScope.launch {
            delay(5_000L)
            _undoAction.value = null
        }
    }
}
