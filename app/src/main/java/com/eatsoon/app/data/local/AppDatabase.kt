package com.eatsoon.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.eatsoon.app.domain.key.ItemKeyGenerator

@Database(
    entities = [ProductEntity::class, InventoryItemEntity::class, PriceEntryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun priceEntryDao(): PriceEntryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Preserves all existing v1 items while adding the unique editable `item_key` column
         * and backfilling deterministic human-readable keys (e.g., SOY-01, OAT-01).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inventory_items ADD COLUMN item_key TEXT NOT NULL DEFAULT ''")

                val cursor = db.query(
                    """
                    SELECT i.id, p.display_name
                    FROM inventory_items i
                    LEFT JOIN products p ON p.id = i.product_id
                    ORDER BY i.created_at ASC, i.id ASC
                    """.trimIndent()
                )
                val assigned = mutableListOf<String>()
                val updates = mutableListOf<Pair<String, String>>()
                cursor.use {
                    while (it.moveToNext()) {
                        val id = it.getString(0)
                        val name = if (it.isNull(1)) "Item" else it.getString(1)
                        val key = ItemKeyGenerator.generateUnique(name, assigned)
                        assigned.add(key)
                        updates.add(id to key)
                    }
                }
                for ((id, key) in updates) {
                    db.execSQL(
                        "UPDATE inventory_items SET item_key = ? WHERE id = ?",
                        arrayOf(key, id)
                    )
                }

                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_inventory_items_item_key ON inventory_items(item_key)"
                )
            }
        }

        /**
         * Migrates v2 month-only items to DD/MM/YY (defaulting existing expiry_day to 1st of month)
         * and adds optional nullable price column. Zero data is lost.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inventory_items ADD COLUMN expiry_day INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE inventory_items ADD COLUMN price REAL DEFAULT NULL")
            }
        }

        /**
         * Adds Grocery Price Tracker schema (`price_entries` + product unit defaults) and
         * backfills all existing priced inventory items without losing any data.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN default_unit TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE products ADD COLUMN default_pack_size REAL DEFAULT NULL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_entries` (
                        `id` TEXT NOT NULL,
                        `product_id` TEXT NOT NULL,
                        `inventory_item_id` TEXT,
                        `purchased_at` TEXT NOT NULL,
                        `unit_price_paid` REAL NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `total_paid` REAL NOT NULL,
                        `pack_size` REAL,
                        `pack_unit` TEXT,
                        `normalized_unit_price` REAL,
                        `store_name` TEXT,
                        `section_tag` TEXT,
                        `notes` TEXT NOT NULL,
                        `created_at` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`product_id`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_entries_product_id_purchased_at` ON `price_entries` (`product_id`, `purchased_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_entries_inventory_item_id` ON `price_entries` (`inventory_item_id`)")

                // Backfill existing priced items using created_at date (YYYY-MM-DD)
                val cursor = db.query(
                    """
                    SELECT id, product_id, created_at, price, quantity, storage_tag, notes
                    FROM inventory_items
                    WHERE price IS NOT NULL AND price > 0
                    """.trimIndent()
                )
                val inserts = mutableListOf<Array<Any?>>()
                cursor.use {
                    while (it.moveToNext()) {
                        val itemId = it.getString(0)
                        val productId = it.getString(1)
                        val createdAt = it.getString(2)
                        val unitPrice = it.getDouble(3)
                        val qty = it.getInt(4).coerceAtLeast(1)
                        val storageTag = if (it.isNull(5)) null else it.getString(5)
                        val notes = if (it.isNull(6)) "" else it.getString(6)
                        val purchasedDate = if (createdAt.length >= 10) createdAt.substring(0, 10) else java.time.LocalDate.now().toString()
                        val entryId = "backfill_$itemId"
                        inserts.add(
                            arrayOf(
                                entryId, productId, itemId, purchasedDate,
                                unitPrice, qty, unitPrice * qty,
                                null, null, unitPrice,
                                null, storageTag, notes, createdAt
                            )
                        )
                    }
                }
                for (args in inserts) {
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO price_entries (
                            id, product_id, inventory_item_id, purchased_at,
                            unit_price_paid, quantity, total_paid,
                            pack_size, pack_unit, normalized_unit_price,
                            store_name, section_tag, notes, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        args
                    )
                }
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "eatsoon.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
