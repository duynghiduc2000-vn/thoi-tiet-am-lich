package com.mrwind.vn

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// =====================================================================================
//  ĐIỂM DANH & SƯU TẬP HUY HIỆU
//  - Tự điểm danh khi mở app lần đầu trong ngày (giờ Việt Nam).
//  - 3 nhóm huy hiệu tính theo CHUỖI NGÀY LIÊN TỤC: Điểm danh, Cảm xúc, Ăn uống.
//  - Nhóm "Quan tâm người khác" tính theo SỐ SINH NHẬT đang lưu (xóa bớt -> huy hiệu bị thu hồi).
//  - Mỗi tháng có 3 lượt điểm danh bù cho ngày hôm qua (chỉ khi quên đúng 1 ngày).
//    Đạt huy hiệu điểm danh 30 / 50 / 100 ngày / 1 năm -> tăng lên 5 / 7 / 10 / 15 lượt mỗi tháng.
//  - Nhóm "Chuyên gia tướng số" tính theo TỔNG SỐ NGÀY đã mở Tử vi / Can chi hằng ngày (không cần liên tiếp).
//  - Huy hiệu đã đạt được giữ vĩnh viễn (kể cả khi chuỗi bị đứt), chỉ mất khi bấm nút Reset chuỗi.
//  - Nhóm "Chuyên gia Nhật kí" tính theo TỔNG SỐ NGÀY đã viết nhật kí (không cần liên tiếp).
//  - Nhóm "Thần số may mắn" tính theo CHUỖI NGÀY LIÊN TỤC bấm xem số may mắn (đứt chuỗi là về 0).
//  - NỐI CHUỖI: các nhóm tính chuỗi (Cảm xúc, Ăn uống, Dậy sớm, Thần số may mắn) mỗi tháng có 3 lượt nối chuỗi
//    cho từng nhóm (quên đúng 1 ngày). Mỗi mốc huy hiệu của nhóm đạt được -> +1 lượt mỗi tháng cho nhóm đó.
//  - Nhóm "Mùng 1 Tết" tính theo CHUỖI NĂM LIÊN TIẾP mở app đúng ngày Mùng 1 Tết Âm lịch (mốc 1-5 năm).
//    KHÔNG nối chuỗi được, KHÔNG bị xóa khi Reset chuỗi, hiệu ứng rực rỡ hơn mọi hạng khác ngay từ mốc đầu tiên.
//  - Dữ liệu lưu trong SharedPreferences "badge_prefs", có xuất / nhập qua BackupHelper.
// =====================================================================================

enum class BadgeTrack(val key: String, val title: String, val emoji: String, val howTo: String) {
    CHECKIN("checkin", "Điểm danh", "📅", "Điểm danh hằng ngày để nhận huy hiệu khi đạt mốc!"),
    MOOD("mood", "Cảm xúc", "😊", "Ghi lại cảm xúc hằng ngày để nhận huy hiệu khi đạt mốc!"),
    FOOD("food", "Ăn uống", "🍽️", "Sử dụng tính năng gợi ý món ăn hằng ngày để nhận huy hiệu khi đạt mốc!"),
    EARLY("early", "Dậy sớm", "🌅", "Mở ứng dụng trong khoảng 4h - 6h hằng ngày để nhận huy hiệu khi đạt mốc!"),
    CARE("care", "Quan tâm người khác", "🎂", "Thêm nhắc ngày sinh nhật và nhận huy hiệu khi đạt mốc!"),
    TUVI("tuvi", "Chuyên gia tướng số", "🔮", "Mở tính năng Tử vi / Can chi hằng ngày để nhận huy hiệu khi đạt mốc (không cần liên tiếp)!"),
    DIARY("diary", "Chuyên gia Nhật kí", "📓", "Hãy chăm viết nhật kí để nhận huy hiệu khi đạt mốc nhé!"),
    LUCKY("lucky", "Thần số may mắn", "🍀", "Ấn vào mục số may mắn hằng ngày để nhận huy hiệu khi đạt mốc nhé!"),
    TET("tet", "Mùng 1 Tết", "🧧", "Mở ứng dụng đúng ngày Mùng 1 Tết Âm lịch mỗi năm, liên tiếp nhiều năm để nhận huy hiệu khi đạt mốc! Bỏ lỡ 1 năm là chuỗi về 0 và không thể nối chuỗi.");

    /** Nhóm tính theo TỔNG SỐ NGÀY đã dùng (đứt ngày vẫn được), không phải chuỗi liên tiếp. */
    val cumulative: Boolean get() = this == TUVI || this == DIARY

    /** Nhóm tính chuỗi liên tiếp và được dùng lượt "Nối chuỗi" (Điểm danh có mục Điểm danh bù riêng). */
    val repairable: Boolean get() = this == MOOD || this == FOOD || this == EARLY || this == LUCKY

    /** Nhóm tính CHUỖI THEO NĂM (Mùng 1 Tết): đứt 1 năm là về 0, không có Nối chuỗi. */
    val yearly: Boolean get() = this == TET
}

/** Hạng đặc biệt của huy hiệu Mùng 1 Tết bắt đầu từ chỉ số này (6..10 = mốc 1..5 năm). */
internal const val TET_FIRST_TIER = 6

private val BADGE_TIER_NAMES = listOf(
    "Đồng", "Bạc", "Vàng", "Đỏ", "Siêu cấp", "Huyền thoại",
    "Lộc Xuân", "Phúc Xuân", "Cát Tường", "Phú Quý", "Vạn Phúc"
)

data class BadgeDef(
    val track: BadgeTrack,
    val days: Int,
    val tier: Int,
    val name: String,
    val glyph: String
) {
    val id: String get() = "${track.key}_$days"
    /** Chữ trên dải ruy băng của huy hiệu (Mùng 1 Tết: "3 năm", còn lại: số ngày / số người). */
    val ribbonLabel: String get() = if (track == BadgeTrack.TET) "$days năm" else days.toString()
    val tierName: String get() = BADGE_TIER_NAMES[tier.coerceIn(0, BADGE_TIER_NAMES.lastIndex)]
    val milestoneLabel: String
        get() = when {
            track == BadgeTrack.CARE -> "$days người"
            track == BadgeTrack.TET -> "$days năm"
            days >= 365 -> "1 năm"
            else -> "$days ngày"
        }
    val description: String
        get() = when (track) {
            BadgeTrack.CHECKIN -> "Mở ứng dụng điểm danh liên tục $milestoneLabel."
            BadgeTrack.MOOD -> "Ghi lại cảm xúc liên tục $milestoneLabel."
            BadgeTrack.FOOD -> "Chọn gợi ý món ăn liên tục $milestoneLabel."
            BadgeTrack.EARLY -> "Mở ứng dụng trong khung ${BadgeHelper.EARLY_START_HOUR}h–${BadgeHelper.EARLY_END_HOUR}h sáng liên tục $milestoneLabel."
            BadgeTrack.CARE -> "Lưu ngày sinh nhật của $days người và giữ nguyên, không xóa."
            BadgeTrack.TUVI -> "Mở Tử vi / Can chi hằng ngày tổng cộng $milestoneLabel (không cần liên tiếp)."
            BadgeTrack.DIARY -> "Viết nhật kí tổng cộng $milestoneLabel (không cần liên tiếp)."
            BadgeTrack.LUCKY -> "Bấm xem số may mắn hằng ngày liên tục $milestoneLabel."
            BadgeTrack.TET -> "Mở ứng dụng đúng ngày Mùng 1 Tết Âm lịch liên tiếp $milestoneLabel."
        }
}

object BadgeCatalog {
    private val CHECKIN_DAYS = listOf(7, 30, 50, 70, 100, 365)
    private val CHECKIN_NAMES = listOf(
        "Điểm danh 7 ngày", "Điểm danh 30 ngày", "Điểm danh 50 ngày",
        "Điểm danh 70 ngày", "Điểm danh 100 ngày", "Điểm danh 1 năm"
    )
    // Nhóm 5 mốc: Đồng, Bạc, Vàng, Siêu cấp, Huyền thoại (bỏ hạng Đỏ) để MỐC CAO NHẤT của mọi nhóm đều là hạng Huyền thoại.
    // Nhóm 6 mốc (Điểm danh, Nhật kí) dùng đủ 6 hạng.
    private val FIVE_TIERS = listOf(0, 1, 2, 4, 5)
    private val STREAK_DAYS = listOf(7, 30, 50, 70, 100)
    private val MOOD_NAMES = listOf(
        "Vua cảm xúc tuần", "Vua cảm xúc mới nổi", "Vua cảm xúc",
        "Bậc thầy cảm xúc", "Siêu bậc thầy cảm xúc"
    )
    private val MOOD_GLYPHS = listOf("🙂", "😄", "🥰", "🤩", "👑")
    private val FOOD_NAMES = listOf("Ăn chơi", "Sành ăn", "Food reviewer", "Thánh ăn", "Bậc thầy ăn uống")
    private val FOOD_GLYPHS = listOf("🍜", "🍱", "🍽️", "😋", "🏆")
    private val EARLY_DAYS = listOf(3, 7, 14, 30, 50)
    private val EARLY_NAMES = listOf("Dậy sớm tập sự", "Chim sớm", "Ong thợ chăm chỉ", "Bình minh của tôi", "Bậc thầy bình minh")
    private val EARLY_GLYPHS = listOf("🐣", "🐦", "🐝", "🌅", "🌞")
    private val CARE_COUNTS = listOf(1, 3, 5, 7, 10)
    private val CARE_NAMES = listOf("Người ghi nhớ", "Người chu đáo", "Trái tim ấm áp", "Người kết nối", "Bậc thầy quan tâm")
    private val CARE_GLYPHS = listOf("🎂", "🎁", "💝", "🤝", "💖")
    // Chuyên gia tướng số: hạng 0 (Đồng, 3 ngày) không có hiệu ứng, các mốc sau tăng dần.
    private val TUVI_DAYS = listOf(3, 7, 30, 60, 100)
    private val TUVI_NAMES = listOf("Xem cho vui", "Tạm tạm", "Tin tưởng", "Chuyên gia tướng số", "Bậc thầy tử vi")
    private val TUVI_GLYPHS = listOf("🔮", "🃏", "☯️", "🧿", "🌌")
    // Chuyên gia Nhật kí: 6 mốc = 6 hạng (Đồng -> Huyền thoại). Mốc 1 năm là hạng Huyền thoại (lấp lánh, rực rỡ nhất).
    private val DIARY_DAYS = listOf(3, 7, 30, 60, 100, 365)
    private val DIARY_NAMES = listOf("Viết chơi", "Tập tành", "Thói quen", "Siêng năng", "Chuyên gia nhật kí", "Bậc thầy nhật kí")
    private val DIARY_GLYPHS = listOf("✏️", "📝", "📖", "✒️", "📚", "🌟")
    // Thần số may mắn: 5 mốc, bỏ hạng Đỏ để mốc 100 ngày nhảy thẳng lên hạng Huyền thoại (lấp lánh nhất).
    private val LUCKY_DAYS = listOf(7, 15, 30, 50, 100)
        private val LUCKY_NAMES = listOf("Bấm chơi", "Tạm được", "Tin tưởng", "Chuyên gia số học", "Thần số may mắn")
    private val LUCKY_GLYPHS = listOf("🎲", "🍀", "🙏", "🔢", "🌠")
    // Mùng 1 Tết: 5 mốc = 5 năm liên tiếp. Hạng đặc biệt 6..10 (mốc nào cũng có hiệu ứng, rực rỡ hơn Huyền thoại).
    private val TET_YEARS = listOf(1, 2, 3, 4, 5)
    private val TET_NAMES = listOf(
        "Mùng 1 Tết 1 năm", "Mùng 1 Tết 2 năm", "Mùng 1 Tết 3 năm", "Mùng 1 Tết 4 năm", "Mùng 1 Tết 5 năm"
    )
    private val TET_GLYPHS = listOf("🧧", "🌸", "🏮", "🎆", "🐉")

    val all: List<BadgeDef> by lazy {
        val list = ArrayList<BadgeDef>()
        CHECKIN_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.CHECKIN, d, i, CHECKIN_NAMES[i], "")) }
        STREAK_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.MOOD, d, FIVE_TIERS[i], MOOD_NAMES[i], MOOD_GLYPHS[i])) }
        STREAK_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.FOOD, d, FIVE_TIERS[i], FOOD_NAMES[i], FOOD_GLYPHS[i])) }
        EARLY_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.EARLY, d, FIVE_TIERS[i], EARLY_NAMES[i], EARLY_GLYPHS[i])) }
        CARE_COUNTS.forEachIndexed { i, n -> list.add(BadgeDef(BadgeTrack.CARE, n, FIVE_TIERS[i], CARE_NAMES[i], CARE_GLYPHS[i])) }
        TUVI_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.TUVI, d, FIVE_TIERS[i], TUVI_NAMES[i], TUVI_GLYPHS[i])) }
        DIARY_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.DIARY, d, i, DIARY_NAMES[i], DIARY_GLYPHS[i])) }
        LUCKY_DAYS.forEachIndexed { i, d -> list.add(BadgeDef(BadgeTrack.LUCKY, d, FIVE_TIERS[i], LUCKY_NAMES[i], LUCKY_GLYPHS[i])) }
        TET_YEARS.forEachIndexed { i, y -> list.add(BadgeDef(BadgeTrack.TET, y, TET_FIRST_TIER + i, TET_NAMES[i], TET_GLYPHS[i])) }
        list
    }

    fun forTrack(track: BadgeTrack): List<BadgeDef> = all.filter { it.track == track }
    fun byId(id: String): BadgeDef? = all.firstOrNull { it.id == id }
}

