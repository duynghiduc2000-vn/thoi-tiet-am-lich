package com.mrwind.vn

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

// Cách hiển thị riêng cho 2 nhóm Việc cần làm và Thuốc trên thẻ Bản tin sáng (Trang chủ).
// Thông báo và ảnh chia sẻ vẫn dùng MorningBriefHelper.rows().

private const val NBSP = '\u00A0'

private fun minuteOf(time: String): Int = time.substring(0, 2).toInt() * 60 + time.substring(3, 5).toInt()

/** Màu theo giờ: quá giờ = cam, giờ sắp tới gần nhất = màu nhấn, còn lại = màu chữ thường. */
private fun timeStyle(time: String, now: Int, next: Int?, normal: Color, highlight: Color, late: Color): SpanStyle {
    val m = minuteOf(time)
    return when {
        m < now -> SpanStyle(color = late, fontWeight = FontWeight.Bold)
        m == next -> SpanStyle(color = highlight, fontWeight = FontWeight.Bold)
        else -> SpanStyle(color = normal)
    }
}

private fun nowMinute(): Int = Calendar.getInstance(AppTz.local()).let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}

/** "08:00 · Việc A  |  09:00 · Việc B  |  +2 việc", chỉ ngắt dòng ở giữa hai việc. */
internal fun briefTodoText(b: MorningBrief, normal: Color, highlight: Color, late: Color): AnnotatedString {
    val now = nowMinute()
    val next = b.todoPreview.map { minuteOf(it.take(5)) }.firstOrNull { it >= now }
    return buildAnnotatedString {
        b.todoPreview.forEachIndexed { i, item ->
            if (i > 0) append("$NBSP$NBSP| ")
            val time = item.take(5)
            withStyle(timeStyle(time, now, next, normal, highlight, late)) { append(time) }
            append("$NBSP·$NBSP")
            append(item.drop(6).replace(' ', NBSP))
        }
        val more = b.todoPending - b.todoPreview.size
        if (more > 0) append("$NBSP$NBSP| +$more${NBSP}việc")
    }
}

/** Mỗi loại thuốc một dòng, kèm các giờ chưa uống. */
internal fun briefMedText(b: MorningBrief, normal: Color, highlight: Color, late: Color): AnnotatedString {
    val now = nowMinute()
    val next = b.medPending.map { minuteOf(it.take(5)) }.firstOrNull { it >= now }
    val groups = b.medPending.groupBy({ it.drop(6) }, { it.take(5) })
    return buildAnnotatedString {
        groups.entries.forEachIndexed { i, (name, times) ->
            if (i > 0) append("\n")
            append("$name: ")
            times.forEachIndexed { j, time ->
                if (j > 0) append(", ")
                withStyle(timeStyle(time, now, next, normal, highlight, late)) { append(time) }
            }
        }
    }
}

@Composable
internal fun BriefGroupRow(
    emoji: String,
    label: String,
    count: String,
    text: AnnotatedString,
    textColor: Color,
    labelColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("$label · $count", fontSize = 11.sp, color = labelColor, fontWeight = FontWeight.Bold)
            Text(text, fontSize = 13.5.sp, lineHeight = 20.sp, color = textColor)
        }
    }
}
