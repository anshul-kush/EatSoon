package com.eatsoon.app.data.repository

import androidx.room.withTransaction
import com.eatsoon.app.data.local.AppDatabase
import com.eatsoon.app.data.local.InventoryItemEntity
import com.eatsoon.app.data.local.InventoryItemWithProduct
import com.eatsoon.app.data.local.PriceEntryEntity
import com.eatsoon.app.data.local.PriceEntryWithProduct
import com.eatsoon.app.data.local.ProductEntity
import com.eatsoon.app.domain.expiry.ExpiryCalculator
import com.eatsoon.app.domain.key.ItemKeyGenerator
import com.eatsoon.app.domain.normalize.ProductNameNormalizer
import com.eatsoon.app.domain.price.PriceAnalytics
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class UndoAction(
    val previousState: InventoryItemEntity,
    val message: String
)

class InventoryRepository(private val database: AppDatabase) {
    private val productDao = database.productDao()
    private val inventoryDao = database.inventoryDao()
    private val priceEntryDao = database.priceEntryDao()

    val activeItemsFlow: Flow<List<InventoryItemWithProduct>> = inventoryDao.observeActiveWithProduct()
    val historyItemsFlow: Flow<List<InventoryItemWithProduct>> = inventoryDao.observeHistoryWithProduct()
    val productsFlow: Flow<List<ProductEntity>> = productDao.observeAll()
    val priceEntriesFlow: Flow<List<PriceEntryWithProduct>> = priceEntryDao.observeAllWithProduct()
    val storesFlow: Flow<List<String>> = priceEntryDao.observeDistinctStores()

    suspend fun getPriceEntryForItem(itemId: String): PriceEntryEntity? =
        priceEntryDao.findByInventoryItemId(itemId)

    suspend fun searchProductSuggestions(rawQuery: String): List<ProductEntity> {
        val norm = ProductNameNormalizer.normalize(rawQuery)
        if (norm.isEmpty()) return emptyList()
        return productDao.searchSuggestions(norm)
    }

    suspend fun suggestUniqueKey(productName: String): String {
        val existingKeys = inventoryDao.getAllKeys()
        return ItemKeyGenerator.generateUnique(productName, existingKeys)
    }

    suspend fun saveItem(
        editId: String?,
        rawItemKey: String,
        rawName: String,
        expiryYear: Int,
        expiryMonth: Int,
        expiryDay: Int,
        price: Double?,
        quantity: Int,
        storageTag: String?,
        notes: String,
        packSize: Double? = null,
        packUnit: String? = null,
        storeName: String? = null,
        purchasedAtIso: String = LocalDate.now().toString()
    ): Result<String> = runCatching {
        val display = ProductNameNormalizer.cleanDisplay(rawName)
        val normalized = ProductNameNormalizer.normalize(rawName)
        require(normalized.isNotEmpty()) { "Product name cannot be empty." }
        require(expiryMonth in 1..12) { "Expiry month must be between 01 and 12." }
        require(expiryDay in 1..ExpiryCalculator.daysInMonth(expiryYear, expiryMonth)) {
            "Invalid day for the selected month."
        }
        require(price == null || (price.isFinite() && price >= 0.0)) { "Price cannot be negative." }
        require(packSize == null || (packSize.isFinite() && packSize > 0.0)) { "Pack size must be greater than 0." }

        val cleanStorage = storageTag?.takeIf { it.isNotBlank() && it != "None" }
        val cleanUnit = if (packSize != null) packUnit?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanStore = storeName?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }
        val cleanQty = quantity.coerceAtLeast(1)
        val nowIso = Instant.now().toString()
        val positivePrice = price?.takeIf { it > 0.0 }
        val validPurchaseDate = runCatching { LocalDate.parse(purchasedAtIso).toString() }
            .getOrElse { LocalDate.now().toString() }