data class BadgeTrackState(
    val last: String = "",
    val streak: Int = 0,
    val best: Int = 0,
    val total: Int = 0,
    /**
     * Chỉ dùng cho Nối chuỗi: nếu chuỗi bị đứt do quên ĐÚNG 1 ngày rồi người dùng đã ghi hôm nay (chuỗi bắt đầu lại từ 1),
     * lưu lại ngày cuối của chuỗi cũ ([gapLast]) và độ dài chuỗi cũ ([gapStreak]) để còn nối lại được.
     */
    val gapLast: String = "",
    val gapStreak: Int = 0
)

data class BadgeState(
    val tracks: Map<BadgeTrack, BadgeTrackState> = emptyMap(),
    /** id huy hiệu -> ngày đạt được (yyyy-MM-dd) */
    val unlocked: Map<String, String> = emptyMap(),
    /** Các ngày đã điểm danh (yyyy-MM-dd), tăng dần */
    val checkInDays: List<String> = emptyList(),
    /** Các ngày đã dùng lượt điểm danh bù (yyyy-MM-dd của ngày bấm bù) */
    val makeups: List<String> = emptyList(),
    /** Nối chuỗi: key nhóm -> các ngày đã dùng lượt nối chuỗi (yyyy-MM-dd của ngày bấm nối). */
    val repairs: Map<String, List<String>> = emptyMap()
) {
    fun track(t: BadgeTrack): BadgeTrackState = tracks[t] ?: BadgeTrackState()

    /** Tổng số lượt điểm danh bù mỗi tháng, tăng theo huy hiệu điểm danh đã mở khóa. */
    fun makeupQuota(): Int {
        var quota = BadgeHelper.MAKEUP_BASE
        for ((days, q) in BadgeHelper.MAKEUP_TIERS) {
            if (unlocked.containsKey("${BadgeTrack.CHECKIN.key}_$days")) quota = max(quota, q)
        }
        return quota
    }

    /** Số lượt điểm danh bù còn lại trong tháng của [today]. */
    fun makeupsLeft(today: String): Int {
        val month = today.take(7)
        return (makeupQuota() - makeups.count { it.startsWith(month) }).coerceAtLeast(0)
    }

    /**
     * Được điểm danh bù khi: hôm qua quên điểm danh, hôm kia có điểm danh
     * (quên liên tiếp 2 ngày thì không bù được) và còn lượt trong tháng.
     */
    fun canMakeUp(today: String): Boolean {
        val days = checkInDays.toHashSet()
        return !days.contains(BadgeHelper.shiftDay(today, -1)) &&
            days.contains(BadgeHelper.shiftDay(today, -2)) &&
            makeupsLeft(today) > 0
    }

    /** Tổng số lượt nối chuỗi mỗi tháng của nhóm [t]: 3 lượt mặc định, mỗi huy hiệu của nhóm đã đạt +1. */
    fun repairQuota(t: BadgeTrack): Int =
        BadgeHelper.REPAIR_BASE + BadgeCatalog.forTrack(t).count { unlocked.containsKey(it.id) }

    /** Số lượt nối chuỗi còn lại trong tháng của [today] cho nhóm [t]. */
    fun repairsLeft(t: BadgeTrack, today: String): Int {
        val month = today.take(7)
        val used = repairs[t.key].orEmpty().count { it.startsWith(month) }
        return (repairQuota(t) - used).coerceAtLeast(0)
    }

    /**
     * Độ dài chuỗi sau khi nối, hoặc null nếu chưa nối được. Chỉ nối được khi quên ĐÚNG 1 ngày (hôm qua),
     * trước đó đang có chuỗi và còn lượt trong tháng:
     *  - Hôm nay chưa ghi: chuỗi cũ + hôm qua.
     *  - Hôm nay đã ghi (chuỗi vừa bắt đầu lại từ 1 sau đúng 1 ngày nghỉ): chuỗi cũ + hôm qua + hôm nay.
     */
    fun repairedStreakIfUsed(t: BadgeTrack, today: String): Int? {
        if (!t.repairable || repairsLeft(t, today) <= 0) return null
        val s = track(t)
        val dayBefore = BadgeHelper.shiftDay(today, -2)
        return when {
            s.last == dayBefore && s.streak > 0 -> s.streak + 1
            s.last == today && s.gapLast == dayBefore && s.gapStreak > 0 -> s.gapStreak + 2
            else -> null
        }
    }

    fun canRepair(t: BadgeTrack, today: String): Boolean = repairedStreakIfUsed(t, today) != null

    /** Chuỗi hiện tại: chỉ còn hiệu lực nếu lần cuối là hôm nay hoặc hôm qua. */
    fun currentStreak(t: BadgeTrack, today: String): Int {
        val s = track(t)
        // Mùng 1 Tết: chuỗi tính theo NĂM, còn hiệu lực đến hết Mùng 1 Tết năm nay (qua rồi mà chưa mở app -> về 0)
        if (t == BadgeTrack.TET) return BadgeHelper.tetStreakNow(s, today)
        return if (s.last == today || s.last == BadgeHelper.shiftDay(today, -1)) s.streak else 0
    }

    /** Tiến độ hiện tại: tổng số ngày (nhóm cộng dồn như Tử vi) hoặc chuỗi liên tiếp (các nhóm còn lại). */
    fun progress(t: BadgeTrack, today: String): Int =
        if (t.cumulative) track(t).total else currentStreak(t, today)
}

object BadgeHelper {
    private const val PREFS = "badge_prefs"
    private const val KEY_STATE = "state_v1"
    private const val TZ_ID = "Asia/Ho_Chi_Minh"
    const val MAX_CHECKIN_DAYS = 800
    /** Số lượt điểm danh bù mỗi tháng mặc định. */
    const val MAKEUP_BASE = 3
    /** Mốc huy hiệu điểm danh (số ngày) -> số lượt bù mỗi tháng tương ứng. */
    val MAKEUP_TIERS = listOf(30 to 5, 50 to 7, 100 to 10, 365 to 15)
    /** Số lượt nối chuỗi mỗi tháng mặc định cho từng nhóm (mỗi huy hiệu đạt được của nhóm +1). */
    const val REPAIR_BASE = 3
    /** Khung giờ "dậy sớm": từ 4h00 đến trước 6h00 sáng (giờ Việt Nam). */
    const val EARLY_START_HOUR = 4
    const val EARLY_END_HOUR = 6
    private const val MAX_MAKEUPS = 200
    /** Đặt true để thử huy hiệu Mùng 1 Tết ngay hôm nay (nhớ trả về false khi phát hành). */
    private const val TET_FORCE_TODAY_FOR_TESTING = false
    private const val MAX_COUNT = 100_000
    private val DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")

    class RecordResult(val firstToday: Boolean, val streak: Int, val unlocked: List<BadgeDef>)

    private fun tz(): TimeZone = TimeZone.getTimeZone(TZ_ID)

