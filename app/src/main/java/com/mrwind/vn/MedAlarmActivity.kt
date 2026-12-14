package com.mrwind.vn

import android.app.AlarmManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Màn hình báo thức của Thuốc và Thói quen (hiện trên màn hình khóa, tự bật sáng màn hình).
 * Thuốc: Đã uống / Báo lại 10 phút / Bỏ qua. Thói quen: Đã xong (+1) / Nhắc lại sau 1 giờ / Tắt.
 * Chuông + rung do thông báo (MedHelper.postReminder) phát, bấm nút nào cũng xóa thông báo nên chuông dừng ngay.
 */
class MedAlarmActivity : ComponentActivity() {

    private var kind by mutableStateOf(MedHelper.KIND_MED)
    private var itemId by mutableStateOf("")
    private var date by mutableStateOf("")
    private var minute by mutableStateOf(0)

    private fun readIntent(i: Intent?) {
        kind = i?.getIntExtra(MedHelper.EXTRA_KIND, MedHelper.KIND_MED) ?: MedHelper.KIND_MED
        itemId = i?.getStringExtra(MedHelper.EXTRA_ID).orEmpty()
        date = i?.getStringExtra(MedHelper.EXTRA_DATE).orEmpty()
        minute = i?.getIntExtra(MedHelper.EXTRA_MIN, 0) ?: 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        readIntent(intent)

        setContent {
            val k = kind
            val id = itemId
            val med = remember(id, k) { if (k == MedHelper.KIND_MED) MedHelper.loadAll(this).firstOrNull { it.id == id } else null }
            val habit = remember(id, k) { if (k == MedHelper.KIND_HABIT) HabitHelper.loadAll(this).firstOrNull { it.id == id } else null }
            val title = med?.name ?: habit?.name ?: "Nhắc nhở"
            val sub = when {
                med != null -> {
                    val t = MedHelper.timingLabel(med.timing)
                    if (t.isEmpty()) med.doseText else "${med.doseText} · $t"
                }
                habit != null -> if (habit.kind == 1) "Mục tiêu ${habit.target} ${habit.unit}".trim() else "Thói quen hằng ngày"
                else -> ""
            }
            val clock = if (k == MedHelper.KIND_MED) BillHelper.timeLabel(minute) else MedHelper.hhmm(System.currentTimeMillis())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF14121A))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    if (k == MedHelper.KIND_MED) "ĐẾN GIỜ UỐNG THUỐC" else "THÓI QUEN",
                    color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(clock, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                if (sub.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(sub, color = Color(0xFFC9C0A0), fontSize = 16.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(44.dp))

                Button(
                    onClick = {
                        if (k == MedHelper.KIND_MED) MedHelper.setDose(this@MedAlarmActivity, id, date, minute, MedHelper.STATUS_TAKEN)
                        else HabitHelper.markFromNotification(this@MedAlarmActivity, id)
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD54F))
                ) {
                    Text(
                        if (k == MedHelper.KIND_MED) "Đã uống" else "Đã xong",
                        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A1405)
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        MedHelper.cancelNotification(this@MedAlarmActivity, id)
                        val pi = MedHelper.alarmPi(
                            this@MedAlarmActivity, MedHelper.ACTION_REMIND, k, id, date, minute,
                            (if (k == MedHelper.KIND_MED) "med_snz_" else "hab_snz_") + id
                        )
                        MedHelper.scheduleAt(this@MedAlarmActivity, System.currentTimeMillis() + MedHelper.laterMillis(k), pi)
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(
                        if (k == MedHelper.KIND_MED) "Báo lại 10 phút" else "Nhắc lại sau 1 giờ",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        if (k == MedHelper.KIND_MED) MedHelper.setDose(this@MedAlarmActivity, id, date, minute, MedHelper.STATUS_SKIPPED)
                        else MedHelper.cancelNotification(this@MedAlarmActivity, id)
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(
                        if (k == MedHelper.KIND_MED) "Bỏ qua liều này" else "Tắt",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }
}
