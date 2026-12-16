package com.mrwind.vn

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

private enum class NumStage { FORM, LOADING, RESULT }

private fun numTint(palette: AdaptivePalette, accent: Color): Color =
    if (palette.isMono) palette.textPrimary else accent

private fun numBorder(palette: AdaptivePalette, accent: Color): Color =
    if (palette.isMono) Color.White.copy(alpha = 0.35f) else accent.copy(alpha = 0.35f)

private fun numberLabel(n: Int): String = if (NumerologyTexts.isMaster(n)) "$n (bậc thầy)" else n.toString()

/** Thẻ "Thần số học": nhập họ tên + ngày sinh, loading 2-4 giây, rồi hiện kết quả đầy đủ, có tải ảnh và chia sẻ. */
@Composable
internal fun NumerologySection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tint = numTint(palette, accentColor)

    val saved = remember { AppPrefs.getNumerologyInput(context) }
    // Chưa từng nhập ở đây thì điền sẵn từ Cài đặt > Thông tin cá nhân (vẫn sửa được)
    val personal = remember { SharedBirthStore.load(context) }
    var nameText by remember { mutableStateOf(saved[0].ifBlank { personal?.nameFor(60) ?: "" }) }
    val sharedBirth = remember { if (saved[1].isBlank() && saved[2].isBlank() && saved[3].isBlank()) personal else null }
    var dayText by remember { mutableStateOf(sharedBirth?.day?.toString() ?: saved[1]) }
    var monthText by remember { mutableStateOf(sharedBirth?.month?.toString() ?: saved[2]) }
    var yearText by remember { mutableStateOf(sharedBirth?.year?.toString() ?: saved[3]) }
    var stage by remember { mutableStateOf(NumStage.FORM) }
    var loadingMs by remember { mutableStateOf(3000L) }
    var result by remember { mutableStateOf<NumerologyResult?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSavingCard by remember { mutableStateOf(false) }

    val effectiveStage = if (stage != NumStage.FORM && result == null) NumStage.FORM else stage

    fun renderAndSaveCard() {
        val r = result ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderNumerologyAsync(context, buildNumerologyCardData(r), palette.isMono)
                ShareCardHelper.saveToGalleryAsync(context, bmp, "ThanSoHoc")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ Thần số học vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) renderAndSaveCard()
        else Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
    }

    fun saveCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveCard()
        }
    }

    fun shareCard() {
        val r = result ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderNumerologyAsync(context, buildNumerologyCardData(r), palette.isMono)
                CardSharer.share(context, bmp, "ThanSoHoc")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    fun submit() {
        if (!NumerologyEngine.hasEnoughLetters(nameText)) {
            formError = "Vui lòng nhập họ và tên (ít nhất 2 chữ cái)."
            return
        }
        val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val now = trueCalendar(tz)
        val curYear = now.get(Calendar.YEAR)
        val d = dayText.toIntOrNull() ?: 0
        val m = monthText.toIntOrNull() ?: 0
        val y = yearText.toIntOrNull() ?: 0
        if (y !in 1900..curYear || m !in 1..12 || d !in 1..31) {
            formError = "Vui lòng nhập ngày sinh hợp lệ (năm 1900–$curYear)."
            return
        }
        try {
            val cal = trueCalendar(tz).apply {
                isLenient = false
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, m - 1)
                set(Calendar.DAY_OF_MONTH, d)
            }
            if (cal.timeInMillis > TrueTime.now()) {
                formError = "Ngày sinh không thể ở tương lai."
                return
            }
        } catch (_: Exception) {
            formError = "Ngày tháng năm sinh không tồn tại."
            return
        }
        AppPrefs.saveNumerologyInput(context, nameText.trim(), dayText, monthText, yearText)
        result = NumerologyEngine.calculate(
            rawName = nameText,
            day = d, month = m, year = y,
            todayYear = curYear,
            todayMonth = now.get(Calendar.MONTH) + 1,
            todayDay = now.get(Calendar.DAY_OF_MONTH)
        )
        formError = null
        loadingMs = kotlin.random.Random.nextLong(2000L, 4001L)
        stage = NumStage.LOADING
    }

    CollapsibleSectionCard(
        title = "Thần số học",
        badgeText = result?.let { "Đường đời ${it.lifePath}" } ?: "Chưa nhập",
        accentColor = accentColor,
        palette = palette,
        bounceEnabled = bounceEnabled,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        when (effectiveStage) {
            NumStage.LOADING -> NumerologyLoadingPanel(
                durationMs = loadingMs,
                accentColor = accentColor,
                palette = palette,
                onDone = { stage = NumStage.RESULT }
            )

            NumStage.FORM -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Nhập họ tên khai sinh (có thể gõ có dấu) và ngày sinh Dương lịch để xem các con số chủ đạo, " +
                        "chu kỳ năm cá nhân, đỉnh cao, thách thức và biểu đồ ngày sinh theo hệ Pythagoras.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                ModernTextField(
                    value = nameText,
                    onValueChange = { nameText = it.take(60); formError = null },
                    label = "Họ và tên khai sinh",
                    accentColor = accentColor,
                    palette = palette,
                    marqueeLabel = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = dayText,
                        onValueChange = { dayText = it.filter { ch -> ch.isDigit() }.take(2); formError = null },
                        label = "Ngày sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = monthText,
                        onValueChange = { monthText = it.filter { ch -> ch.isDigit() }.take(2); formError = null },
                        label = "Tháng sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4); formError = null },
                        label = "Năm sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                formError?.let {
                    Text(it, color = Color(0xFFE53935), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                GlassPillButton(
                    onClick = { submit() },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Xem Thần số học", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }

            NumStage.RESULT -> {
                val r = result
                if (r != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumerologyResultContent(r, accentColor, palette)

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GlassPillButton(
                                onClick = { saveCard() },
                                accentColor = accentColor,
                                palette = palette,
                                style = GlassPillStyle.SOLID,
                                enabled = !isSavingCard,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isSavingCard) "Đang tạo..." else "Tải ảnh",
                                        fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1
                                    )
                                }
                            }
                            GlassPillButton(
                                onClick = { shareCard() },
                                accentColor = accentColor,
                                palette = palette,
                                style = GlassPillStyle.GLASS,
                                enabled = !isSavingCard,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chia sẻ", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                                }
                            }
                        }
                        GlassPillButton(
                            onClick = { stage = NumStage.FORM },
                            accentColor = accentColor,
                            palette = palette,
                            style = GlassPillStyle.GLASS,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Nhập lại / xem người khác", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumerologyLoadingPanel(
    durationMs: Long,
    accentColor: Color,
    palette: AdaptivePalette,
    onDone: () -> Unit
) {
    val tint = numTint(palette, accentColor)
    val infinite = rememberInfiniteTransition(label = "numerology_loading")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "numerology_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "numerology_pulse"
    )
    var elapsed by remember { mutableStateOf(0L) }
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(durationMs) {
        val start = System.currentTimeMillis()
        while (true) {
            val e = System.currentTimeMillis() - start
            elapsed = e
            if (e >= durationMs) break
            delay(60)
        }
        currentOnDone()
    }
    val frame = (elapsed / 90L).toInt()
    val frac = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val message = when {
        frac < 0.25f -> "Đang chuẩn hóa họ tên"
        frac < 0.50f -> "Đang quy đổi chữ cái thành con số"
        frac < 0.75f -> "Đang tính số đường đời và sứ mệnh"
        else -> "Đang lập biểu đồ ngày sinh"
    }
    val dots = ".".repeat((elapsed / 360L).toInt() % 3 + 1).padEnd(3, ' ')

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .padding(vertical = 8.dp)
    ) {
        Text(
            "🔢",
            fontSize = 40.sp,
            modifier = Modifier
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .rotate(spin)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 5) {
                val digit = if (frac >= 0.2f * (i + 1)) {
                    // Chốt dần từng ô theo tiến độ
                    ((i * 4 + 1) % 9 + 1).toString()
                } else {
                    kotlin.random.Random(frame * 31 + i * 7).nextInt(1, 10).toString()
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.subtleBg)
                        .border(1.dp, numBorder(palette, accentColor), RoundedCornerShape(12.dp))
                ) {
                    Text(digit, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = tint)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            message + dots,
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(6.dp)
                .clip(CircleShape)
                .background(palette.subtleBg)
                .border(0.5.dp, numBorder(palette, accentColor), CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}

@Composable
private fun NumTextBlock(title: String, body: String, palette: AdaptivePalette) {
    Column {
        Text(
            title,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            body,
            color = palette.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun NumTile(label: String, number: Int, caption: String, accentColor: Color, palette: AdaptivePalette, modifier: Modifier) {
    val tint = numTint(palette, accentColor)
    val shape = RoundedCornerShape(16.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .background(palette.subtleBg)
            .border(1.dp, numBorder(palette, accentColor), shape)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        // Mọi ô cao bằng nhau: nhãn / caption nằm trong khung cao cố định, chữ tự thu nhỏ cho vừa khung
        Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
            NumFitText(label, palette.textSecondary, 11.5f, 8f, FontWeight.SemiBold, 1)
        }
        Text(number.toString(), color = tint, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp)
        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
            NumFitText(caption, palette.textPrimary, 11.5f, 8f, FontWeight.SemiBold, 2)
        }
    }
}

/** Chữ tự thu nhỏ (từng 0,5sp, không nhỏ hơn minSp) cho đến khi vừa khung chứa: đủ số dòng, không tràn ngang / dọc. */
@Composable
private fun NumFitText(
    text: String, color: Color, maxSp: Float, minSp: Float,
    weight: FontWeight, maxLines: Int
) {
    var size by remember(text, maxSp) { mutableStateOf(maxSp) }
    Text(
        text,
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.25f).sp,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        onTextLayout = { r ->
            if ((r.hasVisualOverflow || r.didOverflowWidth || r.didOverflowHeight) && size > minSp) {
                size = maxOf(minSp, size - 0.5f)
            }
        }
    )
}

@Composable
private fun NumSectionTitle(text: String, palette: AdaptivePalette, accentColor: Color) {
    Text(
        text,
        color = numTint(palette, accentColor),
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun NumerologyResultContent(r: NumerologyResult, accentColor: Color, palette: AdaptivePalette) {
    val tint = numTint(palette, accentColor)
    val lp = NumerologyTexts.info(r.lifePath)
    val shape = RoundedCornerShape(20.dp)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "${r.displayName} • ${"%02d/%02d/%04d".format(r.day, r.month, r.year)}",
            color = palette.textSecondary,
            fontSize = 12.sp
        )

        // Số đường đời: con số quan trọng nhất
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.subtleBg)
                .border(1.3.dp, numBorder(palette, accentColor), shape)
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(2.dp, tint, CircleShape)
            ) {
                Text(r.lifePath.toString(), color = tint, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Số đường đời", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    lp.title + if (NumerologyTexts.isMaster(r.lifePath)) " • Số bậc thầy" else "",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(lp.summary, color = palette.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        NumTextBlock("Điểm mạnh", lp.strengths, palette)
        NumTextBlock("Cần lưu ý", lp.challenges, palette)

        NumSectionTitle("Các con số cốt lõi", palette, accentColor)
        val tiles = listOf(
            Triple("Sứ mệnh", r.expression, NumerologyTexts.info(r.expression).title),
            Triple("Linh hồn", r.soul, NumerologyTexts.info(r.soul).title),
            Triple("Nhân cách", r.personality, NumerologyTexts.info(r.personality).title),
            Triple("Ngày sinh", r.birthDay, NumerologyTexts.info(r.birthDay).title),
            Triple("Thái độ", r.attitude, NumerologyTexts.info(r.attitude).title),
            Triple("Trưởng thành", r.maturity, NumerologyTexts.info(r.maturity).title)
        )
        tiles.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (label, n, cap) ->
                    NumTile(label, n, cap, accentColor, palette, Modifier.weight(1f))
                }
            }
        }
        NumTextBlock("Số sứ mệnh ${numberLabel(r.expression)}", NumerologyTexts.info(r.expression).talent, palette)
        NumTextBlock("Số linh hồn ${numberLabel(r.soul)}", NumerologyTexts.info(r.soul).soul, palette)
        NumTextBlock("Số nhân cách ${numberLabel(r.personality)}", NumerologyTexts.info(r.personality).persona, palette)
        NumTextBlock(
            "Số trưởng thành ${numberLabel(r.maturity)}",
            "Từ khoảng tuổi trung niên, bạn càng hướng về tinh thần \"${NumerologyTexts.info(r.maturity).title}\".",
            palette
        )

        NumSectionTitle("Chu kỳ hiện tại (${r.cycleYear})", palette, accentColor)
        NumTextBlock("Năm cá nhân ${r.personalYear}", NumerologyTexts.yearTheme(r.personalYear), palette)
        NumTextBlock("Tháng cá nhân ${r.personalMonth}", "Tháng này thiên về ${NumerologyTexts.shortTheme(r.personalMonth)}.", palette)
        NumTextBlock("Ngày cá nhân ${r.personalDay}", "Hôm nay thiên về ${NumerologyTexts.shortTheme(r.personalDay)}.", palette)

        NumSectionTitle("Bốn đỉnh cao cuộc đời", palette, accentColor)
        r.pinnacles.forEachIndexed { i, p ->
            val range = if (p.toAge == null) "từ ${p.fromAge} tuổi" else "${p.fromAge}–${p.toAge} tuổi"
            NumTextBlock("Đỉnh cao ${i + 1} (${range}): số ${p.number}", NumerologyTexts.pinnacleLine(p.number), palette)
        }

        NumSectionTitle("Bốn thách thức", palette, accentColor)
        r.challenges.forEachIndexed { i, c ->
            val range = if (c.toAge == null) "từ ${c.fromAge} tuổi" else "${c.fromAge}–${c.toAge} tuổi"
            NumTextBlock("Thách thức ${i + 1} (${range}): số ${c.number}", NumerologyTexts.challengeLine(c.number), palette)
        }

        NumSectionTitle("Biểu đồ ngày sinh", palette, accentColor)
        NumerologyGrid(r, accentColor, palette)
        if (r.missingDigits.isNotEmpty()) {
            NumTextBlock(
                "Số còn thiếu: ${r.missingDigits.joinToString(", ")}",
                r.missingDigits.joinToString("\n") { NumerologyTexts.missingLine(it) },
                palette
            )
        } else {
            NumTextBlock("Số còn thiếu", "Ngày sinh của bạn có đủ cả 9 chữ số.", palette)
        }
        if (r.strongArrows.isNotEmpty()) {
            NumTextBlock("Mũi tên mạnh", r.strongArrows.joinToString(", ") { "Mũi tên $it" }, palette)
        }
        if (r.weakArrows.isNotEmpty()) {
            NumTextBlock("Mũi tên trống", r.weakArrows.joinToString(", ") { "Mũi tên $it" } + " (còn thiếu cả 3 số của hàng này).", palette)
        }

        Text(
            NumerologyTexts.DISCLAIMER,
            color = palette.textSecondary.copy(alpha = 0.75f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun NumerologyGrid(r: NumerologyResult, accentColor: Color, palette: AdaptivePalette) {
    val tint = numTint(palette, accentColor)
    val order = NumerologyEngine.GRID_ORDER
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        for (row in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 3) {
                    val digit = order[row * 3 + col]
                    val count = r.digitCounts[digit]
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(shape)
                            .background(palette.subtleBg)
                            .border(
                                if (count > 0) 1.3.dp else 0.8.dp,
                                if (count > 0) tint else palette.border,
                                shape
                            )
                    ) {
                        Text(
                            if (count > 0) digit.toString().repeat(count) else digit.toString(),
                            color = if (count > 0) tint else palette.textSecondary.copy(alpha = 0.35f),
                            fontSize = if (count > 0) 20.sp else 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

/** Dữ liệu cho thẻ ảnh chia sẻ. */
internal fun buildNumerologyCardData(r: NumerologyResult): NumerologyCardData {
    val lp = NumerologyTexts.info(r.lifePath)
    return NumerologyCardData(
        ownerLine = r.displayName.ifBlank { "Thần số học" },
        dateLine = "Sinh ngày ${"%02d/%02d/%04d".format(r.day, r.month, r.year)}",
        lifePath = r.lifePath,
        lifePathTitle = lp.title + if (NumerologyTexts.isMaster(r.lifePath)) " • Số bậc thầy" else "",
        core = listOf(
            "Sứ mệnh" to r.expression.toString(),
            "Linh hồn" to r.soul.toString(),
            "Nhân cách" to r.personality.toString(),
            "Ngày sinh" to r.birthDay.toString()
        ),
        cycles = listOf(
            "Năm ${r.cycleYear}" to r.personalYear.toString(),
            "Tháng" to r.personalMonth.toString(),
            "Hôm nay" to r.personalDay.toString()
        ),
        gridCounts = NumerologyEngine.GRID_ORDER.map { r.digitCounts[it] },
        gridDigits = NumerologyEngine.GRID_ORDER.toList(),
        rows = listOf(
            "Điểm mạnh" to lp.strengths,
            "Cần lưu ý" to lp.challenges,
            "Năm cá nhân ${r.personalYear}" to NumerologyTexts.yearTheme(r.personalYear)
        )
    )
}
