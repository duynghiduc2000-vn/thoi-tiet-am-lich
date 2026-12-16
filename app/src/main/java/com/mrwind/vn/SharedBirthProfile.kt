package com.mrwind.vn

import android.content.Context

/**
 * Ngày sinh + giới tính dùng chung cho các thẻ Tử vi, Bản đồ sao, Bát tự, Cung phi, Thần số học
 * (nhập 1 lần ở đầu trang Tính năng của giao diện gọn). Chưa nhập thì lấy từ Cài đặt > Thông tin cá nhân (nếu có).
 */
data class SharedBirth(val day: Int, val month: Int, val year: Int, val isMale: Boolean)

object SharedBirthStore {
    private const val PREFS = "shared_birth_prefs"
    private const val K_DAY = "day"
    private const val K_MONTH = "month"
    private const val K_YEAR = "year"
    private const val K_MALE = "is_male"

    private fun valid(d: Int, m: Int, y: Int) = d in 1..31 && m in 1..12 && y in 1900..2200

    fun load(context: Context): SharedBirth? {
        return try {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = p.getInt(K_DAY, 0)
            val m = p.getInt(K_MONTH, 0)
            val y = p.getInt(K_YEAR, 0)
            if (valid(d, m, y)) {
                SharedBirth(d, m, y, p.getBoolean(K_MALE, true))
            } else {
                PersonalInfoStore.load(context)
                    ?.takeIf { valid(it.day, it.month, it.year) }
                    ?.let { SharedBirth(it.day, it.month, it.year, it.isMale) }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, b: SharedBirth) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(K_DAY, b.day)
                .putInt(K_MONTH, b.month)
                .putInt(K_YEAR, b.year)
                .putBoolean(K_MALE, b.isMale)
                .apply()
        } catch (_: Exception) {
        }
    }
}
