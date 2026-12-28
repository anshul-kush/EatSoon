package com.eatsoon.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.eatsoon.app.domain.key.ItemKeyGenerator

@Database(
    entities = [ProductEntity::class, InventoryItemEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun inventoryDao(): InventoryDao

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

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "eatsoon.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
