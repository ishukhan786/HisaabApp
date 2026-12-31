package com.ishtiaquddin.hisaab.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class HisaabDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        db.setForeignKeyConstraintsEnabled(true)
        // High-speed WAL settings (crash-safe under WAL, memory-mapped reads, bounded WAL size)
        db.rawQuery("PRAGMA synchronous = NORMAL", null).use { }
        db.rawQuery("PRAGMA temp_store = MEMORY", null).use { }
        db.rawQuery("PRAGMA cache_size = -8000", null).use { }
        db.rawQuery("PRAGMA mmap_size = 33554432", null).use { }
        db.rawQuery("PRAGMA journal_size_limit = 16777216", null).use { }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE app_settings (
                id INTEGER PRIMARY KEY CHECK(id = 1),
                title TEXT NOT NULL,
                dark_theme INTEGER NOT NULL DEFAULT 0,
                locked_dates TEXT NOT NULL DEFAULT '[]',
                audit_rate TEXT NOT NULL DEFAULT '',
                audit_fee TEXT NOT NULL DEFAULT '10',
                last_backup_at TEXT NOT NULL DEFAULT '',
                profile_photo TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("INSERT INTO app_settings (id, title) VALUES (1, 'Hisaab Register')")

        db.execSQL(
            """
            CREATE TABLE parties (
                name TEXT PRIMARY KEY,
                currency TEXT NOT NULL CHECK(currency IN ('pkr', 'afn')),
                position INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE register_entries (
                id TEXT PRIMARY KEY,
                position INTEGER NOT NULL,
                entry_date TEXT NOT NULL,
                sender TEXT NOT NULL DEFAULT '',
                mobile TEXT NOT NULL DEFAULT '',
                receiver TEXT NOT NULL DEFAULT '',
                place TEXT NOT NULL DEFAULT '',
                branch TEXT NOT NULL DEFAULT '',
                balance TEXT NOT NULL DEFAULT '',
                aed TEXT NOT NULL DEFAULT '',
                pkr TEXT NOT NULL DEFAULT '',
                order_type TEXT NOT NULL DEFAULT '',
                balance_type TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_register_date_branch ON register_entries(entry_date, branch)")

        db.execSQL(
            """
            CREATE TABLE journal_entries (
                id TEXT PRIMARY KEY,
                position INTEGER NOT NULL,
                entry_date TEXT NOT NULL,
                detail TEXT NOT NULL DEFAULT '',
                debit TEXT NOT NULL DEFAULT '',
                credit TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_journal_date ON journal_entries(entry_date)")

        db.execSQL(
            """
            CREATE TABLE cash_counts (
                entry_date TEXT PRIMARY KEY,
                amount TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE khata_accounts (
                id TEXT PRIMARY KEY,
                position INTEGER NOT NULL,
                code TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                mobile TEXT NOT NULL DEFAULT '',
                address TEXT NOT NULL DEFAULT '',
                currency TEXT NOT NULL DEFAULT 'pkr' CHECK(currency IN ('pkr', 'aed')),
                opened_date TEXT NOT NULL DEFAULT '',
                opened_time TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE khata_entries (
                id TEXT PRIMARY KEY,
                khata_id TEXT NOT NULL REFERENCES khata_accounts(id) ON DELETE CASCADE,
                position INTEGER NOT NULL,
                entry_date TEXT NOT NULL,
                entry_time TEXT NOT NULL DEFAULT '',
                detail TEXT NOT NULL DEFAULT '',
                debit TEXT NOT NULL DEFAULT '',
                credit TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_khata_entries_account ON khata_entries(khata_id, position)")

        createSyncedIdsTable(db)
        createKhataTrashTable(db)
        createKhataAccountTrashTable(db)
        createPerformanceIndexes(db)
        createChatMediaTable(db)
        createTrashTombstonesTable(db)
        createChatCacheTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        val ownTransaction = !db.inTransaction()
        if (ownTransaction) db.beginTransaction()
        try {
            if (oldVersion < 2) createSyncedIdsTable(db)
            if (oldVersion < 3) createKhataTrashTable(db)
            if (oldVersion < 4) {
                addColumnIfMissing(db, "khata_entries", "entry_time", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "khata_trash", "entry_time", "TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion < 5) createKhataAccountTrashTable(db)
            if (oldVersion < 6) createPerformanceIndexes(db)
            if (oldVersion < 7) {
                addColumnIfMissing(db, "app_settings", "profile_photo", "TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion < 8) {
                createChatMediaTable(db)
            }
            if (oldVersion < 9) {
                createTrashTombstonesTable(db)
            }
            if (oldVersion < 10) {
                createChatCacheTables(db)
            }
            if (oldVersion < 11) {
                addColumnIfMissing(db, "khata_accounts", "opened_date", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "khata_accounts", "opened_time", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "khata_account_trash", "opened_date", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "khata_account_trash", "opened_time", "TEXT NOT NULL DEFAULT ''")
            }
            if (ownTransaction) db.setTransactionSuccessful()
        } finally {
            if (ownTransaction) db.endTransaction()
        }
    }

    /** Explicitly checks PRAGMA table_info before ALTER TABLE — never swallows real SQLite failures. */
    internal fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            if (nameIdx < 0) return false
            while (c.moveToNext()) {
                if (c.getString(nameIdx).equals(column, ignoreCase = true)) return true
            }
        }
        return false
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        if (!hasColumn(db, table, column)) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    /** Verifies SQLite schema & foreign-key integrity without modifying any user records. */
    fun verifyDatabaseIntegrity(db: SQLiteDatabase = readableDatabase): Boolean {
        val integrityOk = db.rawQuery("PRAGMA integrity_check", null).use { c ->
            c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
        }
        if (!integrityOk) return false
        val fkViolations = db.rawQuery("PRAGMA foreign_key_check", null).use { c -> c.count }
        return fkViolations == 0
    }

    private fun createTrashTombstonesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS trash_tombstones (
                kind TEXT NOT NULL,
                item_id TEXT NOT NULL,
                deleted_at_ms INTEGER NOT NULL,
                PRIMARY KEY (kind, item_id)
            )
            """.trimIndent()
        )
    }

    private fun createChatMediaTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_media (
                id TEXT PRIMARY KEY,
                peer_username TEXT NOT NULL,
                media_type TEXT NOT NULL,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                local_path TEXT NOT NULL,
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    /**
     * Offline-first persistent chat cache added in DB v10.
     * Isolated per account via collision-resistant [AccountKeyEncoder] keys so multiple users
     * on the same device never share cached threads, decrypted messages, or reactions.
     */
    private fun createChatCacheTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_threads_cache (
                owner_key TEXT NOT NULL,
                peer_key TEXT NOT NULL,
                peer_username TEXT NOT NULL,
                is_admin INTEGER NOT NULL DEFAULT 0,
                profile_photo TEXT NOT NULL DEFAULT '',
                chat_public_key TEXT NOT NULL DEFAULT '',
                last_seen_ms INTEGER NOT NULL DEFAULT 0,
                unread_count INTEGER NOT NULL DEFAULT 0,
                last_message TEXT NOT NULL DEFAULT '',
                last_message_from_me INTEGER NOT NULL DEFAULT 0,
                last_message_at_ms INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (owner_key, peer_key)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_messages_cache (
                owner_key TEXT NOT NULL,
                peer_key TEXT NOT NULL,
                id TEXT NOT NULL,
                from_username TEXT NOT NULL,
                to_username TEXT NOT NULL,
                text TEXT NOT NULL,
                from_me INTEGER NOT NULL DEFAULT 0,
                is_read INTEGER NOT NULL DEFAULT 0,
                is_delivered INTEGER NOT NULL DEFAULT 0,
                created_at_ms INTEGER NOT NULL DEFAULT 0,
                is_legacy_plaintext INTEGER NOT NULL DEFAULT 0,
                decryption_failed INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (owner_key, peer_key, id)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_chat_msgs_cache_order ON chat_messages_cache(owner_key, peer_key, created_at_ms ASC)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_reactions_cache (
                owner_key TEXT NOT NULL,
                peer_key TEXT NOT NULL,
                message_id TEXT NOT NULL,
                sender TEXT NOT NULL,
                emoji TEXT NOT NULL,
                PRIMARY KEY (owner_key, peer_key, message_id, sender)
            )
            """.trimIndent()
        )
    }

    /**
     * Non-destructive indexes added in DB v6 to keep 10k-100k record queries fast without
     * altering or dropping any existing customer tables or columns.
     */
    private fun createPerformanceIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_register_position ON register_entries(position)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_register_branch_date ON register_entries(branch, entry_date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_journal_position ON journal_entries(position)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_khata_entries_date ON khata_entries(khata_id, entry_date, entry_time, position)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_khata_accounts_code ON khata_accounts(code)")
    }

    private fun createKhataAccountTrashTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS khata_account_trash (
                id TEXT PRIMARY KEY,
                code TEXT NOT NULL,
                name TEXT NOT NULL,
                mobile TEXT NOT NULL DEFAULT '',
                address TEXT NOT NULL DEFAULT '',
                currency TEXT NOT NULL DEFAULT 'pkr',
                opened_date TEXT NOT NULL DEFAULT '',
                opened_time TEXT NOT NULL DEFAULT '',
                entries_json TEXT NOT NULL DEFAULT '[]',
                deleted_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_khata_account_trash_deleted ON khata_account_trash(deleted_at_ms DESC)")
    }

    private fun createKhataTrashTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS khata_trash (
                id TEXT PRIMARY KEY,
                khata_id TEXT NOT NULL,
                khata_name TEXT NOT NULL DEFAULT '',
                khata_code TEXT NOT NULL DEFAULT '',
                entry_date TEXT NOT NULL,
                entry_time TEXT NOT NULL DEFAULT '',
                detail TEXT NOT NULL DEFAULT '',
                debit TEXT NOT NULL DEFAULT '',
                credit TEXT NOT NULL DEFAULT '',
                deleted_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_khata_trash_deleted ON khata_trash(deleted_at_ms DESC)")
    }

    /** Ids that the server and this device had in common at the last sync (see CloudSyncManager.mergeStates). */
    private fun createSyncedIdsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE synced_ids (
                kind TEXT NOT NULL,
                id TEXT NOT NULL,
                PRIMARY KEY (kind, id)
            )
            """.trimIndent()
        )
    }

    fun readSyncedIds(): Map<String, Set<String>> {
        val map = mutableMapOf<String, MutableSet<String>>()
        readableDatabase.rawQuery("SELECT kind, id FROM synced_ids", null).use { c ->
            while (c.moveToNext()) {
                map.getOrPut(c.getString(0)) { mutableSetOf() }.add(c.getString(1))
            }
        }
        return map
    }

    fun replaceSyncedIds(ids: Map<String, Set<String>>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("synced_ids", null, null)
            val stmt = db.compileStatement("INSERT INTO synced_ids (kind, id) VALUES (?, ?)")
            try {
                ids.forEach { (kind, values) ->
                    values.forEach { id ->
                        stmt.clearBindings()
                        stmt.bindString(1, kind)
                        stmt.bindString(2, id)
                        stmt.executeInsert()
                    }
                }
            } finally {
                stmt.close()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadState(): HisaabState {
        val db = readableDatabase
        val settings = readSettings(db)
        val parties = readParties(db)
        val registerEntries = readRegisterEntries(db)
        val journalEntries = readJournalEntries(db)
        val cashCounts = readCashCounts(db)
        val khataAccounts = readKhataAccounts(db)
        val khataEntries = readKhataEntries(db)
        val khataTrash = readKhataTrash(db)
        val khataAccountTrash = readKhataAccountTrash(db)
        val deletedKhataTrashIds = readTrashTombstones(db, TOMBSTONE_KHATA_ENTRY)
        val deletedKhataAccountTrashIds = readTrashTombstones(db, TOMBSTONE_KHATA_ACCOUNT)
        return HisaabState(
            settings = settings,
            parties = parties,
            registerEntries = registerEntries,
            journalEntries = journalEntries,
            cashCounts = cashCounts,
            khataAccounts = khataAccounts,
            khataEntries = khataEntries,
            khataTrash = khataTrash,
            khataAccountTrash = khataAccountTrash,
            deletedKhataTrashIds = deletedKhataTrashIds,
            deletedKhataAccountTrashIds = deletedKhataAccountTrashIds
        )
    }

    fun saveFullState(state: HisaabState, replaceTrash: Boolean = false) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            writeFullStateInTransaction(db, state, replaceTrash)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun writeFullStateInTransaction(db: SQLiteDatabase, state: HisaabState, replaceTrash: Boolean) {
            writeSettings(db, state.settings)

            db.delete("parties", null, null)
            if (state.parties.isNotEmpty()) {
                val stmt = db.compileStatement("INSERT INTO parties (name, currency, position) VALUES (?, ?, ?)")
                try {
                    state.parties.forEachIndexed { idx, p ->
                        stmt.clearBindings()
                        stmt.bindString(1, p.name)
                        stmt.bindString(2, if (p.currency == "afn") "afn" else "pkr")
                        stmt.bindLong(3, idx.toLong())
                        stmt.executeInsert()
                    }
                } finally {
                    stmt.close()
                }
            }

            db.delete("register_entries", null, null)
            if (state.registerEntries.isNotEmpty()) {
                val stmt = db.compileStatement(
                    "INSERT INTO register_entries (id, position, entry_date, sender, mobile, receiver, place, branch, balance, aed, pkr, order_type, balance_type) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                )
                try {
                    state.registerEntries.forEachIndexed { idx, r ->
                        stmt.clearBindings()
                        stmt.bindString(1, r.id)
                        stmt.bindLong(2, idx.toLong())
                        stmt.bindString(3, r.entryDate)
                        stmt.bindString(4, r.sender)
                        stmt.bindString(5, r.mobile)
                        stmt.bindString(6, r.receiver)
                        stmt.bindString(7, r.place)
                        stmt.bindString(8, r.branch)
                        stmt.bindString(9, r.balance)
                        stmt.bindString(10, r.aed)
                        stmt.bindString(11, r.pkr)
                        stmt.bindString(12, r.orderType)
                        stmt.bindString(13, r.balanceType)
                        stmt.executeInsert()
                    }
                } finally {
                    stmt.close()
                }
            }

            db.delete("journal_entries", null, null)
            if (state.journalEntries.isNotEmpty()) {
                val stmt = db.compileStatement(
                    "INSERT INTO journal_entries (id, position, entry_date, detail, debit, credit) VALUES (?, ?, ?, ?, ?, ?)"
                )
                try {
                    state.journalEntries.forEachIndexed { idx, j ->
                        stmt.clearBindings()
                        stmt.bindString(1, j.id)
                        stmt.bindLong(2, idx.toLong())
                        stmt.bindString(3, j.date)
                        stmt.bindString(4, j.detail)
                        stmt.bindString(5, j.debit)
                        stmt.bindString(6, j.credit)
                        stmt.executeInsert()
                    }
                } finally {
                    stmt.close()
                }
            }

            db.delete("cash_counts", null, null)
            if (state.cashCounts.isNotEmpty()) {
                val stmt = db.compileStatement("INSERT INTO cash_counts (entry_date, amount) VALUES (?, ?)")
                try {
                    state.cashCounts.forEach { (date, amount) ->
                        if (amount.isNotBlank()) {
                            stmt.clearBindings()
                            stmt.bindString(1, date)
                            stmt.bindString(2, amount)
                            stmt.executeInsert()
                        }
                    }
                } finally {
                    stmt.close()
                }
            }

            db.delete("khata_entries", null, null)
            db.delete("khata_accounts", null, null)
            if (state.khataAccounts.isNotEmpty()) {
                val accStmt = db.compileStatement(
                    "INSERT INTO khata_accounts (id, position, code, name, mobile, address, currency, opened_date, opened_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)"
                )
                try {
                    state.khataAccounts.forEachIndexed { idx, k ->
                        accStmt.clearBindings()
                        accStmt.bindString(1, k.id)
                        accStmt.bindLong(2, idx.toLong())
                        accStmt.bindString(3, k.code.trim().uppercase())
                        accStmt.bindString(4, k.name.trim())
                        accStmt.bindString(5, k.mobile)
                        accStmt.bindString(6, k.address)
                        accStmt.bindString(7, if (k.currency == "aed") "aed" else "pkr")
                        accStmt.bindString(8, k.openedDate)
                        accStmt.bindString(9, k.openedTime)
                        accStmt.executeInsert()
                    }
                } finally {
                    accStmt.close()
                }
            }
            if (state.khataEntries.isNotEmpty()) {
                val entryStmt = db.compileStatement(
                    "INSERT INTO khata_entries (id, khata_id, position, entry_date, entry_time, detail, debit, credit) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                )
                try {
                    state.khataEntries.forEachIndexed { idx, e ->
                        entryStmt.clearBindings()
                        entryStmt.bindString(1, e.id)
                        entryStmt.bindString(2, e.khataId)
                        entryStmt.bindLong(3, idx.toLong())
                        entryStmt.bindString(4, e.date)
                        entryStmt.bindString(5, e.time)
                        entryStmt.bindString(6, e.detail)
                        entryStmt.bindString(7, e.debit)
                        entryStmt.bindString(8, e.credit)
                        entryStmt.executeInsert()
                    }
                } finally {
                    entryStmt.close()
                }
            }
            if (replaceTrash) {
                db.delete("khata_trash", null, null)
                state.khataTrash.forEach { insertKhataTrashRowInDb(db, it) }
                db.delete("khata_account_trash", null, null)
                state.khataAccountTrash.forEach { insertKhataAccountTrashRowInDb(db, it) }
                db.delete("trash_tombstones", null, null)
                state.deletedKhataTrashIds.forEach { (id, ts) ->
                    insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ENTRY, id, ts)
                }
                state.deletedKhataAccountTrashIds.forEach { (id, ts) ->
                    insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ACCOUNT, id, ts)
                }
            }
    }

    fun saveSettingsOnly(settings: AppSettings) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            writeSettings(db, settings)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertRegisterRow(entry: RegisterEntry) {
        writableDatabase.insertWithOnConflict(
            "register_entries",
            null,
            ContentValues().apply {
                put("id", entry.id)
                put("position", entry.position)
                put("entry_date", entry.entryDate)
                put("sender", entry.sender)
                put("mobile", entry.mobile)
                put("receiver", entry.receiver)
                put("place", entry.place)
                put("branch", entry.branch)
                put("balance", entry.balance)
                put("aed", entry.aed)
                put("pkr", entry.pkr)
                put("order_type", entry.orderType)
                put("balance_type", entry.balanceType)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteRegisterRow(id: String) {
        writableDatabase.delete("register_entries", "id = ?", arrayOf(id))
    }

    fun upsertJournalRow(entry: JournalEntry) {
        writableDatabase.insertWithOnConflict(
            "journal_entries",
            null,
            ContentValues().apply {
                put("id", entry.id)
                put("position", entry.position)
                put("entry_date", entry.date)
                put("detail", entry.detail)
                put("debit", entry.debit)
                put("credit", entry.credit)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteJournalRow(id: String) {
        writableDatabase.delete("journal_entries", "id = ?", arrayOf(id))
    }

    fun upsertKhataAccountRow(account: KhataAccount) {
        val cv = ContentValues().apply {
            put("id", account.id)
            put("position", account.position)
            put("code", account.code.trim().uppercase())
            put("name", account.name.trim())
            put("mobile", account.mobile)
            put("address", account.address)
            put("currency", if (account.currency == "aed") "aed" else "pkr")
            put("opened_date", account.openedDate)
            put("opened_time", account.openedTime)
        }
        val db = writableDatabase
        // Use UPDATE-first instead of CONFLICT_REPLACE so ON DELETE CASCADE never wipes child khata_entries
        val updated = db.update("khata_accounts", cv, "id = ?", arrayOf(account.id))
        if (updated == 0) {
            db.insertOrThrow("khata_accounts", null, cv)
        }
    }

    fun deleteKhataAccountRow(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_entries", "khata_id = ?", arrayOf(id))
            db.delete("khata_accounts", "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertKhataEntryRow(entry: KhataEntry) {
        writableDatabase.insertWithOnConflict(
            "khata_entries",
            null,
            ContentValues().apply {
                put("id", entry.id)
                put("khata_id", entry.khataId)
                put("position", entry.position)
                put("entry_date", entry.date)
                put("entry_time", entry.time)
                put("detail", entry.detail)
                put("debit", entry.debit)
                put("credit", entry.credit)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteKhataEntryRow(id: String) {
        writableDatabase.delete("khata_entries", "id = ?", arrayOf(id))
    }

    private fun insertKhataTrashRowInDb(db: SQLiteDatabase, item: KhataTrashItem) {
        db.insertWithOnConflict(
            "khata_trash",
            null,
            ContentValues().apply {
                put("id", item.id)
                put("khata_id", item.khataId)
                put("khata_name", item.khataName)
                put("khata_code", item.khataCode)
                put("entry_date", item.date)
                put("entry_time", item.time)
                put("detail", item.detail)
                put("debit", item.debit)
                put("credit", item.credit)
                put("deleted_at_ms", item.deletedAtMs)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun insertKhataTrashRow(item: KhataTrashItem) {
        insertKhataTrashRowInDb(writableDatabase, item)
    }

    fun deleteKhataTrashRow(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_trash", "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun purgeExpiredKhataTrash(cutoffMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_trash", "deleted_at_ms < ?", arrayOf(cutoffMs.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearKhataTrash(khataId: String? = null) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (khataId.isNullOrBlank()) {
                db.delete("khata_trash", null, null)
            } else {
                db.delete("khata_trash", "khata_id = ?", arrayOf(khataId))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertKhataAccountTrashRowInDb(db: SQLiteDatabase, item: KhataAccountTrashItem) {
        val entriesArr = JSONArray().apply {
            item.entries.forEach { e ->
                put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("khataId", e.khataId)
                        put("position", e.position)
                        put("date", e.date)
                        put("time", e.time)
                        put("detail", e.detail)
                        put("debit", e.debit)
                        put("credit", e.credit)
                    }
                )
            }
        }
        db.insertWithOnConflict(
            "khata_account_trash",
            null,
            ContentValues().apply {
                put("id", item.id)
                put("code", item.code)
                put("name", item.name)
                put("mobile", item.mobile)
                put("address", item.address)
                put("currency", if (item.currency == "aed") "aed" else "pkr")
                put("opened_date", item.openedDate)
                put("opened_time", item.openedTime)
                put("entries_json", entriesArr.toString())
                put("deleted_at_ms", item.deletedAtMs)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun insertKhataAccountTrashRow(item: KhataAccountTrashItem) {
        insertKhataAccountTrashRowInDb(writableDatabase, item)
    }

    fun deleteKhataAccountTrashRow(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_account_trash", "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Atomically deletes a trashed khata account and records its permanent-delete tombstone. */
    fun permanentlyDeleteKhataAccountTrashAtomic(id: String, deletedAtMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_account_trash", "id = ?", arrayOf(id))
            insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ACCOUNT, id, deletedAtMs)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Atomically clears all trashed khata accounts and records their permanent-delete tombstones. */
    fun clearKhataAccountTrashAtomic(tombstoneIds: List<String>, deletedAtMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_account_trash", null, null)
            tombstoneIds.forEach { id ->
                insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ACCOUNT, id, deletedAtMs)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Atomically deletes a trashed khata entry and records its permanent-delete tombstone. */
    fun permanentlyDeleteKhataTrashAtomic(id: String, deletedAtMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_trash", "id = ?", arrayOf(id))
            insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ENTRY, id, deletedAtMs)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Atomically clears trashed khata entries (optionally scoped to [khataId]) and records tombstones. */
    fun clearKhataTrashAtomic(khataId: String?, tombstoneIds: List<String>, deletedAtMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (khataId.isNullOrBlank()) {
                db.delete("khata_trash", null, null)
            } else {
                db.delete("khata_trash", "khata_id = ?", arrayOf(khataId))
            }
            tombstoneIds.forEach { id ->
                insertTrashTombstoneInDb(db, TOMBSTONE_KHATA_ENTRY, id, deletedAtMs)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun purgeExpiredKhataAccountTrash(cutoffMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_account_trash", "deleted_at_ms < ?", arrayOf(cutoffMs.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearKhataAccountTrash() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("khata_account_trash", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Atomically archives a customer account + all its entries into `khata_account_trash`
     * BEFORE deleting the original account and child entries. Rolls back completely on any error.
     */
    fun moveKhataAccountToTrashTransaction(accountId: String, trashItem: KhataAccountTrashItem, cutoffMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            insertKhataAccountTrashRowInDb(db, trashItem)
            db.delete("khata_entries", "khata_id = ?", arrayOf(accountId))
            db.delete("khata_accounts", "id = ?", arrayOf(accountId))
            db.delete("khata_account_trash", "deleted_at_ms < ?", arrayOf(cutoffMs.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Atomically archives a khata entry into `khata_trash` BEFORE deleting the original row.
     * Rolls back completely on any error so no entry is ever lost.
     */
    fun moveKhataEntryToTrashTransaction(entryId: String, trashItem: KhataTrashItem, cutoffMs: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            insertKhataTrashRowInDb(db, trashItem)
            db.delete("khata_entries", "id = ?", arrayOf(entryId))
            db.delete("khata_trash", "deleted_at_ms < ?", arrayOf(cutoffMs.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Atomically restores a khata entry from `khata_trash` into `khata_entries` and removes its trash row.
     */
    fun restoreKhataEntryFromTrashTransaction(entry: KhataEntry, trashId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict(
                "khata_entries",
                null,
                ContentValues().apply {
                    put("id", entry.id)
                    put("khata_id", entry.khataId)
                    put("position", entry.position)
                    put("entry_date", entry.date)
                    put("entry_time", entry.time)
                    put("detail", entry.detail)
                    put("debit", entry.debit)
                    put("credit", entry.credit)
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
            db.delete("khata_trash", "id = ?", arrayOf(trashId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Atomically restores a deleted khata entry at its original position and deletes its trash copy
     * inside a single SQLite transaction.
     */
    fun restoreKhataEntryAtPositionTransaction(updatedState: HisaabState, trashId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            writeFullStateInTransaction(db, updatedState, replaceTrash = false)
            db.delete("khata_trash", "id = ?", arrayOf(trashId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun restoreKhataAccountTransaction(account: KhataAccount, entries: List<KhataEntry>, trashId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow("khata_accounts", null, ContentValues().apply {
                put("id", account.id)
                put("position", account.position)
                put("code", account.code.trim().uppercase())
                put("name", account.name.trim())
                put("mobile", account.mobile)
                put("address", account.address)
                put("currency", if (account.currency == "aed") "aed" else "pkr")
                put("opened_date", account.openedDate)
                put("opened_time", account.openedTime)
            })
            entries.forEach { e ->
                db.insertWithOnConflict(
                    "khata_entries",
                    null,
                    ContentValues().apply {
                        put("id", e.id)
                        put("khata_id", e.khataId)
                        put("position", e.position)
                        put("entry_date", e.date)
                        put("entry_time", e.time)
                        put("detail", e.detail)
                        put("debit", e.debit)
                        put("credit", e.credit)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.delete("khata_account_trash", "id = ?", arrayOf(trashId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertCashCount(isoDate: String, amount: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (amount.isBlank()) {
                db.delete("cash_counts", "entry_date = ?", arrayOf(isoDate))
            } else {
                db.insertWithOnConflict(
                    "cash_counts",
                    null,
                    ContentValues().apply {
                        put("entry_date", isoDate)
                        put("amount", amount)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun writeSettings(db: SQLiteDatabase, settings: AppSettings) {
        val lockedJson = JSONArray(settings.lockedDates.toList()).toString()
        val cv = ContentValues().apply {
            put("title", settings.title)
            put("dark_theme", if (settings.darkTheme) 1 else 0)
            put("locked_dates", lockedJson)
            put("audit_rate", settings.auditRate)
            put("audit_fee", settings.auditFee)
            put("last_backup_at", settings.lastBackupAt)
            put("profile_photo", settings.profilePhotoBase64)
        }
        db.update("app_settings", cv, "id = 1", null)
    }

    private fun readSettings(db: SQLiteDatabase): AppSettings {
        db.rawQuery("SELECT title, dark_theme, locked_dates, audit_rate, audit_fee, last_backup_at, profile_photo FROM app_settings WHERE id = 1", null).use { c ->
            if (!c.moveToFirst()) return AppSettings()
            val lockedSet = mutableSetOf<String>()
            runCatching {
                val arr = JSONArray(c.getString(2))
                for (i in 0 until arr.length()) lockedSet.add(arr.getString(i))
            }
            return AppSettings(
                title = c.getString(0),
                darkTheme = c.getInt(1) == 1,
                lockedDates = lockedSet,
                auditRate = c.getString(3),
                auditFee = c.getString(4),
                lastBackupAt = c.getString(5),
                profilePhotoBase64 = c.getString(6) ?: ""
            )
        }
    }

    private fun readParties(db: SQLiteDatabase): List<Party> {
        db.rawQuery("SELECT name, currency, position FROM parties ORDER BY position ASC, name ASC", null).use { c ->
            val list = ArrayList<Party>(c.count)
            while (c.moveToNext()) {
                list.add(Party(name = c.getString(0), currency = c.getString(1), position = c.getInt(2)))
            }
            return list
        }
    }

    private fun readRegisterEntries(db: SQLiteDatabase): List<RegisterEntry> {
        db.rawQuery(
            "SELECT id, position, entry_date, sender, mobile, receiver, place, branch, balance, aed, pkr, order_type, balance_type FROM register_entries ORDER BY position ASC, id ASC",
            null
        ).use { c ->
            val list = ArrayList<RegisterEntry>(c.count)
            while (c.moveToNext()) {
                list.add(
                    RegisterEntry(
                        id = c.getString(0),
                        position = c.getInt(1),
                        entryDate = c.getString(2),
                        sender = c.getString(3),
                        mobile = c.getString(4),
                        receiver = c.getString(5),
                        place = c.getString(6),
                        branch = c.getString(7),
                        balance = c.getString(8),
                        aed = c.getString(9),
                        pkr = c.getString(10),
                        orderType = c.getString(11),
                        balanceType = c.getString(12)
                    )
                )
            }
            return list
        }
    }

    private fun readJournalEntries(db: SQLiteDatabase): List<JournalEntry> {
        db.rawQuery(
            "SELECT id, position, entry_date, detail, debit, credit FROM journal_entries ORDER BY position ASC, id ASC",
            null
        ).use { c ->
            val list = ArrayList<JournalEntry>(c.count)
            while (c.moveToNext()) {
                list.add(
                    JournalEntry(
                        id = c.getString(0),
                        position = c.getInt(1),
                        date = c.getString(2),
                        detail = c.getString(3),
                        debit = c.getString(4),
                        credit = c.getString(5)
                    )
                )
            }
            return list
        }
    }

    private fun readCashCounts(db: SQLiteDatabase): Map<String, String> {
        db.rawQuery("SELECT entry_date, amount FROM cash_counts", null).use { c ->
            val map = LinkedHashMap<String, String>((c.count * 4) / 3 + 1)
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getString(1)
            }
            return map
        }
    }

    private fun readKhataAccounts(db: SQLiteDatabase): List<KhataAccount> {
        db.rawQuery(
            "SELECT id, position, code, name, mobile, address, currency, opened_date, opened_time FROM khata_accounts ORDER BY position ASC, id ASC",
            null
        ).use { c ->
            val list = ArrayList<KhataAccount>(c.count)
            while (c.moveToNext()) {
                list.add(
                    KhataAccount(
                        id = c.getString(0),
                        position = c.getInt(1),
                        code = c.getString(2),
                        name = c.getString(3),
                        mobile = c.getString(4),
                        address = c.getString(5),
                        currency = c.getString(6),
                        openedDate = c.getString(7),
                        openedTime = c.getString(8)
                    )
                )
            }
            return list
        }
    }

    private fun readKhataEntries(db: SQLiteDatabase): List<KhataEntry> {
        db.rawQuery(
            "SELECT id, khata_id, position, entry_date, entry_time, detail, debit, credit FROM khata_entries ORDER BY position ASC, id ASC",
            null
        ).use { c ->
            val list = ArrayList<KhataEntry>(c.count)
            while (c.moveToNext()) {
                list.add(
                    KhataEntry(
                        id = c.getString(0),
                        khataId = c.getString(1),
                        position = c.getInt(2),
                        date = c.getString(3),
                        time = c.getString(4),
                        detail = c.getString(5),
                        debit = c.getString(6),
                        credit = c.getString(7)
                    )
                )
            }
            return list
        }
    }

    private fun readKhataTrash(db: SQLiteDatabase): List<KhataTrashItem> {
        db.rawQuery(
            "SELECT id, khata_id, khata_name, khata_code, entry_date, entry_time, detail, debit, credit, deleted_at_ms FROM khata_trash ORDER BY deleted_at_ms DESC",
            null
        ).use { c ->
            val list = ArrayList<KhataTrashItem>(c.count)
            while (c.moveToNext()) {
                list.add(
                    KhataTrashItem(
                        id = c.getString(0),
                        khataId = c.getString(1),
                        khataName = c.getString(2),
                        khataCode = c.getString(3),
                        date = c.getString(4),
                        time = c.getString(5),
                        detail = c.getString(6),
                        debit = c.getString(7),
                        credit = c.getString(8),
                        deletedAtMs = c.getLong(9)
                    )
                )
            }
            return list
        }
    }

    private fun readKhataAccountTrash(db: SQLiteDatabase): List<KhataAccountTrashItem> {
        db.rawQuery(
            "SELECT id, code, name, mobile, address, currency, opened_date, opened_time, entries_json, deleted_at_ms FROM khata_account_trash ORDER BY deleted_at_ms DESC",
            null
        ).use { c ->
            val list = ArrayList<KhataAccountTrashItem>(c.count)
            while (c.moveToNext()) {
                val entries = mutableListOf<KhataEntry>()
                runCatching {
                    val arr = JSONArray(c.getString(8))
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        entries.add(
                            KhataEntry(
                                id = o.optString("id"),
                                khataId = o.optString("khataId"),
                                position = o.optInt("position", i),
                                date = o.optString("date"),
                                time = o.optString("time"),
                                detail = o.optString("detail"),
                                debit = o.optString("debit"),
                                credit = o.optString("credit")
                            )
                        )
                    }
                }
                list.add(
                    KhataAccountTrashItem(
                        id = c.getString(0),
                        code = c.getString(1),
                        name = c.getString(2),
                        mobile = c.getString(3),
                        address = c.getString(4),
                        currency = c.getString(5),
                        openedDate = c.getString(6),
                        openedTime = c.getString(7),
                        entries = entries,
                        deletedAtMs = c.getLong(9)
                    )
                )
            }
            return list
        }
    }

    fun saveChatMedia(
        mediaId: String,
        peerUsername: String,
        mediaType: String,
        durationMs: Long,
        localPath: String
    ) {
        val cv = ContentValues().apply {
            put("id", mediaId)
            put("peer_username", peerUsername)
            put("media_type", mediaType)
            put("duration_ms", durationMs)
            put("local_path", localPath)
            put("created_at_ms", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("chat_media", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getChatMediaPath(mediaId: String): String? {
        readableDatabase.rawQuery(
            "SELECT local_path FROM chat_media WHERE id = ? LIMIT 1",
            arrayOf(mediaId)
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun deleteChatMedia(mediaId: String) {
        val path = getChatMediaPath(mediaId)
        writableDatabase.delete("chat_media", "id = ?", arrayOf(mediaId))
        if (!path.isNullOrBlank()) {
            runCatching { java.io.File(path).delete() }
        }
    }

    fun clearAllChatMedia(filesDir: java.io.File) {
        runCatching { writableDatabase.delete("chat_media", null, null) }
        runCatching { java.io.File(filesDir, "chat_media").deleteRecursively() }
    }

    fun saveChatThreadsCache(ownerUsername: String, threads: List<ChatThreadSummary>) {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        if (ownerKey.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("chat_threads_cache", "owner_key = ?", arrayOf(ownerKey))
            threads.forEach { t ->
                val peerKey = AccountKeyEncoder.encode(t.username)
                if (peerKey.isEmpty()) return@forEach
                val cv = ContentValues().apply {
                    put("owner_key", ownerKey)
                    put("peer_key", peerKey)
                    put("peer_username", t.username)
                    put("is_admin", if (t.isAdmin) 1 else 0)
                    put("profile_photo", t.profilePhotoBase64)
                    put("chat_public_key", t.chatPublicKey)
                    put("last_seen_ms", t.lastSeenMs)
                    put("unread_count", t.unreadCount)
                    put("last_message", t.lastMessage)
                    put("last_message_from_me", if (t.lastMessageFromMe) 1 else 0)
                    put("last_message_at_ms", t.lastMessageAtMs)
                }
                db.insertWithOnConflict("chat_threads_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadChatThreadsCache(ownerUsername: String): List<ChatThreadSummary> {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        if (ownerKey.isEmpty()) return emptyList()
        val list = mutableListOf<ChatThreadSummary>()
        readableDatabase.rawQuery(
            """
            SELECT peer_username, is_admin, profile_photo, chat_public_key, last_seen_ms,
                   unread_count, last_message, last_message_from_me, last_message_at_ms
            FROM chat_threads_cache
            WHERE owner_key = ?
            ORDER BY last_message_at_ms DESC, peer_username COLLATE NOCASE ASC
            """.trimIndent(),
            arrayOf(ownerKey)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ChatThreadSummary(
                        username = c.getString(0),
                        isAdmin = c.getInt(1) != 0,
                        profilePhotoBase64 = c.getString(2),
                        chatPublicKey = c.getString(3),
                        isOnline = false,
                        lastSeenMs = c.getLong(4),
                        isTyping = false,
                        unreadCount = c.getInt(5),
                        lastMessage = c.getString(6),
                        lastMessageFromMe = c.getInt(7) != 0,
                        lastMessageAtMs = c.getLong(8)
                    )
                )
            }
        }
        return list
    }

    fun saveChatConversationCache(
        ownerUsername: String,
        peerUsername: String,
        messages: List<ChatMessageItem>,
        reactions: Map<String, Map<String, String>>
    ) {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        val peerKey = AccountKeyEncoder.encode(peerUsername)
        if (ownerKey.isEmpty() || peerKey.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("chat_messages_cache", "owner_key = ? AND peer_key = ?", arrayOf(ownerKey, peerKey))
            messages.filterNot { it.id.startsWith("local_") }.forEach { m ->
                db.insertWithOnConflict(
                    "chat_messages_cache",
                    null,
                    chatMessageContentValues(ownerKey, peerKey, m),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.delete("chat_reactions_cache", "owner_key = ? AND peer_key = ?", arrayOf(ownerKey, peerKey))
            reactions.forEach { (msgId, senderMap) ->
                senderMap.forEach { (sender, emoji) ->
                    if (emoji.isNotBlank()) {
                        val cv = ContentValues().apply {
                            put("owner_key", ownerKey)
                            put("peer_key", peerKey)
                            put("message_id", msgId)
                            put("sender", sender)
                            put("emoji", emoji)
                        }
                        db.insertWithOnConflict("chat_reactions_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertCachedChatMessage(ownerUsername: String, peerUsername: String, msg: ChatMessageItem) {
        if (msg.id.isBlank() || msg.id.startsWith("local_")) return
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        val peerKey = AccountKeyEncoder.encode(peerUsername)
        if (ownerKey.isEmpty() || peerKey.isEmpty()) return
        writableDatabase.insertWithOnConflict(
            "chat_messages_cache",
            null,
            chatMessageContentValues(ownerKey, peerKey, msg),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun upsertCachedChatReaction(
        ownerUsername: String,
        peerUsername: String,
        messageId: String,
        sender: String,
        emoji: String
    ) {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        val peerKey = AccountKeyEncoder.encode(peerUsername)
        if (ownerKey.isEmpty() || peerKey.isEmpty() || messageId.isBlank() || sender.isBlank()) return
        if (emoji.isBlank()) {
            writableDatabase.delete(
                "chat_reactions_cache",
                "owner_key = ? AND peer_key = ? AND message_id = ? AND sender = ?",
                arrayOf(ownerKey, peerKey, messageId, sender)
            )
        } else {
            val cv = ContentValues().apply {
                put("owner_key", ownerKey)
                put("peer_key", peerKey)
                put("message_id", messageId)
                put("sender", sender)
                put("emoji", emoji)
            }
            writableDatabase.insertWithOnConflict("chat_reactions_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun deleteCachedChatMessage(ownerUsername: String, messageId: String) {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        if (ownerKey.isEmpty() || messageId.isBlank()) return
        val db = writableDatabase
        db.delete("chat_messages_cache", "owner_key = ? AND id = ?", arrayOf(ownerKey, messageId))
        db.delete("chat_reactions_cache", "owner_key = ? AND message_id = ?", arrayOf(ownerKey, messageId))
    }

    fun loadChatMessagesCache(ownerUsername: String, peerUsername: String): List<ChatMessageItem> {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        val peerKey = AccountKeyEncoder.encode(peerUsername)
        if (ownerKey.isEmpty() || peerKey.isEmpty()) return emptyList()
        val list = mutableListOf<ChatMessageItem>()
        readableDatabase.rawQuery(
            """
            SELECT id, from_username, to_username, text, from_me, is_read, is_delivered,
                   created_at_ms, is_legacy_plaintext, decryption_failed
            FROM chat_messages_cache
            WHERE owner_key = ? AND peer_key = ?
            ORDER BY created_at_ms ASC
            """.trimIndent(),
            arrayOf(ownerKey, peerKey)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ChatMessageItem(
                        id = c.getString(0),
                        fromUsername = c.getString(1),
                        toUsername = c.getString(2),
                        text = c.getString(3),
                        fromMe = c.getInt(4) != 0,
                        isRead = c.getInt(5) != 0,
                        createdAtMs = c.getLong(7),
                        isDelivered = c.getInt(6) != 0,
                        isLegacyPlaintext = c.getInt(8) != 0,
                        decryptionFailed = c.getInt(9) != 0
                    )
                )
            }
        }
        return list
    }

    fun loadChatReactionsCache(ownerUsername: String, peerUsername: String): Map<String, Map<String, String>> {
        val ownerKey = AccountKeyEncoder.encode(ownerUsername)
        val peerKey = AccountKeyEncoder.encode(peerUsername)
        if (ownerKey.isEmpty() || peerKey.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, MutableMap<String, String>>()
        readableDatabase.rawQuery(
            """
            SELECT message_id, sender, emoji
            FROM chat_reactions_cache
            WHERE owner_key = ? AND peer_key = ?
            """.trimIndent(),
            arrayOf(ownerKey, peerKey)
        ).use { c ->
            while (c.moveToNext()) {
                val msgId = c.getString(0)
                val sender = c.getString(1)
                val emoji = c.getString(2)
                if (emoji.isNotBlank()) {
                    result.getOrPut(msgId) { LinkedHashMap() }[sender] = emoji
                }
            }
        }
        return result.mapValues { it.value.toMap() }
    }

    fun clearAllChatCache() {
        runCatching {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete("chat_threads_cache", null, null)
                db.delete("chat_messages_cache", null, null)
                db.delete("chat_reactions_cache", null, null)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun chatMessageContentValues(
        ownerKey: String,
        peerKey: String,
        m: ChatMessageItem
    ): ContentValues = ContentValues().apply {
        put("owner_key", ownerKey)
        put("peer_key", peerKey)
        put("id", m.id)
        put("from_username", m.fromUsername)
        put("to_username", m.toUsername)
        put("text", m.text)
        put("from_me", if (m.fromMe) 1 else 0)
        put("is_read", if (m.isRead) 1 else 0)
        put("is_delivered", if (m.isDelivered) 1 else 0)
        put("created_at_ms", m.createdAtMs)
        put("is_legacy_plaintext", if (m.isLegacyPlaintext) 1 else 0)
        put("decryption_failed", if (m.decryptionFailed) 1 else 0)
    }

    fun recordTrashTombstones(kind: String, ids: Collection<String>, deletedAtMs: Long) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id -> insertTrashTombstoneInDb(db, kind, id, deletedAtMs) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertTrashTombstoneInDb(db: SQLiteDatabase, kind: String, itemId: String, deletedAtMs: Long) {
        val cv = ContentValues().apply {
            put("kind", kind)
            put("item_id", itemId)
            put("deleted_at_ms", deletedAtMs)
        }
        db.insertWithOnConflict("trash_tombstones", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun readTrashTombstones(db: SQLiteDatabase, kind: String): Map<String, Long> {
        val map = LinkedHashMap<String, Long>()
        db.rawQuery(
            "SELECT item_id, deleted_at_ms FROM trash_tombstones WHERE kind = ?",
            arrayOf(kind)
        ).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getLong(1)
            }
        }
        return map
    }

    companion object {
        private const val DB_NAME = "hisaab_mobile.db"
        const val DB_VERSION = 11
        const val TOMBSTONE_KHATA_ENTRY = "khata_entry"
        const val TOMBSTONE_KHATA_ACCOUNT = "khata_account"
    }
}
