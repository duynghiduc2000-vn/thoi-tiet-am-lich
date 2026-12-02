package com.mrwind.vn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/**
 * Nội dung pop-up chọn ngày kiểu kính, thay cho DatePickerDialog của hệ thống.
 * Dùng bên trong LiquidGlassDialog (hoặc LiquidGlassPopupSurface).
 *
 * [month] tính từ 1..12. [maxDate] (năm, tháng 1..12, ngày) nếu có thì không cho chọn ngày sau đó.
 */
@Composable
internal fun GlassDatePickerContent(
    palette: AdaptivePalette,
    accent: Color,
    year: Int,
    month: Int,
    day: Int,
    title: String,
    maxDate: Triple<Int, Int, Int>? = null,
    onCancel: () -> Unit,
    onConfirm: (Int, Int, Int) -> Unit
) {
    val maxKey = maxDate?.let { it.first * 10000 + it.second * 100 + it.third } ?: Int.MAX_VALUE
    val startKey = (year * 10000 + month * 100 + day).coerceAtMost(maxKey)
    val sy = startKey / 10000
    val sm = (startKey / 100) % 100
    val sd = startKey % 100

    var selY by remember(year, month, day) { mutableIntStateOf(sy) }
    var selM by remember(year, month, day) { mutableIntStateOf(sm) }
    var selD by remember(year, month, day) { mutableIntStateOf(sd) }
    var viewY by remember(year, month, day) { mutableIntStateOf(sy) }
    var viewM by remember(year, month, day) { mutableIntStateOf(sm) }

    fun shiftMonths(delta: Int) {
        val total = viewY * 12 + (viewM - 1) + delta
        var ny = total / 12
        var nm = total % 12 + 1
        // Không lùi quá năm 1900 và không tiến quá tháng của ngày tối đa
        if (ny < 1900) { ny = 1900; nm = 1 }
        if (maxDate != null && (ny * 100 + nm) > (maxDate.first * 100 + maxDate.second)) {
            ny = maxDate.first; nm = maxDate.second
        }
        viewY = ny
        viewM = nm
    }

    val cal = Calendar.getInstance().apply { clear(); set(viewY, viewM - 1, 1) }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Tuần bắt đầu từ Thứ hai: Thứ hai = 0 ... Chủ nhật = 6
    val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val rows = (offset + daysInMonth + 6) / 7
    val atMaxMonth = maxDate != null && (viewY * 100 + viewM) >= (maxDate.first * 100 + maxDate.second)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp)
    ) {
        Text(
            title,
            color = palette.popupTextPrimary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))

        // Thanh tháng / năm: « ‹ Tháng 5/2026 › »
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DateNavButton("«", palette, accent, true) { shiftMonths(-12) }
            DateNavButton("‹", palette, accent, true) { shiftMonths(-1) }
            Text(
                "Tháng $viewM/$viewY",
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            DateNavButton("›", palette, accent, !atMaxMonth) { shiftMonths(1) }
            DateNavButton("»", palette, accent, !atMaxMonth) { shiftMonths(12) }
        }
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { label ->
                Text(
                    label,
                    color = palette.popupTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val d = r * 7 + c - offset + 1
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        if (d in 1..daysInMonth) {
                            val key = viewY * 10000 + viewM * 100 + d
                            val enabled = key <= maxKey
                            val selected = viewY == selY && viewM == selM && d == selD
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable(enabled = enabled) {
                                        selY = viewY; selM = viewM; selD = d
                                    }
                            ) {
                                Text(
                                    "$d",
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = when {
                                        selected -> palette.onAccentText
                                        enabled -> palette.popupTextPrimary
                                        else -> palette.popupTextSecondary.copy(alpha = 0.35f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassPopupButton("Hủy", onCancel, palette, accent, Modifier.weight(1f), filled = false)
            GlassPopupButton("Ok", { onConfirm(selY, selM, selD) }, palette, accent, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DateNavButton(label: String, palette: AdaptivePalette, accent: Color, enabled: Boolean, onClick: () -> Unit) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        modifier = Modifier.size(34.dp),
        style = GlassPillStyle.GLASS,
        enabled = enabled,
        cornerRadius = 17.dp,
        contentPadding = PaddingValues(0.dp),
        labelTextStyle = false
    ) {
        Text(
            label,
            color = palette.popupTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
