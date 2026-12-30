package com.eatsoon.app.data.backup

import androidx.room.withTransaction
import com.eatsoon.app.BuildConfig
import com.eatsoon.app.data.local.AppDatabase
import com.eatsoon.app.data.local.InventoryItemEntity
import com.eatsoon.app.data.local.PriceEntryEntity
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.data.preferences.SettingsDataStore
import com.eatsoon.app.data.preferences.UserSettings
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.key.ItemKeyGenerator
import com.eatsoon.app.domain.normalize.ProductNameNormalizer
import com.eatsoon.app.domain.price.PriceAnalytics
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class BackupPayload(
    @SerialName("schema_version")
    val schemaVersion: Int = 4,
    @SerialName("exported_at")
    val exportedAt: String,
    @SerialName("app_version")
    val appVersion: String = BuildConfig.VERSION_NAME,
    val settings: BackupSettings = BackupSettings(),
    val products: List<BackupProduct> = emptyList(),
    val items: List<BackupItem> = emptyList(),
    @SerialName("price_entries")
    val priceEntries: List<BackupPriceEntry> = emptyList()
)

@Serializable
data class BackupSettings(
    @SerialName("expiry_input_mode")
    val expiryInputMode: String = "keyboard",
    @SerialName("header_layout_mode")
    val headerLayoutMode: String = "grid",
    @SerialName("weekly_digest_enabled")
    val weeklyDigestEnabled: Boolean = true,
    @SerialName("weekly_digest_day")
    val weeklyDigestDay: Int = 7,
    @SerialName("weekly_digest_hour")
    val weeklyDigestHour: Int = 10,
    @SerialName("weekly_digest_minute")
    val weeklyDigestMinute: Int = 0,
    @SerialName("same_month_escalation_enabled")
    val sameMonthEscalationEnabled: Boolean = true,
    @SerialName("escalation_day")
    val escalationDay: Int = 3,
    @SerialName("camera_scanner_enabled")
    val cameraScannerEnabled: Boolean = false,
    @SerialName("theme_mode")
    val themeMode: String = "system",
    @SerialName("storage_sections")
    val storageSections: List<String> = UserSettings.DEFAULT_STORAGE_SECTIONS,
    @SerialName("daily_alert_enabled")
    val dailyAlertEnabled: Boolean = true,
    @SerialName("daily_alert_hour")
    val dailyAlertHour: Int = 8,
    @SerialName("daily_alert_minute")
    val dailyAlertMinute: Int = 0
)

@Serializable
data class BackupProduct(
    val id: String,
    @SerialName("display_name")
    val displayName: String,
    @SerialName("normalized_name")
    val normalizedName: String,
    @SerialName("usage_count")
    val usageCount: Int = 1,
    @SerialName("default_storage")
    val defaultStorage: String? = null,
    @SerialName("default_unit")
    val defaultUnit: String? = null,
    @SerialName("default_pack_size")
    val defaultPackSize: Double? = null,
    @SerialName("last_used_at")
    val lastUsedAt: String
)