    private fun formatKey(y: Int, m: Int, d: Int): String = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)

    fun todayKey(): String {
        val c = trueCalendar(tz())
        return formatKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Bây giờ có nằm trong khung giờ dậy sớm không. */
    fun isEarlyNow(): Boolean {
        val h = trueCalendar(tz()).get(Calendar.HOUR_OF_DAY)
        return h >= EARLY_START_HOUR && h < EARLY_END_HOUR
    }

    fun parseKey(key: String): Triple<Int, Int, Int>? {
        if (!DATE_REGEX.matches(key)) return null
        val y = key.substring(0, 4).toIntOrNull() ?: return null
        val m = key.substring(5, 7).toIntOrNull() ?: return null
        val d = key.substring(8, 10).toIntOrNull() ?: return null
        return Triple(y, m, d)
    }

    fun isValidKey(key: String): Boolean {
        val (y, m, d) = parseKey(key) ?: return false
        if (y !in 2000..2200) return false
        return try {
            val c = trueCalendar(tz())
            c.isLenient = false
            c.clear()
            c.set(y, m - 1, d)
            c.timeInMillis
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shiftDay(key: String, delta: Int): String {
        val (y, m, d) = parseKey(key) ?: return key
        val c = trueCalendar(tz())
        c.clear()
        c.set(y, m - 1, d)
        c.add(Calendar.DAY_OF_MONTH, delta)
        return formatKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** yyyy-MM-dd -> dd/MM/yyyy */
    fun displayDate(key: String): String {
        val (y, m, d) = parseKey(key) ?: return key
        return String.format(Locale.US, "%02d/%02d/%04d", d, m, y)
    }

    /**
     * Ghi nhận hoạt động của [track] trong hôm nay. Gọi nhiều lần trong ngày vẫn chỉ tính 1 lần.
     * Trả về các huy hiệu vừa đạt được (nếu có).
     */
    @Synchronized
    fun record(context: Context, track: BadgeTrack): RecordResult {
        if (track == BadgeTrack.TET) return recordTet(context)
        val today = todayKey()
        val state = load(context)
        val cur = state.track(track)
        // Đã ghi hôm nay (hoặc đồng hồ máy bị chỉnh lùi): không làm gì
        if (cur.last >= today) return RecordResult(false, if (track.cumulative) cur.total else cur.streak, emptyList())

        val newStreak = if (cur.last == shiftDay(today, -1)) cur.streak + 1 else 1
        // Nhóm cộng dồn (Tử vi, Nhật kí): tính theo tổng số ngày đã dùng, đứt ngày vẫn không mất tiến độ
        val progressCount = if (track.cumulative) cur.total + 1 else newStreak
        // Quên đúng 1 ngày: nhớ lại chuỗi cũ để còn Nối chuỗi được trong ngày hôm nay
        val gapOne = track.repairable && cur.streak > 0 && cur.last.isNotEmpty() && cur.last == shiftDay(today, -2)
        val newTrack = BadgeTrackState(
            last = today,
            streak = newStreak,
            best = max(cur.best, newStreak),
            total = cur.total + 1,
            gapLast = if (gapOne) cur.last else "",
            gapStreak = if (gapOne) cur.streak else 0
        )
        val unlocked = state.unlocked.toMutableMap()
        val newly = ArrayList<BadgeDef>()
        for (b in BadgeCatalog.forTrack(track)) {
            if (progressCount >= b.days && !unlocked.containsKey(b.id)) {
                unlocked[b.id] = today
                newly.add(b)
            }
        }
        val days = if (track == BadgeTrack.CHECKIN) {
            (state.checkInDays + today).distinct().takeLast(MAX_CHECKIN_DAYS)
        } else {
            state.checkInDays
        }
        save(context, state.copy(tracks = state.tracks + (track to newTrack), unlocked = unlocked, checkInDays = days))
        return RecordResult(true, progressCount, newly)
    }

    // ------------------------------- MÙNG 1 TẾT -------------------------------

    /** [key] (yyyy-MM-dd, giờ Việt Nam) có phải Mùng 1 tháng Giêng Âm lịch (không nhuận) không. */
    fun isTetDay(key: String): Boolean {
        if (TET_FORCE_TODAY_FOR_TESTING) return true
        val (y, m, d) = parseKey(key) ?: return false
        return try {
            val lunar = LunarCalendar.convertSolarToLunar(d, m, y)
            !lunar.isLeap && lunar.month == 1 && lunar.day == 1
        } catch (_: Exception) {
            false
        }
    }

    /** Hôm nay có phải Mùng 1 Tết Âm lịch không. */
    fun isTetDay(): Boolean = isTetDay(todayKey())

    /** Ngày Mùng 1 Tết (yyyy-MM-dd) rơi vào năm dương lịch [year], hoặc null nếu không tính được. */
    fun tetDayOfYear(year: Int): String? {
        var key = formatKey(year, 1, 20)
        for (i in 0 until 40) {
            val (y, m, d) = parseKey(key) ?: return null
            val lunar = try {
                LunarCalendar.convertSolarToLunar(d, m, y)
            } catch (_: Exception) {
                return null
            }
            if (!lunar.isLeap && lunar.month == 1 && lunar.day == 1) return key
            key = shiftDay(key, 1)
        }
        return null
    }

    /**
     * Chuỗi Mùng 1 Tết hiện tại (số năm liên tiếp). Còn hiệu lực nếu lần cuối là Tết năm nay,
     * hoặc là Tết năm ngoái và Tết năm nay chưa qua (hôm nay còn kịp mở app).
     */
    fun tetStreakNow(s: BadgeTrackState, today: String): Int {
        if (s.last.isEmpty() || s.streak <= 0) return 0
        val lastYear = parseKey(s.last)?.first ?: return 0
        val thisYear = parseKey(today)?.first ?: return 0
        if (lastYear == thisYear) return s.streak
        if (lastYear == thisYear - 1) {
            val tet = tetDayOfYear(thisYear) ?: return s.streak
            return if (today <= tet) s.streak else 0
        }
        return 0
    }

    /**
     * Ghi nhận mở app đúng Mùng 1 Tết. Chuỗi tăng 1 nếu năm ngoái cũng đã ghi, ngược lại bắt đầu lại từ 1.
     * Mỗi năm chỉ tính 1 lần; KHÔNG có Nối chuỗi.
     */
    @Synchronized
    fun recordTet(context: Context): RecordResult {
        val today = todayKey()
        if (!isTetDay(today)) return RecordResult(false, 0, emptyList())
        val state = load(context)
        val cur = state.track(BadgeTrack.TET)
        if (cur.last >= today) return RecordResult(false, cur.streak, emptyList())

        val year = parseKey(today)?.first ?: return RecordResult(false, 0, emptyList())
        val lastYear = parseKey(cur.last)?.first
        val newStreak = if (lastYear == year - 1 && cur.streak > 0) cur.streak + 1 else 1
        val newTrack = BadgeTrackState(
            last = today,
            streak = newStreak,
            best = max(cur.best, newStreak),
            total = cur.total + 1
        )
        val unlocked = state.unlocked.toMutableMap()
        val newly = ArrayList<BadgeDef>()
        for (b in BadgeCatalog.forTrack(BadgeTrack.TET)) {
            if (newStreak >= b.days && !unlocked.containsKey(b.id)) {
                unlocked[b.id] = today
                newly.add(b)
            }
        }
        save(context, state.copy(tracks = state.tracks + (BadgeTrack.TET to newTrack), unlocked = unlocked))
        return RecordResult(true, newStreak, newly)
    }

    /**
     * Điểm danh bù cho ngày hôm qua. Trả về null nếu không đủ điều kiện,
     * ngược lại trả về danh sách huy hiệu vừa đạt được (có thể rỗng).
     */
    @Synchronized
    fun makeUpYesterday(context: Context): List<BadgeDef>? {
        val today = todayKey()
        val state = load(context)
        if (!state.canMakeUp(today)) return null
        val yesterday = shiftDay(today, -1)
        val days = (state.checkInDays + yesterday).distinct().sorted().takeLast(MAX_CHECKIN_DAYS)
        val set = days.toHashSet()
        val last = days.last()
        var streak = 0
        var k = last
        while (set.contains(k)) {
            streak++
            k = shiftDay(k, -1)
        }
        val cur = state.track(BadgeTrack.CHECKIN)
        val newTrack = BadgeTrackState(
            last = last,
            streak = streak,
            best = max(cur.best, streak),
            total = cur.total + 1
        )
        val unlocked = state.unlocked.toMutableMap()
        val newly = ArrayList<BadgeDef>()
        for (b in BadgeCatalog.forTrack(BadgeTrack.CHECKIN)) {
            if (streak >= b.days && !unlocked.containsKey(b.id)) {
                unlocked[b.id] = today
                newly.add(b)
            }
        }
        save(
            context,
            state.copy(
                tracks = state.tracks + (BadgeTrack.CHECKIN to newTrack),
                unlocked = unlocked,
                checkInDays = days,
                makeups = (state.makeups + today).takeLast(MAX_MAKEUPS)
            )
        )
        return newly
    }

    /**
     * Nối chuỗi cho nhóm [track] (Cảm xúc, Ăn uống, Dậy sớm, Thần số may mắn) khi quên đúng 1 ngày.
     * Trả về null nếu chưa đủ điều kiện, ngược lại trả về các huy hiệu vừa đạt được (có thể rỗng).
     */
    @Synchronized
    fun repairStreak(context: Context, track: BadgeTrack): List<BadgeDef>? {
        val today = todayKey()
        val state = load(context)
        val newStreak = state.repairedStreakIfUsed(track, today) ?: return null
        val cur = state.track(track)
        val newTrack = BadgeTrackState(
            last = if (cur.last == today) today else shiftDay(today, -1),
            streak = newStreak,
            best = max(cur.best, newStreak),
            total = cur.total + 1,
            gapLast = "",
            gapStreak = 0
        )
        val unlocked = state.unlocked.toMutableMap()
        val newly = ArrayList<BadgeDef>()
        for (b in BadgeCatalog.forTrack(track)) {
            if (newStreak >= b.days && !unlocked.containsKey(b.id)) {
                unlocked[b.id] = today
                newly.add(b)
            }
        }
        val used = (state.repairs[track.key].orEmpty() + today).takeLast(MAX_MAKEUPS)
        save(
            context,
            state.copy(
                tracks = state.tracks + (track to newTrack),
                unlocked = unlocked,
                repairs = state.repairs + (track.key to used)
            )
        )
        return newly
    }

    /**
     * Reset chuỗi điểm danh, cảm xúc, ăn uống, dậy sớm, số may mắn và số ngày xem tử vi / viết nhật kí: về 0,
     * huy hiệu của các nhóm này (kể cả Chuyên gia tướng số, Chuyên gia Nhật kí, Thần số may mắn) bị xóa, lịch điểm danh xóa sạch.
     * Giữ lại: huy hiệu "Quan tâm người khác" (tính theo sinh nhật đang lưu), huy hiệu "Mùng 1 Tết" (quá hiếm, mỗi năm chỉ có 1 cơ hội) và lịch sử dùng lượt điểm danh bù /
     * nối chuỗi (để không thể reset nhằm lấy thêm lượt).
     */
    @Synchronized
    fun resetStreaks(context: Context) {
        val state = load(context)
        val keep = setOf(BadgeTrack.CARE, BadgeTrack.TET)
        val unlocked = state.unlocked.filterKeys { id ->
            val t = BadgeCatalog.byId(id)?.track
            t != null && t in keep
        }
        val tracks = state.tracks.filterKeys { it in keep }
        save(context, state.copy(tracks = tracks, unlocked = unlocked, checkInDays = emptyList()))
    }

    /**
     * Đồng bộ huy hiệu "Quan tâm người khác" theo số sinh nhật đang lưu [count]:
     * đủ mốc -> trao huy hiệu, hụt mốc (do xóa bớt) -> thu hồi.
     * Trả về các huy hiệu vừa được trao.
     */
    @Synchronized
    fun syncCareBadges(context: Context, count: Int): List<BadgeDef> {
        val state = load(context)
        val today = todayKey()
        val unlocked = state.unlocked.toMutableMap()
        val newly = ArrayList<BadgeDef>()
        var changed = false
        for (b in BadgeCatalog.forTrack(BadgeTrack.CARE)) {
            val has = unlocked.containsKey(b.id)
            if (count >= b.days && !has) {
                unlocked[b.id] = today
                newly.add(b)
                changed = true
            } else if (count < b.days && has) {
                unlocked.remove(b.id)
                changed = true
            }
        }
        if (changed) save(context, state.copy(unlocked = unlocked))
        return newly
    }

    fun load(context: Context): BadgeState {
        return try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STATE, null)
            if (raw.isNullOrBlank()) BadgeState() else fromJson(JSONObject(raw)) ?: BadgeState()
        } catch (_: Exception) {
            BadgeState()
        }
    }

    @Synchronized
    private fun save(context: Context, state: BadgeState) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, toJson(state).toString())
            .commit()
        WidgetLock.onBadgesChanged(context)
    }

    /** Ghi đè dữ liệu bằng dữ liệu đã kiểm tra từ file sao lưu. */
    @Synchronized
    fun restore(context: Context, state: BadgeState) = save(context, state)

    /**
     * Làm sạch dữ liệu huy hiệu đọc từ file sao lưu để chặn sửa file ăn gian:
     *  - bỏ mọi ngày ở tương lai (so với giờ chuẩn internet);
     *  - chỉ giữ huy hiệu mà tiến độ trong file đủ để đạt (chuỗi tốt nhất / tổng số ngày >= mốc).
     * Huy hiệu "Quan tâm người khác" luôn được giữ vì sẽ tự đồng bộ lại theo số sinh nhật đang lưu.
     */
    fun sanitizeRestored(state: BadgeState): BadgeState {
        val today = todayKey()
        fun notFuture(k: String) = k <= today // yyyy-MM-dd nên so sánh chuỗi là đúng thứ tự ngày

        val tracks = state.tracks
            .filterValues { it.last.isEmpty() || notFuture(it.last) }
            .mapValues { (_, s) ->
                if (s.gapLast.isNotEmpty() && !notFuture(s.gapLast)) s.copy(gapLast = "", gapStreak = 0) else s
            }

        fun earned(id: String): Boolean {
            val def = BadgeCatalog.byId(id) ?: return false
            val s = tracks[def.track]
            return when {
                def.track == BadgeTrack.CARE -> true
                def.track.cumulative -> (s?.total ?: 0) >= def.days
                else -> (s?.best ?: 0) >= def.days
            }
        }

        val unlocked = state.unlocked.filter { (id, date) -> notFuture(date) && earned(id) }
        val repairs = state.repairs
            .mapValues { (_, list) -> list.filter { notFuture(it) } }
            .filterValues { it.isNotEmpty() }

        return state.copy(
            tracks = tracks,
            unlocked = unlocked,
            checkInDays = state.checkInDays.filter { notFuture(it) },
            makeups = state.makeups.filter { notFuture(it) },
            repairs = repairs
        )
    }

    /**
     * Khi khôi phục: gộp lịch sử dùng lượt điểm danh bù / nối chuỗi của máy hiện tại vào dữ liệu trong file,
     * để không thể nhập lại file sao lưu cũ nhằm lấy lại các lượt đã dùng trong tháng.
     */
    fun mergeUsageLogs(current: BadgeState, incoming: BadgeState): BadgeState {
        val makeups = (incoming.makeups + current.makeups).distinct().sorted().takeLast(MAX_MAKEUPS)
        val repairs = LinkedHashMap<String, List<String>>()
        for (k in incoming.repairs.keys + current.repairs.keys) {
            repairs[k] = (incoming.repairs[k].orEmpty() + current.repairs[k].orEmpty())
                .distinct().sorted().takeLast(MAX_MAKEUPS)
        }
        return incoming.copy(makeups = makeups, repairs = repairs)
    }

    fun exportJson(context: Context): JSONObject = toJson(load(context))

    fun toJson(state: BadgeState): JSONObject {
        val tracks = JSONObject()
        for (t in BadgeTrack.entries) {
            val s = state.tracks[t] ?: continue
            tracks.put(
                t.key,
                JSONObject().put("last", s.last).put("streak", s.streak).put("best", s.best).put("total", s.total)
                    .put("gapLast", s.gapLast).put("gapStreak", s.gapStreak)
            )
        }
        val unlocked = JSONObject()
        state.unlocked.forEach { (k, v) -> unlocked.put(k, v) }
        val days = JSONArray()
        state.checkInDays.forEach { days.put(it) }
        val makeups = JSONArray()
        state.makeups.forEach { makeups.put(it) }
        val repairs = JSONObject()
        state.repairs.forEach { (k, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            repairs.put(k, arr)
        }
        return JSONObject().put("tracks", tracks).put("unlocked", unlocked).put("days", days).put("makeups", makeups)
            .put("repairs", repairs)
    }

    private fun intIn(o: JSONObject, key: String): Int {
        val n = o.opt(key) as? Number ?: return 0
        val d = n.toDouble()
        if (!d.isFinite()) return 0
        return d.toInt().coerceIn(0, MAX_COUNT)
    }

    /** Đọc + kiểm tra dữ liệu. [o] null (file cũ không có mục này) -> trả về null. */
    fun fromJson(o: JSONObject?): BadgeState? {
        if (o == null) return null

        val tracks = LinkedHashMap<BadgeTrack, BadgeTrackState>()
        o.optJSONObject("tracks")?.let { tObj ->
            for (t in BadgeTrack.entries) {
                val s = tObj.optJSONObject(t.key) ?: continue
                val last = if (s.isNull("last")) "" else s.optString("last", "")
                if (last.isNotEmpty() && !isValidKey(last)) continue
                val streak = intIn(s, "streak")
                val best = max(intIn(s, "best"), streak)
                val total = max(intIn(s, "total"), streak)
                val gapLastRaw = if (s.isNull("gapLast")) "" else s.optString("gapLast", "")
                val gapLast = if (gapLastRaw.isNotEmpty() && isValidKey(gapLastRaw)) gapLastRaw else ""
                val gapStreak = if (gapLast.isEmpty()) 0 else intIn(s, "gapStreak")
                tracks[t] = BadgeTrackState(
                    last = last, streak = streak, best = best, total = total,
                    gapLast = gapLast, gapStreak = gapStreak
                )
            }
        }

        val unlocked = LinkedHashMap<String, String>()
        o.optJSONObject("unlocked")?.let { u ->
            val ids = u.keys()
            while (ids.hasNext()) {
                val id = ids.next()
                if (BadgeCatalog.byId(id) == null) continue
                val date = u.optString(id, "")
                if (isValidKey(date)) unlocked[id] = date
            }
        }

        val days = ArrayList<String>()
        o.optJSONArray("days")?.let { arr ->
            for (i in 0 until arr.length()) {
                val k = arr.optString(i, "")
                if (isValidKey(k)) days.add(k)
            }
        }
        val cleanDays = days.distinct().sorted().takeLast(MAX_CHECKIN_DAYS)

        val makeups = ArrayList<String>()
        o.optJSONArray("makeups")?.let { arr ->
            for (i in 0 until arr.length()) {
                val k = arr.optString(i, "")
                if (isValidKey(k)) makeups.add(k)
            }
        }

        val repairs = LinkedHashMap<String, List<String>>()
        o.optJSONObject("repairs")?.let { rObj ->
            for (t in BadgeTrack.entries) {
                if (!t.repairable) continue
                val arr = rObj.optJSONArray(t.key) ?: continue
                val list = ArrayList<String>()
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i, "")
                    if (isValidKey(k)) list.add(k)
                }
                if (list.isNotEmpty()) repairs[t.key] = list.sorted().takeLast(MAX_MAKEUPS)
            }
        }
        return BadgeState(tracks, unlocked, cleanDays, makeups.sorted().takeLast(MAX_MAKEUPS), repairs)
    }
}

// =====================================================================================
//  GIAO DIỆN HUY HIỆU (vẽ bằng Canvas, có hiệu ứng lấp lánh theo hạng)
// =====================================================================================

