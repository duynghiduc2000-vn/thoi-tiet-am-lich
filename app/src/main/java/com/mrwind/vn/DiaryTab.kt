package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// =====================================================================
//  TRẠNG THÁI
// =====================================================================

enum class DiaryPinFlow { NONE, MENU, CREATE, CHANGE_OLD, CHANGE_NEW, REMOVE, FINGERPRINT_OFFER }

/** Một phiên viết / sửa nhật kí đang mở trong pop-up. */
class DiaryEditorSession(
    val entryId: String?,
    val date: String,
    createdAt: Long,
    initialText: String,
    initialRuns: List<DiaryRun>,
    initialBg: DiaryBgSpec,
    initialPhoto: Bitmap?,
    initialInline: Bitmap? = null,
    initialAudio: java.io.File? = null
) {
    val buffer = RichBuffer(initialText, initialRuns)
    var bg by mutableStateOf(initialBg)
    var photo by mutableStateOf(initialPhoto)
    var photoChanged by mutableStateOf(false)

    /** Ảnh chèn trong bài (tối đa 1) và cờ ảnh mới chưa ghi ra file. */
    var inlinePhoto by mutableStateOf(initialInline)
    var inlineChanged by mutableStateOf(false)

    /** Đoạn ghi âm đính kèm (tối đa 1): file hiện tại (file đã lưu hoặc file tạm vừa ghi), độ dài và cờ chưa lưu. */
    var audioFile by mutableStateOf<java.io.File?>(initialAudio)
    var audioDurationMs by mutableStateOf(0L)
    var audioChanged by mutableStateOf(false)
    var bgDirty by mutableStateOf(false)
    var savedId by mutableStateOf(entryId)
    var savedCreatedAt by mutableStateOf(createdAt)
    var bgPreview by mutableStateOf<Bitmap?>(null)
    var bgIsDark by mutableStateOf(true)
    var cropSource by mutableStateOf<Bitmap?>(null)
    var showUnsaved by mutableStateOf(false)
    var showSavedAsk by mutableStateOf(false)
    var busy by mutableStateOf(false)

    val dirty: Boolean get() = buffer.dirty || bgDirty || audioChanged
}

@Stable
class DiaryUiState(private val appContext: Context) {
    var entries by mutableStateOf<List<DiaryEntry>>(emptyList())
    var loaded by mutableStateOf(false)
    var selectedDate by mutableStateOf(DiaryStore.todayKey())

    var pinEnabled by mutableStateOf(DiaryStore.hasPin(appContext))
    var biometricOn by mutableStateOf(DiaryStore.biometricEnabled(appContext))
    // Trạng thái mở khóa giữ suốt phiên chạy của app (sống theo tiến trình): chỉ mất khi tắt hẳn app
    private var unlockedState by mutableStateOf(sessionUnlocked)
    var unlocked: Boolean
        get() = unlockedState
        set(v) {
            unlockedState = v
            sessionUnlocked = v
        }
    var pinFlow by mutableStateOf(DiaryPinFlow.NONE)
    var forgotConfirm by mutableStateOf(false)

    /** Font người dùng đã tải lên (tối đa 5). */
    var fonts by mutableStateOf<List<DiaryFontInfo>>(emptyList())

    var searchOpen by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var searchButtonBounds by mutableStateOf(Rect.Zero)
    var searchCardBounds by mutableStateOf(Rect.Zero)

    var editor by mutableStateOf<DiaryEditorSession?>(null)
    var deleteTarget by mutableStateOf<DiaryEntry?>(null)
    var renameTarget by mutableStateOf<DiaryEntry?>(null)
    var closeSwipeTick by mutableIntStateOf(0)

    /** MainActivity gán để xếp hàng pop-up chúc mừng khi viết nhật kí đạt mốc huy hiệu mới. */
    var onBadgesUnlocked: ((List<BadgeDef>) -> Unit)? = null

    /** Đã tự bật hộp thoại vân tay trong lần khóa này chưa. */
    var autoPrompted = false

    private var failCount = 0
    private var lockedUntil = 0L
    private var leftAt = 0L

    val isOpen: Boolean get() = !pinEnabled || unlocked

    companion object {
        /** Biến cấp tiến trình: mất khi app bị tắt hẳn, còn khi đổi tab / xoay màn hình / ra rồi vào lại app. */
        @Volatile
        private var sessionUnlocked = false
    }

    suspend fun load() {
        entries = DiaryStore.loadAll(appContext)
        fonts = DiaryFonts.list(appContext)
        loaded = true
    }

    /** Khóa lại nhật kí (chỉ có tác dụng nếu đã đặt mã PIN). */
    fun lock() {
        if (!pinEnabled) return
        unlocked = false
        autoPrompted = false
        searchOpen = false
        searchQuery = ""
    }

    /** Rời tab Nhật kí: chỉ đóng ô tìm kiếm, KHÔNG khóa lại (đã mở khóa thì giữ đến khi tắt hẳn app). */
    fun onLeaveTab() {
        searchOpen = false
        searchQuery = ""
    }

    /** App nằm nền quá 2 phút rồi quay lại thì khóa lại (trừ khi đang viết dở). Đổi tab thì không khóa. */
    fun onAppResumedChanged(resumed: Boolean) {
        if (!resumed) {
            leftAt = TrueTime.now()
        } else {
            if (leftAt > 0L && editor == null && TrueTime.now() - leftAt > 120_000L) lock()
            leftAt = 0L
        }
    }

