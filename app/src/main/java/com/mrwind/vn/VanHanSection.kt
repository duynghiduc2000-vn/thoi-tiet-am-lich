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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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

// ---------------------------------------------------------------------------------------------
//  KIỂM TRA VẬN HẠN: Kim Lâu, Hoang Ốc, Tam Tai
//  - Xây nhà: cả 3 hạn theo tuổi chủ nhà.
//  - Cưới: Kim Lâu theo tuổi cô dâu, Tam Tai xét cả cô dâu và chú rể.
//  - Làm ăn: Tam Tai theo tuổi người đứng tên.
//  Tuổi mụ tính theo năm sinh. Nội dung theo quan niệm dân gian, chỉ mang tính tham khảo.
// ---------------------------------------------------------------------------------------------

internal enum class VanHanPurpose(val label: String) {
    XAY_NHA("Xây nhà"),
    CUOI("Cưới"),
    LAM_AN("Làm ăn")
}

internal data class VanHanCheck(val name: String, val violated: Boolean, val detail: String)

internal data class VanHanPerson(
    val role: String,
    val birthYear: Int,
    val canChi: String,
    val age: Int,
    val checks: List<VanHanCheck>
) {
    val violatedCount: Int get() = checks.count { it.violated }
}

internal data class VanHanResult(
    val purpose: VanHanPurpose,
    val year: Int,
    val yearCanChi: String,
    val persons: List<VanHanPerson>,
    /** Năm gần nhất sau [year] không phạm hạn nào (null nếu chính [year] đã ổn hoặc không có trong 30 năm tới). */
    val nextSafeYear: Int?,
    /** 6 năm liên tiếp từ [year]: (năm, true nếu không phạm hạn nào). */
    val strip: List<Pair<Int, Boolean>>
) {
    val total: Int get() = persons.sumOf { it.checks.size }
    val violated: Int get() = persons.sumOf { it.violatedCount }
    val safe: Boolean get() = violated == 0
}

internal object VanHanEngine {
    private val CAN = listOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    private val CHI = listOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")

    private fun chiIndex(year: Int): Int = ((year + 8) % 12 + 12) % 12

    fun canChi(year: Int): String = "${CAN[((year + 6) % 10 + 10) % 10]} ${CHI[chiIndex(year)]}"

    /** Tuổi mụ của người sinh năm [birthYear] vào năm [year]. */
    fun age(birthYear: Int, year: Int): Int = year - birthYear + 1

    private fun remainderText(age: Int, divisor: Int): String {
        val r = age % divisor
        return if (r == 0) "$age chia hết cho $divisor" else "$age chia $divisor dư $r"
    }

    /** Kim Lâu: tuổi mụ chia 9 dư 1, 3, 6, 8 là phạm (Thân, Thê, Tử, Lục súc). */
    fun kimLau(age: Int): VanHanCheck {
        val name = when (age % 9) {
            1 -> "Kim Lâu Thân"
            3 -> "Kim Lâu Thê"
            6 -> "Kim Lâu Tử"
            8 -> "Kim Lâu Lục súc"
            else -> null
        }
        return VanHanCheck("Kim Lâu", name != null, remainderText(age, 9) + ": " + (name ?: "không phạm"))
    }

    /** Hoang Ốc: tuổi mụ chia 6 dư 3 (Tam Địa Sát), 5 (Ngũ Thọ Tử), 0 (Lục Hoang Ốc) là phạm. */
    fun hoangOc(age: Int): VanHanCheck {
        val (name, bad) = when (age % 6) {
            1 -> "Nhất Kiết" to false
            2 -> "Nhì Nghi" to false
            3 -> "Tam Địa Sát" to true
            4 -> "Tứ Tấn Tài" to false
            5 -> "Ngũ Thọ Tử" to true
            else -> "Lục Hoang Ốc" to true
        }
        return VanHanCheck("Hoang Ốc", bad, remainderText(age, 6) + ": " + name)
    }

