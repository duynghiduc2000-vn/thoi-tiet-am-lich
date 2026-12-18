package com.mrwind.vn

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Màn hình TRONG SUỐT, không có giao diện: mở khi chạm vào khối thời tiết trên widget.
 * Vì lúc này app đang ở phía trước nên lấy được GPS mà không cần quyền vị trí chạy nền:
 * lấy vị trí mới -> tải lại thời tiết -> cập nhật mọi widget -> tự đóng.
 * Chưa có quyền vị trí thì xin quyền (chỉ khi đang ở chế độ vị trí tự động); từ chối thì vẫn tải lại thời tiết cho vị trí cũ.
 */
class LocationRefreshActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ -> startRefresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val needsPermission = AppPrefs.isAutoLocation(this) && !hasLocationPermission()
        if (needsPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        } else {
            startRefresh()
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun startRefresh() {
        Toast.makeText(this, "Đang cập nhật vị trí và thời tiết...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                // refreshLocation = true: chỉ thực sự lấy GPS khi đang ở chế độ vị trí tự động và đã có quyền
                WeatherService.syncWeather(applicationContext, refreshLocation = true)
            } catch (_: Exception) {
            } finally {
                finish()
            }
        }
    }
}