    /** Kiểm tra mã PIN, có giới hạn số lần nhập sai. Trả về thông báo lỗi, hoặc null nếu đúng. */
    fun verifyPinWithLimit(pin: String): String? {
        val now = TrueTime.now()
        if (now < lockedUntil) {
            return "Nhập sai nhiều lần, thử lại sau ${(lockedUntil - now) / 1000 + 1} giây"
        }
        return if (DiaryStore.verifyPin(appContext, pin)) {
            failCount = 0
            null
        } else {
            failCount++
            if (failCount >= 5) {
                failCount = 0
                lockedUntil = now + 30_000L
                "Sai mã PIN 5 lần, thử lại sau 30 giây"
            } else {
                "Mã PIN không đúng"
            }
        }
    }

    fun openNew() {
        editor = DiaryEditorSession(
            entryId = null,
            date = selectedDate,
            createdAt = 0L,
            initialText = "",
            initialRuns = emptyList(),
            initialBg = DiaryBgSpec(kind = 3),
            initialPhoto = null
        )
    }

    suspend fun openEntry(e: DiaryEntry) {
        val photo = if (e.bg.kind == 2) DiaryStore.loadPhoto(appContext, e.id) else null
        val bg = if (e.bg.kind == 2 && photo == null) DiaryBgSpec(0, e.bg.seed, 0, 0) else e.bg
        val inline = if (e.text.indexOf(DIARY_IMG_CHAR) >= 0) DiaryStore.loadInline(appContext, e.id) else null
        val audio = DiaryStore.audioFile(appContext, e.id).takeIf { it.exists() && it.length() > 0L }
        editor = DiaryEditorSession(e.id, e.date, e.createdAt, e.text, e.runs, bg, photo, inline, audio)
    }

    suspend fun save(session: DiaryEditorSession): Boolean {
        val text = session.buffer.text
        if (text.isBlank()) return false
        val now = TrueTime.now()
        val id = session.savedId ?: DiaryStore.newId()
        val created = if (session.savedId == null) now else session.savedCreatedAt
        val keepTitle = entries.firstOrNull { it.id == id }?.title ?: ""
        val entry = DiaryEntry(id, session.date, created, now, text, session.buffer.toRuns(), session.bg, keepTitle)
        val photoToWrite = if (session.bg.kind == 2 && session.photoChanged) session.photo else null
        val hasImg = text.indexOf(DIARY_IMG_CHAR) >= 0
        val inlineKeep = hasImg && !session.inlineChanged
        val inlineBmp = if (hasImg && session.inlineChanged) session.inlinePhoto else null
        val audioKeep = !session.audioChanged
        val audioSrc = if (session.audioChanged) session.audioFile else null
        val ok = DiaryStore.save(appContext, entry, photoToWrite, inlineBmp, inlineKeep, audioKeep, audioSrc)
        if (ok) {
            if (session.audioChanged) {
                // Trỏ sang file đã lưu chính thức, xóa file tạm vừa ghi
                if (audioSrc != null) {
                    val saved = DiaryStore.audioFile(appContext, id)
                    if (audioSrc.absolutePath != saved.absolutePath) {
                        try { audioSrc.delete() } catch (_: Exception) { }
                        session.audioFile = saved
                    }
                }
                session.audioChanged = false
            }
            session.inlineChanged = false
            session.savedId = id
            session.savedCreatedAt = created
            session.buffer.dirty = false
            session.bgDirty = false
            session.photoChanged = false
            entries = (entries.filter { it.id != id } + entry)
                .sortedWith(compareBy<DiaryEntry>({ it.date }, { it.createdAt }))
            // Huy hiệu Chuyên gia Nhật kí: mỗi ngày (giờ Việt Nam) có viết nhật kí chỉ tính 1 lần
            try {
                val r = BadgeHelper.record(appContext, BadgeTrack.DIARY)
                if (r.unlocked.isNotEmpty()) onBadgesUnlocked?.invoke(r.unlocked)
            } catch (_: Exception) {
            }
        }
        return ok
    }

    /** Đổi tên tiêu đề thẻ nhật kí. Tên trống = quay về "Nhật kí N". */
    suspend fun rename(e: DiaryEntry, newTitle: String): Boolean {
        val t = newTitle.trim().take(DiaryStore.MAX_TITLE)
        val updated = e.copy(title = t, updatedAt = TrueTime.now())
        val ok = DiaryStore.save(appContext, updated, null)
        if (ok) {
            entries = entries.map { if (it.id == e.id) updated else it }
        }
        return ok
    }

    suspend fun delete(e: DiaryEntry) {
        DiaryStore.delete(appContext, e.id)
        entries = entries.filter { it.id != e.id }
    }

    /** Quên mã PIN: xóa toàn bộ nhật kí và mã PIN (có thể khôi phục lại từ file sao lưu). */
    suspend fun resetEverything() {
        DiaryStore.deleteAll(appContext)
        DiaryStore.clearPin(appContext)
        entries = emptyList()
        pinEnabled = false
        biometricOn = false
        unlocked = false
        autoPrompted = false
    }
}

@Composable
fun rememberDiaryUiState(): DiaryUiState {
    val context = LocalContext.current
    return remember { DiaryUiState(context.applicationContext) }
}

// =====================================================================
//  NÚT DÙNG CHUNG
// =====================================================================

@Composable
private fun DiaryGlassButton(
    palette: AdaptivePalette,
    accent: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .background(palette.cardBg)
            .background(palette.liquidGlassBrush)
            .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.dp, if (active) accent else Color.Transparent, shape)
            .border(1.dp, palette.liquidGlassBorder, shape)
            .clickable(onClick = onClick)
    ) {
        content()
    }
}

