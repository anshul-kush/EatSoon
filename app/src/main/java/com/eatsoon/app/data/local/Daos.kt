package com.eatsoon.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY usage_count DESC, last_used_at DESC, display_name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY usage_count DESC, last_used_at DESC, display_name ASC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE normalized_name = :normalized LIMIT 1")
    suspend fun findByNormalized(normalized: String): ProductEntity?

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ProductEntity?

    @Query(
        """
        SELECT * FROM products
        WHERE normalized_name LIKE '%' || :query || '%'
        ORDER BY
            CASE WHEN normalized_name LIKE :query || '%' THEN 0 ELSE 1 END,
            usage_count DESC,
            last_used_at DESC,
            display_name ASC
        LIMIT 8
        """
    )
    suspend fun searchSuggestions(query: String): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(products: List<ProductEntity>)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE products SET default_storage = NULL WHERE LOWER(default_storage) = LOWER(:section)")
    suspend fun clearDefaultStorage(section: String)

    @Query("DELETE FROM products")
    suspend fun clearAll()
}

@Dao
interface InventoryDao {
    @Query(
        """
        SELECT
            i.id, i.item_key, i.product_id, p.display_name, p.normalized_name,
            i.expiry_year, i.expiry_month, i.expiry_day, i.price, i.quantity, i.storage_tag,
            i.notes, i.status, i.created_at, i.archived_at
        FROM inventory_items i
        INNER JOIN products p ON p.id = i.product_id
        WHERE i.status = 'active'
        ORDER BY i.expiry_year ASC, i.expiry_month ASC, i.expiry_day ASC, p.display_name ASC
        """
    )
    fun observeActiveWithProduct(): Flow<List<InventoryItemWithProduct>>

    @Query(
        """
        SELECT
            i.id, i.item_key, i.product_id, p.display_name, p.normalized_name,
            i.expiry_year, i.expiry_month, i.expiry_day, i.price, i.quantity, i.storage_tag,
            i.notes, i.status, i.created_at, i.archived_at
        FROM inventory_items i
        INNER JOIN products p ON p.id = i.product_id
        WHERE i.status = 'consumed'
        ORDER BY i.archived_at DESC, p.display_name ASC
        """
    )
    fun observeHistoryWithProduct(): Flow<List<InventoryItemWithProduct>>

    @Query(
        """
        SELECT
            i.id, i.item_key, i.product_id, p.display_name, p.normalized_name,
            i.expiry_year, i.expiry_month, i.expiry_day, i.price, i.quantity, i.storage_tag,
            i.notes, i.status, i.created_at, i.archived_at
        FROM inventory_items i
        INNER JOIN products p ON p.id = i.product_id
        WHERE i.status = 'active'
        ORDER BY i.expiry_year ASC, i.expiry_month ASC, i.expiry_day ASC, p.display_name ASC
        """
    )
    suspend fun getActiveWithProduct(): List<InventoryItemWithProduct>

    @Query("SELECT item_key FROM inventory_items")
    suspend fun getAllKeys(): List<String>

    @Query("SELECT * FROM inventory_items WHERE UPPER(item_key) = UPPER(:key) LIMIT 1")
    suspend fun findByKey(key: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_items")
    suspend fun getAllRaw(): List<InventoryItemEntity>

    @Query("SELECT * FROM inventory_items WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): InventoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: InventoryItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<InventoryItemEntity>)

    @Update
    suspend fun update(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE inventory_items SET storage_tag = NULL WHERE LOWER(storage_tag) = LOWER(:section)")
    suspend fun clearStorageTag(section: String)

    @Query("DELETE FROM inventory_items")
    suspend fun clearAll()
}

@Dao
interface PriceEntryDao {
    @Query(
        """
        SELECT
            e.id, e.product_id, p.display_name, p.normalized_name, e.inventory_item_id,
            e.purchased_at, e.unit_price_paid, e.quantity, e.total_paid,
            e.pack_size, e.pack_unit, e.normalized_unit_price, e.store_name,
            e.section_tag, e.notes, e.created_at
        FROM price_entries e
        INNER JOIN products p ON p.id = e.product_id
        ORDER BY e.purchased_at ASC, e.created_at ASC, e.id ASC
        """
    )
    fun observeAllWithProduct(): Flow<List<PriceEntryWithProduct>>

    @Query("SELECT DISTINCT store_name FROM price_entries WHERE store_name IS NOT NULL AND TRIM(store_name) != '' ORDER BY store_name ASC")
    fun observeDistinctStores(): Flow<List<String>>

    @Query("SELECT * FROM price_entries")
    suspend fun getAllRaw(): List<PriceEntryEntity>

    @Query("SELECT * FROM price_entries WHERE inventory_item_id = :itemId LIMIT 1")
    suspend fun findByInventoryItemId(itemId: String): PriceEntryEntity?

    @Query("SELECT * FROM price_entries WHERE product_id = :productId ORDER BY purchased_at ASC, created_at ASC, id ASC")
    suspend fun getByProductId(productId: String): List<PriceEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PriceEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<PriceEntryEntity>)

    @Update
    suspend fun update(entry: PriceEntryEntity)

    @Query("DELETE FROM price_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM price_entries WHERE inventory_item_id = :itemId")
    suspend fun deleteByInventoryItemId(itemId: String)

    @Query("UPDATE price_entries SET section_tag = NULL WHERE LOWER(section_tag) = LOWER(:section)")
    suspend fun clearSectionTag(section: String)

    @Query("DELETE FROM price_entries")
    suspend fun clearAll()
}