private const val PI_F = 3.14159265f
private const val TWO_PI_F = 6.2831853f

private class TierStyle(
    val ring: List<Color>,
    val faceTop: Color,
    val faceBottom: Color,
    val glyph: Color,
    val glow: Color,
    val ribbon: Color
)

private val TIER_STYLES = listOf(
    // 0 - Đồng
    TierStyle(
        listOf(Color(0xFFF2B27A), Color(0xFFB8702F), Color(0xFF8A4F1D)),
        Color(0xFFFFF3E4), Color(0xFFFFD9B0), Color(0xFFA85F25), Color(0xFFFFB074), Color(0xFFB8702F)
    ),
    // 1 - Bạc
    TierStyle(
        listOf(Color(0xFFF4F6FA), Color(0xFFA9B2BF), Color(0xFF6F7885)),
        Color(0xFFFFFFFF), Color(0xFFE3E8EF), Color(0xFF5E6877), Color(0xFFD6E4FF), Color(0xFF8A94A3)
    ),
    // 2 - Vàng
    TierStyle(
        listOf(Color(0xFFFFEC8F), Color(0xFFFFC107), Color(0xFFC78500)),
        Color(0xFFFFFBE6), Color(0xFFFFEDA6), Color(0xFFB87800), Color(0xFFFFD54F), Color(0xFFD99A00)
    ),
    // 3 - Đỏ
    TierStyle(
        listOf(Color(0xFFFF8A80), Color(0xFFE53935), Color(0xFF8E0F14)),
        Color(0xFFFFF1F0), Color(0xFFFFC4BF), Color(0xFFC62828), Color(0xFFFF5252), Color(0xFFD32F2F)
    ),
    // 4 - Siêu cấp (viền cầu vồng xoay)
    TierStyle(
        listOf(
            Color(0xFFFF4DA6), Color(0xFFFFB300), Color(0xFF69F0AE),
            Color(0xFF40C4FF), Color(0xFFB388FF), Color(0xFFFF4DA6)
        ),
        Color(0xFFFFFFFF), Color(0xFFF3E5FF), Color(0xFF7B1FA2), Color(0xFFE040FB), Color(0xFF8E24AA)
    ),
    // 5 - Huyền thoại (nền vũ trụ, viền ngũ sắc)
    TierStyle(
        listOf(
            Color(0xFFFFF59D), Color(0xFF4DD0E1), Color(0xFFB388FF),
            Color(0xFFFF80AB), Color(0xFFFFF59D)
        ),
        Color(0xFF4A3A9A), Color(0xFF150E38), Color(0xFFFFE082), Color(0xFF7C4DFF), Color(0xFF5E35B1)
    ),
    // 6..10 - Mùng 1 Tết: đỏ + vàng kim, mốc càng cao càng rực (mặt huy hiệu đỏ thẫm ở các mốc cuối)
    TierStyle(
        listOf(Color(0xFFFFE082), Color(0xFFFF5252), Color(0xFFFFD740), Color(0xFFFF5252), Color(0xFFFFE082)),
        Color(0xFFFFF8E1), Color(0xFFFFCDD2), Color(0xFFC62828), Color(0xFFFFC400), Color(0xFFC62828)
    ),
    TierStyle(
        listOf(Color(0xFFFFF176), Color(0xFFE53935), Color(0xFFFFC107), Color(0xFFFF1744), Color(0xFFFFF176)),
        Color(0xFFFFF3E0), Color(0xFFFFAB91), Color(0xFFC62828), Color(0xFFFFCA28), Color(0xFFB71C1C)
    ),
    TierStyle(
        listOf(Color(0xFFFFF59D), Color(0xFFFF1744), Color(0xFFFFD600), Color(0xFFD50000), Color(0xFFFFF59D)),
        Color(0xFFFF8A65), Color(0xFFD32F2F), Color(0xFFFFD54F), Color(0xFFFFD600), Color(0xFFB71C1C)
    ),
    TierStyle(
        listOf(Color(0xFFFFFFFF), Color(0xFFFFD600), Color(0xFFFF1744), Color(0xFFFFAB00), Color(0xFFFFFFFF)),
        Color(0xFFE53935), Color(0xFF8E0F14), Color(0xFFFFE082), Color(0xFFFFD600), Color(0xFF9B0000)
    ),
    TierStyle(
        listOf(Color(0xFFFFF59D), Color(0xFFFFD600), Color(0xFFFFFFFF), Color(0xFFFF1744), Color(0xFFFFAB00), Color(0xFFFFF59D)),
        Color(0xFFD50000), Color(0xFF4A0000), Color(0xFFFFF176), Color(0xFFFFEA00), Color(0xFF8E0F14)
    )
)

private val LOCKED_STYLE = TierStyle(
    listOf(Color(0xFF9AA0A8), Color(0xFF5F656D)),
    Color(0xFF4A4E55), Color(0xFF33363C), Color(0xFF8E939B), Color.Transparent, Color(0xFF6B7078)
)

/**
 * Bộ hiệu ứng theo hạng. CÙNG MỘT LOẠI hiệu ứng cho mọi huy hiệu, hạng càng cao thì càng nhiều lớp và càng rực:
 * vệt sáng quét -> sao lấp lánh -> vầng sáng thở -> vệt sáng chạy quanh viền -> sóng sáng lan tỏa
 * -> viền cầu vồng xoay + hạt sáng bay vòng quanh + đốm sáng bay lên + tinh vân trên mặt huy hiệu.
 * Mốc CAO NHẤT của mọi nhóm huy hiệu đều là hạng Huyền thoại (đủ tất cả các lớp, mạnh nhất).
 */
private class TierFx(
    val periodMs: Int,
    val glow: Float,
    val pulses: Int,
    val sheen: Float,
    val sheenCount: Int,
    val stars: Int,
    val starSize: Float,
    val starSpeed: Int,
    val rimArcs: Int,
    val orbit: Int,
    val trail: Boolean,
    val spinRing: Boolean,
    val ripples: Int,
    val embers: Int,
    val nebula: Float,
    /** Số tia pháo hoa bắn tỏa ra từ viền huy hiệu (chỉ Mùng 1 Tết). */
    val burst: Int
)

/** Đồng (không hiệu ứng) -> Bạc -> Vàng -> Đỏ -> Siêu cấp -> Huyền thoại. */
private val TIER_FX = listOf(
    TierFx(0, 0f, 0, 0f, 0, 0, 0f, 0, 0, 0, false, false, 0, 0, 0f, 0),
    TierFx(4600, 0f, 0, 0.35f, 1, 3, 0.13f, 1, 0, 0, false, false, 0, 0, 0f, 0),
    TierFx(3800, 0.25f, 1, 0.50f, 1, 6, 0.15f, 1, 1, 0, false, false, 0, 0, 0f, 0),
    TierFx(3200, 0.45f, 2, 0.62f, 1, 9, 0.17f, 1, 2, 0, false, false, 1, 0, 0f, 0),
    TierFx(2800, 0.70f, 3, 0.80f, 2, 13, 0.20f, 2, 2, 6, false, true, 2, 5, 0.35f, 0),
    TierFx(2400, 0.95f, 4, 0.95f, 2, 18, 0.22f, 2, 3, 9, true, true, 3, 9, 0.55f, 0),
    // Mùng 1 Tết (6..10): nền hiệu ứng ngang Huyền thoại ở mốc 1 rồi tăng dần tới mốc 5.
    // Ngoài ra Mùng 1 Tết có BỘ HIỆU ỨNG RIÊNG (bụi vàng, hoa mai/đào rơi, pháo hoa nổ) tăng theo mốc, xem drawTetFx.
    TierFx(2400, 0.95f, 4, 0.95f, 2, 18, 0.22f, 2, 3, 9, true, true, 3, 9, 0.55f, 6),
    TierFx(2200, 1.05f, 4, 1.00f, 2, 24, 0.24f, 2, 4, 11, true, true, 3, 12, 0.65f, 10),
    TierFx(2000, 1.15f, 5, 1.00f, 3, 30, 0.26f, 3, 4, 13, true, true, 4, 16, 0.75f, 14),
    TierFx(1850, 1.25f, 5, 1.00f, 3, 38, 0.28f, 3, 5, 15, true, true, 4, 21, 0.88f, 20),
    TierFx(1700, 1.40f, 6, 1.00f, 3, 48, 0.30f, 4, 6, 18, true, true, 5, 28, 1.00f, 26)
)

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    if (radius <= 0.5f || color.alpha <= 0.01f) return
    val k = radius * 0.14f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x + k, center.y - k, center.x + radius, center.y)
        quadraticBezierTo(center.x + k, center.y + k, center.x, center.y + radius)
        quadraticBezierTo(center.x - k, center.y + k, center.x - radius, center.y)
        quadraticBezierTo(center.x - k, center.y - k, center.x, center.y - radius)
        close()
    }
    drawCircle(color = color.copy(alpha = color.alpha * 0.28f), radius = radius * 0.62f, center = center)
    drawPath(path = path, color = color)
}

/** Hoa mai / hoa đào 5 cánh (hiệu ứng riêng của huy hiệu Mùng 1 Tết). */
private fun DrawScope.drawFlower(center: Offset, radius: Float, color: Color, rotationDeg: Float) {
    if (radius <= 0.5f || color.alpha <= 0.01f) return
    val rot = rotationDeg / 180f * PI_F
    for (k in 0 until 5) {
        val a = rot + k * TWO_PI_F / 5f
        drawCircle(
            color = color,
            radius = radius * 0.46f,
            center = Offset(center.x + cos(a) * radius * 0.55f, center.y + sin(a) * radius * 0.55f)
        )
    }
    drawCircle(color = Color(0xFFFF6F00).copy(alpha = color.alpha), radius = radius * 0.26f, center = center)
}

private val TET_FIREWORK_COLORS = listOf(Color(0xFFFFD600), Color(0xFFFF1744), Color.White, Color(0xFFFFAB00))

/**
 * Bộ hiệu ứng RIÊNG của huy hiệu Mùng 1 Tết, [lvl] = 1..5 (mốc 1..5 năm), mốc càng cao càng nhiều và càng rực:
 * bụi vàng lấp lánh li ti, hoa mai / hoa đào rơi, pháo hoa nổ nhiều màu quanh huy hiệu.
 */
private fun DrawScope.drawTetFx(lvl: Int, p: Float, c: Offset, r: Float, outer: Float, lite: Boolean) {
    // 1) Bụi vàng lấp lánh li ti khắp quanh huy hiệu
    val dustN = if (lite) 10 + lvl * 3 else 16 + lvl * 7
    for (i in 0 until dustN) {
        val ang = i * 2.39996f + 0.7f
        val rr = outer * (0.18f + 0.80f * (((i * 13) % 17) / 16f))
        val pos = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr)
        val ph = (p * 4f + i * 0.137f) % 1f
        val tw = sin(ph * PI_F)
        val a = (tw * tw).coerceIn(0f, 1f)
        val col = if (i % 2 == 0) Color(0xFFFFD600) else Color.White
        drawCircle(color = col.copy(alpha = a * 0.95f), radius = r * (0.012f + 0.012f * (i % 3)), center = pos)
    }

    // 2) Hoa mai (vàng) và hoa đào (hồng) bay rơi
    val petalN = if (lite) minOf(1 + lvl, 4) else 3 + lvl * 2
    for (i in 0 until petalN) {
        val t = (p * 2f + i * 0.6180339f) % 1f
        val sx = (((i * 29) % 19) / 18f - 0.5f) * 2f
        val x = c.x + sx * outer * 0.85f + sin((p * 2f + i * 0.27f) * TWO_PI_F) * outer * 0.08f
        val y = c.y - outer * 0.95f + t * outer * 1.9f
        val a = sin(t * PI_F).coerceIn(0f, 1f)
        val col = if (i % 2 == 0) Color(0xFFFFD600) else Color(0xFFFF80AB)
        drawFlower(Offset(x, y), r * (0.07f + 0.02f * (i % 3)), col.copy(alpha = a), p * 720f + i * 40f)
    }

    // 3) Pháo hoa nổ nhiều màu quanh huy hiệu
    val fwN = if (lite) minOf(lvl, 2) else lvl + 1
    for (b in 0 until fwN) {
        val ph = (p * 2f + b.toFloat() / fwN) % 1f
        val ang0 = b * 4.0799f
        val cb = Offset(c.x + cos(ang0) * outer * 0.78f, c.y + sin(ang0) * outer * 0.78f)
        val rad = outer * 0.26f * ph
        val fade = (1f - ph) * (1f - ph) * (if (ph < 0.08f) ph / 0.08f else 1f)
        for (k in 0 until 10) {
            val ang = k * TWO_PI_F / 10f + b
            val col = TET_FIREWORK_COLORS[(k + b) % TET_FIREWORK_COLORS.size]
            val pos = Offset(cb.x + cos(ang) * rad, cb.y + sin(ang) * rad)
            drawSparkle(pos, r * 0.06f * (1.2f - 0.5f * ph), col.copy(alpha = fade.coerceIn(0f, 1f)))
            drawCircle(
                color = col.copy(alpha = (fade * 0.6f).coerceIn(0f, 1f)),
                radius = r * 0.02f,
                center = Offset(cb.x + cos(ang) * rad * 0.7f, cb.y + sin(ang) * rad * 0.7f)
            )
        }
    }
}