/** Chữ trắng trên nền sáng (giao diện gọn): thêm bóng mờ giống tiêu đề trên cùng để dễ đọc. */
@Composable
internal fun headerTextStyle(white: Boolean): androidx.compose.ui.text.TextStyle {
    val base = androidx.compose.material3.LocalTextStyle.current
    return if (!white) base else base.copy(
        shadow = androidx.compose.ui.graphics.Shadow(
            color = Color.Black.copy(alpha = 0.35f),
            offset = androidx.compose.ui.geometry.Offset(0f, 2f),
            blurRadius = 6f
        )
    )
}

// =====================================================================
//  NỘI DUNG TAB NHẬT KÍ
// =====================================================================

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun DiaryTabContent(state: DiaryUiState, palette: AdaptivePalette, accent: Color, whiteHeader: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (!state.loaded) state.load() }

    var showDatePicker by remember { mutableStateOf(false) }
    fun pickDate() {
        if (DiaryStore.parseKey(state.selectedDate) == null) return
        showDatePicker = true
    }

    // Chọn ngày kiểu kính (không cho chọn ngày trong tương lai), thay cho DatePickerDialog của hệ thống
    if (showDatePicker) {
        val (y, m, d) = DiaryStore.parseKey(state.selectedDate) ?: Triple(2000, 1, 1)
        LiquidGlassDialog(palette = palette, onDismissRequest = { showDatePicker = false }) {
            GlassDatePickerContent(
                palette = palette,
                accent = accent,
                year = y,
                month = m,
                day = d,
                title = "📅 Chọn ngày",
                maxDate = DiaryStore.parseKey(DiaryStore.todayKey()),
                onCancel = { showDatePicker = false },
                onConfirm = { yy, mm, dd ->
                    showDatePicker = false
                    state.selectedDate = DiaryStore.keyOf(yy, mm, dd)
                    state.closeSwipeTick++
                }
            )
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Nhật kí",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (whiteHeader) Color.White else palette.textPrimary,
                style = headerTextStyle(whiteHeader)
            )
            // Gợi ý thao tác: chữ nhỏ, mảnh. Không đủ chỗ thì chữ tự chạy ngang (không cắt bằng dấu ...)
            if (state.isOpen) {
                Text(
                    "Ấn giữ thẻ để đổi tên tiêu đề, kéo thẻ sang trái để xóa",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Light,
                    color = if (whiteHeader) Color.White else palette.textSecondary,
                    style = headerTextStyle(whiteHeader),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp)
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1500,
                            velocity = 28.dp
                        )
                )
            }
        }

        if (!state.isOpen) {
            DiaryLockScreen(state, palette, accent)
            return@Column
        }

        // Hàng điều khiển: nút ngày | kính lúp | mã PIN
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val capsule = RoundedCornerShape(50)
            val isToday = state.selectedDate == DiaryStore.todayKey()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(capsule)
                    .background(palette.cardBg)
                    .background(palette.liquidGlassBrush)
                    .border(1.dp, palette.liquidGlassBorder, capsule)
                    .clickable { pickDate() }
                    .padding(horizontal = 16.dp)
            ) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = "Chọn ngày",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    DiaryStore.displayDate(state.selectedDate),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = palette.textPrimary,
                    maxLines = 1
                )
                if (isToday) {
                    Text(
                        "Hôm nay",
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            DiaryGlassButton(
                palette = palette,
                accent = accent,
                active = state.searchOpen,
                modifier = Modifier.onGloballyPositioned { state.searchButtonBounds = it.boundsInRoot() },
                onClick = { state.searchOpen = !state.searchOpen }
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Tìm trong nhật kí",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            DiaryGlassButton(
                palette = palette,
                accent = accent,
                active = state.pinEnabled,
                onClick = {
                    state.pinFlow = if (state.pinEnabled) DiaryPinFlow.MENU else DiaryPinFlow.CREATE
                }
            ) {
                Icon(
                    if (state.pinEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = "Mã PIN",
                    tint = if (state.pinEnabled) accent else palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Danh sách nhật kí của ngày đang chọn (dạng thẻ)
        val dayEntries = remember(state.entries, state.selectedDate) {
            state.entries.filter { it.date == state.selectedDate }.sortedBy { it.createdAt }
        }
        Text(
            DiaryStore.fullDateLabel(state.selectedDate) +
                if (dayEntries.isNotEmpty()) " • ${dayEntries.size} nhật kí" else "",
            fontSize = 13.sp,
            color = palette.textSecondary
        )

        if (!state.loaded) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
            }
        } else if (dayEntries.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .diaryGlassCard(palette, accent, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 26.dp)
            ) {
                Text(
                    "Chưa có nhật kí nào trong ngày này.\nBấm dấu + để viết nhật kí mới.",
                    fontSize = 14.sp,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            dayEntries.forEachIndexed { index, entry ->
                key(entry.id) {
                    DiaryEntryCard(
                        index = index,
                        entry = entry,
                        palette = palette,
                        accent = accent,
                        closeSignal = state.closeSwipeTick,
                        onOpen = { scope.launch { state.openEntry(entry) } },
                        onRename = { state.renameTarget = entry },
                        onDelete = { state.deleteTarget = entry }
                    )
                }
            }
        }

        // Chừa chỗ cho nút + nổi cố định phía dưới (không bị cuộn đi)
        Spacer(Modifier.height(84.dp))
    }
}

/**
 * Thẻ nhật kí. Chạm để mở; ấn giữ để đổi tên tiêu đề.
 *
 * Vuốt sang trái KIỂU GMAIL (lưu trữ): thẻ trượt theo ngón tay, phía sau là viên thuốc đỏ dài ra dần.
 * Kéo đủ xa (quá ~50% chiều rộng thẻ) rồi thả -> thẻ trượt hẳn ra khỏi màn hình và hiện pop-up hỏi xóa.
 * Kéo chưa đủ xa -> thẻ tự bật về. Pop-up bấm Hủy / Back / chạm nền -> [closeSignal] tăng -> thẻ trải lại bình thường.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DiaryEntryCard(
    index: Int,
    entry: DiaryEntry,
    palette: AdaptivePalette,
    accent: Color,
    closeSignal: Int,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(18.dp)
    val sheenTop = if (palette.isDark) 0.16f else 0.50f
    var cardWidthPx by remember { mutableFloatStateOf(0f) }
    // Đã kéo quá ngưỡng (thả ra là xóa)?
    val pastThreshold = cardWidthPx > 0f && -offset.value > cardWidthPx * 0.5f
    // Biểu tượng thùng rác "nảy" nhẹ khi vượt ngưỡng, giống Gmail đổi biểu tượng
    val iconScale by animateFloatAsState(
        targetValue = if (pastThreshold) 1.25f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "diarySwipeIconScale"
    )

    // Pop-up đóng (Hủy / Back / chạm nền / xóa xong) -> thẻ trải lại về chỗ cũ
    LaunchedEffect(closeSignal) {
        if (offset.value != 0f) offset.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
    }

    fun settle() {
        scope.launch {
            if (cardWidthPx > 0f && -offset.value > cardWidthPx * 0.5f) {
                // Kéo hẳn qua: trượt thẻ ra khỏi màn hình rồi hỏi xóa
                offset.animateTo(-cardWidthPx, tween(180, easing = FastOutSlowInEasing))
                onDelete()
            } else {
                offset.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { cardWidthPx = it.size.width.toFloat() }
    ) {
        // Viên thuốc đỏ phía sau thẻ: dài ra theo quãng thẻ đã trượt (chỉ lộ đúng phần trống)
        val revealed = (-offset.value).coerceAtLeast(0f)
        if (revealed > 1f) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(with(androidx.compose.ui.platform.LocalDensity.current) { revealed.toDp() })
                        .clip(shape)
                        .background(Color(0xFFE53935).copy(alpha = if (pastThreshold) 1f else 0.82f))
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Xóa nhật kí",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(start = 18.dp)
                            .size(26.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                                alpha = (revealed / 120f).coerceIn(0f, 1f)
                            }
                    )
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .clip(shape)
                // Hiệu ứng kính giống thẻ tiêu đề mục (tab Nhắc nhở): nền trong + ánh kính + vệt sáng phía trên
                .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.55f else 0.35f))
                .background(palette.liquidGlassBrush)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = sheenTop), Color.Transparent)
                    )
                )
                .border(1.2.dp, palette.liquidGlassBorder, shape)
                .pointerInput(Unit) {
                    // Vuốt ngang là kéo được ngay (không cần ấn giữ). Kéo tự do tới hết chiều rộng thẻ.
                    detectHorizontalDragGestures(
                        onDragStart = { },
                        onDragEnd = { settle() },
                        onDragCancel = { settle() },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                offset.snapTo((offset.value + dragAmount).coerceIn(-cardWidthPx, 0f))
                            }
                        }
                    )
                }
                .combinedClickable(
                    onClick = { onOpen() },
                    onLongClick = { onRename() }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    entry.title.ifBlank { "Nhật kí ${index + 1}" },
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    DiaryStore.timeLabel(entry.createdAt),
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
            }
            Text(
                DiaryStore.previewText(entry.text),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =====================================================================
//  Ô TÌM KIẾM TRONG NHẬT KÍ (nổi phía trên, giống ô tìm kiếm tính năng)
// =====================================================================

@Composable
internal fun DiarySearchCard(
    state: DiaryUiState,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier,
    originFraction: Float = 0.62f
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val visible = state.searchOpen && state.isOpen
    LaunchedEffect(visible) {
        if (visible) {
            delay(180)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }
    val shape = RoundedCornerShape(22.dp)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) +
            scaleIn(
                initialScale = 0.5f,
                transformOrigin = TransformOrigin(originFraction, 0f),
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            ) +
            slideInVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)) { it / 5 * -1 },
        exit = fadeOut(tween(200, easing = FastOutSlowInEasing)) +
            scaleOut(
                targetScale = 0.5f,
                transformOrigin = TransformOrigin(originFraction, 0f),
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            ) +
            slideOutVertically(animationSpec = tween(240, easing = FastOutSlowInEasing)) { it / 6 * -1 },
        modifier = modifier
    ) {
        Surface(
            shape = shape,
            color = Color.Transparent,
            // Nền sáng: bóng elevation xuyên qua nền kính thành vệt xám bên trong thẻ -> dùng bóng vẽ bên ngoài
            shadowElevation = if (palette.isDark) 14.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { state.searchCardBounds = it.boundsInRoot() }
                .then(if (palette.isDark) Modifier else Modifier.previewSoftShadow(22.dp, 0.045f))
                .clip(shape)
                .background(palette.cardBg)
                .background(palette.liquidGlassBrush)
                .border(1.2.dp, palette.liquidGlassBorder, shape)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text(
                    "Tìm trong nhật kí",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                // Ô nhập kính giống ô "Tìm tính năng" (kính lúp): nền kính trong mờ + vầng sáng khi đang nhập
                GlassInputField(
                    value = state.searchQuery,
                    onValueChange = { state.searchQuery = it.take(100) },
                    accentColor = accent,
                    palette = palette,
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Gõ từ / cụm từ trong tiêu đề hoặc nội dung",
                            color = palette.textSecondary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            androidx.compose.material3.IconButton(onClick = { state.searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Xóa", tint = accent)
                            }
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, tint = accent)
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                val query = state.searchQuery.trim()
                val hits = remember(state.entries, query) { DiaryStore.search(state.entries, query) }
                if (query.isNotEmpty()) {
                    if (hits.isEmpty()) {
                        Text(
                            "Không có nhật kí nào chứa \"$query\". Hãy gõ chính xác hơn.",
                            fontSize = 12.5.sp,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            "Tìm thấy ${hits.size} nhật kí — bấm để mở",
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                        ) {
                            items(hits, key = { it.entry.id }) { hit ->
                                val rowShape = RoundedCornerShape(12.dp)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(palette.subtleBg)
                                        .border(0.8.dp, palette.border, rowShape)
                                        .clickable {
                                            focusManager.clearFocus()
                                            scope.launch {
                                                state.selectedDate = hit.entry.date
                                                state.searchOpen = false
                                                state.openEntry(hit.entry)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        DiaryStore.fullDateLabel(hit.entry.date) +
                                            " • " + DiaryStore.timeLabel(hit.entry.createdAt),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                    if (hit.entry.title.isNotBlank()) {
                                        val t = hit.entry.title
                                        Text(
                                            buildAnnotatedString {
                                                if (hit.titleHlStart >= 0) {
                                                    val a = hit.titleHlStart.coerceIn(0, t.length)
                                                    val b = hit.titleHlEnd.coerceIn(a, t.length)
                                                    append(t.substring(0, a))
                                                    withStyle(SpanStyle(background = accent.copy(alpha = 0.28f))) {
                                                        append(t.substring(a, b))
                                                    }
                                                    append(t.substring(b))
                                                } else {
                                                    append(t)
                                                }
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                    Text(
                                        buildAnnotatedString {
                                            append(hit.snippet.substring(0, hit.hlStart.coerceIn(0, hit.snippet.length)))
                                            withStyle(
                                                SpanStyle(
                                                    fontWeight = FontWeight.Bold,
                                                    background = accent.copy(alpha = 0.28f)
                                                )
                                            ) {
                                                append(
                                                    hit.snippet.substring(
                                                        hit.hlStart.coerceIn(0, hit.snippet.length),
                                                        hit.hlEnd.coerceIn(0, hit.snippet.length)
                                                    )
                                                )
                                            }
                                            append(hit.snippet.substring(hit.hlEnd.coerceIn(0, hit.snippet.length)))
                                        },
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = palette.textPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
//  BÀN PHÍM SỐ NHẬP PIN
// =====================================================================

@Composable
private fun DiaryPinPad(
    title: String,
    subtitle: String?,
    error: String?,
    palette: AdaptivePalette,
    accent: Color,
    showFingerprint: Boolean,
    onFingerprint: () -> Unit,
    onComplete: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            val done = pin
            delay(120)
            onComplete(done)
            pin = ""
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        if (subtitle != null) {
            Text(
                subtitle,
                fontSize = 13.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                Box(
                    modifier = Modifier
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(if (i < pin.length) accent else Color.White.copy(alpha = 0.08f))
                        .border(1.5.dp, if (i < pin.length) accent else palette.textSecondary, CircleShape)
                )
            }
        }
        Text(
            error ?: " ",
            fontSize = 12.5.sp,
            color = Color(0xFFE53935),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
        )

        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { d ->
                    PinKey(palette = palette, accent = accent, onClick = { if (pin.length < 4) pin += d }) {
                        Text(d, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 5.dp)) {
            if (showFingerprint) {
                PinKey(palette = palette, accent = accent, onClick = onFingerprint) {
                    Icon(Icons.Default.Fingerprint, contentDescription = "Vân tay", tint = accent, modifier = Modifier.size(28.dp))
                }
            } else {
                Spacer(Modifier.size(62.dp))
            }
            PinKey(palette = palette, accent = accent, onClick = { if (pin.length < 4) pin += "0" }) {
                Text("0", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
            PinKey(palette = palette, accent = accent, onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) }) {
                Icon(Icons.Default.Backspace, contentDescription = "Xóa số", tint = palette.textSecondary, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/**
 * Thẻ kính nhẹ (cùng mức nổi với 4 ô Nối chuỗi ở BadgeSystem): kính trong, vệt sáng phía trên, bóng tối mỏng
 * ở đáy, ánh màu nhấn hắt từ đáy, viền sáng chéo và đổ bóng nhẹ. Dùng cho thẻ không bấm được.
 */
private fun Modifier.diaryGlassCard(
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
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.14f else 0.05f)),
                    startY = h * 0.55f,
                    endY = h
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (dark) 0.08f else 0.06f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 1.15f),
                    radius = w * 0.60f
                )
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.06f else 0.45f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.45f
                )
            )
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