    /** Tam Tai: 3 năm liên tiếp theo nhóm tam hợp của con giáp năm sinh. */
    fun tamTai(birthYear: Int, year: Int): VanHanCheck {
        val b = chiIndex(birthYear)
        val y = chiIndex(year)
        val start = when (b) {
            8, 0, 4 -> 2      // Thân, Tý, Thìn: phạm Dần, Mão, Thìn
            2, 6, 10 -> 8     // Dần, Ngọ, Tuất: phạm Thân, Dậu, Tuất
            5, 9, 1 -> 11     // Tỵ, Dậu, Sửu: phạm Hợi, Tý, Sửu
            else -> 5         // Hợi, Mão, Mùi: phạm Tỵ, Ngọ, Mùi
        }
        val bad = ((y - start + 12) % 12) in 0..2
        val years = (0..2).joinToString(", ") { CHI[(start + it) % 12] }
        val detail = "Tuổi ${CHI[b]} phạm năm $years" + if (bad) ". Năm ${CHI[y]} trùng" else ""
        return VanHanCheck("Tam Tai", bad, detail)
    }

    private fun checksFor(purpose: VanHanPurpose, role: String, birthYear: Int, year: Int): List<VanHanCheck> {
        val age = age(birthYear, year)
        return when (purpose) {
            VanHanPurpose.XAY_NHA -> listOf(kimLau(age), hoangOc(age), tamTai(birthYear, year))
            VanHanPurpose.CUOI ->
                if (role == "Cô dâu") listOf(kimLau(age), tamTai(birthYear, year)) else listOf(tamTai(birthYear, year))
            VanHanPurpose.LAM_AN -> listOf(tamTai(birthYear, year))
        }
    }

    private fun personsFor(purpose: VanHanPurpose, people: List<Pair<String, Int>>, year: Int): List<VanHanPerson> =
        people.map { (role, birth) ->
            VanHanPerson(role, birth, canChi(birth), age(birth, year), checksFor(purpose, role, birth, year))
        }

    private fun isSafe(purpose: VanHanPurpose, people: List<Pair<String, Int>>, year: Int): Boolean =
        personsFor(purpose, people, year).all { it.violatedCount == 0 }

    /** [people]: danh sách (vai trò, năm sinh). Cưới cần vai trò "Cô dâu" và "Chú rể". */
    fun compute(purpose: VanHanPurpose, people: List<Pair<String, Int>>, year: Int): VanHanResult {
        val persons = personsFor(purpose, people, year)
        val safeNow = persons.all { it.violatedCount == 0 }
        val next = if (safeNow) null else (1..30).map { year + it }.firstOrNull { isSafe(purpose, people, it) }
        val strip = (0..5).map { year + it }.map { it to isSafe(purpose, people, it) }
        return VanHanResult(purpose, year, canChi(year), persons, next, strip)
    }
}

// ---------------------------------------------------------------------------------------------
//  Thẻ ảnh chia sẻ / lưu
// ---------------------------------------------------------------------------------------------

private fun buildVanHanCardData(r: VanHanResult): VanHanCardData {
    val rows = ArrayList<Pair<String, String>>()
    for (p in r.persons) {
        for (c in p.checks) {
            val mark = if (c.violated) "⚠️ Phạm. " else "✅ Không phạm. "
            val who = if (r.persons.size > 1) "${p.role} • " else ""
            rows.add("$who${c.name} (${p.birthYear} ${p.canChi}, tuổi mụ ${p.age})" to (mark + c.detail))
        }
    }
    val hint = when {
        r.safe -> "Năm ${r.year} không phạm hạn nào."
        r.nextSafeYear != null -> "Năm gần nhất không phạm: ${r.nextSafeYear} (${VanHanEngine.canChi(r.nextSafeYear)})."
        else -> "Trong 30 năm tới chưa có năm nào không phạm."
    }
    rows.add("🍀 Gợi ý" to hint)
    return VanHanCardData(
        subtitle = "Năm ${r.year} (${r.yearCanChi}) • ${r.purpose.label}",
        summaryLine = if (r.safe) "Không phạm hạn nào" else "Phạm ${r.violated}/${r.total} hạn",
        rows = rows
    )
}

// ---------------------------------------------------------------------------------------------
//  Giao diện
// ---------------------------------------------------------------------------------------------

private enum class VanHanStage { FORM, LOADING, RESULT }

