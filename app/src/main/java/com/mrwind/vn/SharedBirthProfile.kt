package com.mrwind.vn

import android.content.Context

/**
 * Thông tin điền sẵn cho các thẻ Tử vi, Bản đồ sao, Bát tự, Cung phi, Thần số học.
 * Lấy từ Cài đặt > Thông tin cá nhân (họ tên, ngày sinh, giới tính). Chỉ để điền sẵn vào form:
 * người dùng vẫn nhập hoặc sửa được, và sửa ở form không ghi ngược lại Thông tin cá nhân.
 */
data class SharedBirth(
    val day: Int,
    val month: Int,
    val year: Int,
    val isMale: Boolean,
    val fullName: String = "",
    val firstName: String = ""
) {
    /** Tên điền sẵn vừa với ô nhập giới hạn [max] ký tự: họ tên đầy đủ nếu vừa, không thì chỉ tên gọi. */
    fun nameFor(max: Int): String = when {
        fullName.length <= max -> fullName
        firstName.length <= max -> firstName
        else -> firstName.take(max)
    }
}

object SharedBirthStore {
    fun load(context: Context): SharedBirth? {
        return try {
            PersonalInfoStore.load(context)?.let {
                SharedBirth(it.day, it.month, it.year, it.isMale, it.fullName, it.firstName.trim())
            }
        } catch (_: Exception) {
            null
        }
    }
}