/**
 * Phím số kiểu Liquid Glass NỔI KHỐI: kính trong, vệt sáng phản chiếu phía trên, bóng tối cuối nút,
 * viền sáng chéo và đổ bóng ra ngoài. Khi nhấn: nút lún xuống (thu nhỏ, bóng co lại) và sáng lên màu nhấn.
 */
@Composable
private fun PinKey(
    palette: AdaptivePalette,
    accent: Color,
    onClick: () -> Unit,
    keySize: Dp = 62.dp,
    tint: Float = 0f,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "pin_key_press"
    )
    val dark = palette.isDark
    val baseTop = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.96f)
    val baseBottom = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFFD9E0EC).copy(alpha = 0.80f)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.90f else 0.45f)
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.65f else 1f),
            Color.White.copy(alpha = 0.05f),
            if (dark) accent.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.14f)
        )
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(keySize)
            .graphicsLayer {
                val s = 1f - 0.08f * press
                scaleX = s
                scaleY = s
            }
            .shadow(
                elevation = (12f - 9f * press).dp,
                shape = CircleShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(baseTop, baseBottom)))
            .background(accent.copy(alpha = 0.04f + tint + 0.24f * press))
            .drawBehind {
                val w = size.width
                val h = size.height
                // Bóng tối mỏng ở đáy nút -> tạo độ dày, nhìn như khối nổi
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.34f else 0.12f)),
                        startY = h * 0.50f,
                        endY = h
                    )
                )
                // Ánh màu nhấn loang từ đáy (kính hắt sáng)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.26f + 0.20f * press), Color.Transparent),
                        center = Offset(w * 0.5f, h * 1.02f),
                        radius = w * 0.80f
                    )
                )
                // Vệt sáng phản chiếu phía trên (đặc trưng của kính)
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = if (dark) 0.42f else 0.95f), Color.Transparent),
                        startY = h * 0.05f,
                        endY = h * 0.50f
                    ),
                    topLeft = Offset(w * 0.15f, h * 0.045f),
                    size = Size(w * 0.70f, h * 0.44f)
                )
            }
            .border(1.2.dp, rim, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        content()
    }
}