/** Xanh / đỏ đậm hơn ở chế độ sáng để chữ đọc rõ trên nền kính sáng. */
private fun vanHanGood(palette: AdaptivePalette): Color =
    if (palette.isDark) Color(0xFF4CAF50) else Color(0xFF2E7D32)

private fun vanHanBad(palette: AdaptivePalette): Color =
    if (palette.isDark) Color(0xFFEF5350) else Color(0xFFC62828)

private fun vanHanTint(palette: AdaptivePalette, accent: Color): Color =
    if (palette.isMono) palette.textPrimary else palette.accentText(accent)

private fun vanHanBorder(palette: AdaptivePalette, accent: Color): Color =
    if (palette.isMono) Color.White.copy(alpha = 0.35f) else accent.copy(alpha = 0.35f)

@Composable
private fun VanHanBadge(text: String, bad: Boolean, palette: AdaptivePalette) {
    val c = if (bad) vanHanBad(palette) else vanHanGood(palette)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Màn chờ "Đang kiểm tra vận hạn": bùa xoay, các hạn được chốt dần từng dòng, kéo dài [durationMs]. */
@Composable
private fun VanHanLoadingPanel(
    result: VanHanResult,
    durationMs: Long,
    accentColor: Color,
    palette: AdaptivePalette,
    onDone: () -> Unit
) {
    val tint = vanHanTint(palette, accentColor)
    val infinite = rememberInfiniteTransition(label = "van_han_loading")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "van_han_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "van_han_pulse"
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
        frac < 0.25f -> "Đang quy đổi tuổi mụ"
        frac < 0.55f -> "Đang đối chiếu các hạn"
        frac < 0.80f -> "Đang tìm năm gần nhất không phạm"
        else -> "Đang tổng hợp kết quả"
    }
    val dots = ".".repeat((elapsed / 360L).toInt() % 3 + 1).padEnd(3, ' ')

    // Mỗi hạn của mỗi người là một dòng, được chốt lần lượt theo tiến độ
    val items = result.persons.flatMap { p ->
        p.checks.map { c -> (if (result.persons.size > 1) "${p.role} • " else "") + c.name to c }
    }
    val rolling = listOf(
        "Kim Lâu Thân", "Tam Địa Sát", "Dần, Mão, Thìn", "Ngũ Thọ Tử", "Kim Lâu Thê",
        "Nhất Kiết", "Thân, Dậu, Tuất", "Tứ Tấn Tài", "Kim Lâu Tử", "Hợi, Tý, Sửu", "Nhì Nghi", "Tỵ, Ngọ, Mùi"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .padding(vertical = 8.dp)
    ) {
        Text(
            "\uD83E\uDDFF",
            fontSize = 40.sp,
            modifier = Modifier
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .rotate(spin)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, (label, check) ->
                val lockAt = 0.15f + 0.70f * (i + 1).toFloat() / items.size.toFloat()
                val locked = frac >= lockAt
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(palette, accentColor, 12.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        label,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (locked) {
                        VanHanBadge(if (check.violated) "Phạm" else "Không phạm", check.violated, palette)
                    } else {
                        Text(
                            rolling[(frame * 5 + i * 3) % rolling.size],
                            color = tint.copy(alpha = 0.7f),
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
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
                .background(tint.copy(alpha = 0.18f))
                .border(0.5.dp, vanHanBorder(palette, accentColor), CircleShape)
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

/** Thẻ "Kiểm tra Vận hạn": chọn việc, nhập năm sinh và năm dự định, xem Kim Lâu, Hoang Ốc, Tam Tai. */
@Composable
internal fun VanHanSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tint = vanHanTint(palette, accentColor)
    val colGood = vanHanGood(palette)
    val colBad = vanHanBad(palette)
    val nowYear = remember { trueCalendar(AppTz.local()).get(Calendar.YEAR) }

    val saved = remember { AppPrefs.getVanHanInput(context) }
    // Chưa từng nhập thì điền sẵn năm sinh từ Cài đặt > Thông tin cá nhân (vẫn sửa được)
    val personal = remember { SharedBirthStore.load(context) }
    val neverSaved = remember { saved.drop(1).all { it.isBlank() } }
    var purposeIdx by remember { mutableStateOf(saved[0].toIntOrNull()?.coerceIn(0, 2) ?: 0) }
    var ownerText by remember {
        mutableStateOf(if (neverSaved) personal?.year?.toString() ?: "" else saved[1])
    }
    var brideText by remember {
        mutableStateOf(if (neverSaved) (if (personal != null && !personal.isMale) personal.year.toString() else "") else saved[2])
    }
    var groomText by remember {
        mutableStateOf(if (neverSaved) (if (personal != null && personal.isMale) personal.year.toString() else "") else saved[3])
    }
    var targetText by remember { mutableStateOf(saved[4].ifBlank { nowYear.toString() }) }
    var result by remember { mutableStateOf<VanHanResult?>(null) }
    var stage by remember { mutableStateOf(VanHanStage.FORM) }
    var loadingMs by remember { mutableStateOf(3000L) }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSavingCard by remember { mutableStateOf(false) }

    val purpose = VanHanPurpose.entries[purposeIdx]

    fun renderAndSaveCard() {
        val r = result ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderVanHanAsync(context, buildVanHanCardData(r))
                ShareCardHelper.saveToGalleryAsync(context, bmp, "VanHan")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ Vận hạn vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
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
                val bmp = ShareCardHelper.renderVanHanAsync(context, buildVanHanCardData(r))
                CardSharer.share(context, bmp, "VanHan")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    fun parseBirth(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1900..nowYear }

    fun submit() {
        val target = targetText.toIntOrNull()
        if (target == null || target !in nowYear..(nowYear + 60)) {
            formError = "Năm dự định từ $nowYear đến ${nowYear + 60}."
            return
        }
        val people: List<Pair<String, Int>> = if (purpose == VanHanPurpose.CUOI) {
            val bride = parseBirth(brideText)
            val groom = parseBirth(groomText)
            if (bride == null || groom == null) {
                formError = "Nhập năm sinh của cả cô dâu và chú rể (từ 1900 đến $nowYear)."
                return
            }
            listOf("Cô dâu" to bride, "Chú rể" to groom)
        } else {
            val owner = parseBirth(ownerText)
            if (owner == null) {
                formError = "Nhập năm sinh hợp lệ (từ 1900 đến $nowYear)."
                return
            }
            listOf((if (purpose == VanHanPurpose.XAY_NHA) "Chủ nhà" else "Người đứng tên") to owner)
        }
        AppPrefs.saveVanHanInput(context, purposeIdx, ownerText, brideText, groomText, targetText)
        result = VanHanEngine.compute(purpose, people, target)
        formError = null
        loadingMs = kotlin.random.Random.nextLong(2000L, 4001L)
        stage = VanHanStage.LOADING
    }

    val effectiveStage = if (stage != VanHanStage.FORM && result == null) VanHanStage.FORM else stage
    val r = if (effectiveStage == VanHanStage.RESULT) result else null
    CollapsibleSectionCard(
        title = "Kiểm tra Vận hạn",
        badgeText = when {
            effectiveStage == VanHanStage.LOADING -> "Đang tính"
            r != null -> "Năm ${r.year}: " + if (r.safe) "ổn" else "phạm ${r.violated}/${r.total}"
            else -> "Chưa xem"
        },
        accentColor = accentColor,
        darkAccentText = true,
        palette = palette,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        if (effectiveStage == VanHanStage.LOADING) {
            result?.let { res ->
                VanHanLoadingPanel(
                    result = res,
                    durationMs = loadingMs,
                    accentColor = accentColor,
                    palette = palette,
                    onDone = { stage = VanHanStage.RESULT }
                )
            }
        } else if (r == null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Chọn việc dự định, nhập năm sinh và năm muốn làm để xem có phạm Kim Lâu, Hoang Ốc, Tam Tai hay không " +
                        "và năm gần nhất không phạm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    VanHanPurpose.entries.forEachIndexed { i, p ->
                        GlassPillButton(
                            onClick = { purposeIdx = i; formError = null },
                            accentColor = accentColor,
                            palette = palette,
                            style = if (i == purposeIdx) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(p.label, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
                Text(
                    when (purpose) {
                        VanHanPurpose.XAY_NHA -> "Xây nhà: xem cả 3 hạn theo tuổi chủ nhà."
                        VanHanPurpose.CUOI -> "Cưới: Kim Lâu tính theo tuổi cô dâu, Tam Tai xét cả cô dâu và chú rể."
                        VanHanPurpose.LAM_AN -> "Làm ăn: xem Tam Tai theo tuổi người đứng tên."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (purpose == VanHanPurpose.CUOI) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ModernTextField(
                            value = brideText,
                            onValueChange = { brideText = it.filter { ch -> ch.isDigit() }.take(4); formError = null },
                            label = "Năm sinh cô dâu",
                            accentColor = accentColor,
                            palette = palette,
                            marqueeLabel = true,
                            modifier = Modifier.weight(1f)
                        )
                        ModernTextField(
                            value = groomText,
                            onValueChange = { groomText = it.filter { ch -> ch.isDigit() }.take(4); formError = null },
                            label = "Năm sinh chú rể",
                            accentColor = accentColor,
                            palette = palette,
                            marqueeLabel = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    ModernTextField(
                        value = ownerText,
                        onValueChange = { ownerText = it.filter { ch -> ch.isDigit() }.take(4); formError = null },
                        label = if (purpose == VanHanPurpose.XAY_NHA) "Năm sinh chủ nhà" else "Năm sinh người đứng tên",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ModernTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { ch -> ch.isDigit() }.take(4); formError = null },
                    label = "Năm dự định",
                    accentColor = accentColor,
                    palette = palette,
                    marqueeLabel = true,
                    modifier = Modifier.fillMaxWidth()
                )
                formError?.let {
                    Text(it, color = colBad, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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
                    Text("Kiểm tra vận hạn", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Tóm tắt
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            palette,
                            if (r.safe) colGood else colBad,
                            16.dp,
                            borderColor = (if (r.safe) colGood else colBad).copy(alpha = 0.6f)
                        )
                        .background((if (r.safe) colGood else colBad).copy(alpha = 0.12f))
                        .padding(14.dp)
                ) {
                    Text(
                        "Năm ${r.year} (${r.yearCanChi}) • ${r.purpose.label}",
                        color = palette.textSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (r.safe) "Không phạm hạn nào" else "Phạm ${r.violated}/${r.total} hạn",
                        color = if (r.safe) colGood else colBad,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Từng người
                r.persons.forEach { p ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(palette, accentColor, 16.dp)
                            .padding(14.dp)
                    ) {
                        Text(
                            "${p.role} • ${p.birthYear} (${p.canChi}) • Tuổi mụ ${p.age}",
                            color = tint,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        p.checks.forEachIndexed { i, c ->
                            if (i > 0) Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(c.detail, color = palette.textSecondary, fontSize = 12.5.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                VanHanBadge(if (c.violated) "Phạm" else "Không phạm", c.violated, palette)
                            }
                        }
                    }
                }

                // Gợi ý năm
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(palette, accentColor, 16.dp)
                        .padding(14.dp)
                ) {
                    val next = r.nextSafeYear
                    Text(
                        when {
                            r.safe -> "Năm ${r.year} không phạm hạn nào"
                            next != null -> "Năm gần nhất không phạm: $next"
                            else -> "Trong 30 năm tới chưa có năm nào không phạm"
                        },
                        color = if (r.safe || next != null) colGood else palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (!r.safe && next != null) {
                        Text(
                            "${VanHanEngine.canChi(next)} • Tuổi mụ " +
                                r.persons.joinToString(" / ") { VanHanEngine.age(it.birthYear, next).toString() },
                            color = palette.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        r.strip.forEach { (y, ok) ->
                            val c = if (ok) colGood else colBad
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.copy(alpha = 0.16f))
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(y.toString(), color = c, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(if (ok) "tốt" else "phạm", color = c, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }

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
                    onClick = { result = null; stage = VanHanStage.FORM },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.GLASS,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Nhập lại / xem năm khác", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tint)
                }
                Text(
                    "Tuổi mụ tính theo năm sinh. Ai sinh trước Tết nên nhập năm Âm lịch. " +
                        "Cách tính có thể khác nhau tùy nơi, nội dung chỉ mang tính tham khảo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
