package com.mrwind.vn

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.State
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private enum class TarotPhase { IDLE, SHUFFLING, DEALING, WAIT_FLIP, FLIPPING, REVEALED }

/** Ngưỡng lực lắc (đơn vị g; 1g = đứng yên), bằng ngưỡng của lắc lì xì / rút xăm. */
private const val TAROT_SHAKE_THRESHOLD_G = 2.4f

/** Số lá hiển thị trong chồng bài (xáo bài chia đôi 4 + 4). */
private const val TAROT_DECK_COUNT = 8

private val TAROT_CARD_W = 132.dp
private val TAROT_CARD_H = 224.dp

private fun tarotSuitLabel(card: TarotCard): String =
    if (card.isMajor) "Ẩn chính" else "Ẩn phụ • Bộ ${card.name.substringAfterLast(' ')}"

private fun tarotShareData(card: TarotCard, reversed: Boolean, dayKey: Int) = TarotShareData(
    dateLabel = "Ngày ${TarotDeck.dayLabel(dayKey)}",
    cardId = card.id,
    reversed = reversed,
    cardName = card.name,
    orientation = if (reversed) "Ngược" else "Xuôi",
    keyword = card.keyword.pick(reversed),
    overview = card.overview.pick(reversed),
    rows = listOf(
        "💗 Tình cảm" to card.love.pick(reversed),
        "💰 Tiền tài" to card.money.pick(reversed),
        "💼 Công việc" to card.work.pick(reversed)
    ),
    advice = card.advice.pick(reversed)
)