/**
 * Khung pop-up PIN kiểu Liquid Glass: kính TRONG HƠN pop-up thường (nền phía sau đã được làm mờ bởi
 * PopupBlurState), có ánh sáng loang góc trên, vệt sáng mép trên, ánh màu nhấn ở đáy, viền kép và bóng đổ mềm.
 */
@Composable
private fun DiaryGlassPinSurface(
    palette: AdaptivePalette,
    accent: Color,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(32.dp)
    val dark = palette.isDark
    val tintTop = if (dark) Color(0xFF2B3040).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.72f)
    val tintBottom = if (dark) Color(0xFF0B0D13).copy(alpha = 0.80f) else Color(0xFFE8EDF6).copy(alpha = 0.82f)
    val glowCorner = Color.White.copy(alpha = if (dark) 0.20f else 0.75f)
    val glowTop = Color.White.copy(alpha = if (dark) 0.12f else 0.60f)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.80f else 0.38f)
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(30.dp, shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tintTop, tintBottom)))
            .drawBehind {
                // Ánh sáng loang ở góc trên bên trái
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowCorner, Color.Transparent),
                        center = Offset(size.width * 0.10f, 0f),
                        radius = size.width * 0.95f
                    )
                )
                // Vệt sáng mảnh dọc mép trên
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(glowTop, Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.18f
                    )
                )
                // Ánh màu nhấn hắt lên từ đáy
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (dark) 0.20f else 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 1.05f),
                        radius = size.width * 0.9f
                    )
                )
                // Viền trong mảnh -> cảm giác kính có độ dày
                val inset = 3.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = if (dark) 0.08f else 0.45f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(32.dp.toPx() - inset),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
            .border(1.3.dp, palette.popupBorder, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        content()
    }
}

