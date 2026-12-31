package com.mrwind.vn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phần sao lưu thêm: tùy chọn Màn hình khóa, nhật ký tâm trạng, kết quả MBTI, sổ nợ, danh sách đi chợ.
 * Chỉ các khóa liệt kê ở đây được ghi / đọc. Không gồm ảnh hình khóa và công tắc bật hình khóa.
 */
internal object ExtraBackup {
    private const val LOCK = "lock_calendar"
    private const val MOOD = "mood_log_prefs"
    private const val MOOD_KEY = "mood_log_entries"
    private const val MBTI = "mbti_store"
    private const val MAX_MOOD = 3000

    private val LOCK_BOOLS = listOf("bottom", "blur", "custom_pos", "birthday_deco", "qr", "qr_mask", "map", "place_scene",
        "qr_frame", "quote", "quote_frame", "quote_bold", "quote_italic", "quote_underline", "quote_daily", "weather", "weather_place", "weather_frame")
    private val LOCK_INTS = mapOf("mode" to 10, "scene_kind" to 5, "card_color" to 7, "art" to 7)
    private val LOCK_FLOATS = listOf("dim", "pos", "pos_min", "pos_max", "pos_last")

    private fun prefs(c: Context, name: String) = c.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun export(context: Context): JSONObject {
        val all = prefs(context, LOCK).all
        val lock = JSONObject()
        LOCK_BOOLS.forEach { k -> (all[k] as? Boolean)?.let { lock.put(k, it) } }
        LOCK_INTS.keys.forEach { k -> (all[k] as? Int)?.let { lock.put(k, it) } }
        LOCK_FLOATS.forEach { k -> (all[k] as? Float)?.takeIf { it.isFinite() }?.let { lock.put(k, it.toDouble()) } }
        (all["quote_text"] as? String)?.let { lock.put("quote_text", it) }
        (all["quote_color"] as? Int)?.let { lock.put("quote_color", it) }

        val mood = try {
            JSONArray(prefs(context, MOOD).getString(MOOD_KEY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        val mbti = JSONObject()
            .put("answers", prefs(context, MBTI).getString("answers", "").orEmpty())
            .put("history", prefs(context, MBTI).getString("history", "").orEmpty())

        return JSONObject().put("lockScreen", lock).put("moodLog", mood).put("mbti", mbti)
            .put("debtShop", DebtShopStore.export(context))
    }

    /** [extras] = null (file sao lưu cũ) thì giữ nguyên dữ liệu trên máy. */
    fun restore(context: Context, extras: JSONObject?) {
        if (extras == null) return
        DebtShopStore.restore(context, extras.optJSONObject("debtShop"))
        extras.optJSONObject("lockScreen")?.let { lock ->
            val e = prefs(context, LOCK).edit()
            LOCK_BOOLS.forEach { k ->
                val v = lock.opt(k) as? Boolean
                if (v != null) e.putBoolean(k, v) else e.remove(k)
            }
            LOCK_INTS.forEach { (k, max) ->
                val v = lock.opt(k) as? Int
                if (v != null && v in 0..max) e.putInt(k, v) else e.remove(k)
            }
            LOCK_FLOATS.forEach { k ->
                val v = (lock.opt(k) as? Number)?.toFloat()
                if (v != null && v in 0f..1f) e.putFloat(k, v) else e.remove(k)
            }
            val quote = lock.opt("quote_text") as? String
            if (quote != null) e.putString("quote_text", quote.take(LockCalendar.QUOTE_MAX)) else e.remove("quote_text")
            val quoteColor = lock.opt("quote_color") as? Int
            if (quoteColor != null) e.putInt("quote_color", quoteColor) else e.remove("quote_color")
            e.commit()
        }
        extras.optJSONArray("moodLog")?.let { arr ->
            val out = JSONArray()
            for (i in maxOf(0, arr.length() - MAX_MOOD) until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val d = o.optString("d")
                val id = o.optString("id")
                val h = o.optInt("h", -1)
                if (d.isEmpty() || d.length > 16 || id.isEmpty() || id.length > 32 || h !in 0..23) continue
                out.put(JSONObject().put("d", d).put("h", h).put("m", o.optInt("m", 0).coerceIn(0, 59))
                    .put("id", id).put("w", o.optInt("w", -1)))
            }
            prefs(context, MOOD).edit().putString(MOOD_KEY, out.toString()).commit()
        }
        extras.optJSONObject("mbti")?.let { o ->
            val answers = o.optString("answers").takeIf { s -> s.length <= 40 && s.all { it in '0'..'4' } } ?: ""
            val history = o.optString("history").split('\n')
                .filter { it.contains('|') && it.length <= 60 }.take(10).joinToString("\n")
            prefs(context, MBTI).edit().putString("answers", answers).putString("history", history).commit()
        }
        LockCalendar.refreshAsync(context) // bỏ qua nếu hình khóa đang tắt
    }
}
