package com.mrwind.vn

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast

/**
 * Mở khóa nhật kí bằng vân tay. Dùng BiometricPrompt có sẵn của hệ điều hành (Android 10 trở lên),
 * không cần thêm thư viện. Cần khai báo quyền USE_BIOMETRIC trong AndroidManifest.xml.
 */
object DiaryBiometric {

    fun Context.findActivity(): Activity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    /** Máy có cảm biến vân tay và đã đăng ký ít nhất 1 vân tay hay chưa. */
    @SuppressLint("NewApi")
    @Suppress("DEPRECATION")
    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                bm.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                ) == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Hiện hộp thoại vân tay. [onSuccess] khi quét đúng; [onFailOrCancel] khi người dùng hủy / bấm "Dùng mã PIN" / lỗi.
     */
    @SuppressLint("NewApi")
    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailOrCancel: () -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            onFailOrCancel()
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onFailOrCancel()
            return
        }
        try {
            val executor = activity.mainExecutor
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton("Dùng mã PIN", executor) { _, _ -> onFailOrCancel() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            }
            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFailOrCancel()
                    }

                    override fun onAuthenticationFailed() {
                        // Quét chưa khớp: hộp thoại vẫn mở để thử lại
                    }
                }
            )
        } catch (e: SecurityException) {
            Toast.makeText(
                context,
                "Thiếu quyền USE_BIOMETRIC trong AndroidManifest.xml nên chưa dùng được vân tay",
                Toast.LENGTH_LONG
            ).show()
            onFailOrCancel()
        } catch (_: Exception) {
            onFailOrCancel()
        }
    }
}