/**
 * [scale] > 1: vùng vẽ rộng hơn huy hiệu (huy hiệu cỡ lớn) để hiệu ứng tỏa ra ngoài viền.
 * [scale] = 1: vùng vẽ vừa khít huy hiệu (ô nhỏ trong bộ sưu tập) -> hiệu ứng gọn nhẹ hơn cho đỡ tốn pin.
 */
private fun DrawScope.drawMedal(badge: BadgeDef, unlocked: Boolean, p: Float, scale: Float) {
    val style = if (unlocked) TIER_STYLES[badge.tier.coerceIn(0, TIER_STYLES.lastIndex)] else LOCKED_STYLE
    val fx = TIER_FX[badge.tier.coerceIn(0, TIER_FX.lastIndex)]
    val c = Offset(size.width / 2f, size.height / 2f)
    val outer = size.minDimension / 2f      // nửa cạnh vùng vẽ
    val r = outer / scale                   // bán kính "danh nghĩa" của huy hiệu
    val rm = r * 0.86f
    val live = unlocked && fx.periodMs > 0
    val lite = scale <= 1f
    val tet = badge.track == BadgeTrack.TET

    // Vầng sáng phía sau (nhịp thở), tỏa ra tới mép vùng vẽ
    if (live && fx.glow > 0f) {
        val pulse = 0.55f + 0.45f * sin(p * TWO_PI_F * fx.pulses)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(style.glow.copy(alpha = (0.55f * fx.glow * pulse).coerceIn(0f, 1f)), Color.Transparent),
                center = c,
                radius = outer
            ),
            radius = outer,
            center = c
        )
    }

    // Sóng sáng lan từ viền huy hiệu ra ngoài
    if (live && fx.ripples > 0) {
        val n = if (lite) minOf(fx.ripples, 1) else fx.ripples
        for (i in 0 until n) {
            val ph = (p + i.toFloat() / n) % 1f
            val a = (1f - ph) * (1f - ph) * 0.6f
            drawCircle(
                color = style.glow.copy(alpha = a.coerceIn(0f, 1f)),
                radius = rm + (outer - rm) * ph,
                center = c,
                style = Stroke(width = rm * 0.05f * (1f - 0.5f * ph))
            )
        }
    }

    // Viền huy hiệu
    if (live && fx.spinRing) {
        rotate(degrees = p * 360f, pivot = c) {
            drawCircle(brush = Brush.sweepGradient(style.ring, center = c), radius = rm, center = c)
        }
    } else {
        drawCircle(
            brush = Brush.linearGradient(
                style.ring,
                start = Offset(c.x - rm, c.y - rm),
                end = Offset(c.x + rm, c.y + rm)
            ),
            radius = rm,
            center = c
        )
    }
    drawCircle(color = Color.Black.copy(alpha = 0.12f), radius = rm, center = c, style = Stroke(width = rm * 0.02f))

    // Mặt huy hiệu
    val rf = rm * 0.78f
    drawCircle(
        brush = Brush.verticalGradient(
            listOf(style.faceTop, style.faceBottom),
            startY = c.y - rf,
            endY = c.y + rf
        ),
        radius = rf,
        center = c
    )
    drawCircle(color = Color.White.copy(alpha = 0.55f), radius = rf, center = c, style = Stroke(width = rm * 0.03f))
    if (unlocked) {
        drawArc(
            color = Color.White.copy(alpha = 0.40f),
            startAngle = 200f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(c.x - rm * 0.92f, c.y - rm * 0.92f),
            size = Size(rm * 1.84f, rm * 1.84f),
            style = Stroke(width = rm * 0.05f, cap = StrokeCap.Round)
        )
    }

    // Tinh vân: hai mảng màu trôi chậm trên mặt huy hiệu (Siêu cấp, Huyền thoại)
    if (live && fx.nebula > 0f) {
        val faceClip = Path().apply { addOval(Rect(center = c, radius = rf)) }
        clipPath(faceClip) {
            for (k in 0..1) {
                val ang = (if (k == 0) p else -p) * TWO_PI_F + k * PI_F
                val blob = Offset(c.x + cos(ang) * rf * 0.5f, c.y + sin(ang) * rf * 0.5f)
                val col = if (k == 0) style.glow else style.ring[1 % style.ring.size]
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = (0.55f * fx.nebula).coerceIn(0f, 1f)), Color.Transparent),
                        center = blob,
                        radius = rf * 0.95f
                    ),
                    radius = rf * 0.95f,
                    center = blob
                )
            }
        }
    }

    // Tờ lịch (huy hiệu điểm danh); huy hiệu khác dùng emoji vẽ bên ngoài Canvas
    if (badge.track == BadgeTrack.CHECKIN) {
        val cw = rm * 0.92f
        val ch = rm * 0.86f
        val left = c.x - cw / 2f
        val top = c.y - ch / 2f + rm * 0.06f
        val stroke = rm * 0.07f
        drawRoundRect(
            color = style.glyph,
            topLeft = Offset(left, top),
            size = Size(cw, ch),
            cornerRadius = CornerRadius(rm * 0.12f, rm * 0.12f),
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )
        drawLine(
            color = style.glyph,
            start = Offset(left + cw * 0.28f, top - rm * 0.10f),
            end = Offset(left + cw * 0.28f, top + rm * 0.10f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = style.glyph,
            start = Offset(left + cw * 0.72f, top - rm * 0.10f),
            end = Offset(left + cw * 0.72f, top + rm * 0.10f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = style.glyph,
            start = Offset(left, top + ch * 0.22f),
            end = Offset(left + cw, top + ch * 0.22f),
            strokeWidth = stroke * 0.7f
        )
    }

    if (!live) return

    // Vệt sáng chạy vòng quanh viền (kèm đuôi mờ phía sau)
    if (fx.rimArcs > 0) {
        val arcR = rm * 0.91f
        for (i in 0 until fx.rimArcs) {
            val start = p * 360f + i * 360f / fx.rimArcs
            drawArc(
                color = Color.White.copy(alpha = 0.30f),
                startAngle = start - 36f,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = Offset(c.x - arcR, c.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = rm * 0.05f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.90f),
                startAngle = start,
                sweepAngle = 26f,
                useCenter = false,
                topLeft = Offset(c.x - arcR, c.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = rm * 0.065f, cap = StrokeCap.Round)
            )
        }
    }

    // Vệt sáng quét chéo qua huy hiệu (hạng cao có thêm vệt phụ)
    if (fx.sheen > 0f) {
        val raw = (p * fx.sheenCount) % 1f
        if (raw < 0.55f) {
            val phase = raw / 0.55f
            val clip = Path().apply { addOval(Rect(center = c, radius = rm)) }
            clipPath(clip) {
                val bands = if (fx.sheen >= 1f) 3 else if (fx.sheen >= 0.8f) 2 else 1
                for (k in 0 until bands) {
                    val band = rm * (0.55f - 0.2f * k)
                    val x = -rm * 1.4f + phase * rm * 2.8f - k * rm * 0.4f
                    rotate(degrees = 25f, pivot = c) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = (fx.sheen * (1f - 0.35f * k)).coerceIn(0f, 1f)),
                                    Color.Transparent
                                ),
                                startX = c.x + x - band,
                                endX = c.x + x + band
                            ),
                            topLeft = Offset(c.x - rm * 2f, c.y - rm * 2f),
                            size = Size(rm * 4f, rm * 4f)
                        )
                    }
                }
            }
        }
    }

    // Các ngôi sao lấp lánh nhấp nháy trên mặt huy hiệu
    val starN = if (lite) minOf(fx.stars, 26) else fx.stars
    for (i in 0 until starN) {
        val ang = i * 2.39996f
        val rr = rm * (0.28f + 0.62f * (((i * 7) % 11) / 10f))
        val pos = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr)
        val ph = (p * fx.starSpeed + i * 0.173f) % 1f
        val tw = sin(ph * PI_F)
        val a = (tw * tw * tw).coerceIn(0f, 1f)
        val starColor = if (tet && i % 3 == 0) style.glow else Color.White
        drawSparkle(pos, r * fx.starSize * (0.45f + 0.55f * tw), starColor.copy(alpha = a))
    }

    // Đốm sáng bay lên quanh huy hiệu (Siêu cấp, Huyền thoại)
    if (fx.embers > 0) {
        val n = if (lite) minOf(fx.embers, if (tet) 6 else 3) else fx.embers
        for (i in 0 until n) {
            val sx = (((i * 37) % 23) / 22f - 0.5f) * 2f
            val t = (p * 2f + i * 0.6180339f) % 1f
            val travel = rm * 0.8f + outer
            val x = c.x + sx * rm * 0.95f + sin((p * 2f + i * 0.31f) * TWO_PI_F) * rm * 0.06f
            val y = c.y + rm * 0.8f - t * travel
            val a = sin(t * PI_F).coerceIn(0f, 1f)
            val rad = r * (0.03f + 0.022f * ((i * 5) % 3))
            val col = if (i % 2 == 0) Color.White else style.ring[i % style.ring.size]
            drawCircle(color = col.copy(alpha = a * 0.30f), radius = rad * 2.6f, center = Offset(x, y))
            drawCircle(color = col.copy(alpha = a * 0.95f), radius = rad, center = Offset(x, y))
        }
    }

    // Pháo hoa: tia vàng bắn tỏa ra từ viền huy hiệu rồi tan dần, lặp 3 lần mỗi chu kỳ (chỉ Mùng 1 Tết)
    if (fx.burst > 0) {
        val n = if (lite) minOf(fx.burst, 12) else fx.burst
        val cycles = p * 3f
        val t = cycles % 1f
        val shot = cycles.toInt()
        val a = ((1f - t) * (1f - t) * 1.1f).coerceIn(0f, 1f)
        val near = rm * 1.02f
        for (i in 0 until n) {
            val ang = i * TWO_PI_F / n + shot * 0.37f
            val d0 = near + (outer - near) * t * 0.8f
            val d1 = d0 + (outer - rm) * 0.2f * (1f - 0.5f * t)
            val col = if (i % 2 == 0) style.glow else Color.White
            val from = Offset(c.x + cos(ang) * d0, c.y + sin(ang) * d0)
            val to = Offset(c.x + cos(ang) * d1, c.y + sin(ang) * d1)
            drawLine(
                color = col.copy(alpha = a * 0.85f),
                start = from,
                end = to,
                strokeWidth = (r * 0.028f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
            drawSparkle(to, r * (0.05f + 0.04f * (i % 3)) * (0.6f + 0.4f * a), col.copy(alpha = a))
        }
    }

    // Hiệu ứng riêng của Mùng 1 Tết (tăng dần theo mốc 1..5 năm)
    if (tet) drawTetFx(badge.tier - TET_FIRST_TIER + 1, p, c, r, outer, lite)

    // Hạt sáng bay vòng quanh viền; Huyền thoại có đuôi sao chổi và vài hạt bay ngược chiều
    val orbitN = if (lite) minOf(fx.orbit, 12) else fx.orbit
    for (i in 0 until orbitN) {
        val dir = if (fx.trail && !lite && i % 3 == 2) -1f else 1f
        val ang = dir * p * TWO_PI_F + i * TWO_PI_F / orbitN
        val orbitR = rm + (outer - rm) * (if (dir < 0f) 0.85f else 0.55f)
        val pos = Offset(c.x + cos(ang) * orbitR, c.y + sin(ang) * orbitR)
        val col = if (i % 2 == 0) Color.White else style.ring[i % style.ring.size]
        if (fx.trail && !lite) {
            for (k in 4 downTo 1) {
                val a2 = ang - dir * k * 0.12f
                drawCircle(
                    color = col.copy(alpha = 0.42f * (1f - k / 5f)),
                    radius = r * 0.06f * (1f - k * 0.16f),
                    center = Offset(c.x + cos(a2) * orbitR, c.y + sin(a2) * orbitR)
                )
            }
        }
        val a = 0.70f + 0.30f * sin(p * TWO_PI_F * 3f + i)
        drawSparkle(pos, r * 0.085f, col.copy(alpha = a.coerceIn(0f, 1f)))
    }
}

/** Một huy hiệu (đã đạt: có màu + hiệu ứng theo hạng; chưa đạt: xám mờ). */
@Composable
internal fun BadgeMedal(
    badge: BadgeDef,
    unlocked: Boolean,
    animate: Boolean,
    medalSize: Dp,
    modifier: Modifier = Modifier
) {
    val tier = badge.tier.coerceIn(0, TIER_FX.lastIndex)
    val fx = TIER_FX[tier]
    val style = if (unlocked) TIER_STYLES[tier] else LOCKED_STYLE

    val progress: State<Float> = if (unlocked && animate && fx.periodMs > 0) {
        val t = rememberInfiniteTransition(label = "badge_fx_${badge.id}")
        t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = fx.periodMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "badge_fx_progress"
        )
    } else {
        remember { mutableStateOf(0.3f) }
    }

    // Huy hiệu cỡ lớn (màn chi tiết, xem trước, nhận huy hiệu mới): vùng vẽ rộng hơn để hiệu ứng tỏa ra ngoài viền.
    val rich = unlocked && animate && fx.periodMs > 0 && medalSize >= 96.dp
    val scale = if (rich) 1.5f else 1f

    Box(modifier = modifier.size(medalSize), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.requiredSize(medalSize * scale)) {
            drawMedal(badge, unlocked, progress.value, scale)
        }
        if (badge.track == BadgeTrack.CHECKIN) {
            val label = badge.days.toString()
            Text(
                text = label,
                color = style.glyph,
                fontSize = (medalSize.value * (if (label.length >= 3) 0.20f else 0.27f)).sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.padding(top = medalSize * 0.12f)
            )
        } else {
            Text(
                text = badge.glyph,
                fontSize = (medalSize.value * 0.34f).sp,
                maxLines = 1,
                modifier = Modifier
                    .padding(bottom = medalSize * 0.08f)
                    .graphicsLayer { alpha = if (unlocked) 1f else 0.35f }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = medalSize * 0.05f)
                    .clip(RoundedCornerShape(50))
                    .background(style.ribbon)
                    .padding(horizontal = medalSize * 0.09f, vertical = medalSize * 0.005f)
            ) {
                Text(
                    text = badge.ribbonLabel,
                    color = Color.White,
                    fontSize = (medalSize.value * 0.15f).coerceAtLeast(8f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Tia sáng xoay phía sau huy hiệu (màn chi tiết / xem trước / nhận huy hiệu mới).
 * Hạng càng cao càng nhiều tia, xoay nhanh hơn, thêm lớp tia phụ xoay ngược (Siêu cấp) và lớp tia mảnh (Huyền thoại).
 */
@Composable
private fun BadgeRays(tier: Int, modifier: Modifier = Modifier) {
    val t = tier.coerceIn(0, TIER_STYLES.lastIndex)
    val style = TIER_STYLES[t]
    val inf = rememberInfiniteTransition(label = "badge_rays")
    val angle = inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (t >= 4) 9000 else 16000, easing = LinearEasing), RepeatMode.Restart),
        label = "badge_rays_angle"
    )
    val breathe = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "badge_rays_breathe"
    )
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        val alphaK = 0.8f + 0.2f * sin(breathe.value * TWO_PI_F)

        fun rays(n: Int, width: Float): Path {
            val path = Path()
            for (i in 0 until n) {
                val a0 = i * TWO_PI_F / n
                val a1 = a0 + (TWO_PI_F / n) * width
                path.moveTo(c.x, c.y)
                path.lineTo(c.x + cos(a0) * radius, c.y + sin(a0) * radius)
                path.lineTo(c.x + cos(a1) * radius, c.y + sin(a1) * radius)
                path.close()
            }
            return path
        }

        // Lớp chính
        rotate(degrees = angle.value, pivot = c) {
            drawPath(
                path = rays(8 + t * 2, 0.42f),
                brush = Brush.radialGradient(
                    listOf(style.glow.copy(alpha = (0.50f + 0.04f * t) * alphaK), Color.Transparent),
                    center = c,
                    radius = radius
                )
            )
        }
        // Lớp phụ xoay ngược (Siêu cấp, Huyền thoại)
        if (t >= 4) {
            val col = style.ring[1 % style.ring.size]
            rotate(degrees = -angle.value * 0.6f, pivot = c) {
                drawPath(
                    path = rays(10, 0.30f),
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = 0.38f * alphaK), Color.Transparent),
                        center = c,
                        radius = radius * 0.82f
                    )
                )
            }
        }
        // Lớp tia mảnh, dài, xoay nhanh (Huyền thoại)
        if (t >= 5) {
            rotate(degrees = angle.value * 2f, pivot = c) {
                drawPath(
                    path = rays(24, 0.12f),
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.34f * alphaK), Color.Transparent),
                        center = c,
                        radius = radius
                    )
                )
            }
        }
        // Lớp tia vàng kim lấp lánh quay thuận chiều (Mùng 1 Tết)
        if (t >= TET_FIRST_TIER) {
            rotate(degrees = angle.value * 1.5f, pivot = c) {
                drawPath(
                    path = rays(16, 0.22f),
                    brush = Brush.radialGradient(
                        listOf(style.glow.copy(alpha = 0.50f * alphaK), Color.Transparent),
                        center = c,
                        radius = radius
                    )
                )
            }
        }
    }
}

