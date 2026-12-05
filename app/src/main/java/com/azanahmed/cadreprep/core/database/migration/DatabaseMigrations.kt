package com.azanahmed.cadreprep.core.database.migration

import androidx.room.migration.Migration

object DatabaseMigrations {
    /**
     * Registry of explicit forward schema migrations for CadrePrepDatabase.
     * Schema version 1 is the initial Phase 2 relational baseline exported under app/schemas/.
     * Add future MIGRATION_1_2, MIGRATION_2_3, etc. objects here and verify them with
     * MigrationTestHelper before shipping schema increments.
     */
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
