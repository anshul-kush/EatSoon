package com.eatsoon.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eatsoon.app.EatSoonApp
import com.eatsoon.app.data.backup.ImportMode
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.data.preferences.ExpiryInputMode
import com.eatsoon.app.data.preferences.HeaderLayoutMode
import com.eatsoon.app.data.preferences.ThemeMode
import com.eatsoon.app.data.preferences.UserSettings
import com.eatsoon.app.data.repository.UndoAction
import com.eatsoon.app.data.updater.UpdateInfo
import com.eatsoon.app.domain.expiry.ExpiryBucket
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.price.PriceAnalytics
import com.eatsoon.app.domain.price.PriceMode
import com.eatsoon.app.domain.price.PriceMoverSort
import com.eatsoon.app.domain.price.PricePeriod
import com.eatsoon.app.notifications.ScheduleManager
import com.eatsoon.app.ui.components.HelpHint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class MainNavDestination { PANTRY, PRICES, HISTORY, SETTINGS }

enum class DateEntryKind { EXPIRY, MFG_PLUS_LIFE }

data class EntrySheetState(
    val isOpen: Boolean = false,
    val editId: String? = null,
    val itemKey: String = "",
    val suggestedKey: String = "",
    val itemKeyError: String? = null,
    val name: String = "",
    val nameError: String? = null,
    val isSaving: Boolean = false,
    val dateEntryKind: DateEntryKind = DateEntryKind.EXPIRY,
    val mmYyText: String = "",
    val mmYyError: String? = null,
    val pickerYear: Int = LocalDate.now().year,
    val pickerMonth: Int = LocalDate.now().monthValue,
    val pickerDay: Int = LocalDate.now().dayOfMonth,
    val mfgMmYyText: String = "",
    val mfgPickerYear: Int = YearMonth.now().year,
    val mfgPickerMonth: Int = YearMonth.now().monthValue,
    val shelfLifeMonthsText: String = "36",
    val storageTag: String = "Pantry",
    val priceText: String = "",
    val priceError: String? = null,
    val priceMode: PriceMode = PriceMode.PER_PACK,
    val packSizeText: String = "",
    val packUnit: String = "kg",
    val storeName: String = "",
    val purchasedDateText: String = ExpiryCalculator.formatDDMMYY(
        LocalDate.now().year, LocalDate.now().monthValue, LocalDate.now().dayOfMonth
    ),
    val purchasedDateError: String? = null,
    val quantity: Int = 1,
    val notes: String = "",
    val savedFlash: String? = null,
    val suggestions: List<ProductEntity> = emptyList()
)

sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data object Checking : UpdateDialogState
    data class UpToDate(val currentVersion: String) : UpdateDialogState
    data class Available(val info: UpdateInfo) : UpdateDialogState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateDialogState
    data class ReadyToInstall(val info: UpdateInfo, val needsPermission: Boolean) : UpdateDialogState
    data class Error(val message: String) : UpdateDialogState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EatSoonApp
    private val repository = app.repository
    private val settingsStore = app.settingsStore
    private val backupManager = app.backupManager
    private val appUpdater = app.appUpdater

    val activeItems: StateFlow<List<InventoryItemWithProduct>> =
        repository.activeItemsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val historyItems: StateFlow<List<InventoryItemWithProduct>> =
        repository.historyItemsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val products: StateFlow<List<ProductEntity>> =
        repository.productsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceEntries: StateFlow<List<PriceEntryWithProduct>> =
        repository.priceEntriesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val knownStores: StateFlow<List<String>> =
        repository.storesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<UserSettings> =
        settingsStore.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val _currentNav = MutableStateFlow(MainNavDestination.PANTRY)
    val currentNav: StateFlow<MainNavDestination> = _currentNav.asStateFlow()

    private val _pricePeriod = MutableStateFlow(PricePeriod.SIX_MONTHS)
    val pricePeriod: StateFlow<PricePeriod> = _pricePeriod.asStateFlow()

    private val _priceSort = MutableStateFlow(PriceMoverSort.RISING)
    val priceSort: StateFlow<PriceMoverSort> = _priceSort.asStateFlow()

    private val _helpHint = MutableStateFlow<HelpHint?>(null)
    val helpHint: StateFlow<HelpHint?> = _helpHint.asStateFlow()

    private var helpTimerJob: Job? = null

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

    private val _updateState = MutableStateFlow<UpdateDialogState>(UpdateDialogState.Hidden)
    val updateState: StateFlow<UpdateDialogState> = _updateState.asStateFlow()

    private var pendingApkFile: java.io.File? = null
    private var undoTimerJob: Job? = null
    private var bannerTimerJob: Job? = null
    private var searchJob: Job? = null
    private var suggestKeyJob: Job? = null
    private var hasAutoSelectedInitialBucket = false

    init {
        viewModelScope.launch {
            activeItems.collect { items ->
                if (!hasAutoSelectedInitialBucket && items.isNotEmpty()) {
                    hasAutoSelectedInitialBucket = true
                    val today = LocalDate.now()
                    val buckets = items.map {
                        ExpiryCalculator.classify(it.expiryYear, it.expiryMonth, it.expiryDay, today)
                    }.toSet()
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

    fun selectPricePeriod(period: PricePeriod) {
        _pricePeriod.value = period
    }

    fun selectPriceSort(sort: PriceMoverSort) {
        _priceSort.value = sort
    }

    fun showHelp(hint: HelpHint) {
        _helpHint.value = hint
        helpTimerJob?.cancel()
        helpTimerJob = viewModelScope.launch {
            delay(4_500L)
            _helpHint.value = null
        }
    }

    fun dismissHelp() {
        helpTimerJob?.cancel()
        _helpHint.value = null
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
        val today = LocalDate.now()
        val defaultDate = today.plusMonths(1)
        val available = settings.value.storageSections
        val candidateStorage = prefillStorage ?: _entrySheet.value.storageTag
        val keepStorage = if (available.any { it.equals(candidateStorage, ignoreCase = true) }) {
            available.first { it.equals(candidateStorage, ignoreCase = true) }
        } else {
            "None"
        }
        val matchedProduct = if (prefillName.isNotBlank()) {
            products.value.find { it.displayName.equals(prefillName.trim(), ignoreCase = true) }
        } else {
            null
        }
        _entrySheet.value = EntrySheetState(
            isOpen = true,
            itemKey = "",
            suggestedKey = "",
            name = prefillName,
            pickerYear = defaultDate.year,
            pickerMonth = defaultDate.monthValue,
            pickerDay = defaultDate.dayOfMonth,
            mmYyText = "",
            storageTag = keepStorage,
            priceText = "",
            priceError = null,
            priceMode = PriceMode.PER_PACK,
            packSizeText = matchedProduct?.defaultPackSize?.let { PriceAnalytics.formatSize(it) } ?: "",
            packUnit = matchedProduct?.defaultUnit ?: "kg",
            storeName = "",
            purchasedDateText = ExpiryCalculator.formatDDMMYY(today.year, today.monthValue, today.dayOfMonth),
            purchasedDateError = null,
            quantity = 1,
            notes = ""
        )
        if (prefillName.isNotBlank()) {
            refreshSuggestedKey(prefillName)
        }
    }

    fun openEditSheet(item: InventoryItemWithProduct) {
        val today = LocalDate.now()
        val fallbackPurchased = ExpiryCalculator.formatDDMMYY(today.year, today.monthValue, today.dayOfMonth)
        _entrySheet.value = EntrySheetState(
            isOpen = true,
            editId = item.id,
            itemKey = item.itemKey,
            suggestedKey = item.itemKey,
            name = item.displayName,
            pickerYear = item.expiryYear,
            pickerMonth = item.expiryMonth,
            pickerDay = item.expiryDay,
            mmYyText = ExpiryCalculator.formatDDMMYY(item.expiryYear, item.expiryMonth, item.expiryDay),
            storageTag = item.storageTag ?: "None",
            priceText = item.price?.let { p ->
                if (p % 1.0 == 0.0) p.toLong().toString() else "%.2f".format(java.util.Locale.US, p)
            } ?: "",
            priceError = null,
            priceMode = PriceMode.PER_PACK,
            packSizeText = "",
            packUnit = "kg",
            storeName = "",
            purchasedDateText = fallbackPurchased,
            purchasedDateError = null,
            quantity = item.quantity,
            notes = item.notes
        )
        viewModelScope.launch {
            val pe = repository.getPriceEntryForItem(item.id)
            if (pe != null && _entrySheet.value.editId == item.id) {
                val pDate = runCatching { LocalDate.parse(pe.purchasedAt.take(10)) }.getOrNull()
                _entrySheet.value = _entrySheet.value.copy(
                    packSizeText = pe.packSize?.let { PriceAnalytics.formatSize(it) } ?: "",
                    packUnit = pe.packUnit ?: _entrySheet.value.packUnit,
                    storeName = pe.storeName ?: "",
                    purchasedDateText = pDate?.let {
                        ExpiryCalculator.formatDDMMYY(it.year, it.monthValue, it.dayOfMonth)
                    } ?: fallbackPurchased
                )
            }
        }
    }

    fun closeEntrySheet() {
        searchJob?.cancel()
        suggestKeyJob?.cancel()
        _entrySheet.value = _entrySheet.value.copy(
            isOpen = false,
            savedFlash = null,
            nameError = null,
            mmYyError = null,
            itemKeyError = null,
            isSaving = false
        )
    }

    fun updateEntryKey(raw: String) {
        _entrySheet.value = _entrySheet.value.copy(itemKey = raw, itemKeyError = null)
    }

    private fun refreshSuggestedKey(name: String) {
        if (_entrySheet.value.editId != null) return
        suggestKeyJob?.cancel()
        suggestKeyJob = viewModelScope.launch {
            val suggestion = if (name.trim().isNotEmpty()) {
                repository.suggestUniqueKey(name)
            } else {
                ""
            }
            if (_entrySheet.value.editId == null && _entrySheet.value.name.trim() == name.trim()) {
                _entrySheet.value = _entrySheet.value.copy(suggestedKey = suggestion)
            }
        }
    }

    fun updateEntryName(raw: String) {
        _entrySheet.value = _entrySheet.value.copy(name = raw, nameError = null, savedFlash = null)
        refreshSuggestedKey(raw)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val matches = if (raw.trim().length >= 1) {
                repository.searchProductSuggestions(raw).filter {
                    !it.displayName.equals(raw.trim(), ignoreCase = true)
                }
            } else {
                emptyList()
            }
            if (_entrySheet.value.name == raw) {
                _entrySheet.value = _entrySheet.value.copy(suggestions = matches)
            }
        }
    }

    fun applySuggestion(product: ProductEntity) {
        searchJob?.cancel()
        val sh = _entrySheet.value
        _entrySheet.value = sh.copy(
            name = product.displayName,
            nameError = null,
            storageTag = product.defaultStorage ?: sh.storageTag,
            packSizeText = if (sh.packSizeText.isBlank()) {
                product.defaultPackSize?.let { PriceAnalytics.formatSize(it) } ?: ""
            } else sh.packSizeText,
            packUnit = if (sh.packSizeText.isBlank() && product.defaultUnit != null) {
                product.defaultUnit
            } else sh.packUnit,
            suggestions = emptyList()
        )
        refreshSuggestedKey(product.displayName)
    }

    fun updateEntryMmYy(raw: String) {
        val sh = _entrySheet.value
        if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
            val masked = ExpiryCalculator.formatMmYyInputMask(raw)
            val parsed = if (masked.length == 5) ExpiryCalculator.parseMMYY(masked) else null
            val error = if (masked.length == 5 && parsed == null) {
                "Enter a valid month between 01 and 12."
            } else {
                null
            }
            _entrySheet.value = sh.copy(
                mfgMmYyText = masked,
                mmYyError = error,
                mfgPickerYear = parsed?.first ?: sh.mfgPickerYear,
                mfgPickerMonth = parsed?.second ?: sh.mfgPickerMonth
            )
        } else {
            val masked = ExpiryCalculator.formatDdMmYyInputMask(raw)
            val parsed = if (masked.length == 8) ExpiryCalculator.parseDDMMYY(masked) else null
            val error = if (masked.length == 8 && parsed == null) {
                "Enter a valid date (DD/MM/YY)."
            } else {
                null
            }
            _entrySheet.value = sh.copy(
                mmYyText = masked,
                mmYyError = error,
                pickerYear = parsed?.year ?: sh.pickerYear,
                pickerMonth = parsed?.monthValue ?: sh.pickerMonth,
                pickerDay = parsed?.dayOfMonth ?: sh.pickerDay
            )
        }
    }

    fun updateEntryPicker(year: Int, month: Int) {
        val sh = _entrySheet.value
        _entrySheet.value = if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
            sh.copy(
                mfgPickerYear = year,
                mfgPickerMonth = month,
                mfgMmYyText = ExpiryCalculator.formatMMYY(year, month),
                mmYyError = null
            )
        } else {
            val clamped = sh.pickerDay.coerceIn(1, ExpiryCalculator.daysInMonth(year, month))
            sh.copy(
                pickerYear = year,
                pickerMonth = month,
                pickerDay = clamped,
                mmYyText = ExpiryCalculator.formatDDMMYY(year, month, clamped),
                mmYyError = null
            )
        }
    }

    fun updateEntryDayPicker(year: Int, month: Int, day: Int) {
        val clamped = day.coerceIn(1, ExpiryCalculator.daysInMonth(year, month))
        _entrySheet.value = _entrySheet.value.copy(
            pickerYear = year,
            pickerMonth = month,
            pickerDay = clamped,
            mmYyText = ExpiryCalculator.formatDDMMYY(year, month, clamped),
            mmYyError = null
        )
    }

    fun setExpiryOffsetDays(daysFromToday: Long) {
        val target = LocalDate.now().plusDays(daysFromToday)
        updateEntryDayPicker(target.year, target.monthValue, target.dayOfMonth)
    }

    fun updateDateEntryKind(kind: DateEntryKind) {
        _entrySheet.value = _entrySheet.value.copy(
            dateEntryKind = kind,
            mmYyError = null
        )
    }

    fun updateShelfLifeMonths(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(3)
        _entrySheet.value = _entrySheet.value.copy(
            shelfLifeMonthsText = digits,
            mmYyError = null
        )
    }

    fun toggleExpiryInputMode() {
        val currentMode = settings.value.expiryInputMode
        val sh = _entrySheet.value
        val nextMode = if (currentMode == ExpiryInputMode.KEYBOARD) {
            if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
                val parsed = ExpiryCalculator.parseMMYY(sh.mfgMmYyText)
                if (parsed != null) {
                    _entrySheet.value = sh.copy(mfgPickerYear = parsed.first, mfgPickerMonth = parsed.second, mmYyError = null)
                }
            } else {
                val parsed = ExpiryCalculator.parseDDMMYY(sh.mmYyText)
                if (parsed != null) {
                    _entrySheet.value = sh.copy(
                        pickerYear = parsed.year,
                        pickerMonth = parsed.monthValue,
                        pickerDay = parsed.dayOfMonth,
                        mmYyError = null
                    )
                }
            }
            ExpiryInputMode.PICKER
        } else {
            if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
                _entrySheet.value = sh.copy(
                    mfgMmYyText = ExpiryCalculator.formatMMYY(sh.mfgPickerYear, sh.mfgPickerMonth),
                    mmYyError = null
                )
            } else {
                _entrySheet.value = sh.copy(
                    mmYyText = ExpiryCalculator.formatDDMMYY(sh.pickerYear, sh.pickerMonth, sh.pickerDay),
                    mmYyError = null
                )
            }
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

    fun setCameraScannerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setCameraScannerEnabled(enabled)
            if (!enabled) _isScannerOpen.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun addStorageSection(rawName: String): String? {
        val cleaned = rawName.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return "Enter a section name."
        if (cleaned.equals("None", ignoreCase = true) || cleaned.equals("All", ignoreCase = true)) {
            return "\"$cleaned\" is reserved."
        }
        val currentPreview = settings.value.storageSections
        if (currentPreview.any { it.equals(cleaned, ignoreCase = true) }) {
            return "\"$cleaned\" already exists."
        }
        viewModelScope.launch {
            // Read freshest persisted list to avoid mutating stale default state.
            val persisted = settingsStore.getCurrent().storageSections
            if (persisted.none { it.equals(cleaned, ignoreCase = true) }) {
                settingsStore.setStorageSections(persisted + cleaned)
            }
        }
        return null
    }

    fun removeStorageSection(section: String) {
        if (_storageFilter.value.equals(section, ignoreCase = true)) {
            _storageFilter.value = "All"
        }
        if (_entrySheet.value.storageTag.equals(section, ignoreCase = true)) {
            _entrySheet.value = _entrySheet.value.copy(storageTag = "None")
        }
        viewModelScope.launch {
            val persisted = settingsStore.getCurrent().storageSections
            if (persisted.size <= 1) return@launch
            val next = persisted.filterNot { it.equals(section, ignoreCase = true) }
            settingsStore.setStorageSections(next)
            repository.clearStorageSection(section)
        }
    }

    fun resetStorageSections() {
        _storageFilter.value = "All"
        viewModelScope.launch {
            settingsStore.setStorageSections(UserSettings.DEFAULT_STORAGE_SECTIONS)
        }
    }

    fun updateEntryStorage(tag: String) {
        _entrySheet.value = _entrySheet.value.copy(storageTag = tag)
    }

    fun updateEntryPrice(raw: String) {
        val filtered = PriceAnalytics.sanitizeDecimal(raw, maxDecimals = 2, maxIntDigits = 8)
        _entrySheet.value = _entrySheet.value.copy(priceText = filtered, priceError = null)
    }

    fun updatePriceMode(mode: PriceMode) {
        _entrySheet.value = _entrySheet.value.copy(priceMode = mode)
    }

    fun updatePackSize(raw: String) {
        val filtered = PriceAnalytics.sanitizeDecimal(raw, maxDecimals = 2, maxIntDigits = 6)
        _entrySheet.value = _entrySheet.value.copy(packSizeText = filtered, priceError = null)
    }

    fun updatePackUnit(unit: String) {
        _entrySheet.value = _entrySheet.value.copy(packUnit = unit)
    }

    fun updateStoreName(raw: String) {
        _entrySheet.value = _entrySheet.value.copy(storeName = raw)
    }

    fun updatePurchasedDate(raw: String) {
        val masked = ExpiryCalculator.formatDdMmYyInputMask(raw)
        val parsed = if (masked.length == 8) ExpiryCalculator.parseDDMMYY(masked) else null
        val err = if (masked.length == 8 && parsed == null) "Enter a valid date (DD/MM/YY)." else null
        _entrySheet.value = _entrySheet.value.copy(purchasedDateText = masked, purchasedDateError = err)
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
        if (!settings.value.cameraScannerEnabled) return
        _isScannerOpen.value = true
    }

    fun closeScanner() {
        _isScannerOpen.value = false
    }

    fun applyScannedDate(year: Int, month: Int) {
        val sh = _entrySheet.value
        _entrySheet.value = if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
            sh.copy(
                mfgPickerYear = year,
                mfgPickerMonth = month,
                mfgMmYyText = ExpiryCalculator.formatMMYY(year, month),
                mmYyError = null
            )
        } else {
            sh.copy(
                pickerYear = year,
                pickerMonth = month,
                pickerDay = 1,
                mmYyText = ExpiryCalculator.formatDDMMYY(year, month, 1),
                mmYyError = null
            )
        }
        _isScannerOpen.value = false
    }

    fun saveEntry(addAnother: Boolean) {
        val sh = _entrySheet.value
        if (sh.isSaving) return
        val name = sh.name.trim()
        if (name.isEmpty()) {
            _entrySheet.value = sh.copy(nameError = "Enter a product name.")
            return
        }

        val mode = settings.value.expiryInputMode
        val year: Int
        val month: Int
        val day: Int
        if (sh.dateEntryKind == DateEntryKind.MFG_PLUS_LIFE) {
            val mfg = if (mode == ExpiryInputMode.KEYBOARD) {
                ExpiryCalculator.parseMMYY(sh.mfgMmYyText) ?: run {
                    _entrySheet.value = sh.copy(mmYyError = "Enter MFG date as MM/YY (month 01–12).")
                    return
                }
            } else {
                sh.mfgPickerYear to sh.mfgPickerMonth
            }
            val months = sh.shelfLifeMonthsText.toIntOrNull()?.takeIf { it > 0 } ?: run {
                _entrySheet.value = sh.copy(mmYyError = "Enter shelf life in months (e.g. 36).")
                return
            }
            val calc = ExpiryCalculator.addMonths(mfg.first, mfg.second, months)
            year = calc.first
            month = calc.second
            day = 1
        } else {
            if (mode == ExpiryInputMode.KEYBOARD) {
                val parsed = ExpiryCalculator.parseDDMMYY(sh.mmYyText) ?: run {
                    _entrySheet.value = sh.copy(mmYyError = "Enter expiry as DD/MM/YY (e.g. 30/12/26).")
                    return
                }
                year = parsed.year
                month = parsed.monthValue
                day = parsed.dayOfMonth
            } else {
                year = sh.pickerYear
                month = sh.pickerMonth
                day = sh.pickerDay.coerceIn(1, ExpiryCalculator.daysInMonth(sh.pickerYear, sh.pickerMonth))
            }
        }

        val trimmedPrice = sh.priceText.trim()
        val parsedRawPrice: Double? = if (trimmedPrice.isEmpty()) {
            null
        } else {
            ExpiryCalculator.parsePriceInput(trimmedPrice) ?: run {
                _entrySheet.value = sh.copy(priceError = "Enter a valid price.")
                return
            }
        }
        val perPackPrice = parsedRawPrice?.takeIf { it > 0.0 }?.let { rawP ->
            if (sh.priceMode == PriceMode.TOTAL) rawP / sh.quantity.coerceAtLeast(1) else rawP
        }

        val trimmedPackSize = sh.packSizeText.trim()
        val parsedPackSize: Double? = if (trimmedPackSize.isEmpty()) {
            null
        } else {
            PriceAnalytics.parsePositiveDecimal(trimmedPackSize) ?: run {
                _entrySheet.value = sh.copy(priceError = "Pack size must be greater than 0.")
                return
            }
        }

        val purchasedLocalDate = ExpiryCalculator.parseDDMMYY(sh.purchasedDateText) ?: run {
            _entrySheet.value = sh.copy(purchasedDateError = "Enter valid Purchased date (DD/MM/YY).")
            return
        }

        _entrySheet.value = sh.copy(
            isSaving = true,
            nameError = null,
            mmYyError = null,
            itemKeyError = null,
            priceError = null,
            purchasedDateError = null
        )
        viewModelScope.launch {
            val result = repository.saveItem(
                editId = sh.editId,
                rawItemKey = sh.itemKey,
                rawName = name,
                expiryYear = year,
                expiryMonth = month,
                expiryDay = day,
                price = perPackPrice,
                quantity = sh.quantity,
                storageTag = sh.storageTag,
                notes = sh.notes,
                packSize = parsedPackSize,
                packUnit = if (parsedPackSize != null) sh.packUnit else null,
                storeName = sh.storeName,
                purchasedAtIso = purchasedLocalDate.toString()
            )
            result.onSuccess { assignedKey ->
                val targetBucket = ExpiryCalculator.classify(year, month, day)
                _selectedBucket.value = targetBucket
                _currentNav.value = MainNavDestination.PANTRY

                if (addAnother) {
                    val formatted = ExpiryCalculator.formatDDMMYY(year, month, day)
                    val priceNote = perPackPrice?.let { " · ${ExpiryCalculator.formatPrice(it)}" } ?: ""
                    _entrySheet.value = sh.copy(
                        editId = null,
                        itemKey = "",
                        suggestedKey = "",
                        itemKeyError = null,
                        name = "",
                        nameError = null,
                        isSaving = false,
                        dateEntryKind = DateEntryKind.EXPIRY,
                        mmYyText = "",
                        mfgMmYyText = "",
                        mmYyError = null,
                        priceText = "",
                        priceError = null,
                        priceMode = PriceMode.PER_PACK,
                        packSizeText = "",
                        purchasedDateError = null,
                        quantity = 1,
                        notes = "",
                        suggestions = emptyList(),
                        savedFlash = "Saved $name [$assignedKey] ($formatted$priceNote) — add next"
                    )
                } else {
                    closeEntrySheet()
                }
            }.onFailure { err ->
                _entrySheet.value = _entrySheet.value.copy(
                    isSaving = false,
                    itemKeyError = err.message ?: "Could not save item."
                )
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
            val allowedSections = settingsStore.getCurrent().storageSections
            repository.restore(action.previousState, allowedSections)
                .onFailure { showBanner(it.message ?: "Could not undo action.") }
        }
    }

    fun toggleDailyAlert(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDailyAlertEnabled(enabled)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
        }
    }

    fun updateDailyAlertTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setDailyAlertTime(hour, minute)
            ScheduleManager.rescheduleAll(app, settingsStore.getCurrent())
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

    fun renameProduct(productId: String, newName: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.renameProduct(productId, newName)
                .onSuccess { onResult(null) }
                .onFailure { onResult(it.message ?: "Could not rename product.") }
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

    fun checkForUpdates() {
        _updateState.value = UpdateDialogState.Checking
        viewModelScope.launch {
            appUpdater.checkLatestRelease()
                .onSuccess { info ->
                    _updateState.value = if (info.isNewer) {
                        UpdateDialogState.Available(info)
                    } else {
                        UpdateDialogState.UpToDate(com.eatsoon.app.BuildConfig.VERSION_NAME)
                    }
                }
                .onFailure { err ->
                    _updateState.value = UpdateDialogState.Error(
                        err.message ?: "Could not reach GitHub releases."
                    )
                }
        }
    }

    fun startUpdateDownload(info: UpdateInfo) {
        _updateState.value = UpdateDialogState.Downloading(info, 0f)
        viewModelScope.launch {
            appUpdater.downloadApk(info) { progress ->
                _updateState.value = UpdateDialogState.Downloading(info, progress)
            }.onSuccess { apkFile ->
                pendingApkFile = apkFile
                val needsPerm = !appUpdater.canInstallPackages()
                _updateState.value = UpdateDialogState.ReadyToInstall(info, needsPerm)
                if (!needsPerm) {
                    appUpdater.launchInstaller(apkFile)
                        .onFailure { e ->
                            _updateState.value = UpdateDialogState.Error("Installer failed: ${e.message}")
                        }
                }
            }.onFailure { err ->
                _updateState.value = UpdateDialogState.Error(
                    err.message ?: "Download failed."
                )
            }
        }
    }

    fun installDownloadedUpdate() {
        val file = pendingApkFile ?: return
        val needsPerm = !appUpdater.canInstallPackages()
        val currentState = _updateState.value
        if (currentState is UpdateDialogState.ReadyToInstall && currentState.needsPermission != needsPerm) {
            _updateState.value = currentState.copy(needsPermission = needsPerm)
        }
        if (needsPerm) {
            app.startActivity(appUpdater.createInstallPermissionIntent())
            return
        }
        appUpdater.launchInstaller(file)
            .onFailure { e ->
                _updateState.value = UpdateDialogState.Error("Installer failed: ${e.message}")
            }
    }

    fun refreshUpdatePermissionState() {
        val currentState = _updateState.value
        if (currentState is UpdateDialogState.ReadyToInstall) {
            val needsPerm = !appUpdater.canInstallPackages()
            if (currentState.needsPermission != needsPerm) {
                _updateState.value = currentState.copy(needsPermission = needsPerm)
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateState.value = UpdateDialogState.Hidden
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
