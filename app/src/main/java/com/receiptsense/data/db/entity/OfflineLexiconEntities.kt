package com.receiptsense.data.db.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "product_lexicon",
    indices = [
        Index(value = ["normalizedName"], unique = true),
        Index(value = ["category"]),
    ],
)
data class ProductLexiconEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val category: String,
    val subcategory: String,
    val defaultWarrantyMonths: Int = 0,
    val defaultReturnDays: Int = 30,
)

@Fts4(contentEntity = ProductLexiconEntity::class, tokenizer = "unicode61")
@Entity(tableName = "product_lexicon_fts")
data class ProductLexiconFtsEntity(
    val name: String,
    val category: String,
    val subcategory: String,
)

@Entity(
    tableName = "brand_lexicon",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class BrandLexiconEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val defaultCategory: String,
)

@Entity(
    tableName = "synonym_lexicon",
    indices = [Index(value = ["abbreviation"], unique = true)],
)
data class SynonymLexiconEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val abbreviation: String,
    val expansion: String,
)
