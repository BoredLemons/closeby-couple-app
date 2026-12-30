package com.closeby.app.data.chat

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.closeby.app.data.model.PartnerRole
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ChatDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MESSAGES (
                id TEXT PRIMARY KEY,
                thread_key TEXT NOT NULL,
                sender_uid TEXT NOT NULL,
                sender_role TEXT NOT NULL,
                is_mine INTEGER NOT NULL,
                type TEXT NOT NULL,
                text TEXT NOT NULL,
                reply_to_id TEXT NOT NULL,
                reply_to_author TEXT NOT NULL,
                reply_to_preview TEXT NOT NULL,
                local_photo_path TEXT NOT NULL,
                photo_mime_type TEXT NOT NULL,
                photo_byte_size INTEGER NOT NULL,
                status TEXT NOT NULL,
                created_at_millis INTEGER NOT NULL,
                reactions_json TEXT NOT NULL,
                my_reactions_json TEXT NOT NULL,
                is_unread INTEGER NOT NULL,
                decrypt_failed INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_chat_thread_time ON $TABLE_MESSAGES(thread_key, created_at_millis)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DRIVE_PENDING (
                message_id TEXT PRIMARY KEY,
                drive_file_id TEXT NOT NULL,
                uploaded_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_META (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations
    }

    fun insertOrReplace(threadKey: String, message: ChatMessage) {
        val values = ContentValues().apply {
            put("id", message.id)
            put("thread_key", threadKey)
            put("sender_uid", message.senderUid)
            put("sender_role", message.senderRole.name)
            put("is_mine", if (message.isMine) 1 else 0)
            put("type", message.type.name)
            put("text", message.text)
            put("reply_to_id", message.replyToId)
            put("reply_to_author", message.replyToAuthor)
            put("reply_to_preview", message.replyToPreview)
            put("local_photo_path", message.localPhotoPath)
            put("photo_mime_type", message.photoMimeType)
            put("photo_byte_size", message.photoByteSize)
            put("status", message.status.name)
            put("created_at_millis", message.createdAtMillis)
            put("reactions_json", encodeReactions(message.reactions))
            put("my_reactions_json", encodeMyReactions(message.myReactions))
            put("is_unread", if (message.isUnread) 1 else 0)
            put("decrypt_failed", if (message.decryptFailed) 1 else 0)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_MESSAGES,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun hasMessage(id: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_MESSAGES WHERE id = ? LIMIT 1",
            arrayOf(id)
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    fun getMessageById(id: String): ChatMessage? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_MESSAGES WHERE id = ? LIMIT 1",
            arrayOf(id)
        ).use { cursor ->
            return if (cursor.moveToFirst()) readMessage(cursor) else null
        }
    }

    fun getMessages(threadKey: String): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_MESSAGES WHERE thread_key = ? ORDER BY created_at_millis ASC",
            arrayOf(threadKey)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(readMessage(cursor))
            }
        }
        return list
    }

    fun getUnreadCount(threadKey: String): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_MESSAGES WHERE thread_key = ? AND is_unread = 1 AND is_mine = 0",
            arrayOf(threadKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun getUnreadPartnerMessages(threadKey: String): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_MESSAGES WHERE thread_key = ? AND is_unread = 1 AND is_mine = 0",
            arrayOf(threadKey)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(readMessage(cursor))
            }
        }
        return list
    }

    fun markAllRead(threadKey: String) {
        val values = ContentValues().apply { put("is_unread", 0) }
        writableDatabase.update(
            TABLE_MESSAGES,
            values,
            "thread_key = ? AND is_unread = 1",
            arrayOf(threadKey)
        )
    }

    fun markMessagesReadByRole(threadKey: String, readerRole: PartnerRole) {
        val values = ContentValues().apply {
            put("is_unread", 0)
            put("status", ChatDeliveryStatus.READ.name)
        }
        writableDatabase.update(
            TABLE_MESSAGES,
            values,
            "thread_key = ? AND sender_role != ? AND type != ?",
            arrayOf(threadKey, readerRole.name, ChatMessageType.SYSTEM.name)
        )
    }

    fun updateStatus(id: String, status: ChatDeliveryStatus) {
        val current = getMessageById(id)?.status ?: return
        val allowed = when {
            status == ChatDeliveryStatus.FAILED ->
                current == ChatDeliveryStatus.SENDING || current == ChatDeliveryStatus.FAILED
            status == ChatDeliveryStatus.SENDING && current == ChatDeliveryStatus.FAILED -> true
            else -> statusRank(status) > statusRank(current)
        }
        if (!allowed) return
        val values = ContentValues().apply { put("status", status.name) }
        writableDatabase.update(TABLE_MESSAGES, values, "id = ?", arrayOf(id))
    }

    private fun statusRank(status: ChatDeliveryStatus): Int = when (status) {
        ChatDeliveryStatus.FAILED -> -1
        ChatDeliveryStatus.SENDING -> 0
        ChatDeliveryStatus.SENT -> 1
        ChatDeliveryStatus.DELIVERED -> 2
        ChatDeliveryStatus.READ -> 3
    }

    fun applyReaction(id: String, emoji: String, active: Boolean, isMine: Boolean) {
        val current = getMessageById(id) ?: return
        val counts = current.reactions.toMutableMap()
        val mine = current.myReactions.toMutableSet()

        if (isMine) {
            val wasActive = emoji in mine
            if (active && !wasActive) {
                mine.add(emoji)
                counts[emoji] = (counts[emoji] ?: 0) + 1
            } else if (!active && wasActive) {
                mine.remove(emoji)
                val next = (counts[emoji] ?: 1) - 1
                if (next > 0) counts[emoji] = next else counts.remove(emoji)
            }
        } else {
            val myContrib = if (emoji in mine) 1 else 0
            val next = myContrib + (if (active) 1 else 0)
            if (next > 0) counts[emoji] = next else counts.remove(emoji)
        }

        val values = ContentValues().apply {
            put("reactions_json", encodeReactions(counts))
            put("my_reactions_json", encodeMyReactions(mine))
        }
        writableDatabase.update(TABLE_MESSAGES, values, "id = ?", arrayOf(id))
    }

    fun deleteLocalMessage(id: String) {
        val existing = getMessageById(id)
        if (existing != null && existing.localPhotoPath.isNotBlank()) {
            runCatching { File(existing.localPhotoPath).delete() }
        }
        writableDatabase.delete(TABLE_MESSAGES, "id = ?", arrayOf(id))
    }

    fun addPendingDriveRelay(messageId: String, driveFileId: String, uploadedAtMillis: Long) {
        val values = ContentValues().apply {
            put("message_id", messageId)
            put("drive_file_id", driveFileId)
            put("uploaded_at_millis", uploadedAtMillis)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_DRIVE_PENDING,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getPendingDriveRelay(messageId: String): PendingDriveRelay? {
        readableDatabase.rawQuery(
            "SELECT message_id, drive_file_id, uploaded_at_millis FROM $TABLE_DRIVE_PENDING WHERE message_id = ? LIMIT 1",
            arrayOf(messageId)
        ).use { cursor ->
            return if (cursor.moveToFirst()) {
                PendingDriveRelay(
                    messageId = cursor.getString(0),
                    driveFileId = cursor.getString(1),
                    uploadedAtMillis = cursor.getLong(2)
                )
            } else null
        }
    }

    fun getOldPendingDriveRelays(olderThanMillis: Long): List<PendingDriveRelay> {
        val list = mutableListOf<PendingDriveRelay>()
        readableDatabase.rawQuery(
            "SELECT message_id, drive_file_id, uploaded_at_millis FROM $TABLE_DRIVE_PENDING WHERE uploaded_at_millis < ?",
            arrayOf(olderThanMillis.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    PendingDriveRelay(
                        messageId = cursor.getString(0),
                        driveFileId = cursor.getString(1),
                        uploadedAtMillis = cursor.getLong(2)
                    )
                )
            }
        }
        return list
    }

    fun removePendingDriveRelay(messageId: String) {
        writableDatabase.delete(TABLE_DRIVE_PENDING, "message_id = ?", arrayOf(messageId))
    }

    fun getMeta(key: String): String? {
        readableDatabase.rawQuery(
            "SELECT value FROM $TABLE_META WHERE key = ? LIMIT 1",
            arrayOf(key)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    fun setMeta(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_META,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteMeta(key: String) {
        writableDatabase.delete(TABLE_META, "key = ?", arrayOf(key))
    }

    private fun readMessage(cursor: android.database.Cursor): ChatMessage {
        val senderRole = runCatching {
            PartnerRole.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("sender_role")))
        }.getOrDefault(PartnerRole.BOY)
        val type = runCatching {
            ChatMessageType.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("type")))
        }.getOrDefault(ChatMessageType.TEXT)
        val status = runCatching {
            ChatDeliveryStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status")))
        }.getOrDefault(ChatDeliveryStatus.SENT)

        return ChatMessage(
            id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
            senderUid = cursor.getString(cursor.getColumnIndexOrThrow("sender_uid")),
            senderRole = senderRole,
            isMine = cursor.getInt(cursor.getColumnIndexOrThrow("is_mine")) == 1,
            type = type,
            text = cursor.getString(cursor.getColumnIndexOrThrow("text")),
            replyToId = cursor.getString(cursor.getColumnIndexOrThrow("reply_to_id")),
            replyToAuthor = cursor.getString(cursor.getColumnIndexOrThrow("reply_to_author")),
            replyToPreview = cursor.getString(cursor.getColumnIndexOrThrow("reply_to_preview")),
            localPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("local_photo_path")),
            photoMimeType = cursor.getString(cursor.getColumnIndexOrThrow("photo_mime_type")),
            photoByteSize = cursor.getLong(cursor.getColumnIndexOrThrow("photo_byte_size")),
            status = status,
            createdAtMillis = cursor.getLong(cursor.getColumnIndexOrThrow("created_at_millis")),
            reactions = decodeReactions(cursor.getString(cursor.getColumnIndexOrThrow("reactions_json"))),
            myReactions = decodeMyReactions(cursor.getString(cursor.getColumnIndexOrThrow("my_reactions_json"))),
            isUnread = cursor.getInt(cursor.getColumnIndexOrThrow("is_unread")) == 1,
            decryptFailed = cursor.getInt(cursor.getColumnIndexOrThrow("decrypt_failed")) == 1
        )
    }

    private fun encodeReactions(reactions: Map<String, Int>): String {
        val obj = JSONObject()
        reactions.forEach { (k, v) -> if (v > 0) obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeReactions(json: String): Map<String, Int> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, Int>()
            obj.keys().forEach { key ->
                val value = obj.optInt(key, 0)
                if (value > 0) map[key] = value
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun encodeMyReactions(myReactions: Set<String>): String {
        val arr = JSONArray()
        myReactions.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeMyReactions(json: String): Set<String> {
        if (json.isBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(json)
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) set.add(item)
            }
            set
        }.getOrDefault(emptySet())
    }

    companion object {
        private const val DB_NAME = "closeby_chat.db"
        private const val DB_VERSION = 1
        private const val TABLE_MESSAGES = "chat_messages"
        private const val TABLE_DRIVE_PENDING = "drive_relay_pending"
        private const val TABLE_META = "chat_meta"
    }
}