/** Giấy hoa rơi khi nhận huy hiệu mới. */
@Composable
private fun ConfettiLayer(modifier: Modifier = Modifier, festive: Boolean = false) {
    val t = rememberInfiniteTransition(label = "badge_confetti")
    val p = t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "badge_confetti_p"
    )
    val colors = if (festive) {
        // Mùng 1 Tết: giấy hoa đỏ - vàng kim, nhiều hơn
        listOf(
            Color(0xFFFFD600), Color(0xFFFF1744), Color(0xFFFFC107),
            Color(0xFFFF5252), Color(0xFFFFFFFF), Color(0xFFFF9100)
        )
    } else {
        listOf(
            Color(0xFFFF5252), Color(0xFFFFC107), Color(0xFF69F0AE),
            Color(0xFF40C4FF), Color(0xFFE040FB), Color(0xFFFF9100)
        )
    }
    val total = if (festive) 64 else 28
    Canvas(modifier = modifier) {
        for (i in 0 until total) {
            val x = (((i * 0.137f) + 0.04f * sin(p.value * TWO_PI_F + i)) % 1f) * size.width
            val y = ((p.value + i * 0.071f) % 1f) * size.height
            val s = (2.5f + (i % 3) * 1.6f) * density
            val col = colors[i % colors.size]
            if (i % 2 == 0) {
                drawCircle(color = col, radius = s * 0.6f, center = Offset(x, y))
            } else {
                rotate(degrees = p.value * 360f + i * 20f, pivot = Offset(x, y)) {
                    drawRect(color = col, topLeft = Offset(x - s / 2f, y - s / 2f), size = Size(s, s * 1.5f))
                }
            }
        }
    }
}

