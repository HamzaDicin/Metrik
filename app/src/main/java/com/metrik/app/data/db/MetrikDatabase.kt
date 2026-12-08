package com.metrik.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        ProjectEntity::class,
        BoqItemEntity::class,
        BoqMaterialEntity::class,
        PriceItemEntity::class,
        CustomCurrencyEntity::class,
    ],
    version = MetrikDatabase.VERSION,
    exportSchema = true,
)
abstract class MetrikDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun boqDao(): BoqDao
    abstract fun priceBookDao(): PriceBookDao
    abstract fun customCurrencyDao(): CustomCurrencyDao

    companion object {
        const val NAME = "metrik.db"
        const val VERSION = 1
    }
}

/**
 * Every schema change bumps [MetrikDatabase.VERSION] and adds a migration here
 * (never destructive: users' projects must survive app updates). Each one is
 * verified against the exported JSON schemas in app/schemas by MigrationTest.
 */
object Migrations {
    val ALL: Array<Migration> = arrayOf()
}
