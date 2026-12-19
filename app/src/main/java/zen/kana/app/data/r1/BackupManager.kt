package zen.kana.app.data.r1

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup/restore r1: playlist, favorit, pengaturan, equalizer, dan statistik
 * ke folder pilihan pengguna (SAF, izin persisten — selamat dari uninstall).
 *
 * Keamanan: hanya file SharedPreferences dalam [BACKUP_PREFS] yang disertakan.
 * Preferensi autentikasi (login YT Music) TIDAK pernah masuk backup, dan
 * kunci [EXCLUDED_KEYS] (URI folder unduhan yang spesifik perangkat) dibuang.
 */
object BackupManager {

    const val BACKUP_FORMAT = "kana-backup"
    const val BACKUP_VERSION = 1

    /** File prefs yang aman dibackup. Auth sengaja tidak ada di sini. */
    val BACKUP_PREFS = listOf(
        "kana_settings",
        "kana_playlists",
        "kana_favorites",
        "kana_history_store",
        "kana_equalizer"
    )

    private val EXCLUDED_KEYS = setOf("download_tree_uri")

    /** Serialisasi seluruh prefs allowlist menjadi JSON backup. */
    fun exportToJson(context: Context): String {
        val root = JSONObject()
        root.put("format", BACKUP_FORMAT)
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        val prefsObj = JSONObject()
        for (name in BACKUP_PREFS) {
            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            prefsObj.put(name, encodePrefs(prefs))
        }
        root.put("prefs", prefsObj)
        return root.toString()
    }

    internal fun encodePrefs(prefs: SharedPreferences): JSONObject {
        val obj = JSONObject()
        for ((key, value) in prefs.all) {
            if (key in EXCLUDED_KEYS) continue
            val wrapped = encodeValue(value) ?: continue
            obj.put(key, wrapped)
        }
        return obj
    }

    internal fun encodeValue(value: Any?): JSONObject? = when (value) {
        is String -> JSONObject().put("t", "s").put("v", value)
        is Boolean -> JSONObject().put("t", "b").put("v", value)
        is Int -> JSONObject().put("t", "i").put("v", value)
        is Long -> JSONObject().put("t", "l").put("v", value)
        is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
        is Set<*> -> JSONObject().put("t", "ss")
            .put("v", JSONArray(value.filterIsInstance<String>()))
        else -> null
    }

    /** Validasi + terapkan JSON backup. Mengembalikan false bila tidak valid. */
    fun importFromJson(context: Context, json: String): Boolean {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return false
        if (root.optString("format") != BACKUP_FORMAT) return false
        if (root.optInt("version", -1) > BACKUP_VERSION) return false
        val prefsObj = root.optJSONObject("prefs") ?: return false
        var applied = false
        for (name in BACKUP_PREFS) {
            val entries = prefsObj.optJSONObject(name) ?: continue
            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            val keys = entries.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key in EXCLUDED_KEYS) continue
                val wrapped = entries.optJSONObject(key) ?: continue
                applyValue(editor, key, wrapped)
            }
            editor.apply()
            applied = true
        }
        return applied
    }

    private fun applyValue(editor: SharedPreferences.Editor, key: String, wrapped: JSONObject) {
        when (wrapped.optString("t")) {
            "s" -> editor.putString(key, wrapped.optString("v"))
            "b" -> editor.putBoolean(key, wrapped.optBoolean("v"))
            "i" -> editor.putInt(key, wrapped.optInt("v"))
            "l" -> editor.putLong(key, wrapped.optLong("v"))
            "f" -> editor.putFloat(key, wrapped.optDouble("v").toFloat())
            "ss" -> {
                val arr = wrapped.optJSONArray("v") ?: JSONArray()
                val set = LinkedHashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                editor.putStringSet(key, set)
            }
        }
    }

    /** Tulis backup ke folder SAF [treeUri]. Mengembalikan nama file atau null. */
    fun writeBackupToFolder(context: Context, treeUri: Uri): String? {
        return runCatching {
            val fileName = "kana-backup-${System.currentTimeMillis()}.json"
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val fileUri = DocumentsContract.createDocument(
                context.contentResolver, parentUri, "application/json", fileName
            ) ?: return null
            context.contentResolver.openOutputStream(fileUri)?.use { out ->
                out.write(exportToJson(context).toByteArray(Charsets.UTF_8))
            } ?: return null
            fileName
        }.getOrNull()
    }

    /** Baca + terapkan backup dari file SAF [fileUri]. */
    fun restoreFromFile(context: Context, fileUri: Uri): Boolean {
        val json = runCatching {
            context.contentResolver.openInputStream(fileUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull() ?: return false
        return importFromJson(context, json)
    }
}