        database.withTransaction {
            val cleanedKeyInput = ItemKeyGenerator.cleanKey(rawItemKey)
            val finalKey = if (cleanedKeyInput.isEmpty()) {
                ItemKeyGenerator.generateUnique(display, inventoryDao.getAllKeys())
            } else {
                val conflict = inventoryDao.findByKey(cleanedKeyInput)
                if (conflict != null && conflict.id != editId) {
                    throw IllegalArgumentException("Key \"$cleanedKeyInput\" is already used by another item.")
                }
                cleanedKeyInput
            }

            val existingProduct = productDao.findByNormalized(normalized)
            val product = if (existingProduct != null) {
                existingProduct.copy(
                    usageCount = if (editId == null) existingProduct.usageCount + 1 else existingProduct.usageCount,
                    defaultStorage = cleanStorage ?: existingProduct.defaultStorage,
                    defaultUnit = cleanUnit ?: existingProduct.defaultUnit,
                    defaultPackSize = packSize ?: existingProduct.defaultPackSize,
                    lastUsedAt = nowIso
                ).also { productDao.update(it) }
            } else {
                ProductEntity(
                    id = UUID.randomUUID().toString(),
                    displayName = display,
                    normalizedName = normalized,
                    usageCount = 1,
                    defaultStorage = cleanStorage,
                    defaultUnit = cleanUnit,
                    defaultPackSize = packSize,
                    lastUsedAt = nowIso
                ).also { productDao.upsert(it) }
            }

            val savedItemId = if (editId != null) {
                val existing = inventoryDao.findById(editId) ?: error("Item not found.")
                inventoryDao.update(
                    existing.copy(
                        itemKey = finalKey,
                        productId = product.id,
                        expiryYear = expiryYear,
                        expiryMonth = expiryMonth,
                        expiryDay = expiryDay,
                        price = positivePrice,
                        quantity = cleanQty,
                        storageTag = cleanStorage,
                        notes = notes.trim()
                    )
                )
                existing.id
            } else {
                val newId = UUID.randomUUID().toString()
                inventoryDao.upsert(
                    InventoryItemEntity(
                        id = newId,
                        itemKey = finalKey,
                        productId = product.id,
                        expiryYear = expiryYear,
                        expiryMonth = expiryMonth,
                        expiryDay = expiryDay,
                        price = positivePrice,
                        quantity = cleanQty,
                        storageTag = cleanStorage,
                        notes = notes.trim(),
                        status = InventoryItemEntity.STATUS_ACTIVE,
                        createdAt = nowIso,
                        archivedAt = null
                    )
                )
                newId
            }

            // Sync append-only price history (update linked entry on Edit; no bogus duplicates!)
            val linkedPrice = priceEntryDao.findByInventoryItemId(savedItemId)
            if (positivePrice != null) {
                val normalizedPrice = PriceAnalytics.normalizeUnit(packSize, cleanUnit, positivePrice).pricePerBaseUnit
                if (linkedPrice != null) {
                    priceEntryDao.update(
                        linkedPrice.copy(
                            productId = product.id,
                            purchasedAt = validPurchaseDate,
                            unitPricePaid = positivePrice,
                            quantity = cleanQty,
                            totalPaid = positivePrice * cleanQty,
                            packSize = packSize,
                            packUnit = cleanUnit,
                            normalizedUnitPrice = normalizedPrice,
                            storeName = cleanStore,
                            sectionTag = cleanStorage,
                            notes = notes.trim()
                        )
                    )
                } else {
                    priceEntryDao.upsert(
                        PriceEntryEntity(
                            id = UUID.randomUUID().toString(),
                            productId = product.id,
                            inventoryItemId = savedItemId,
                            purchasedAt = validPurchaseDate,
                            unitPricePaid = positivePrice,
                            quantity = cleanQty,
                            totalPaid = positivePrice * cleanQty,
                            packSize = packSize,
                            packUnit = cleanUnit,
                            normalizedUnitPrice = normalizedPrice,
                            storeName = cleanStore,
                            sectionTag = cleanStorage,
                            notes = notes.trim(),
                            createdAt = nowIso
                        )
                    )
                }
            } else if (editId != null && linkedPrice != null) {
                priceEntryDao.deleteById(linkedPrice.id)
            }
            finalKey
        }
    }

    /**
     * Decrements quantity by 1 if quantity > 1; archives as consumed when reaching 0.
     * Returns an UndoAction so the floating Undo pill can restore the prior state cleanly.
     */
    suspend fun consumeOne(itemId: String, displayName: String): UndoAction? {
        val existing = inventoryDao.findById(itemId) ?: return null
        val message = if (existing.quantity > 1) {
            val newQty = existing.quantity - 1
            inventoryDao.update(existing.copy(quantity = newQty))
            "1 $displayName consumed ($newQty left)"
        } else {
            inventoryDao.update(
                existing.copy(
                    status = InventoryItemEntity.STATUS_CONSUMED,
                    archivedAt = Instant.now().toString()
                )
            )
            "$displayName marked consumed"
        }
        return UndoAction(previousState = existing, message = message)
    }

    suspend fun consumeAll(itemId: String, displayName: String): UndoAction? {
        val existing = inventoryDao.findById(itemId) ?: return null
        inventoryDao.update(
            existing.copy(
                status = InventoryItemEntity.STATUS_CONSUMED,
                archivedAt = Instant.now().toString()
            )
        )
        return UndoAction(
            previousState = existing,
            message = "$displayName archived"
        )
    }

    suspend fun restore(previousState: InventoryItemEntity, allowedStorageSections: List<String>): Result<Unit> = runCatching {
        if (productDao.findById(previousState.productId) == null) {
            error("Product was deleted from catalog.")
        }
        val safeStorage = previousState.storageTag?.takeIf { tag ->
            allowedStorageSections.any { it.equals(tag, ignoreCase = true) }
        }
        inventoryDao.upsert(previousState.copy(storageTag = safeStorage))
    }

    suspend fun deleteItem(itemId: String) {
        inventoryDao.deleteById(itemId)
    }

    suspend fun renameProduct(productId: String, newRawName: String): Result<Unit> = runCatching {
        val display = ProductNameNormalizer.cleanDisplay(newRawName)
        val norm = ProductNameNormalizer.normalize(newRawName)
        require(norm.isNotEmpty()) { "Name cannot be empty." }
        val existing = productDao.findById(productId) ?: error("Product not found.")
        val duplicate = productDao.findByNormalized(norm)
        require(duplicate == null || duplicate.id == productId) { "Another product already has that name." }
        productDao.update(existing.copy(displayName = display, normalizedName = norm))
    }

    suspend fun deleteProduct(productId: String) {
        productDao.deleteById(productId)
    }

    suspend fun clearStorageSection(section: String) {
        database.withTransaction {
            inventoryDao.clearStorageTag(section)
            productDao.clearDefaultStorage(section)
            priceEntryDao.clearSectionTag(section)
        }
    }
}
