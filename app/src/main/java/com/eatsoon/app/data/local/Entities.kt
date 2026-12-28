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
