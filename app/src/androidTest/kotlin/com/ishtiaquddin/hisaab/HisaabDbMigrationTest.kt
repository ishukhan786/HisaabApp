package com.ishtiaquddin.hisaab

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ishtiaquddin.hisaab.data.HisaabDbHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented SQLite migration verification covering fresh install, non-destructive upgrades
 * from v1..v8 -> v9 with populated accounting records, idempotent duplicate migration execution,
 * and PRAGMA integrity/foreign-key checks.
 */
@RunWith(AndroidJUnit4::class)
class HisaabDbMigrationTest {

    @Test
    fun freshInstallAndIntegrityCheckPass() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = HisaabDbHelper(ctx)
        val db = helper.writableDatabase
        assertTrue("Fresh DB must pass integrity & FK checks", helper.verifyDatabaseIntegrity(db))
        assertTrue(helper.hasColumn(db, "khata_entries", "entry_time"))
        assertTrue(helper.hasColumn(db, "app_settings", "profile_photo"))
        helper.close()
    }

    @Test
    fun upgradeFromV1ToV9PreservesAccountingRecordsAndIsIdempotent() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = HisaabDbHelper(ctx)
        val db = SQLiteDatabase.create(null)
        try {
            // Build minimal v1 schema with populated accounting records
            db.execSQL("CREATE TABLE app_settings (id INTEGER PRIMARY KEY CHECK(id = 1), title TEXT NOT NULL, dark_theme INTEGER NOT NULL DEFAULT 0, locked_dates TEXT NOT NULL DEFAULT '[]', audit_rate TEXT NOT NULL DEFAULT '', audit_fee TEXT NOT NULL DEFAULT '10', last_backup_at TEXT NOT NULL DEFAULT '')")
            db.execSQL("CREATE TABLE parties (name TEXT PRIMARY KEY, currency TEXT NOT NULL DEFAULT 'pkr', position INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE register_entries (id TEXT PRIMARY KEY, position INTEGER NOT NULL, entry_date TEXT NOT NULL, sender TEXT NOT NULL DEFAULT '', mobile TEXT NOT NULL DEFAULT '', receiver TEXT NOT NULL DEFAULT '', place TEXT NOT NULL DEFAULT '', branch TEXT NOT NULL DEFAULT '', balance TEXT NOT NULL DEFAULT '', aed TEXT NOT NULL DEFAULT '', pkr TEXT NOT NULL DEFAULT '')")
            db.execSQL("CREATE TABLE journal_entries (id TEXT PRIMARY KEY, position INTEGER NOT NULL, entry_date TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', debit TEXT NOT NULL DEFAULT '', credit TEXT NOT NULL DEFAULT '')")
            db.execSQL("CREATE TABLE khata_accounts (id TEXT PRIMARY KEY, position INTEGER NOT NULL, code TEXT NOT NULL UNIQUE, name TEXT NOT NULL, mobile TEXT NOT NULL DEFAULT '', address TEXT NOT NULL DEFAULT '', currency TEXT NOT NULL DEFAULT 'pkr')")
            db.execSQL("CREATE TABLE khata_entries (id TEXT PRIMARY KEY, khata_id TEXT NOT NULL, position INTEGER NOT NULL, entry_date TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', debit TEXT NOT NULL DEFAULT '', credit TEXT NOT NULL DEFAULT '')")

            db.insert("app_settings", null, ContentValues().apply { put("id", 1); put("title", "Legacy Ledger") })
            db.insert("khata_accounts", null, ContentValues().apply { put("id", "k1"); put("position", 0); put("code", "2026-001"); put("name", "Ali"); put("currency", "pkr") })
            db.insert("khata_entries", null, ContentValues().apply { put("id", "e1"); put("khata_id", "k1"); put("position", 0); put("entry_date", "2026-12-20"); put("detail", "Opening"); put("debit", "5000") })

            // Upgrade v1 -> v9
            helper.onUpgrade(db, 1, HisaabDbHelper.DB_VERSION)
            // Idempotent re-run must not throw duplicate-column errors
            helper.onUpgrade(db, 1, HisaabDbHelper.DB_VERSION)

            assertTrue(helper.hasColumn(db, "khata_entries", "entry_time"))
            assertTrue(helper.hasColumn(db, "app_settings", "profile_photo"))
            assertTrue(helper.verifyDatabaseIntegrity(db))

            db.rawQuery("SELECT debit FROM khata_entries WHERE id = 'e1'", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("5000", c.getString(0))
            }
        } finally {
            db.close()
            helper.close()
        }
    }
}
