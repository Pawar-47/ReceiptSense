package com.receiptsense.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.AttachmentEntity
import com.receiptsense.data.db.entity.BrandLexiconEntity
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.MerchantEntity
import com.receiptsense.data.db.entity.ProductLexiconEntity
import com.receiptsense.data.db.entity.ProductLexiconFtsEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseFtsEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import com.receiptsense.data.db.entity.ReminderEntity
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.db.entity.SynonymLexiconEntity
import com.receiptsense.data.db.entity.WarrantyEntity

@Database(
    entities = [
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        MerchantEntity::class,
        CategoryEntity::class,
        ReceiptDocumentEntity::class,
        AttachmentEntity::class,
        DeadlineEntity::class,
        ReminderEntity::class,
        WarrantyEntity::class,
        ClaimEntity::class,
        RepairRecordEntity::class,
        ActivityEventEntity::class,
        PurchaseFtsEntity::class,
        ProductLexiconEntity::class,
        ProductLexiconFtsEntity::class,
        BrandLexiconEntity::class,
        SynonymLexiconEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ReceiptSenseDatabase : RoomDatabase() {
    abstract fun purchaseDao(): com.receiptsense.data.db.dao.PurchaseDao
    abstract fun deadlineDao(): com.receiptsense.data.db.dao.DeadlineDao
    abstract fun protectionDao(): com.receiptsense.data.db.dao.ProtectionDao
    abstract fun searchDao(): com.receiptsense.data.db.dao.SearchDao
    abstract fun categoryDao(): com.receiptsense.data.db.dao.CategoryDao
    abstract fun offlineLexiconDao(): com.receiptsense.data.db.dao.OfflineLexiconDao
}
