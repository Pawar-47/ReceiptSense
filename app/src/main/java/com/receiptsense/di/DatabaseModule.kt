package com.receiptsense.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.receiptsense.data.db.ReceiptSenseDatabase
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.dao.ProtectionDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.dao.SearchDao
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
            .addMigrations(MIGRATION_1_2)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    /**
     * A deadline or a warranty can name one product on a receipt. The columns are added, never
     * rewritten: a record saved before this change stays the receipt's own, with null.
     */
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

    /** Default categories so a brand-new vault is usable immediately. */
    private object SeedCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val defaults = listOf(
                Triple("Electronics", "devices", "#0A84FF"),
                Triple("Home & Kitchen", "chair", "#30B0C7"),
                Triple("Apparel", "checkroom", "#FF9500"),
                Triple("Furniture", "weekend", "#8E8E93"),
                Triple("Health & Beauty", "spa", "#AF52DE"),
                Triple("Tools & Garden", "handyman", "#34C759"),
                Triple("Vehicles", "directions_car", "#5856D6"),
                Triple("Other", "category", "#666C7A"),
            )
            defaults.forEachIndexed { index, (name, icon, color) ->
                db.execSQL(
                    "INSERT INTO categories (name, iconKey, colorHex, sortOrder, isDefault) VALUES (?, ?, ?, ?, 1)",
                    arrayOf<Any?>(name, icon, color, index),
                )
            }
        }
    }
}
