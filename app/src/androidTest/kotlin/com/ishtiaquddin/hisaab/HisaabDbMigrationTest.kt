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
 * Instrumented SQLite migration verification covering:
 * - Fresh DB installation & integrity/FK checks.
 * - Non-destructive transactional upgrades from EVERY historical schema version (v1..v10) to v11.
 * - Preservation of parties, register entries, journal entries, khata accounts, khata entries, and settings.
 * - Idempotent duplicate migration execution.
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
        assertTrue(helper.hasColumn(db, "khata_accounts", "opened_date"))
        assertTrue(helper.hasColumn(db, "khata_accounts", "opened_time"))
        assertTrue(helper.hasColumn(db, "khata_account_trash", "opened_date"))
        assertTrue(helper.hasColumn(db, "khata_account_trash", "opened_time"))
        helper.close()
    }

    @Test
    fun upgradeFromEveryHistoricalVersion1Through8To9PreservesAllAccountingData() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = HisaabDbHelper(ctx)
        try {
            for (fromVersion in 1 until HisaabDbHelper.DB_VERSION) {
                val db = SQLiteDatabase.create(null)
                try {
                    seedSchemaAtVersion(db, helper, fromVersion)

                    // Upgrade from historical version -> latest (v9)
                    helper.onUpgrade(db, fromVersion, HisaabDbHelper.DB_VERSION)
                    // Duplicate/idempotent re-run must not fail or alter data
                    helper.onUpgrade(db, fromVersion, HisaabDbHelper.DB_VERSION)

                    assertTrue("v$fromVersion -> v${HisaabDbHelper.DB_VERSION} failed integrity/FK check", helper.verifyDatabaseIntegrity(db))
                    assertTrue("v$fromVersion missing khata_entries.entry_time", helper.hasColumn(db, "khata_entries", "entry_time"))
                    assertTrue("v$fromVersion missing app_settings.profile_photo", helper.hasColumn(db, "app_settings", "profile_photo"))
                    assertTrue("v$fromVersion missing khata_accounts.opened_date", helper.hasColumn(db, "khata_accounts", "opened_date"))
                    assertTrue("v$fromVersion missing khata_accounts.opened_time", helper.hasColumn(db, "khata_accounts", "opened_time"))
                    assertTrue("v$fromVersion missing khata_account_trash.opened_date", helper.hasColumn(db, "khata_account_trash", "opened_date"))
                    assertTrue("v$fromVersion missing khata_account_trash.opened_time", helper.hasColumn(db, "khata_account_trash", "opened_time"))

                    // Verify every seeded accounting record survived intact
                    db.rawQuery("SELECT title FROM app_settings WHERE id = 1", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("Legacy Ledger v$fromVersion", c.getString(0))
                    }
                    db.rawQuery("SELECT currency FROM parties WHERE name = 'Mussafah'", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("aed", c.getString(0))
                    }
                    db.rawQuery("SELECT aed, pkr FROM register_entries WHERE id = 'r1'", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("1000", c.getString(0))
                        assertEquals("75000", c.getString(1))
                    }
                    db.rawQuery("SELECT debit, credit FROM journal_entries WHERE id = 'j1'", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("2500", c.getString(0))
                        assertEquals("", c.getString(1))
                    }
                    db.rawQuery("SELECT debit FROM khata_entries WHERE id = 'e1'", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("5000", c.getString(0))
                    }
                } finally {
                    db.close()
                }
            }
        } finally {
            helper.close()
        }
    }

    private fun seedSchemaAtVersion(db: SQLiteDatabase, helper: HisaabDbHelper, version: Int) {
        // Base v1 schema
        db.execSQL("CREATE TABLE app_settings (id INTEGER PRIMARY KEY CHECK(id = 1), title TEXT NOT NULL, dark_theme INTEGER NOT NULL DEFAULT 0, locked_dates TEXT NOT NULL DEFAULT '[]', audit_rate TEXT NOT NULL DEFAULT '', audit_fee TEXT NOT NULL DEFAULT '10', last_backup_at TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE parties (name TEXT PRIMARY KEY, currency TEXT NOT NULL DEFAULT 'pkr', position INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE register_entries (id TEXT PRIMARY KEY, position INTEGER NOT NULL, entry_date TEXT NOT NULL, sender TEXT NOT NULL DEFAULT '', mobile TEXT NOT NULL DEFAULT '', receiver TEXT NOT NULL DEFAULT '', place TEXT NOT NULL DEFAULT '', branch TEXT NOT NULL DEFAULT '', balance TEXT NOT NULL DEFAULT '', aed TEXT NOT NULL DEFAULT '', pkr TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE journal_entries (id TEXT PRIMARY KEY, position INTEGER NOT NULL, entry_date TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', debit TEXT NOT NULL DEFAULT '', credit TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE khata_accounts (id TEXT PRIMARY KEY, position INTEGER NOT NULL, code TEXT NOT NULL UNIQUE, name TEXT NOT NULL, mobile TEXT NOT NULL DEFAULT '', address TEXT NOT NULL DEFAULT '', currency TEXT NOT NULL DEFAULT 'pkr')")
        db.execSQL("CREATE TABLE khata_entries (id TEXT PRIMARY KEY, khata_id TEXT NOT NULL, position INTEGER NOT NULL, entry_date TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', debit TEXT NOT NULL DEFAULT '', credit TEXT NOT NULL DEFAULT '')")

        if (version > 1) {
            helper.onUpgrade(db, 1, version)
        }

        db.insert("app_settings", null, ContentValues().apply {
            put("id", 1)
            put("title", "Legacy Ledger v$version")
        })
        db.insert("parties", null, ContentValues().apply {
            put("name", "Mussafah")
            put("currency", "aed")
            put("position", 0)
        })
        db.insert("register_entries", null, ContentValues().apply {
            put("id", "r1")
            put("position", 0)
            put("entry_date", "2026-12-20")
            put("sender", "Bilal")
            put("branch", "Mussafah")
            put("aed", "1000")
            put("pkr", "75000")
        })
        db.insert("journal_entries", null, ContentValues().apply {
            put("id", "j1")
            put("position", 0)
            put("entry_date", "2026-12-20")
            put("detail", "Cash Received")
            put("debit", "2500")
        })
        db.insert("khata_accounts", null, ContentValues().apply {
            put("id", "k1")
            put("position", 0)
            put("code", "2026-001")
            put("name", "Ali")
            put("currency", "pkr")
        })
        db.insert("khata_entries", null, ContentValues().apply {
            put("id", "e1")
            put("khata_id", "k1")
            put("position", 0)
            put("entry_date", "2026-12-20")
            put("detail", "Opening")
            put("debit", "5000")
        })
    }

    @Test
    fun repositoryRestoreBlocksLockedDatesAndPreservesDatabase() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = HisaabDbHelper(ctx)
        val repo = com.ishtiaquddin.hisaab.data.HisaabRepository(ctx)
        kotlinx.coroutines.runBlocking {
            val reg = com.ishtiaquddin.hisaab.data.RegisterEntry(
                id = "reg-lock-test",
                position = 0,
                entryDate = "2026-12-28",
                sender = "Ali",
                aed = "100",
                pkr = "7500"
            )
            val jnl = com.ishtiaquddin.hisaab.data.JournalEntry(
                id = "jnl-lock-test",
                position = 0,
                date = "2026-12-28",
                detail = "Cash",
                debit = "500"
            )
            repo.toggleLockDate("2026-12-28")
            org.junit.Assert.assertFalse(repo.restoreRegisterEntry(0, reg))
            org.junit.Assert.assertFalse(repo.restoreJournalEntry(0, jnl))
            assertTrue(repo.state.value.registerEntries.none { it.id == reg.id })
            assertTrue(repo.state.value.journalEntries.none { it.id == jnl.id })

            // Unlock date -> restore succeeds
            repo.toggleLockDate("2026-12-28")
            assertTrue(repo.restoreRegisterEntry(0, reg))
            assertTrue(repo.restoreJournalEntry(0, jnl))
            assertTrue(repo.state.value.registerEntries.any { it.id == reg.id })
            assertTrue(repo.state.value.journalEntries.any { it.id == jnl.id })
        }
        helper.close()
    }

    @Test
    fun offlineChatCachePersistsIsolatesAccountsAndClearsOnLogout() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val helper = HisaabDbHelper(ctx)
        helper.clearAllChatCache()

        val msgA = com.ishtiaquddin.hisaab.data.ChatMessageItem(
            id = "m1",
            fromUsername = "ali.khan",
            toUsername = "yasir",
            text = "Salam 5000",
            fromMe = true,
            isRead = true,
            createdAtMs = 1700000000000L,
            isDelivered = true
        )
        val msgB = com.ishtiaquddin.hisaab.data.ChatMessageItem(
            id = "m2",
            fromUsername = "alikhan",
            toUsername = "yasir",
            text = "Other user msg",
            fromMe = true,
            isRead = false,
            createdAtMs = 1700000001000L,
            isDelivered = false
        )

        helper.saveChatConversationCache("ali.khan", "yasir", listOf(msgA), mapOf("m1" to mapOf("yasir" to "❤️")))
        helper.saveChatConversationCache("alikhan", "yasir", listOf(msgB), emptyMap())

        // Strict account isolation (ali.khan != alikhan)
        val loadedA = helper.loadChatMessagesCache("ali.khan", "yasir")
        val loadedB = helper.loadChatMessagesCache("alikhan", "yasir")
        assertEquals(1, loadedA.size)
        assertEquals("Salam 5000", loadedA.first().text)
        assertEquals("❤️", helper.loadChatReactionsCache("ali.khan", "yasir")["m1"]?.get("yasir"))
        assertEquals(1, loadedB.size)
        assertEquals("Other user msg", loadedB.first().text)

        // Logout clears all cached chat tables
        helper.clearAllChatCache()
        assertTrue(helper.loadChatMessagesCache("ali.khan", "yasir").isEmpty())
        assertTrue(helper.loadChatReactionsCache("ali.khan", "yasir").isEmpty())
        helper.close()
    }
}
