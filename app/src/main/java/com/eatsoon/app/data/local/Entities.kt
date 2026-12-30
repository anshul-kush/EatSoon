package com.eatsoon.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "products",
    indices = [Index(value = ["normalized_name"], unique = true)]
)
data class ProductEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    @ColumnInfo(name = "usage_count")
    val usageCount: Int = 1,
    @ColumnInfo(name = "default_storage")
    val defaultStorage: String? = null,
    @ColumnInfo(name = "default_unit")
    val defaultUnit: String? = null,
    @ColumnInfo(name = "default_pack_size")
    val defaultPackSize: Double? = null,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: String
)

@Entity(
    tableName = "inventory_items",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["product_id"]),
        Index(value = ["status", "expiry_year", "expiry_month"]),
        Index(value = ["item_key"], unique = true)
    ]
)
data class InventoryItemEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "item_key")
    val itemKey: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "expiry_year")
    val expiryYear: Int,
    @ColumnInfo(name = "expiry_month")
    val expiryMonth: Int,
    @ColumnInfo(name = "expiry_day")
    val expiryDay: Int = 1,
    val price: Double? = null,
    val quantity: Int = 1,
    @ColumnInfo(name = "storage_tag")
    val storageTag: String? = null,
    val notes: String = "",
    val status: String = STATUS_ACTIVE,
    @ColumnInfo(name = "created_at")
    val createdAt: String,
    @ColumnInfo(name = "archived_at")
    val archivedAt: String? = null
) {
    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_CONSUMED = "consumed"
    }
}

data class InventoryItemWithProduct(
    val id: String,
    @ColumnInfo(name = "item_key")
    val itemKey: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    @ColumnInfo(name = "expiry_year")
    val expiryYear: Int,
    @ColumnInfo(name = "expiry_month")
    val expiryMonth: Int,
    @ColumnInfo(name = "expiry_day")
    val expiryDay: Int,
    val price: Double?,
    val quantity: Int,
    @ColumnInfo(name = "storage_tag")
    val storageTag: String?,
    val notes: String,
    val status: String,
    @ColumnInfo(name = "created_at")
    val createdAt: String,
    @ColumnInfo(name = "archived_at")
    val archivedAt: String?
)

@Entity(
    tableName = "price_entries",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["product_id", "purchased_at"]),
        Index(value = ["inventory_item_id"])
    ]
)
data class PriceEntryEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "inventory_item_id")
    val inventoryItemId: String? = null,
    @ColumnInfo(name = "purchased_at")
    val purchasedAt: String, // ISO date YYYY-MM-DD
    @ColumnInfo(name = "unit_price_paid")
    val unitPricePaid: Double, // price per single pack
    val quantity: Int = 1,
    @ColumnInfo(name = "total_paid")
    val totalPaid: Double,
    @ColumnInfo(name = "pack_size")
    val packSize: Double? = null,
    @ColumnInfo(name = "pack_unit")
    val packUnit: String? = null, // g | kg | ml | L | pc | pack
    @ColumnInfo(name = "normalized_unit_price")
    val normalizedUnitPrice: Double? = null, // per kg | L | pc | pack
    @ColumnInfo(name = "store_name")
    val storeName: String? = null,
    @ColumnInfo(name = "section_tag")
    val sectionTag: String? = null,
    val notes: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: String
)

data class PriceEntryWithProduct(
    val id: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    @ColumnInfo(name = "inventory_item_id")
    val inventoryItemId: String?,
    @ColumnInfo(name = "purchased_at")
    val purchasedAt: String,
    @ColumnInfo(name = "unit_price_paid")
    val unitPricePaid: Double,
    val quantity: Int,
    @ColumnInfo(name = "total_paid")
    val totalPaid: Double,
    @ColumnInfo(name = "pack_size")
    val packSize: Double?,
    @ColumnInfo(name = "pack_unit")
    val packUnit: String?,
    @ColumnInfo(name = "normalized_unit_price")
    val normalizedUnitPrice: Double?,
    @ColumnInfo(name = "store_name")
    val storeName: String?,
    @ColumnInfo(name = "section_tag")
    val sectionTag: String?,
    val notes: String,
    @ColumnInfo(name = "created_at")
    val createdAt: String
)