// =====================================================================
//  MÀN HÌNH KHÓA (khi đã đặt mã PIN)
// =====================================================================

@Composable
private fun DiaryLockScreen(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }

    fun promptFingerprint() {
        DiaryBiometric.authenticate(
            context = context,
            title = "Mở khóa nhật kí",
            subtitle = "Dùng vân tay để mở nhật kí",
            onSuccess = { state.unlocked = true },
            onFailOrCancel = { }
        )
    }

    val bioReady = state.biometricOn && DiaryBiometric.isAvailable(context)
    LaunchedEffect(bioReady) {
        if (bioReady && !state.autoPrompted) {
            state.autoPrompted = true
            delay(250)
            promptFingerprint()
        }
    }

    val shape = RoundedCornerShape(24.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .background(palette.liquidGlassBrush)
            .border(1.dp, palette.liquidGlassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 22.dp)
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(8.dp))
        DiaryPinPad(
            title = "Nhật kí đã được khóa",
            subtitle = "Nhập mã PIN 4 số để mở",
            error = error,
            palette = palette,
            accent = accent,
            showFingerprint = bioReady,
            onFingerprint = { promptFingerprint() },
            onComplete = { pin ->
                error = state.verifyPinWithLimit(pin)
                if (error == null) state.unlocked = true
            }
        )
        TextButton(onClick = { state.forgotConfirm = true }) {
            Text("Quên mã PIN?", color = palette.textSecondary, fontSize = 13.sp)
        }
    }
}

// =====================================================================
//  CÁC POP-UP Ở TẦNG NGOÀI CÙNG (đặt 1 lần ở gốc màn hình)
// =====================================================================