/** Nội dung pop-up "Bạn vừa nhận huy hiệu mới" (bọc trong LiquidGlassPopupSurface ở MainActivity). */
@Composable
internal fun BadgeUnlockedContent(
    palette: AdaptivePalette,
    accent: Color,
    badge: BadgeDef,
    animate: Boolean,
    onOk: () -> Unit
) {
    key(badge.id) {
        val pop = remember { Animatable(0.25f) }
        LaunchedEffect(badge.id) {
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "🎉 Huy hiệu mới!",
                style = MaterialTheme.typography.titleMedium,
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                if (animate && badge.tier >= 2) {
                    BadgeRays(tier = badge.tier, modifier = Modifier.fillMaxSize())
                }
                if (animate) {
                    ConfettiLayer(modifier = Modifier.fillMaxSize(), festive = badge.track == BadgeTrack.TET)
                }
                BadgeMedal(
                    badge = badge,
                    unlocked = true,
                    animate = animate,
                    medalSize = 132.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = badge.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Hạng ${badge.tierName} • ${badge.description}",
                fontSize = 13.sp,
                color = palette.popupTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onOk,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccentText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Tuyệt vời!", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// =====================================================================================
//  POP-UP ĐIỂM DANH: lịch tháng -> sưu tập huy hiệu -> chi tiết huy hiệu
// =====================================================================================

/**
 * Nội dung pop-up Điểm danh (bọc trong LiquidGlassPopupSurface ở MainActivity).
 * Phần tiêu đề (nút quay lại / tiêu đề / nút reset) cố định, chỉ phần nội dung bên dưới được cuộn.
 */
@Composable
internal fun CheckInPopupContent(
    palette: AdaptivePalette,
    accent: Color,
    animate: Boolean,
    reloadSignal: Int,
    onRequestReset: () -> Unit,
    onBadgesUnlocked: (List<BadgeDef>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val today = remember { BadgeHelper.todayKey() }
    var state by remember { mutableStateOf(BadgeHelper.load(context)) }
    // 0 = lịch điểm danh, 1 = sưu tập huy hiệu, 2 = chi tiết 1 huy hiệu, 3 = nối chuỗi
    var screen by remember { mutableIntStateOf(0) }
    var detailId by remember { mutableStateOf<String?>(null) }
    var openTrack by remember { mutableStateOf(BadgeTrack.CHECKIN) }
    val scrollState = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    val careCount = remember(state) {
        try {
            AppPrefs.getBirthdays(context).size
        } catch (_: Exception) {
            0
        }
    }

    // Reset chuỗi xong (MainActivity báo qua reloadSignal) -> đọc lại dữ liệu
    LaunchedEffect(reloadSignal) { state = BadgeHelper.load(context) }
    LaunchedEffect(screen) { scrollState.scrollTo(0) }

    val detail = detailId?.let { BadgeCatalog.byId(it) }
    val showDetail = screen == 2 && detail != null
    val showCollection = !showDetail && screen == 1
    val showRepair = screen == 3
    // Back của hệ thống: từ màn con (sưu tập / chi tiết / nối chuỗi) quay về màn trước, giống nút Trở về
    BackHandler(enabled = screen != 0) { screen = if (showDetail) 1 else 0 }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .heightIn(max = maxHeight)
            .padding(top = 16.dp, start = 20.dp, end = 20.dp)
    ) {
        // ----- Phần cố định (không cuộn) -----
        CheckInHeader(
            title = when {
                showDetail -> "Chi tiết huy hiệu"
                showCollection -> "Sưu tập huy hiệu"
                showRepair -> "Nối chuỗi"
                else -> "Điểm danh"
            },
            subtitle = if (showCollection) {
                "Đã sưu tập ${state.unlocked.size}/${BadgeCatalog.all.size} • chạm vào huy hiệu để xem chi tiết"
            } else {
                null
            },
            showBack = showDetail || showCollection || showRepair,
            showReset = !showDetail && !showCollection && !showRepair,
            palette = palette,
            accent = accent,
            onBack = { screen = if (showDetail) 1 else 0 },
            onReset = onRequestReset
        )

        // ----- Phần cuộn -----
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(scrollState)
        ) {
            when {
                showDetail && detail != null -> BadgeDetailScreen(
                    palette = palette, accent = accent, state = state, today = today,
                    badge = detail, careCount = careCount, animate = animate
                )
                showCollection -> BadgeCollectionScreen(
                    palette = palette, accent = accent, state = state, today = today,
                    careCount = careCount, animate = animate,
                    openTrack = openTrack,
                    onSelectTrack = { openTrack = it },
                    onOpenDetail = { detailId = it; screen = 2 }
                )
                showRepair -> RepairScreen(
                    palette = palette, accent = accent, state = state, today = today,
                    onRepair = { track ->
                        val newly = BadgeHelper.repairStreak(context, track)
                        state = BadgeHelper.load(context)
                        if (newly != null) {
                            val streak = state.currentStreak(track, today)
                            Toast.makeText(
                                context,
                                "🔗 Đã nối chuỗi ${track.title} • chuỗi hiện tại $streak ngày",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (newly.isNotEmpty()) onBadgesUnlocked(newly)
                        }
                    }
                )
                else -> CheckInCalendarScreen(
                    palette = palette, accent = accent, state = state, today = today, animate = animate,
                    onMakeUp = {
                        val newly = BadgeHelper.makeUpYesterday(context)
                        state = BadgeHelper.load(context)
                        if (newly != null) {
                            val streak = state.currentStreak(BadgeTrack.CHECKIN, today)
                            Toast.makeText(
                                context,
                                "✅ Đã điểm danh bù hôm qua • chuỗi hiện tại $streak ngày",
                                Toast.LENGTH_SHORT
                            ).show()
                            if (newly.isNotEmpty()) onBadgesUnlocked(newly)
                        }
                    },
                    onOpenBadges = { openTrack = BadgeTrack.CHECKIN; screen = 1 },
                    onOpenRepair = { screen = 3 },
                    onClose = onClose
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/** Tiêu đề cố định của pop-up: [Quay lại] Tiêu đề; riêng màn lịch có nút Reset chuỗi ngay trên cùng. */
@Composable
private fun CheckInHeader(
    title: String,
    subtitle: String?,
    showBack: Boolean,
    showReset: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onBack: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (showReset) {
            val red = if (palette.isDark) Color(0xFFFF8A80) else Color(0xFFC62828)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                GlassPillButton(
                    onClick = onReset,
                    accentColor = red,
                    palette = palette,
                    style = GlassPillStyle.SOFT,
                    cornerRadius = 50.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    labelTextStyle = false
                ) {
                    Text(
                        text = "↺ Reset chuỗi",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = red
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showBack) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    CheckInBackButton(palette, accent, onBack)
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 42.dp)
            )
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = palette.popupTextSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CheckInBackButton(
    palette: AdaptivePalette,
    accent: Color,
    onClick: () -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        modifier = Modifier.size(34.dp),
        style = GlassPillStyle.GLASS,
        cornerRadius = 17.dp,
        contentPadding = PaddingValues(0.dp),
        labelTextStyle = false
    ) {
        val arrowColor = palette.popupTextPrimary
        Canvas(modifier = Modifier.size(16.dp)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.92f, h * 0.5f)
                lineTo(w * 0.10f, h * 0.5f)
                moveTo(w * 0.46f, h * 0.12f)
                lineTo(w * 0.10f, h * 0.5f)
                lineTo(w * 0.46f, h * 0.88f)
            }
            drawPath(
                path = path,
                color = arrowColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
private fun CheckInArrow(
    symbol: String,
    enabled: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onClick: () -> Unit
) {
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
            text = symbol,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary
        )
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    checked: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    animate: Boolean
) {
    val pulse: Float = if (checked && isToday && animate) {
        val t = rememberInfiniteTransition(label = "today_pulse")
        t.animateFloat(
            initialValue = 1f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "today_pulse_value"
        ).value
    } else {
        1f
    }
    val base = Modifier
        .size(34.dp)
        .graphicsLayer {
            scaleX = pulse
            scaleY = pulse
        }
        .clip(CircleShape)
    val styled = when {
        checked -> base.background(
            Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.78f)))
        )
        isToday -> base.border(1.5.dp, accent, CircleShape)
        else -> base
    }
    Box(contentAlignment = Alignment.Center, modifier = styled) {
        if (checked) {
            val checkColor = palette.onAccentText
            Canvas(modifier = Modifier.size(16.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.12f, size.height * 0.54f)
                    lineTo(size.width * 0.40f, size.height * 0.80f)
                    lineTo(size.width * 0.90f, size.height * 0.22f)
                }
                drawPath(
                    path = path,
                    color = checkColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        } else {
            Text(
                text = day.toString(),
                fontSize = 14.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = palette.popupTextPrimary.copy(alpha = if (isFuture) 0.35f else 0.7f)
            )
        }
    }
}



@Composable
private fun CheckInCalendarScreen(
    palette: AdaptivePalette,
    accent: Color,
    state: BadgeState,
    today: String,
    animate: Boolean,
    onMakeUp: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenRepair: () -> Unit,
    onClose: () -> Unit
) {
    val todayParts = BadgeHelper.parseKey(today) ?: Triple(2026, 1, 1)
    var viewYear by remember { mutableIntStateOf(todayParts.first) }
    var viewMonth by remember { mutableIntStateOf(todayParts.second) }
    val checked = remember(state) { state.checkInDays.toHashSet() }
    val streak = state.currentStreak(BadgeTrack.CHECKIN, today)
    val checkTrack = state.track(BadgeTrack.CHECKIN)
    val earliestMonth = (state.checkInDays.firstOrNull() ?: today).substring(0, 7)
    val viewKey = String.format(Locale.US, "%04d-%02d", viewYear, viewMonth)
    val canMakeUp = state.canMakeUp(today)

    fun shiftMonth(delta: Int) {
        val total = viewYear * 12 + (viewMonth - 1) + delta
        viewYear = total / 12
        viewMonth = total % 12 + 1
    }

    Box(
        modifier = Modifier
            .glassSurface(palette, accent, 50.dp, accent.copy(alpha = 0.5f))
            .background(accent.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(
            text = if (streak > 0) "🔥 Đã điểm danh liên tục $streak ngày" else "Hãy mở app mỗi ngày để bắt đầu chuỗi",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.popupTextPrimary
        )
    }

    // Điểm danh bù: chỉ hiện khi quên đúng 1 ngày (hôm qua) và còn lượt trong tháng
    if (canMakeUp) {
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onMakeUp,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = palette.onAccentText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
        ) {
            Text(
                text = "🩹 Điểm danh bù hôm qua (còn ${state.makeupsLeft(today)}/${state.makeupQuota()} lượt tháng này)",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        CheckInArrow("‹", viewKey > earliestMonth, palette, accent) { shiftMonth(-1) }
        Text(
            text = String.format(Locale.US, "Tháng %d/%d", viewMonth, viewYear),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.popupTextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        CheckInArrow("›", viewKey < today.substring(0, 7), palette, accent) { shiftMonth(1) }
    }
    Spacer(modifier = Modifier.height(10.dp))

    val weekdays = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
    Row(modifier = Modifier.fillMaxWidth()) {
        weekdays.forEach { w ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = w,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.popupTextSecondary
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(4.dp))

    val first = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
        clear()
        set(viewYear, viewMonth - 1, 1)
    }
    val firstDow = first.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Chủ nhật
    val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (firstDow + daysInMonth + 6) / 7
    for (row in 0 until rows) {
        Row(modifier = Modifier.fillMaxWidth()) {
            for (col in 0 until 7) {
                val day = row * 7 + col - firstDow + 1
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    if (day in 1..daysInMonth) {
                        val key = String.format(Locale.US, "%04d-%02d-%02d", viewYear, viewMonth, day)
                        CalendarDayCell(
                            day = day,
                            checked = checked.contains(key),
                            isToday = key == today,
                            isFuture = key > today,
                            palette = palette,
                            accent = accent,
                            animate = animate
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = "Tổng ${checkTrack.total} ngày điểm danh • Chuỗi dài nhất ${checkTrack.best} ngày",
        fontSize = 12.sp,
        color = palette.popupTextSecondary,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(14.dp))
    val unlockedCount = state.unlocked.size
    GlassPillButton(
        onClick = onOpenBadges,
        accentColor = accent,
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        style = GlassPillStyle.GLASS,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        labelTextStyle = false
    ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("🏅", fontSize = 20.sp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Huy hiệu",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$unlockedCount/${BadgeCatalog.all.size}",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("›", fontSize = 22.sp, color = palette.popupTextSecondary)
    }
    }

    Spacer(modifier = Modifier.height(10.dp))
    val repairableNow = BadgeTrack.entries.count { state.canRepair(it, today) }
    GlassPillButton(
        onClick = onOpenRepair,
        accentColor = accent,
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        style = GlassPillStyle.GLASS,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        labelTextStyle = false
    ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("🔗", fontSize = 20.sp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Nối chuỗi",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (repairableNow > 0) {
            Text(
                text = "$repairableNow có thể nối",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text("›", fontSize = 22.sp, color = palette.popupTextSecondary)
    }
    }

    Spacer(modifier = Modifier.height(12.dp))
    // Nút kính giống "Huy hiệu"/"Nối chuỗi". Giữ nguyên cao 46dp (hiệu ứng nhún chỉ thu nhỏ nút,
    // không làm nút phình ra), thêm đệm dưới để nút không sát mép dưới của pop-up.
    GlassPillButton(
        onClick = onClose,
        accentColor = accent,
        palette = palette,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        style = GlassPillStyle.GLASS,
        cornerRadius = 16.dp
    ) {
        Text("Đóng", fontWeight = FontWeight.Bold, color = palette.popupTextPrimary)
    }
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun RepairScreen(
    palette: AdaptivePalette,
    accent: Color,
    state: BadgeState,
    today: String,
    onRepair: (BadgeTrack) -> Unit
) {
    Text(
        text = "Lỡ quên đúng 1 ngày? Dùng lượt Nối chuỗi để giữ chuỗi huy hiệu. " +
            "Mỗi huy hiệu có ${BadgeHelper.REPAIR_BASE} lượt mỗi tháng, mỗi mốc đạt được của huy hiệu đó cộng thêm 1 lượt. " +
            "(Huy hiệu Điểm danh dùng mục Điểm danh bù riêng.)",
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = palette.popupTextSecondary,
        textAlign = TextAlign.Center
    )
    BadgeTrack.entries.filter { it.repairable }.forEach { track ->
        val streak = state.currentStreak(track, today)
        val left = state.repairsLeft(track, today)
        val quota = state.repairQuota(track)
        val newStreak = state.repairedStreakIfUsed(track, today)
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(palette, accent, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${track.emoji} ${track.title}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.popupTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Còn $left/$quota lượt",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Chuỗi hiện tại: $streak ngày",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.popupTextPrimary.copy(alpha = 0.92f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (newStreak != null) {
                Button(
                    onClick = { onRepair(track) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccentText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                ) {
                    Text(
                        text = "🔗 Nối chuỗi • chuỗi sẽ thành $newStreak ngày",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Text(
                    text = if (left <= 0) {
                        "Đã hết lượt tháng này. Đạt thêm mốc huy hiệu để có thêm lượt."
                    } else {
                        "Chưa cần nối: chỉ nối được khi bạn quên đúng 1 ngày (hôm qua) và trước đó đang có chuỗi."
                    },
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.popupTextPrimary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun BadgeCollectionScreen(
    palette: AdaptivePalette,
    accent: Color,
    state: BadgeState,
    today: String,
    careCount: Int,
    animate: Boolean,
    openTrack: BadgeTrack,
    onSelectTrack: (BadgeTrack) -> Unit,
    onOpenDetail: (String) -> Unit
) {
    Spacer(modifier = Modifier.height(14.dp))
    Text(
        text = "Vuốt qua để xem thêm",
        fontSize = 12.sp,
        color = palette.popupTextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(2.dp))

    // Hàng ô bo góc: mỗi loại huy hiệu 1 ô, vuốt ngang để xem thêm.
    // Chạm nhanh = mở loại đó. Ấn giữ = hiện thẻ tên loại (dùng chung kiểu thẻ của menu ba gạch).
    // Padding đủ rộng để bóng đổ của ô nổi khối không bị LazyRow cắt mất.
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(BadgeTrack.entries) { track ->
            val selected = openTrack == track
            BadgeTrackTile(
                track = track,
                selected = selected,
                palette = palette,
                accent = accent,
                // Ô đang mở thì bấm không làm gì (không thu lại, không chạy lại hiệu ứng)
                onSelect = { if (!selected) onSelectTrack(track) }
            )
        }
    }

    // Danh sách huy hiệu của loại đang mở.
    // Khung chứa có chiều cao CỐ ĐỊNH (= loại cao nhất) nên khung lớn đứng yên khi đổi loại;
    // chỉ nội dung bên trong trượt nhẹ + mờ dần giữa hai loại.
    val prevOpen = remember { mutableStateOf(openTrack) }
    val dir = remember(openTrack) { if (openTrack.ordinal >= prevOpen.value.ordinal) 1 else -1 }
    SideEffect { prevOpen.value = openTrack }

    FixedHeightTrackArea(
        measureContent = { track ->
            // Bản "nhẹ" (không vẽ huy hiệu thật) chỉ để đo chiều cao.
            // Phải bọc trong Column để cả loại huy hiệu là MỘT khối, nếu không sẽ chỉ đo từng mảnh rời.
            Column {
                BadgeTrackSection(
                    track = track, palette = palette, accent = accent, state = state,
                    today = today, careCount = careCount, animate = false,
                    onOpenDetail = {}, placeholderMedals = true
                )
            }
        }
    ) {
        BadgeTrack.entries.forEach { track ->
            AnimatedVisibility(
                visible = openTrack == track,
                enter = fadeIn(tween(240, delayMillis = 120)) +
                    slideInHorizontally(tween(280, delayMillis = 120)) { w -> dir * w / 6 },
                exit = fadeOut(tween(160)) +
                    slideOutHorizontally(tween(240)) { w -> -dir * w / 6 }
            ) {
                Column {
                    BadgeTrackSection(
                        track = track, palette = palette, accent = accent, state = state,
                        today = today, careCount = careCount, animate = animate,
                        onOpenDetail = onOpenDetail
                    )
                }
            }
        }
    }
}

/**
 * Ô / thẻ chữ nhật kiểu Liquid Glass NỔI KHỐI (cùng phong cách phím số PIN và ô loại huy hiệu):
 * kính trong, vệt sáng phía trên, bóng tối mỏng ở đáy, ánh màu nhấn hắt từ đáy, viền sáng chéo và đổ bóng ra ngoài.
 * Dùng cho các thẻ không bấm được (hiệu ứng lún nằm ở BadgeTrackTile).
 */
private fun Modifier.glassCard(
    palette: AdaptivePalette,
    accent: Color,
    shape: Shape,
    elevation: Dp = 3.dp
): Modifier {
    val dark = palette.isDark
    val baseTop = if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.90f)
    val baseBottom = if (dark) Color.White.copy(alpha = 0.02f) else Color(0xFFDDE3EE).copy(alpha = 0.70f)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.22f)
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.26f else 0.85f),
            Color.White.copy(alpha = 0.04f),
            if (dark) accent.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.07f)
        )
    )
    return this
        .shadow(elevation, shape, ambientColor = shadowColor, spotColor = shadowColor)
        .clip(shape)
        .background(if (dark) Color(0xFF0B0D12).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.55f))
        .background(Brush.verticalGradient(listOf(baseTop, baseBottom)))
        .drawBehind {
            val w = size.width
            val h = size.height
            // Bóng tối mỏng ở đáy -> tạo độ dày
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.14f else 0.05f)),
                    startY = h * 0.55f,
                    endY = h
                )
            )
            // Ánh màu nhấn hắt lên từ đáy
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (dark) 0.08f else 0.06f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 1.15f),
                    radius = w * 0.60f
                )
            )
            // Vệt sáng phản chiếu phía trên
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.06f else 0.45f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.45f
                )
            )
            // Ánh sáng loang ở góc trên bên trái
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.06f else 0.30f), Color.Transparent),
                    center = Offset(w * 0.04f, 0f),
                    radius = w * 0.45f
                )
            )
        }
        .border(1.dp, rim, shape)
}

/** Quan sát việc đang chạm hay không, KHÔNG tiêu thụ sự kiện (chạy ở pass Initial) nên không phá chạm nhanh / ấn giữ. */
private fun Modifier.trackPress(onPressedChange: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPressedChange(true)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val moved = event.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }
            } while (event.changes.any { it.pressed } && !moved)
            onPressedChange(false)
        }
    }

private fun tileMix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t
)

/**
 * Ô vuông bo góc chứa icon loại huy hiệu, kiểu Liquid Glass NỔI KHỐI (cùng phong cách phím số PIN):
 * kính trong, vệt sáng phản chiếu phía trên, bóng tối ở đáy, viền sáng chéo, đổ bóng ra ngoài.
 * Ô đang chọn ngả sang màu nhấn; khi chạm thì lún xuống rồi bật lại.
 * Chạm nhanh = mở loại, ấn giữ = hiện thẻ tên (do CircleActionTooltipWrapper xử lý).
 */
@Composable
private fun BadgeTrackTile(
    track: BadgeTrack,
    selected: Boolean,
    palette: AdaptivePalette,
    accent: Color,
    onSelect: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "track_press"
    )
    val sel by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(250),
        label = "track_sel"
    )
    val shape = RoundedCornerShape(16.dp)
    val dark = palette.isDark
    val baseTop = if (dark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.96f)
    val baseBottom = if (dark) Color.White.copy(alpha = 0.04f) else Color(0xFFD9E0EC).copy(alpha = 0.80f)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.85f else 0.40f)
    val rimStart = tileMix(Color.White.copy(alpha = if (dark) 0.55f else 1f), accent.copy(alpha = 0.95f), sel)
    val rimEnd = tileMix(
        if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.12f),
        accent.copy(alpha = 0.55f),
        sel
    )
    val rim = Brush.linearGradient(listOf(rimStart, Color.White.copy(alpha = 0.04f), rimEnd))

    CircleActionTooltipWrapper(
        tooltipText = track.title,
        palette = palette,
        accentColor = accent,
        onClick = onSelect,
        // Vùng chạm giữ nguyên kích thước 56dp; hiệu ứng lún chỉ áp lên lớp vẽ bên trong
        modifier = Modifier
            .size(56.dp)
            .trackPress { pressed = it }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val sc = 1f - 0.08f * press
                    scaleX = sc
                    scaleY = sc
                }
                .shadow(
                    elevation = (8f - 6f * press).dp,
                    shape = shape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
                .clip(shape)
                .background(Brush.verticalGradient(listOf(baseTop, baseBottom)))
                .background(accent.copy(alpha = 0.03f + 0.20f * sel + 0.16f * press))
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    // Bóng tối mỏng ở đáy -> tạo độ dày
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.32f else 0.11f)),
                            startY = h * 0.50f,
                            endY = h
                        )
                    )
                    // Ánh màu nhấn hắt lên từ đáy (mạnh hơn khi đang chọn / đang nhấn)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.18f + 0.22f * sel + 0.16f * press),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 1.02f),
                            radius = w * 0.85f
                        )
                    )
                    // Vệt sáng phản chiếu phía trên
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (dark) 0.38f else 0.90f), Color.Transparent),
                            startY = h * 0.04f,
                            endY = h * 0.50f
                        ),
                        topLeft = Offset(w * 0.10f, h * 0.04f),
                        size = Size(w * 0.80f, h * 0.46f),
                        cornerRadius = CornerRadius(12.dp.toPx())
                    )
                }
                .border(width = (1f + 0.8f * sel).dp, brush = rim, shape = shape)
        ) {
            Text(text = track.emoji, fontSize = 26.sp)
        }
    }
}

