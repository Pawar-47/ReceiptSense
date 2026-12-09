package com.receiptsense.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.receiptsense.data.db.ReceiptSenseDatabase
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.dao.OfflineLexiconDao
import com.receiptsense.data.db.dao.ProtectionDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.dao.SearchDao
import com.receiptsense.domain.intelligence.OfflineDictionaries
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    const val DATABASE_NAME = "receiptsense.db"

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReceiptSenseDatabase =
        Room.databaseBuilder(context, ReceiptSenseDatabase::class.java, DATABASE_NAME)
            .addCallback(SeedCallback)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE deadlines ADD COLUMN purchaseItemId INTEGER")
            db.execSQL("ALTER TABLE warranties ADD COLUMN purchaseItemId INTEGER")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_deadlines_purchaseItemId ON deadlines(purchaseItemId)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_warranties_purchaseItemId ON warranties(purchaseItemId)",
            )
        }
    }

    private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `product_lexicon` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `normalizedName` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `subcategory` TEXT NOT NULL,
                    `defaultWarrantyMonths` INTEGER NOT NULL,
                    `defaultReturnDays` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_product_lexicon_normalizedName` ON `product_lexicon` (`normalizedName`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_product_lexicon_category` ON `product_lexicon` (`category`)",
            )
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS `product_lexicon_fts` USING FTS4(`name` TEXT NOT NULL, `category` TEXT NOT NULL, `subcategory` TEXT NOT NULL, tokenize=unicode61, content=`product_lexicon`)",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_product_lexicon_fts_BEFORE_UPDATE BEFORE UPDATE ON `product_lexicon` BEGIN DELETE FROM `product_lexicon_fts` WHERE `docid`=OLD.`rowid`; END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_product_lexicon_fts_BEFORE_DELETE BEFORE DELETE ON `product_lexicon` BEGIN DELETE FROM `product_lexicon_fts` WHERE `docid`=OLD.`rowid`; END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_product_lexicon_fts_AFTER_UPDATE AFTER UPDATE ON `product_lexicon` BEGIN INSERT INTO `product_lexicon_fts`(`docid`, `name`, `category`, `subcategory`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category`, NEW.`subcategory`); END",
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_product_lexicon_fts_AFTER_INSERT AFTER INSERT ON `product_lexicon` BEGIN INSERT INTO `product_lexicon_fts`(`docid`, `name`, `category`, `subcategory`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category`, NEW.`subcategory`); END",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `brand_lexicon` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `normalizedName` TEXT NOT NULL,
                    `defaultCategory` TEXT NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_brand_lexicon_normalizedName` ON `brand_lexicon` (`normalizedName`)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `synonym_lexicon` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `abbreviation` TEXT NOT NULL,
                    `expansion` TEXT NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_synonym_lexicon_abbreviation` ON `synonym_lexicon` (`abbreviation`)",
            )

            // Upgrade legacy category names in place when unoccupied so existing foreign keys remain valid.
            val legacyRenames = listOf(
                "Home & Kitchen" to "Home Appliances",
                "Apparel" to "Clothing & Accessories",
                "Tools & Garden" to "Tools & Equipment",
                "Vehicles" to "Automotive",
            )
            legacyRenames.forEach { (oldName, newName) ->
                db.execSQL(
                    "UPDATE OR IGNORE categories SET name = ? WHERE name = ?",
                    arrayOf<Any?>(newName, oldName),
                )
            }
            seedCanonicalCategories(db)
        }
    }

    /** Version 4 keeps each product's own category, so one shop cannot rename what was bought. */
    private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE purchase_items ADD COLUMN categoryName TEXT")
            seedCanonicalCategories(db)
        }
    }

    /** Version 5 keeps a model and a serial number on the product they were printed for. */
    private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE purchase_items ADD COLUMN modelNumber TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE purchase_items ADD COLUMN serialNumber TEXT NOT NULL DEFAULT ''")
        }
    }

    /** Version 6 names the product a claim is about, so a receipt keeps a claim per product. */
    private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE claims ADD COLUMN purchaseItemId INTEGER")
        }
    }

    @Provides
    fun providePurchaseDao(database: ReceiptSenseDatabase): PurchaseDao = database.purchaseDao()

    @Provides
    fun provideDeadlineDao(database: ReceiptSenseDatabase): DeadlineDao = database.deadlineDao()

    @Provides
    fun provideProtectionDao(database: ReceiptSenseDatabase): ProtectionDao = database.protectionDao()

    @Provides
    fun provideSearchDao(database: ReceiptSenseDatabase): SearchDao = database.searchDao()

    @Provides
    fun provideCategoryDao(database: ReceiptSenseDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideOfflineLexiconDao(database: ReceiptSenseDatabase): OfflineLexiconDao =
        database.offlineLexiconDao()

    private fun seedCanonicalCategories(db: SupportSQLiteDatabase) {
        OfflineDictionaries.canonicalCategories.forEach { spec ->
            db.execSQL(
                "INSERT OR IGNORE INTO categories (name, iconKey, colorHex, sortOrder, isDefault) VALUES (?, ?, ?, ?, 1)",
                arrayOf<Any?>(spec.name, spec.iconKey, spec.colorHex, spec.sortOrder),
            )
            db.execSQL(
                "UPDATE categories SET iconKey = ?, colorHex = ?, sortOrder = ? WHERE name = ? AND isDefault = 1",
                arrayOf<Any?>(spec.iconKey, spec.colorHex, spec.sortOrder, spec.name),
            )
        }
    }

    private object SeedCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            seedCanonicalCategories(db)
        }
    }
}