/** Nút + viết nhật kí mới, đặt cố định ở cuối tab (phía trên thanh tab), không cuộn theo danh sách. */
@Composable
internal fun DiaryAddButton(
    state: DiaryUiState,
    palette: AdaptivePalette,
    accent: Color,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible && state.loaded && state.isOpen && state.editor == null,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.7f),
        exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.7f),
        modifier = modifier
    ) {
        // Cùng kiểu kính nổi khối với phím số PIN, ngả màu nhấn để nổi bật là nút chính
        PinKey(
            palette = palette,
            accent = accent,
            onClick = { state.openNew() },
            keySize = 58.dp,
            tint = 0.30f
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = "Viết nhật kí mới",
                tint = accent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
internal fun DiaryOverlays(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    DiaryEditorOverlay(state, palette, accent)
    DiaryRenameOverlay(state, palette, accent)
    DiaryPinOverlay(state, palette, accent)
    DiaryDeleteOverlay(state, palette, accent)
    DiaryForgotOverlay(state, palette, accent)
}

@Composable
private fun DiaryRenameOverlay(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val target = state.renameTarget
    var lastTarget by remember { mutableStateOf<DiaryEntry?>(null) }
    if (target != null) lastTarget = target
    var name by remember { mutableStateOf("") }
    LaunchedEffect(target?.id) {
        if (target != null) {
            name = target.title
            kotlinx.coroutines.delay(250)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun submit() {
        val t = state.renameTarget ?: return
        state.renameTarget = null
        scope.launch { state.rename(t, name) }
    }

    AnimatedPopupOverlay(
        visible = target != null,
        onDismiss = { state.renameTarget = null },
        dismissOnBackdropClick = true
    ) {
        LiquidGlassPopupSurface(palette = palette) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                Text(
                    "Đổi tên nhật kí",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.popupTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Để trống để dùng tên mặc định (Nhật kí 1, 2, 3...)",
                    fontSize = 12.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= DiaryStore.MAX_TITLE) name = it.replace("\n", " ") },
                    singleLine = true,
                    placeholder = { Text("Nhập tên nhật kí") },
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    supportingText = {
                        Text("${name.length}/${DiaryStore.MAX_TITLE}", fontSize = 11.sp, color = palette.popupTextSecondary)
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { state.renameTarget = null },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Hủy", fontWeight = FontWeight.Bold, maxLines = 1) }
                    Button(
                        onClick = { submit() },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Lưu", fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun DiaryDeleteOverlay(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Hủy / Back / chạm nền đều đi qua đây: bỏ mục tiêu xóa và tăng closeSwipeTick để thẻ trải lại
    fun dismiss() {
        state.deleteTarget = null
        state.closeSwipeTick++
    }
    val danger = Color(0xFFE53935)
    val dangerText = if (palette.isDark) Color(0xFFFF8A80) else Color(0xFFD32F2F)
    AnimatedPopupOverlay(
        visible = state.deleteTarget != null,
        onDismiss = { dismiss() },
        dismissOnBackdropClick = true
    ) {
        // Cùng kiểu Liquid Glass với pop-up PIN / chọn cảm xúc
        DiaryGlassPinSurface(palette = palette, accent = accent) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    "Xóa nhật kí này?",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.popupTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Bạn có chắc chắn muốn xóa nhật kí này không? Sau khi xóa sẽ không thể khôi phục (trừ khi bạn đã sao lưu).",
                    fontSize = 14.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    // Nút Hủy: kính trong + viền kính
                    GlassPillButton(
                        onClick = { dismiss() },
                        accentColor = accent,
                        palette = palette,
                        style = GlassPillStyle.GLASS,
                        cornerRadius = 18.dp,
                        labelTextStyle = false,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    }
                    // Nút Xóa: kính nhuộm đỏ (viền đỏ, nền đỏ trong) thay vì khối đỏ đặc
                    GlassPillButton(
                        onClick = {
                            val target = state.deleteTarget
                            state.deleteTarget = null
                            if (target != null) {
                                scope.launch {
                                    state.delete(target)
                                    state.closeSwipeTick++
                                    Toast.makeText(context, "Đã xóa nhật kí", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        accentColor = danger,
                        palette = palette,
                        style = GlassPillStyle.SOFT,
                        cornerRadius = 18.dp,
                        labelTextStyle = false,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Xóa", color = dangerText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryForgotOverlay(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    AnimatedPopupOverlay(
        visible = state.forgotConfirm,
        onDismiss = { state.forgotConfirm = false },
        dismissOnBackdropClick = true
    ) {
        LiquidGlassPopupSurface(palette = palette) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    "Quên mã PIN?",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.popupTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Mã PIN không thể khôi phục. Nếu tiếp tục, TOÀN BỘ nhật kí trong máy và mã PIN sẽ bị xóa. " +
                        "Bạn có thể khôi phục lại nhật kí từ file sao lưu (Cài đặt > Sao lưu và khôi phục).",
                    fontSize = 14.sp,
                    color = palette.popupTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { state.forgotConfirm = false },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Giữ lại", fontWeight = FontWeight.Bold, maxLines = 1) }
                    Button(
                        onClick = {
                            state.forgotConfirm = false
                            scope.launch {
                                state.resetEverything()
                                Toast.makeText(context, "Đã xóa nhật kí và mã PIN", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Xóa tất cả", fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }
    }
}

/** Tạo mã PIN mới: nhập 2 lần để xác nhận. */
@Composable
private fun DiaryPinCreateSteps(
    title: String,
    palette: AdaptivePalette,
    accent: Color,
    onDone: (String) -> Unit
) {
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    DiaryPinPad(
        title = if (first == null) title else "Nhập lại mã PIN để xác nhận",
        subtitle = if (first == null) "Gồm 4 chữ số" else null,
        error = error,
        palette = palette,
        accent = accent,
        showFingerprint = false,
        onFingerprint = { },
        onComplete = { pin ->
            val f = first
            if (f == null) {
                first = pin
                error = null
            } else if (f == pin) {
                onDone(pin)
            } else {
                error = "Hai mã PIN không khớp, hãy nhập lại"
                first = null
            }
        }
    )
}

@Composable
private fun DiaryPinOverlay(state: DiaryUiState, palette: AdaptivePalette, accent: Color) {
    val context = LocalContext.current
    val flow = state.pinFlow
    fun close() {
        state.pinFlow = DiaryPinFlow.NONE
    }

    AnimatedPopupOverlay(
        visible = flow != DiaryPinFlow.NONE,
        onDismiss = { close() },
        dismissOnBackdropClick = flow == DiaryPinFlow.MENU || flow == DiaryPinFlow.FINGERPRINT_OFFER
    ) {
        DiaryGlassPinSurface(palette = palette, accent = accent) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                // Bàn phím PIN dùng chung màu của pop-up
                val popupPalette = palette.copy(
                    textPrimary = palette.popupTextPrimary,
                    textSecondary = palette.popupTextSecondary
                )
                when (flow) {
                    DiaryPinFlow.CREATE -> key("create") {
                        DiaryPinCreateSteps("Tạo mã PIN cho nhật kí", popupPalette, accent) { pin ->
                            DiaryStore.setPin(context, pin)
                            state.pinEnabled = true
                            state.unlocked = true
                            state.biometricOn = false
                            Toast.makeText(context, "Đã tạo mã PIN", Toast.LENGTH_SHORT).show()
                            state.pinFlow = if (DiaryBiometric.isAvailable(context)) DiaryPinFlow.FINGERPRINT_OFFER else DiaryPinFlow.NONE
                        }
                        // Cho phép hủy nếu không muốn tạo mã PIN nữa
                        TextButton(onClick = { close() }) { Text("Hủy", color = palette.popupTextSecondary) }
                    }

                    DiaryPinFlow.FINGERPRINT_OFFER -> {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Thêm dấu vân tay?",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.popupTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Chọn \"Có\" để mở khóa nhật kí bằng vân tay (vẫn có thể dùng mã PIN). Chọn \"Không\" thì chỉ dùng mã PIN.",
                            fontSize = 14.sp,
                            color = palette.popupTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { close() },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.popupTextPrimary),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Không", fontWeight = FontWeight.Bold, maxLines = 1) }
                            Button(
                                onClick = {
                                    DiaryBiometric.authenticate(
                                        context = context,
                                        title = "Thêm dấu vân tay",
                                        subtitle = "Quét vân tay để xác nhận",
                                        onSuccess = {
                                            DiaryStore.setBiometricEnabled(context, true)
                                            state.biometricOn = true
                                            Toast.makeText(context, "Đã bật mở khóa bằng vân tay", Toast.LENGTH_SHORT).show()
                                            close()
                                        },
                                        onFailOrCancel = { }
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Có", fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }

                    DiaryPinFlow.MENU -> {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Mã PIN nhật kí",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.popupTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { state.pinFlow = DiaryPinFlow.CHANGE_OLD },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccentText),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Đổi mã PIN", fontWeight = FontWeight.Bold, maxLines = 1) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { state.pinFlow = DiaryPinFlow.REMOVE },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE53935)),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Xóa mã PIN (không dùng mã PIN)", fontWeight = FontWeight.Bold, maxLines = 1) }
                        if (DiaryBiometric.isAvailable(context)) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Mở khóa bằng vân tay",
                                    fontSize = 14.sp,
                                    color = palette.popupTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = state.biometricOn,
                                    onCheckedChange = { on ->
                                        if (on) {
                                            DiaryBiometric.authenticate(
                                                context = context,
                                                title = "Bật mở khóa bằng vân tay",
                                                subtitle = "Quét vân tay để xác nhận",
                                                onSuccess = {
                                                    DiaryStore.setBiometricEnabled(context, true)
                                                    state.biometricOn = true
                                                },
                                                onFailOrCancel = { }
                                            )
                                        } else {
                                            DiaryStore.setBiometricEnabled(context, false)
                                            state.biometricOn = false
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = accent)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { close() }) {
                            Text("Đóng", color = palette.popupTextSecondary)
                        }
                    }

                    DiaryPinFlow.CHANGE_OLD -> key("change_old") {
                        var error by remember { mutableStateOf<String?>(null) }
                        DiaryPinPad(
                            title = "Nhập mã PIN cũ",
                            subtitle = "Để đổi sang mã PIN mới",
                            error = error,
                            palette = popupPalette,
                            accent = accent,
                            showFingerprint = false,
                            onFingerprint = { },
                            onComplete = { pin ->
                                error = state.verifyPinWithLimit(pin)
                                if (error == null) state.pinFlow = DiaryPinFlow.CHANGE_NEW
                            }
                        )
                        TextButton(onClick = { close() }) { Text("Hủy", color = palette.popupTextSecondary) }
                    }

                    DiaryPinFlow.CHANGE_NEW -> key("change_new") {
                        DiaryPinCreateSteps("Nhập mã PIN mới", popupPalette, accent) { pin ->
                            DiaryStore.setPin(context, pin)
                            Toast.makeText(context, "Đã đổi mã PIN", Toast.LENGTH_SHORT).show()
                            close()
                        }
                        TextButton(onClick = { close() }) { Text("Hủy", color = palette.popupTextSecondary) }
                    }

                    DiaryPinFlow.REMOVE -> key("remove") {
                        var error by remember { mutableStateOf<String?>(null) }
                        DiaryPinPad(
                            title = "Nhập mã PIN để xóa",
                            subtitle = "Sau khi xóa, nhật kí sẽ không còn bị khóa",
                            error = error,
                            palette = popupPalette,
                            accent = accent,
                            showFingerprint = false,
                            onFingerprint = { },
                            onComplete = { pin ->
                                error = state.verifyPinWithLimit(pin)
                                if (error == null) {
                                    DiaryStore.clearPin(context)
                                    state.pinEnabled = false
                                    state.biometricOn = false
                                    state.unlocked = true
                                    Toast.makeText(context, "Đã xóa mã PIN", Toast.LENGTH_SHORT).show()
                                    close()
                                }
                            }
                        )
                        TextButton(onClick = { close() }) { Text("Hủy", color = palette.popupTextSecondary) }
                    }

                    DiaryPinFlow.NONE -> Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}