/** Đo trước chiều cao của mọi loại huy hiệu, rồi giữ khung ở chiều cao lớn nhất để không bị nhún. */
@Composable
private fun FixedHeightTrackArea(
    measureContent: @Composable (BadgeTrack) -> Unit,
    content: @Composable () -> Unit
) {
    SubcomposeLayout(modifier = Modifier.fillMaxWidth().clipToBounds()) { constraints ->
        val loose = constraints.copy(minHeight = 0)
        var maxH = 0
        BadgeTrack.entries.forEach { track ->
            subcompose("measure_${track.key}") { measureContent(track) }.forEach {
                maxH = maxOf(maxH, it.measure(loose).height)
            }
        }
        val fixed = constraints.copy(minHeight = maxH, maxHeight = maxH)
        val placeables = subcompose("content", content).map { it.measure(fixed) }
        layout(constraints.maxWidth, maxH) {
            placeables.forEach { it.place(0, 0) }
        }
    }
}

@Composable
private fun BadgeTrackSection(
    track: BadgeTrack,
    palette: AdaptivePalette,
    accent: Color,
    state: BadgeState,
    today: String,
    careCount: Int,
    animate: Boolean,
    onOpenDetail: (String) -> Unit,
    placeholderMedals: Boolean = false
) {
    val list = BadgeCatalog.forTrack(track)
    val got = list.count { state.unlocked.containsKey(it.id) }
    val progressLabel = when {
        track == BadgeTrack.CARE -> "Đang lưu: $careCount người"
        track.yearly -> "Chuỗi: ${state.currentStreak(track, today)} năm"
        track.cumulative -> "Tổng: ${state.progress(track, today)} ngày"
        else -> "Chuỗi: ${state.currentStreak(track, today)} ngày"
    }
    Spacer(modifier = Modifier.height(16.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "${track.emoji} ${track.title} ($got/${list.size})",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.popupTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = progressLabel,
            fontSize = 11.5.sp,
            color = accent
        )
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = track.howTo,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = palette.popupTextSecondary,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    list.chunked(4).forEach { rowItems ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            rowItems.forEach { badge ->
                val unlocked = state.unlocked.containsKey(badge.id)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenDetail(badge.id) }
                        .padding(vertical = 4.dp)
                ) {
                    if (placeholderMedals) {
                        Spacer(modifier = Modifier.size(62.dp))
                    } else {
                        BadgeMedal(
                            badge = badge,
                            unlocked = unlocked,
                            animate = animate,
                            medalSize = 62.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = badge.name,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (unlocked) palette.popupTextPrimary else palette.popupTextSecondary.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.heightIn(min = 26.dp)
                    )
                    Text(
                        text = badge.milestoneLabel,
                        fontSize = 9.5.sp,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            repeat(4 - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BadgeDetailScreen(
    palette: AdaptivePalette,
    accent: Color,
    state: BadgeState,
    today: String,
    badge: BadgeDef,
    careCount: Int,
    animate: Boolean
) {
    val unlockedDate = state.unlocked[badge.id]
    val unlocked = unlockedDate != null
    val isCare = badge.track == BadgeTrack.CARE
    val current = if (isCare) careCount else state.progress(badge.track, today)
    val unit = if (isCare) "người" else if (badge.track.yearly) "năm" else "ngày"

    // Ấn giữ vào huy hiệu CHƯA đạt -> hiện thẻ xem trước hiệu ứng ngay phía trên; thả tay là tắt.
    // Huy hiệu ĐÃ đạt thì không cần (hiệu ứng đã chạy sẵn ngay trên huy hiệu).
    var showPreview by remember(badge.id) { mutableStateOf(false) }
    val longPressMs = LocalViewConfiguration.current.longPressTimeoutMillis
    val haptic = LocalHapticFeedback.current
    val holdModifier = if (unlocked) {
        Modifier
    } else {
        Modifier.pointerInput(badge.id) {
            detectTapGestures(
                onPress = {
                    coroutineScope {
                        val timerJob = launch {
                            delay(longPressMs)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showPreview = true
                        }
                        tryAwaitRelease() // chờ người dùng thả tay (hoặc kéo ra ngoài / cuộn)
                        timerJob.cancel()
                        showPreview = false
                    }
                }
            )
        }
    }

    Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        if (animate && unlocked && badge.tier >= 2) {
            BadgeRays(tier = badge.tier, modifier = Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier
                .size(130.dp)
                .then(holdModifier),
            contentAlignment = Alignment.Center
        ) {
            BadgeMedal(badge = badge, unlocked = unlocked, animate = animate, medalSize = 130.dp)
            if (showPreview && !unlocked) {
                BadgeEffectPreviewPopup(palette = palette, accent = accent, badge = badge)
            }
        }
    }
    if (!unlocked) {
        Text(
            text = "👆 Ấn giữ huy hiệu để xem trước hiệu ứng",
            fontSize = 11.5.sp,
            color = palette.popupTextSecondary,
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = badge.name,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold,
        color = if (unlocked) accent else palette.popupTextPrimary,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = "Hạng ${badge.tierName}",
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.popupTextSecondary
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = badge.description,
        fontSize = 14.sp,
        color = palette.popupTextPrimary,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(12.dp))

    if (unlocked) {
        Text(
            text = "✅ Đã đạt ngày ${BadgeHelper.displayDate(unlockedDate ?: "")}",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary
        )
        if (isCare) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Huy hiệu sẽ bị thu hồi nếu bạn xóa bớt sinh nhật và số người đã lưu xuống dưới ${badge.days}.",
                fontSize = 12.sp,
                color = palette.popupTextSecondary,
                textAlign = TextAlign.Center
            )
        }
        // Chỉ huy hiệu ĐÃ ĐẠT mới có nút chia sẻ (tạo thẻ ảnh & tải về); huy hiệu chưa đạt thì không có.
        Spacer(modifier = Modifier.height(14.dp))
        BadgeShareButton(
            palette = palette,
            accent = accent,
            badge = badge,
            achievedDate = unlockedDate ?: "",
            currentStreak = state.currentStreak(badge.track, today),
            bestStreak = state.track(badge.track).best
        )
    } else {
        val ratio = (current.toFloat() / badge.days.toFloat()).coerceIn(0f, 1f)
        Text(
            text = "🔒 Chưa đạt • hiện tại $current/${badge.days} $unit",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent.copy(alpha = 0.15f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio)
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isCare) {
                "Còn ${(badge.days - current).coerceAtLeast(0)} người nữa. Hãy lưu sinh nhật ở mục Nhắc ngày sinh nhật."
            } else if (badge.track.yearly) {
                "Còn ${(badge.days - current).coerceAtLeast(0)} năm nữa. Hãy mở app đúng ngày Mùng 1 Tết Âm lịch mỗi năm. " +
                    "Bỏ lỡ 1 năm thì chuỗi về 0 và không thể nối chuỗi."
            } else if (badge.track.cumulative) {
                val tip = if (badge.track == BadgeTrack.DIARY) "Chỉ cần viết nhật kí mỗi ngày" else "Chỉ cần mở Tử vi / Can chi mỗi ngày"
                "Còn ${(badge.days - current).coerceAtLeast(0)} ngày nữa. $tip, bỏ lỡ ngày nào cũng không sao."
            } else {
                val repairTip = if (badge.track.repairable) " Quên đúng 1 ngày thì có thể dùng lượt Nối chuỗi." else ""
                "Còn ${(badge.days - current).coerceAtLeast(0)} ngày nữa. Nếu bỏ lỡ 1 ngày, chuỗi sẽ tính lại từ đầu.$repairTip"
            },
            fontSize = 12.sp,
            color = palette.popupTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Nút "Chia sẻ" ở màn chi tiết huy hiệu ĐÃ ĐẠT: vẽ thẻ ảnh thành tựu (BadgeShareCard) rồi lưu vào thư viện ảnh.
 * Android 9 trở xuống cần xin quyền ghi bộ nhớ (giống các thẻ ảnh khác trong app).
 */
@Composable
private fun BadgeShareButton(
    palette: AdaptivePalette,
    accent: Color,
    badge: BadgeDef,
    achievedDate: String,
    currentStreak: Int,
    bestStreak: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(badge.id) { mutableStateOf(false) }

    fun generateAndSave() {
        if (busy) return
        scope.launch {
            busy = true
            val ok = try {
                val bmp = BadgeShareCard.renderAsync(context, badge, achievedDate, currentStreak, bestStreak)
                ShareCardHelper.saveToGalleryAsync(context, bmp, "HuyHieu")
            } catch (_: Exception) {
                false
            }
            busy = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ huy hiệu vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            generateAndSave()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    Button(
        onClick = {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                generateAndSave()
            }
        },
        enabled = !busy,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = palette.onAccentText
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
    ) {
        Text(
            text = if (busy) "Đang tạo thẻ ảnh…" else "📤 Chia sẻ thành tích",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

// =====================================================================================
//  XEM TRƯỚC HIỆU ỨNG HUY HIỆU (ấn giữ ở màn chi tiết huy hiệu chưa đạt)
// =====================================================================================

/** Đặt thẻ NGAY PHÍA TRÊN huy hiệu (căn giữa), luôn nằm trọn trong màn hình và không chui xuống dưới thanh trạng thái. */
private class BadgePreviewPositionProvider(
    private val gapPx: Int,
    private val minTopPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val centerX = anchorBounds.left + anchorBounds.width / 2
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (centerX - popupContentSize.width / 2).coerceIn(0, maxX)
        val y = (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(minTopPx)
        return IntOffset(x, y)
    }
}

/**
 * Thẻ nổi chỉ gồm dòng "Xem trước hiệu ứng" và huy hiệu với đầy đủ màu sắc + hiệu ứng của hạng (như khi đã đạt được).
 * Dùng Popup riêng nên không bị cắt bởi pop-up Điểm danh phía sau.
 * Thẻ chỉ tồn tại khi còn giữ tay; thả tay thì BadgeDetailScreen bỏ nó khỏi màn hình.
 */
@Composable
private fun BadgeEffectPreviewPopup(
    palette: AdaptivePalette,
    accent: Color,
    badge: BadgeDef
) {
    val density = LocalDensity.current
    val gapPx = with(density) { 8.dp.roundToPx() }
    // Không để thẻ chui xuống dưới thanh đồng hồ / pin / sóng của điện thoại
    val minTopPx = WindowInsets.statusBars.getTop(density) + with(density) { 6.dp.roundToPx() }
    val positionProvider = remember(gapPx, minTopPx) { BadgePreviewPositionProvider(gapPx, minTopPx) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
    }

    Popup(
        popupPositionProvider = positionProvider,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = false
        )
    ) {
        Box(
            modifier = Modifier
                .padding(8.dp)
                .graphicsLayer {
                    val v = pop.value
                    scaleX = 0.8f + 0.2f * v
                    scaleY = 0.8f + 0.2f * v
                    alpha = v.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
        ) {
            LiquidGlassPopupSurface(palette = palette, modifier = Modifier.width(190.dp)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "✨ Xem trước hiệu ứng",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                        if (badge.tier >= 2) {
                            BadgeRays(tier = badge.tier, modifier = Modifier.fillMaxSize())
                        }
                        BadgeMedal(
                            badge = badge,
                            unlocked = true,
                            animate = true,
                            medalSize = 96.dp
                        )
                    }
                }
            }
        }
    }
}
