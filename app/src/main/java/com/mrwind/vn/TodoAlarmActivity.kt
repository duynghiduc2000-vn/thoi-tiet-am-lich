package com.mrwind.vn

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
 * Màn hình báo thức của Việc cần làm (hiện trên màn hình khóa, tự bật sáng màn hình).
 * Ba nút: Đã xong / Báo lại 5 phút / Tắt. Chuông + rung do thông báo (TodoHelper.showAlarmNotification) phát,
 * bấm nút nào cũng xóa thông báo nên chuông dừng ngay.
 */
class TodoAlarmActivity : ComponentActivity() {

    private var taskId by mutableStateOf<String?>(null)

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
        taskId = intent?.getStringExtra(TodoHelper.EXTRA_TASK_ID)

        setContent {
            val id = taskId
            val task = remember(id) { TodoHelper.peekTodayTasks(this).firstOrNull { it.id == id } }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF14121A))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("⏰", fontSize = 56.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    task?.timeFormatted ?: "",
                    color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    task?.title ?: "Việc cần làm",
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(48.dp))

                Button(
                    onClick = {
                        id?.let { TodoHelper.markTaskDone(this@TodoAlarmActivity, it) }
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3DBE7A))
                ) { Text("Đã xong", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White) }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        id?.let { TodoHelper.snoozeAlarm(this@TodoAlarmActivity, it) }
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Báo lại 5 phút", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White) }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        id?.let { TodoHelper.stopAlarm(this@TodoAlarmActivity, it) }
                        finish()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Tắt", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        taskId = intent.getStringExtra(TodoHelper.EXTRA_TASK_ID)
    }
}