@Serializable
data class BackupPriceEntry(
    val id: String,
    @SerialName("product_id")
    val productId: String,
    @SerialName("inventory_item_id")
    val inventoryItemId: String? = null,
    @SerialName("purchased_at")
    val purchasedAt: String,
    @SerialName("unit_price_paid")
    val unitPricePaid: Double,
    val quantity: Int = 1,
    @SerialName("total_paid")
    val totalPaid: Double? = null,
    @SerialName("pack_size")
    val packSize: Double? = null,
    @SerialName("pack_unit")
    val packUnit: String? = null,
    @SerialName("normalized_unit_price")
    val normalizedUnitPrice: Double? = null,
    @SerialName("store_name")
    val storeName: String? = null,
    @SerialName("section_tag")
    val sectionTag: String? = null,
    val notes: String = "",
    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class BackupItem(
    val id: String,
    @SerialName("item_key")
    val itemKey: String = "",
    @SerialName("product_id")
    val productId: String,
    @SerialName("expiry_year")
    val expiryYear: Int,
    @SerialName("expiry_month")
    val expiryMonth: Int,
    @SerialName("expiry_day")
    val expiryDay: Int = 1,
    val price: Double? = null,
    val quantity: Int = 1,
    @SerialName("storage_tag")
    val storageTag: String? = null,
    val notes: String = "",
    val status: String = InventoryItemEntity.STATUS_ACTIVE,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("archived_at")
    val archivedAt: String? = null
)

enum class ImportMode { MERGE, REPLACE }

data class ImportSummary(val productsImported: Int, val itemsImported: Int)

class BackupManager(
    private val database: AppDatabase,
    private val settingsStore: SettingsDataStore
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToJson(): String {
        val products = database.productDao().getAll()
        val items = database.inventoryDao().getAllRaw()
        val priceEntries = database.priceEntryDao().getAllRaw()
        val settings = settingsStore.getCurrent()
        val nowIso = Instant.now().toString()

        val payload = BackupPayload(
            schemaVersion = 4,
            exportedAt = nowIso,
            appVersion = BuildConfig.VERSION_NAME,
            settings = BackupSettings(
                expiryInputMode = settings.expiryInputMode.value,
                headerLayoutMode = settings.headerLayoutMode.value,
                weeklyDigestEnabled = settings.weeklyDigestEnabled,
                weeklyDigestDay = settings.weeklyDigestDay,
                weeklyDigestHour = settings.weeklyDigestHour,
                weeklyDigestMinute = settings.weeklyDigestMinute,
                sameMonthEscalationEnabled = settings.sameMonthEscalationEnabled,
                escalationDay = settings.escalationDay,
                cameraScannerEnabled = settings.cameraScannerEnabled,
                themeMode = settings.themeMode.value,
                storageSections = settings.storageSections,
                dailyAlertEnabled = settings.dailyAlertEnabled,
                dailyAlertHour = settings.dailyAlertHour,
                dailyAlertMinute = settings.dailyAlertMinute
            ),
            products = products.map {
                BackupProduct(
                    id = it.id,
                    displayName = it.displayName,
                    normalizedName = it.normalizedName,
                    usageCount = it.usageCount,
                    defaultStorage = it.defaultStorage,
                    defaultUnit = it.defaultUnit,
                    defaultPackSize = it.defaultPackSize,
                    lastUsedAt = it.lastUsedAt
                )
            },
            items = items.map {
                BackupItem(
                    id = it.id,
                    itemKey = it.itemKey,
                    productId = it.productId,
                    expiryYear = it.expiryYear,
                    expiryMonth = it.expiryMonth,
                    expiryDay = it.expiryDay,
                    price = it.price,
                    quantity = it.quantity,
                    storageTag = it.storageTag,
                    notes = it.notes,
                    status = it.status,
                    createdAt = it.createdAt,
                    archivedAt = it.archivedAt
                )
            },
            priceEntries = priceEntries.map {
                BackupPriceEntry(
                    id = it.id,
                    productId = it.productId,
                    inventoryItemId = it.inventoryItemId,
                    purchasedAt = it.purchasedAt,
                    unitPricePaid = it.unitPricePaid,
                    quantity = it.quantity,
                    totalPaid = it.totalPaid,
                    packSize = it.packSize,
                    packUnit = it.packUnit,
                    normalizedUnitPrice = it.normalizedUnitPrice,
                    storeName = it.storeName,
                    sectionTag = it.sectionTag,
                    notes = it.notes,
                    createdAt = it.createdAt
                )
            }
        )
        val encoded = json.encodeToString(payload)
        settingsStore.setLastBackupAt(nowIso)
        return encoded
    }

    suspend fun importFromJson(rawJson: String, mode: ImportMode): ImportSummary {
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        require(payload.schemaVersion in 1..4) { "Unsupported backup schema version: ${payload.schemaVersion}" }
        payload.items.forEach { item ->
            require(item.expiryYear in 2000..2100) { "Invalid expiry year ${item.expiryYear} in backup." }
            require(item.expiryMonth in 1..12) { "Invalid expiry month ${item.expiryMonth} in backup." }
            require(item.expiryDay in 1..ExpiryCalculator.daysInMonth(item.expiryYear, item.expiryMonth)) {
                "Invalid expiry day ${item.expiryDay} for ${item.expiryYear}-${item.expiryMonth}."
            }
            require(item.price == null || (item.price.isFinite() && item.price >= 0.0)) {
                "Invalid price ${item.price} in backup."
            }
            require(item.quantity >= 1) { "Invalid quantity ${item.quantity} in backup." }
        }
        payload.priceEntries.forEach { entry ->
            require(entry.unitPricePaid.isFinite() && entry.unitPricePaid >= 0.0) {
                "Invalid price entry amount ${entry.unitPricePaid} in backup."
            }
            require(entry.quantity >= 1) { "Invalid price entry quantity ${entry.quantity} in backup." }
            require(entry.packSize == null || (entry.packSize.isFinite() && entry.packSize > 0.0)) {
                "Invalid pack size ${entry.packSize} in backup."
            }
        }

        val productDao = database.productDao()
        val inventoryDao = database.inventoryDao()
        val priceEntryDao = database.priceEntryDao()

        return database.withTransaction {
            if (mode == ImportMode.REPLACE) {
                priceEntryDao.clearAll()
                inventoryDao.clearAll()
                productDao.clearAll()
                val replaceIdRemap = mutableMapOf<String, String>()
                val canonicalByNorm = mutableMapOf<String, ProductEntity>()
                for (incoming in payload.products) {
                    val norm = ProductNameNormalizer.normalize(incoming.normalizedName.ifBlank { incoming.displayName })
                    if (norm.isEmpty()) continue
                    val existingCanonical = canonicalByNorm[norm]
                    if (existingCanonical != null) {
                        replaceIdRemap[incoming.id] = existingCanonical.id
                        if (incoming.usageCount > existingCanonical.usageCount) {
                            canonicalByNorm[norm] = existingCanonical.copy(usageCount = incoming.usageCount)
                        }
                    } else {
                        val entity = ProductEntity(
                            id = incoming.id,
                            displayName = ProductNameNormalizer.cleanDisplay(incoming.displayName),
                            normalizedName = norm,
                            usageCount = incoming.usageCount.coerceAtLeast(1),
                            defaultStorage = incoming.defaultStorage?.takeIf { s -> s.isNotBlank() },
                            defaultUnit = incoming.defaultUnit?.takeIf { s -> s.isNotBlank() },
                            defaultPackSize = incoming.defaultPackSize?.takeIf { s -> s.isFinite() && s > 0.0 },
                            lastUsedAt = incoming.lastUsedAt
                        )
                        canonicalByNorm[norm] = entity
                        replaceIdRemap[incoming.id] = entity.id
                    }
                }
                val validProducts = canonicalByNorm.values.toList()
                val productNames = validProducts.associate { it.id to it.displayName }
                productDao.upsertAll(validProducts)

                val usedKeys = mutableSetOf<String>()
                val seenIds = mutableSetOf<String>()
                val validItems = payload.items
                    .mapNotNull { item ->
                        val mappedProductId = replaceIdRemap[item.productId] ?: return@mapNotNull null
                        if (!seenIds.add(item.id)) return@mapNotNull null
                        val desiredKey = ItemKeyGenerator.cleanKey(item.itemKey)
                        val resolvedKey = if (desiredKey.isNotEmpty() && ItemKeyGenerator.normalizeKey(desiredKey) !in usedKeys) {
                            desiredKey
                        } else {
                            ItemKeyGenerator.generateUnique(productNames[mappedProductId] ?: "Item", usedKeys)
                        }
                        usedKeys.add(ItemKeyGenerator.normalizeKey(resolvedKey))

                        InventoryItemEntity(
                            id = item.id,
                            itemKey = resolvedKey,
                            productId = mappedProductId,
                            expiryYear = item.expiryYear,
                            expiryMonth = item.expiryMonth,
                            expiryDay = item.expiryDay.coerceIn(1, ExpiryCalculator.daysInMonth(item.expiryYear, item.expiryMonth)),
                            price = item.price?.takeIf { p -> p.isFinite() && p > 0.0 },
                            quantity = item.quantity.coerceAtLeast(1),
                            storageTag = item.storageTag?.takeIf { s -> s.isNotBlank() },
                            notes = item.notes,
                            status = if (item.status == InventoryItemEntity.STATUS_CONSUMED) {
                                InventoryItemEntity.STATUS_CONSUMED
                            } else {
                                InventoryItemEntity.STATUS_ACTIVE
                            },
                            createdAt = item.createdAt,
                            archivedAt = item.archivedAt
                        )
                    }
                inventoryDao.upsertAll(validItems)

                val validPriceEntries = resolvePriceEntriesForImport(payload, validItems, replaceIdRemap)
                if (validPriceEntries.isNotEmpty()) {
                    priceEntryDao.upsertAll(validPriceEntries)
                }

                val s = payload.settings
                settingsStore.applyImported(
                    expiryInputMode = s.expiryInputMode,
                    headerLayoutMode = s.headerLayoutMode,
                    weeklyDigestEnabled = s.weeklyDigestEnabled,
                    weeklyDigestDay = s.weeklyDigestDay,
                    weeklyDigestHour = s.weeklyDigestHour,
                    weeklyDigestMinute = s.weeklyDigestMinute,
                    sameMonthEscalationEnabled = s.sameMonthEscalationEnabled,
                    escalationDay = s.escalationDay,
                    cameraScannerEnabled = s.cameraScannerEnabled,
                    themeMode = s.themeMode,
                    storageSections = s.storageSections,
                    dailyAlertEnabled = s.dailyAlertEnabled,
                    dailyAlertHour = s.dailyAlertHour,
                    dailyAlertMinute = s.dailyAlertMinute
                )
                ImportSummary(validProducts.size, validItems.size)
            } else {
                // MERGE: map incoming product IDs to existing normalized products where possible
                val idRemap = mutableMapOf<String, String>()
                var addedProducts = 0
                for (incoming in payload.products) {
                    val norm = ProductNameNormalizer.normalize(incoming.normalizedName.ifBlank { incoming.displayName })
                    val existing = productDao.findByNormalized(norm)
                    if (existing != null) {
                        idRemap[incoming.id] = existing.id
                        if (incoming.usageCount > existing.usageCount) {
                            productDao.update(existing.copy(usageCount = incoming.usageCount))
                        }
                    } else {
                        val entity = ProductEntity(
                            id = incoming.id,
                            displayName = ProductNameNormalizer.cleanDisplay(incoming.displayName),
                            normalizedName = norm,
                            usageCount = incoming.usageCount.coerceAtLeast(1),
                            defaultStorage = incoming.defaultStorage?.takeIf { s -> s.isNotBlank() },
                            defaultUnit = incoming.defaultUnit?.takeIf { s -> s.isNotBlank() },
                            defaultPackSize = incoming.defaultPackSize?.takeIf { s -> s.isFinite() && s > 0.0 },
                            lastUsedAt = incoming.lastUsedAt
                        )
                        productDao.upsert(entity)
                        idRemap[incoming.id] = entity.id
                        addedProducts++
                    }
                }

                var addedItems = 0
                val newlyAddedItems = mutableListOf<InventoryItemEntity>()
                val usedKeys = inventoryDao.getAllKeys().map { ItemKeyGenerator.normalizeKey(it) }.toMutableSet()
                val productNames = payload.products.associate { it.id to it.displayName }
                for (incoming in payload.items) {
                    val mappedProductId = idRemap[incoming.productId] ?: continue
                    if (inventoryDao.findById(incoming.id) != null) continue

                    val desiredKey = ItemKeyGenerator.cleanKey(incoming.itemKey)
                    val resolvedKey = if (desiredKey.isNotEmpty() && ItemKeyGenerator.normalizeKey(desiredKey) !in usedKeys) {
                        desiredKey
                    } else {
                        ItemKeyGenerator.generateUnique(productNames[incoming.productId] ?: "Item", usedKeys)
                    }
                    usedKeys.add(ItemKeyGenerator.normalizeKey(resolvedKey))

                    val entity = InventoryItemEntity(
                        id = incoming.id,
                        itemKey = resolvedKey,
                        productId = mappedProductId,
                        expiryYear = incoming.expiryYear,
                        expiryMonth = incoming.expiryMonth,
                        expiryDay = incoming.expiryDay.coerceIn(1, ExpiryCalculator.daysInMonth(incoming.expiryYear, incoming.expiryMonth)),
                        price = incoming.price?.takeIf { p -> p.isFinite() && p > 0.0 },
                        quantity = incoming.quantity.coerceAtLeast(1),
                        storageTag = incoming.storageTag?.takeIf { s -> s.isNotBlank() },
                        notes = incoming.notes,
                        status = if (incoming.status == InventoryItemEntity.STATUS_CONSUMED) {
                            InventoryItemEntity.STATUS_CONSUMED
                        } else {
                            InventoryItemEntity.STATUS_ACTIVE
                        },
                        createdAt = incoming.createdAt,
                        archivedAt = incoming.archivedAt
                    )
                    inventoryDao.upsert(entity)
                    newlyAddedItems.add(entity)
                    addedItems++
                }

                val existingPriceIds = priceEntryDao.getAllRaw().map { it.id }.toSet()
                val incomingEntries = resolvePriceEntriesForImport(payload, newlyAddedItems, idRemap)
                    .filter { it.id !in existingPriceIds }
                if (incomingEntries.isNotEmpty()) {
                    priceEntryDao.upsertAll(incomingEntries)
                }

                ImportSummary(addedProducts, addedItems)
            }
        }
    }

    private fun resolvePriceEntriesForImport(
        payload: BackupPayload,
        importedItems: List<InventoryItemEntity>,
        productIdRemap: Map<String, String>
    ): List<PriceEntryEntity> {
        if (payload.priceEntries.isNotEmpty()) {
            val seen = mutableSetOf<String>()
            return payload.priceEntries.mapNotNull { entry ->
                val mappedProductId = productIdRemap[entry.productId] ?: return@mapNotNull null
                if (!seen.add(entry.id)) return@mapNotNull null
                if (entry.unitPricePaid <= 0.0) return@mapNotNull null
                val qty = entry.quantity.coerceAtLeast(1)
                val size = entry.packSize?.takeIf { it.isFinite() && it > 0.0 }
                val unit = if (size != null) entry.packUnit?.takeIf { it.isNotBlank() } else null
                val norm = entry.normalizedUnitPrice?.takeIf { it.isFinite() && it > 0.0 }
                    ?: PriceAnalytics.normalizeUnit(size, unit, entry.unitPricePaid).pricePerBaseUnit
                PriceEntryEntity(
                    id = entry.id,
                    productId = mappedProductId,
                    inventoryItemId = entry.inventoryItemId,
                    purchasedAt = entry.purchasedAt.take(10),
                    unitPricePaid = entry.unitPricePaid,
                    quantity = qty,
                    totalPaid = entry.totalPaid?.takeIf { it.isFinite() && it >= 0.0 } ?: (entry.unitPricePaid * qty),
                    packSize = size,
                    packUnit = unit,
                    normalizedUnitPrice = norm,
                    storeName = entry.storeName?.takeIf { it.isNotBlank() },
                    sectionTag = entry.sectionTag?.takeIf { it.isNotBlank() },
                    notes = entry.notes,
                    createdAt = entry.createdAt
                )
            }
        }
        // Backward compatibility for v1–v3 backups without explicit price_entries
        return importedItems.mapNotNull { item ->
            val p = item.price?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
            val qty = item.quantity.coerceAtLeast(1)
            val date = if (item.createdAt.length >= 10) item.createdAt.substring(0, 10) else java.time.LocalDate.now().toString()
            PriceEntryEntity(
                id = "backfill_${item.id}",
                productId = item.productId,
                inventoryItemId = item.id,
                purchasedAt = date,
                unitPricePaid = p,
                quantity = qty,
                totalPaid = p * qty,
                packSize = null,
                packUnit = null,
                normalizedUnitPrice = p,
                storeName = null,
                sectionTag = item.storageTag,
                notes = item.notes,
                createdAt = item.createdAt
            )
        }
    }
}