/** Thẻ "Tarot hôm nay" ở tab Tính năng: xáo bài -> một lá rơi ra -> chạm để lật -> lời giải chung 3 chủ đề. */
@Composable
internal fun TarotSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val todayKey = remember { TarotDeck.todayKey() }

    var history by remember { mutableStateOf(TarotStore.load(context)) }
    val todayEntry = history.firstOrNull { it.dayKey == todayKey }
    val draw = remember(todayKey, todayEntry) {
        todayEntry?.let { TarotDraw(it.cardId, it.reversed) }
            ?: TarotDeck.drawForDay(todayKey, TarotStore.salt(context))
    }
    val card = TarotDeck.card(draw.cardId)

    var phase by remember { mutableStateOf(if (todayEntry != null) TarotPhase.REVEALED else TarotPhase.IDLE) }
    val shuffleT = remember { Animatable(0f) }
    val dealT = remember { Animatable(if (todayEntry != null) 1f else 0f) }
    val flipT = remember { Animatable(if (todayEntry != null) 1f else 0f) }
    val glintT = remember { Animatable(0f) }
    // Hiệu ứng chạm bàn khi lá bài rơi xuống (1 = không chạy)
    val landT = remember { Animatable(1f) }
    var glintActive by remember { mutableStateOf(false) }
    var drawToken by remember { mutableIntStateOf(0) }
    var flipToken by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var showReadyDialog by remember { mutableStateOf(false) }

    // Pop-up "thành tâm": chỉ hiện 1 lần mỗi ngày, và chỉ khi hôm nay chưa rút bài.
    // Trả về true nếu đã hiện pop-up (người dùng bấm OK mới bắt đầu rút).
    fun maybeShowReadyPrompt(): Boolean {
        if (phase != TarotPhase.IDLE || showReadyDialog) return false
        if (TarotStore.promptShownToday(context, todayKey)) return false
        TarotStore.markPromptShown(context, todayKey)
        showReadyDialog = true
        return true
    }

    fun requestDraw() {
        if (maybeShowReadyPrompt()) return
        drawToken++
    }
    val requestDrawState = rememberUpdatedState(::requestDraw)

    // Xáo bài (2 lượt riffle) -> một lá bật ra khỏi chồng bài, bay vòng cung rồi rơi xuống có nảy
    LaunchedEffect(drawToken) {
        if (drawToken == 0) return@LaunchedEffect
        phase = TarotPhase.SHUFFLING
        shuffleT.snapTo(0f)
        shuffleT.animateTo(1f, tween(2600, easing = LinearEasing))
        phase = TarotPhase.DEALING
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        landT.snapTo(1f)
        dealT.snapTo(0f)
        dealT.animateTo(1f, tween(820, easing = LinearEasing))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        launch {
            landT.snapTo(0f)
            landT.animateTo(1f, tween(1000, easing = LinearEasing))
        }
        phase = TarotPhase.WAIT_FLIP
    }

    // Chạm -> lật bài (+ vài tia lấp lánh chỉ chạy trong lúc lật)
    LaunchedEffect(flipToken) {
        if (flipToken == 0) return@LaunchedEffect
        phase = TarotPhase.FLIPPING
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        glintActive = true
        launch {
            glintT.snapTo(0f)
            glintT.animateTo(1f, tween(1900, easing = LinearEasing))
            glintActive = false
        }
        flipT.snapTo(0f)
        flipT.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        // Đã rút bài hôm nay thì coi như pop-up của hôm nay đã dùng xong (kể cả khi bài được rút từ trước khi có pop-up)
        TarotStore.markPromptShown(context, todayKey)
        history = TarotStore.record(
            context,
            TarotHistoryEntry(todayKey, draw.cardId, draw.reversed, System.currentTimeMillis())
        )
        phase = TarotPhase.REVEALED
    }

    // ----- Lắc điện thoại để rút bài -----
    // Cảm biến chỉ bật khi thẻ đang mở, đang chờ rút và app đang ở phía trước; xong là tắt ngay.
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val accelerometer = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val canShake = sensorManager != null && accelerometer != null
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(context) {
        var host: Context? = context
        while (host is ContextWrapper && host !is ComponentActivity) host = host.baseContext
        val owner = host as? ComponentActivity
        if (owner == null) return@DisposableEffect onDispose { }
        isResumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) isResumed = true
            else if (event == Lifecycle.Event.ON_PAUSE) isResumed = false
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val shakeListening = canShake && expanded && phase == TarotPhase.IDLE && isResumed && !showReadyDialog
    DisposableEffect(shakeListening) {
        if (!shakeListening || sensorManager == null || accelerometer == null) return@DisposableEffect onDispose { }
        var lastShakeMs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                val gz = event.values[2] / SensorManager.GRAVITY_EARTH
                if (sqrt(gx * gx + gy * gy + gz * gz) > TAROT_SHAKE_THRESHOLD_G) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs > 1200L) {
                        lastShakeMs = now
                        requestDrawState.value()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    // ----- Tải ảnh / chia sẻ -----
    fun renderAndSave() {
        if (isSaving) return
        scope.launch {
            isSaving = true
            val ok = try {
                val bmp = ShareCardHelper.renderTarotAsync(context, tarotShareData(card, draw.reversed, todayKey))
                ShareCardHelper.saveToGalleryAsync(context, bmp, "TarotHomNay")
            } catch (e: Exception) {
                false
            }
            isSaving = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu ảnh lá bài vào thư viện ảnh" else "Không lưu được ảnh, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) renderAndSave()
        else Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải ảnh về máy", Toast.LENGTH_LONG).show()
    }

    fun saveCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSave()
        }
    }

    fun shareCard() {
        if (isSharing) return
        scope.launch {
            isSharing = true
            val ok = try {
                val bmp = ShareCardHelper.renderTarotAsync(context, tarotShareData(card, draw.reversed, todayKey))
                CardSharer.share(context, bmp, "TarotHomNay")
            } catch (e: Exception) {
                false
            }
            isSharing = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    if (showReadyDialog) {
        LiquidGlassDialog(
            palette = palette,
            onDismissRequest = { showReadyDialog = false },
            dismissOnClickOutside = false
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.18f))
                ) {
                    Text("🔮", fontSize = 30.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Tarot hôm nay",
                    color = palette.popupTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Hãy thành tâm và tập trung năng lượng cho điều bạn nghĩ đến!\nBấm OK nếu bạn đã sẵn sàng!",
                    color = palette.popupTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                GlassPopupButton(
                    text = "OK",
                    onClick = { showReadyDialog = false },
                    palette = palette,
                    accent = accentColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    CollapsibleSectionCard(
        title = "Tarot hôm nay",
        badgeText = todayEntry?.let { TarotDeck.card(it.cardId).name } ?: "Chưa rút",
        accentColor = accentColor,
        darkAccentText = true,
        palette = palette,
        expanded = expanded,
        onToggle = {
            // Lần đầu trong ngày mở thẻ (khi chưa rút) -> hiện pop-up trước
            if (!expanded) maybeShowReadyPrompt()
            onToggle()
        },
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (phase == TarotPhase.IDLE) {
                Text(
                    "Bấm nút hoặc lắc điện thoại để rút một lá bài cho hôm nay. Lời giải chung cho cả tình cảm, tiền tài và công việc. Mỗi ngày một lá, mở lại trong ngày vẫn ra đúng lá đó.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            TarotStage(
                phase = phase,
                shuffleT = shuffleT,
                dealT = dealT,
                flipT = flipT,
                glintT = glintT,
                landT = landT,
                glintActive = glintActive,
                card = card,
                reversed = draw.reversed,
                theme = if (palette.isDark) TarotArtTheme.DARK else TarotArtTheme.LIGHT,
                onTapCard = { if (phase == TarotPhase.WAIT_FLIP) flipToken++ }
            )

            when (phase) {
                TarotPhase.IDLE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(
                        onClick = { requestDraw() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TarotBackIcon(Modifier.size(19.dp, 32.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Rút bài hôm nay", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                    if (canShake) TarotStatus("📳 Hoặc lắc điện thoại để rút bài", palette)
                }
                TarotPhase.SHUFFLING -> TarotStatus("Đang xáo bài…", palette)
                TarotPhase.DEALING -> TarotStatus("Một lá bài đang bật ra…", palette)
                TarotPhase.WAIT_FLIP -> TarotStatus("👆 Chạm vào lá bài để lật", palette, accentColor, pulse = true)
                TarotPhase.FLIPPING -> TarotStatus("✨", palette)
                TarotPhase.REVEALED -> Unit
            }

            AnimatedVisibility(
                visible = phase == TarotPhase.REVEALED,
                enter = fadeIn(tween(500)) + expandVertically(tween(500))
            ) {
                val rev = draw.reversed
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            card.name,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "${card.enName} • ${tarotSuitLabel(card)}",
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            (if (rev) "Lá ngược • " else "Lá xuôi • ") + card.keyword.pick(rev),
                            color = palette.accentText(accentColor),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        card.overview.pick(rev),
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider(color = palette.border)
                    TarotReadingRow("💗 Tình cảm", card.love.pick(rev), accentColor, palette)
                    TarotReadingRow("💰 Tiền tài", card.money.pick(rev), accentColor, palette)
                    TarotReadingRow("💼 Công việc", card.work.pick(rev), accentColor, palette)
                    HorizontalDivider(color = palette.border)
                    Text(
                        "✨ Lời khuyên: ${card.advice.pick(rev)}",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Chỉ mang tính giải trí. Tarot dựa trên lá bài bạn rút, không liên quan đến ngày sinh hay thẻ Tử vi.",
                        color = palette.textSecondary.copy(alpha = 0.75f),
                        fontSize = 11.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        GlassPillButton(
                            onClick = { saveCard() },
                            accentColor = accentColor,
                            palette = palette,
                            style = GlassPillStyle.SOLID,
                            enabled = !isSaving,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSaving) "Đang tạo..." else "Tải ảnh", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                        }
                        GlassPillButton(
                            onClick = { shareCard() },
                            accentColor = accentColor,
                            palette = palette,
                            style = GlassPillStyle.GLASS,
                            enabled = !isSharing,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isSharing) "Đang tạo..." else "Chia sẻ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                HorizontalDivider(color = palette.border)
                Text(
                    "Lịch sử rút bài",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    history.take(7).forEach { e ->
                        Text(
                            "• ${TarotDeck.dayLabel(e.dayKey)} — ${TarotDeck.card(e.cardId).name} (${if (e.reversed) "ngược" else "xuôi"})",
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                GlassPillButton(
                    onClick = {
                        TarotStore.clear(context)
                        // Xóa lịch sử không được làm hiện lại pop-up "thành tâm" trong cùng ngày
                        TarotStore.markPromptShown(context, todayKey)
                        history = emptyList()
                        scope.launch {
                            phase = TarotPhase.IDLE
                            glintActive = false
                            flipT.snapTo(0f)
                            dealT.snapTo(0f)
                            landT.snapTo(1f)
                            shuffleT.snapTo(0f)
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.GLASS,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Xóa lịch sử rút bài", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Biểu tượng tính năng Tarot: mặt sau lá bài thu nhỏ (cùng hình với chồng bài). */
@Composable
private fun TarotBackIcon(modifier: Modifier = Modifier) {
    val painter = remember { TarotArtPainter() }
    val rect = remember { RectF() }
    Canvas(modifier) {
        rect.set(0f, 0f, size.width, size.height)
        drawIntoCanvas { painter.drawBack(it.nativeCanvas, rect) }
    }
}

@Composable
private fun TarotStatus(
    text: String,
    palette: AdaptivePalette,
    color: Color = palette.textSecondary,
    pulse: Boolean = false
) {
    // Dòng gợi ý "Chạm để lật" nhấp nháy nhẹ; chỉ tồn tại khi pulse = true (hết chờ là bị gỡ ra)
    val pulseA: State<Float> = if (pulse) {
        rememberInfiniteTransition(label = "tarot_hint").animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "tarot_hint_a"
        )
    } else {
        remember { mutableStateOf(1f) }
    }
    Text(
        text,
        color = color,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = pulseA.value }
    )
}

@Composable
private fun TarotReadingRow(label: String, text: String, accent: Color, palette: AdaptivePalette) {
    Column {
        Text(label, color = palette.accentText(accent), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Text(text, color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
    }
}

private fun tarotEase(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * Vẽ chồng bài bằng canvas gốc: chỉ lá trên cùng vẽ đầy đủ hoạ tiết, các lá bên dưới chỉ là cạnh bài
 * (nhẹ hơn nhiều mà nhìn vẫn như một xấp bài). Có sẵn hiệu ứng xáo kiểu riffle.
 */
private class TarotDeckFx(private val painter: TarotArtPainter) {
    private val rect = RectF()
    private val edgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF1B1548.toInt()
    }
    private val edgeLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xB3E8C26A.toInt()
    }
    private val u = FloatArray(TAROT_DECK_COUNT)
    private val srcH = IntArray(TAROT_DECK_COUNT)
    private val fromL = BooleanArray(TAROT_DECK_COUNT)

    fun card(
        nc: android.graphics.Canvas,
        cx: Float, cy: Float, rot: Float, scale: Float,
        w: Float, h: Float, full: Boolean
    ) {
        nc.save()
        nc.translate(cx, cy)
        if (rot != 0f) nc.rotate(rot)
        if (scale != 1f) nc.scale(scale, scale)
        rect.set(-w / 2f, -h / 2f, w / 2f, h / 2f)
        if (full) {
            painter.drawBack(nc, rect)
        } else {
            val rad = w * 0.07f
            nc.drawRoundRect(rect, rad, rad, edgeFill)
            edgeLine.strokeWidth = w * 0.012f
            nc.drawRoundRect(rect, rad, rad, edgeLine)
        }
        nc.restore()
    }

    /**
     * Xáo kiểu riffle, 2 lượt (t: 0..1). Mỗi lượt: chồng bài tách đôi sang hai bên (hơi nghiêng vào nhau),
     * từng lá bật lên theo vòng cung xen kẽ rơi về giữa, rồi vỗ chồng bài cho gọn.
     * Kết thúc đúng tư thế chồng bài lúc nghỉ (không có độ lệch).
     */
    fun shuffle(
        nc: android.graphics.Canvas,
        cx: Float, cy: Float, w: Float, h: Float,
        step: Float, gap: Float, arc: Float, t: Float
    ) {
        val n = TAROT_DECK_COUNT
        val half = n / 2
        val tt = t * 2f
        val round = if (tt >= 1f) 1 else 0
        val r = (tt - round).coerceIn(0f, 1f)
        val open = tarotEase(r / 0.2f)
        val rif = ((r - 0.2f) / 0.66f).coerceIn(0f, 1f)
        val settle = ((r - 0.86f) / 0.14f).coerceIn(0f, 1f)
        val tap = sin(PI.toFloat() * settle) * step * 2.5f
        val tilt = 7f

        var leftL = half
        var leftR = half
        var lastLanded = -1
        for (j in 0 until n) {
            u[j] = ((rif - j * 0.095f) / 0.3f).coerceIn(0f, 1f)
            fromL[j] = (j + round) % 2 == 0
            if (u[j] > 0f) {
                if (fromL[j]) leftL-- else leftR--
            }
            srcH[j] = if (fromL[j]) leftL else leftR
            if (u[j] >= 1f) lastLanded = j
        }

        // hai nửa chồng bài còn lại ở hai bên
        for (side in 0..1) {
            val left = side == 0
            val cnt = if (left) leftL else leftR
            val base = if (left) 0 else half
            for (hg in 0 until cnt) {
                val x = (if (left) -gap else gap) * open
                val y = -(base + hg) * step * (1f - open) - hg * step * open
                val rot = (if (left) tilt else -tilt) * open
                card(nc, cx + x, cy + y, rot, 1f, w, h, hg == cnt - 1)
            }
        }

        // các lá đã rơi vào chồng giữa
        for (j in 0 until n) {
            if (u[j] >= 1f) card(nc, cx, cy - j * step - tap, 0f, 1f, w, h, j == lastLanded)
        }

        // các lá đang bay (vòng cung, hơi lật nhẹ khi bay)
        for (j in 0 until n) {
            val uj = u[j]
            if (uj <= 0f || uj >= 1f) continue
            val e = tarotEase(uj)
            val left = fromL[j]
            val sx = if (left) -gap else gap
            val sy = -srcH[j] * step
            val sr = if (left) tilt else -tilt
            val s = sin(PI.toFloat() * uj)
            val x = sx * (1f - e)
            val y = sy + (-j * step - sy) * e - arc * s
            val rot = sr * (1f - e) + (if (left) -1f else 1f) * 6f * s
            card(nc, cx + x, cy + y, rot, 1f + 0.05f * s, w, h, true)
        }
    }
}

/**
 * Sân khấu: chồng bài nhấp nhô nhẹ. Bấm rút -> xáo riffle 2 lượt (tách đôi, bật từng lá xen kẽ, vỗ gọn),
 * một lá bật ra khỏi đỉnh chồng, bay vòng cung rồi rơi xuống bàn (có bóng, nảy, bụi và tia sáng),
 * chồng bài mờ dần, còn lá bài để chạm lật quanh trục dọc.
 */
@Composable
private fun TarotStage(
    phase: TarotPhase,
    shuffleT: Animatable<Float, AnimationVector1D>,
    dealT: Animatable<Float, AnimationVector1D>,
    flipT: Animatable<Float, AnimationVector1D>,
    glintT: Animatable<Float, AnimationVector1D>,
    landT: Animatable<Float, AnimationVector1D>,
    glintActive: Boolean,
    card: TarotCard,
    reversed: Boolean,
    theme: TarotArtTheme,
    onTapCard: () -> Unit
) {
    val painter = remember { TarotArtPainter() }
    val deckFx = remember { TarotDeckFx(painter) }
    val faceRect = remember { RectF() }
    val interaction = remember { MutableInteractionSource() }
    val gold = Color(0xFFFFE29A)
    // Lá bài bật ra về bên nào (cố định theo lá bài, mỗi lá một kiểu)
    val flySide = if (card.id % 2 == 0) 1f else -1f

    // Hoạt ảnh nhấp nhô của chồng bài: chỉ chạy khi đang chờ rút (không tốn pin ở các trạng thái khác)
    val idle: State<Float> = if (phase == TarotPhase.IDLE) {
        rememberInfiniteTransition(label = "tarot_idle").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
            label = "tarot_idle_t"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    // ----- Hiệu ứng "chờ lật": chỉ chạy khi lá bài đang chờ được chạm -----
    // waitAmt: 0 -> 1 mượt khi vào trạng thái chờ, 1 -> 0 mượt khi bị chạm; REVEALED thì mọi thứ về 0 (đứng im như cũ).
    val waiting = phase == TarotPhase.WAIT_FLIP
    val waitAmt: State<Float> = animateFloatAsState(
        targetValue = if (waiting) 1f else 0f,
        animationSpec = tween(if (waiting) 450 else 220),
        label = "tarot_wait_amt"
    )
    val waitActive = phase == TarotPhase.WAIT_FLIP || phase == TarotPhase.FLIPPING
    // Một chu kỳ 9 giây: lơ lửng 3 nhịp, nghiêng 2 nhịp, vòng sóng 4 nhịp, ánh quét 3 nhịp, chớp sao (số nguyên nhịp -> lặp liền mạch)
    val waitFx: State<Float> = if (waitActive) {
        rememberInfiniteTransition(label = "tarot_wait").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "tarot_wait_t"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val shinePath = remember { Path() }
    val twoPi = 2f * PI.toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TAROT_CARD_H + 72.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1740), Color(0xFF0E0B26)))),
        contentAlignment = Alignment.Center
    ) {
        // Chồng bài (biến mất khi lá bài đã rơi xuống)
        if (phase.ordinal <= TarotPhase.DEALING.ordinal) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (phase == TarotPhase.DEALING) {
                            (1f - (dealT.value - 0.55f) / 0.4f).coerceIn(0f, 1f)
                        } else 1f
                    }
            ) {
                val dw = TAROT_CARD_W.toPx()
                val dh = TAROT_CARD_H.toPx()
                val step = 1.6.dp.toPx()
                val cxp = size.width / 2f
                val cyp = size.height / 2f
                if (phase == TarotPhase.SHUFFLING) {
                    val t = shuffleT.value
                    val env = sin(PI.toFloat() * t)
                    // quầng sáng vàng thở theo nhịp xáo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(gold.copy(alpha = 0.30f * env), Color.Transparent),
                            center = Offset(cxp, cyp),
                            radius = dh * 0.78f
                        ),
                        radius = dh * 0.78f,
                        center = Offset(cxp, cyp)
                    )
                    drawIntoCanvas {
                        deckFx.shuffle(
                            it.nativeCanvas, cxp, cyp, dw, dh, step,
                            min(dw * 0.6f, size.width * 0.25f), 14.dp.toPx(), t
                        )
                    }
                    // bụi sáng bay lên quanh chồng bài
                    for (k in 0 until 14) {
                        val frac = (t * 1.2f + fxRand(k, 62)) % 1f
                        val mx = cxp + (fxRand(k, 61) - 0.5f) * size.width * 0.7f + 8.dp.toPx() * sin(twoPi * (frac + k * 0.1f))
                        val my = cyp + dh * 0.45f - frac * dh * 0.95f
                        drawCircle(
                            color = (if (k % 3 == 0) Color.White else gold).copy(alpha = (env * 0.75f * sin(PI.toFloat() * frac)).coerceIn(0f, 1f)),
                            radius = (1.2f + 1.4f * fxRand(k, 63)).dp.toPx(),
                            center = Offset(mx, my)
                        )
                    }
                } else {
                    val sw = sin(twoPi * idle.value)
                    // Lúc bài đang bật ra thì chồng bài bớt đi một lá
                    val n = if (phase == TarotPhase.DEALING) TAROT_DECK_COUNT - 1 else TAROT_DECK_COUNT
                    drawIntoCanvas { c ->
                        val nc = c.nativeCanvas
                        for (i in 0 until n) {
                            deckFx.card(
                                nc, cxp, cyp - i * step + sw * 3.dp.toPx(),
                                (i - 3.5f) * sw, 1f, dw, dh, i == n - 1
                            )
                        }
                    }
                }
            }
        }

        // Quầng sáng vàng thở + vòng sóng toả ra từ viền lá bài (gợi ý "chạm vào đây"), nằm sau lá bài
        if (waitActive) {
            Canvas(Modifier.fillMaxSize()) {
                val a = waitAmt.value
                if (a <= 0.01f) return@Canvas
                val tw = waitFx.value
                val cxp = size.width / 2f
                val cyp = size.height / 2f
                val cw = TAROT_CARD_W.toPx()
                val ch = TAROT_CARD_H.toPx()
                val pulse = 0.5f + 0.5f * sin(twoPi * 3f * tw - 1.2f)
                val rr = ch * (0.62f + 0.06f * pulse)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gold.copy(alpha = (0.20f + 0.22f * pulse) * a), Color.Transparent),
                        center = Offset(cxp, cyp),
                        radius = rr
                    ),
                    radius = rr,
                    center = Offset(cxp, cyp)
                )
                for (k in 0 until 2) {
                    val p = (tw * 4f + k * 0.5f) % 1f
                    val e = p * 14.dp.toPx()
                    drawRoundRect(
                        color = gold.copy(alpha = (1f - p) * 0.45f * a),
                        topLeft = Offset(cxp - cw / 2f - e, cyp - ch / 2f - e),
                        size = Size(cw + 2f * e, ch + 2f * e),
                        cornerRadius = CornerRadius(cw * 0.07f + e),
                        style = Stroke(1.5.dp.toPx())
                    )
                }
            }
        }

        // Bóng đổ dưới lá bài + vòng bụi / hạt bụi toả ra khi chạm bàn (nằm sau lá bài)
        if (phase.ordinal >= TarotPhase.DEALING.ordinal) {
            Canvas(Modifier.fillMaxSize()) {
                val d = dealT.value.coerceIn(0f, 1f)
                val l = landT.value
                val cxp = size.width / 2f
                val cyp = size.height / 2f
                val cw = TAROT_CARD_W.toPx()
                val ch = TAROT_CARD_H.toPx()
                val q = d.pow(0.55f)
                val upN = 4f * q * (1f - q)
                val floorY = cyp + ch / 2f + 9.dp.toPx()

                // bóng: nhỏ và nhạt khi lá bài ở trên cao, đậm và to dần khi sắp chạm bàn
                val shadowA = if (phase == TarotPhase.DEALING) 1f else (1f - l).coerceIn(0f, 1f)
                if (shadowA > 0.01f) {
                    val sxp = cxp + flySide * 58.dp.toPx() * sin(PI.toFloat() * d)
                    val sw = cw * (0.92f - 0.22f * upN)
                    val sh = 13.dp.toPx() * (1f - 0.3f * upN)
                    val a = 0.40f * (1f - 0.6f * upN) * shadowA
                    scale(1f, sh / sw, pivot = Offset(sxp, floorY)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Black.copy(alpha = a), Color.Transparent),
                                center = Offset(sxp, floorY),
                                radius = sw / 2f
                            ),
                            radius = sw / 2f,
                            center = Offset(sxp, floorY)
                        )
                    }
                }

                if (l < 1f) {
                    val e = 1f - (1f - l) * (1f - l)
                    val fade = (1f - l).pow(1.6f)
                    val landY = cyp + ch / 2f + 4.dp.toPx()
                    // vòng sóng dẹt trên mặt bàn
                    val rw = cw * (0.55f + 0.85f * e)
                    val rh = rw * 0.14f
                    drawOval(
                        color = gold.copy(alpha = fade * 0.55f),
                        topLeft = Offset(cxp - rw / 2f, landY - rh / 2f),
                        size = Size(rw, rh),
                        style = Stroke(1.6.dp.toPx())
                    )
                    // hạt bụi bắn sang hai bên
                    for (k in 0 until 12) {
                        val dir = if (k % 2 == 0) 1f else -1f
                        val spd = (26f + 62f * fxRand(k, 31)).dp.toPx()
                        val px = cxp + dir * (cw * 0.30f + spd * e)
                        val rise = (10f + 16f * fxRand(k, 32)).dp.toPx() * sin(PI.toFloat() * min(1f, l * 1.4f))
                        val rad = (2.2f + 3.2f * fxRand(k, 33)).dp.toPx() * (0.6f + e)
                        drawCircle(
                            color = (if (k % 3 == 0) gold else Color.White).copy(alpha = fade * 0.85f),
                            radius = rad,
                            center = Offset(px, landY - rise)
                        )
                    }
                }
            }
        }

        // Lá bài: bật ra từ đỉnh chồng bài, bay vòng cung sang một bên rồi rơi về giữa có nảy; chạm để lật
        if (phase.ordinal >= TarotPhase.DEALING.ordinal) {
            Box(
                modifier = Modifier
                    .size(TAROT_CARD_W, TAROT_CARD_H)
                    .graphicsLayer {
                        val d = dealT.value.coerceIn(0f, 1f)
                        val l = landT.value
                        val f = flipT.value
                        val wa = waitAmt.value
                        val tw = waitFx.value
                        val pi = PI.toFloat()
                        // lơ lửng + nghiêng nhẹ + thở khi chờ lật (wa = 0 thì đứng im hoàn toàn)
                        val bob = -wa * 4.dp.toPx() * sin(twoPi * 3f * tw)
                        val tilt = wa * 1.6f * sin(twoPi * 2f * tw + 1.3f)
                        val breathe = 1f + wa * 0.012f * sin(twoPi * 3f * tw)

                        // đường bay: bật lên nhanh (đỉnh sớm), sang ngang rồi rơi xuống về giữa
                        val deckTop = (TAROT_DECK_COUNT - 1) * 1.6.dp.toPx()
                        val q = d.pow(0.55f)
                        val upN = 4f * q * (1f - q)
                        val flyX = flySide * 58.dp.toPx() * sin(pi * d)
                        val flyY = -upN * 30.dp.toPx() - (1f - d) * deckTop
                        // chạm bàn: nảy một nhịp rồi tắt dần + bẹp nhẹ lúc chạm
                        val hop = if (l < 1f) 7.dp.toPx() * exp(-5.5f * l) * abs(sin(pi * 2.2f * l)) else 0f
                        val squash = if (l < 1f) exp(-9f * l) else 0f
                        val fly = 1f + 0.10f * sin(pi * d)

                        translationX = flyX
                        translationY = flyY - hop + bob
                        val lift = fly * (1f + 0.08f * sin(pi * f)) * breathe
                        scaleX = lift * (1f + 0.035f * squash)
                        scaleY = lift * (1f - 0.05f * squash)
                        rotationZ = flySide * 26f * sin(pi * d) * (1f - 0.3f * d) + tilt
                        rotationX = 24f * sin(pi * d)
                        rotationY = 180f * f
                        cameraDistance = 14f * density
                    }
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = phase == TarotPhase.WAIT_FLIP,
                        onClick = onTapCard
                    )
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val f = flipT.value
                    faceRect.set(0f, 0f, size.width, size.height)
                    drawIntoCanvas { c ->
                        val nc = c.nativeCanvas
                        if (f < 0.5f) {
                            painter.drawBack(nc, faceRect)
                        } else {
                            // Quá 90° nội dung bị lật gương -> vẽ ngược lại để mặt bài đọc được
                            nc.save()
                            nc.scale(-1f, 1f, size.width / 2f, size.height / 2f)
                            painter.drawFace(nc, faceRect, card, reversed, theme)
                            nc.restore()
                        }
                    }
                }
                // Vệt sáng chéo quét qua mặt sau lá bài (quét ~1/2 thời gian của mỗi nhịp, còn lại nghỉ)
                if (waitActive) {
                    Canvas(Modifier.fillMaxSize()) {
                        val a = waitAmt.value
                        if (a <= 0.01f) return@Canvas
                        val p = ((waitFx.value * 3f) % 1f) / 0.5f
                        if (p > 1f) return@Canvas
                        val bandW = size.width * 0.7f
                        val x = -bandW + (size.width + bandW * 2f) * p
                        shinePath.rewind()
                        shinePath.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.width * 0.07f)))
                        clipPath(shinePath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.34f * a), Color.Transparent),
                                    start = Offset(x, 0f),
                                    end = Offset(x + bandW, size.height * 0.45f)
                                ),
                                size = size
                            )
                        }
                    }
                }
            }
        }

        // Tia sáng chớp quanh lá bài ngay khi chạm bàn
        if (phase.ordinal >= TarotPhase.DEALING.ordinal) {
            Canvas(Modifier.fillMaxSize()) {
                val l = landT.value
                if (l >= 1f) return@Canvas
                val cxp = size.width / 2f
                val cyp = size.height / 2f
                val cw = TAROT_CARD_W.toPx()
                val ch = TAROT_CARD_H.toPx()
                val e = 1f - (1f - l) * (1f - l)
                for (k in 0 until 9) {
                    val ang = twoPi * k / 9f + fxRand(k, 51) * 0.7f
                    val gx = cxp + cos(ang) * (cw * 0.5f + (14f + 30f * fxRand(k, 52)).dp.toPx() * e)
                    val gy = cyp + sin(ang) * (ch * 0.5f + 14.dp.toPx() * e)
                    val tw = sin(PI.toFloat() * ((l * 1.6f + fxRand(k, 53)) % 1f))
                    val arm = (3f + 4f * fxRand(k, 54)).dp.toPx() * tw
                    val col = (if (k % 2 == 0) gold else Color.White).copy(alpha = ((1f - l) * tw).coerceIn(0f, 1f))
                    drawLine(col, Offset(gx - arm, gy), Offset(gx + arm, gy), 1.3.dp.toPx())
                    drawLine(col, Offset(gx, gy - arm), Offset(gx, gy + arm), 1.3.dp.toPx())
                }
            }
        }

        // Sao chớp quanh và trên lá bài khi chờ lật
        if (waitActive) {
            Canvas(Modifier.size(TAROT_CARD_W + 110.dp, TAROT_CARD_H + 36.dp)) {
                val a = waitAmt.value
                if (a > 0.01f) {
                    val t = waitFx.value
                    fxGlints(t, gold.copy(alpha = 0.95f * a), 12, yFrac = 1f, maxArmDp = 9f, salt = 900)
                    fxGlints(t, Color.White.copy(alpha = 0.9f * a), 7, yFrac = 1f, maxArmDp = 6f, salt = 1000)
                }
            }
        }

        // Tia lấp lánh quanh lá bài: chỉ tồn tại trong lúc lật
        if (glintActive) {
            Canvas(Modifier.size(TAROT_CARD_W + 80.dp, TAROT_CARD_H + 40.dp)) {
                val t = glintT.value * 0.24f
                fxGlints(t, gold, 22, yFrac = 1f, maxArmDp = 10f, salt = 700)
                fxGlints(t, Color.White, 12, yFrac = 1f, maxArmDp = 7f, salt = 800)
            }
        }
    }
}
