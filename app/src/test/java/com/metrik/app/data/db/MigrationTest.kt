package com.metrik.app.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds each exported schema version and migrates it to the current version,
 * letting Room verify the result matches the entities exactly. When a v2 schema
 * is added, this test fails until a v1→v2 migration exists in [Migrations.ALL].
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MetrikDatabase::class.java,
    )

    @Test
    fun `every exported version migrates to the current schema`() {
        val name = "migration-test"
        helper.createDatabase(name, 1).use { db ->
            db.execSQL(
                """INSERT INTO projects (uuid, name, client, location, date_epoch_day, notes, currency_code, archived,
                   labor_mode, labor_value, contingency_percent, tax_percent, created_at, updated_at)
                   VALUES ('u1', 'Chantier test', '', '', 20000, '', 'DJF', 0, 'PERCENT', 0, 0, 0, 1, 1)""",
            )
        }
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val room = Room.databaseBuilder(ctx, MetrikDatabase::class.java, name)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        // Opening validates the migrated schema against the current entities.
        room.openHelper.writableDatabase.query("SELECT name FROM projects").use {
            it.moveToFirst()
            assertEquals("Chantier test", it.getString(0))
        }
        room.close()
    }
}
