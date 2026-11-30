package com.mrwind.vn

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.content.pm.PackageManager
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
import kotlin.math.sin
import kotlin.math.sqrt

private enum class TarotPhase { IDLE, SHUFFLING, DEALING, WAIT_FLIP, FLIPPING, REVEALED }

/** Ngưỡng lực lắc (đơn vị g; 1g = đứng yên), bằng ngưỡng của lắc lì xì / rút xăm. */
private const val TAROT_SHAKE_THRESHOLD_G = 2.4f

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
    bounceEnabled: Boolean,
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
    var glintActive by remember { mutableStateOf(false) }
    var drawToken by remember { mutableIntStateOf(0) }
    var flipToken by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }

    // Xáo bài -> một lá rơi ra khỏi chồng bài
    LaunchedEffect(drawToken) {
        if (drawToken == 0) return@LaunchedEffect
        phase = TarotPhase.SHUFFLING
        shuffleT.snapTo(0f)
        shuffleT.animateTo(1f, tween(1700, easing = LinearEasing))
        phase = TarotPhase.DEALING
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dealT.snapTo(0f)
        dealT.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 110f))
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
    val shakeListening = canShake && expanded && phase == TarotPhase.IDLE && isResumed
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
                        drawToken++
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

    CollapsibleSectionCard(
        title = "Tarot hôm nay",
        badgeText = todayEntry?.let { TarotDeck.card(it.cardId).name } ?: "Chưa rút",
        accentColor = accentColor,
        palette = palette,
        bounceEnabled = bounceEnabled,
        expanded = expanded,
        onToggle = onToggle,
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
                glintActive = glintActive,
                card = card,
                reversed = draw.reversed,
                theme = if (palette.isDark) TarotArtTheme.DARK else TarotArtTheme.LIGHT,
                onTapCard = { if (phase == TarotPhase.WAIT_FLIP) flipToken++ }
            )

            when (phase) {
                TarotPhase.IDLE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { drawToken++ },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccentText),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        TarotBackIcon(Modifier.size(19.dp, 32.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Rút bài hôm nay", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                    if (canShake) TarotStatus("📳 Hoặc lắc điện thoại để rút bài", palette)
                }
                TarotPhase.SHUFFLING -> TarotStatus("Đang xáo bài…", palette)
                TarotPhase.DEALING -> TarotStatus("Một lá bài đang bật ra…", palette)
                TarotPhase.WAIT_FLIP -> TarotStatus("👆 Chạm vào lá bài để lật", palette, accentColor)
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
                            color = accentColor,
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
                        Button(
                            onClick = { saveCard() },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccentText),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSaving) "Đang tạo..." else "Tải ảnh", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        OutlinedButton(
                            onClick = { shareCard() },
                            enabled = !isSharing,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isSharing) "Đang tạo..." else "Chia sẻ",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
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
                OutlinedButton(
                    onClick = {
                        TarotStore.clear(context)
                        history = emptyList()
                        scope.launch {
                            phase = TarotPhase.IDLE
                            glintActive = false
                            flipT.snapTo(0f)
                            dealT.snapTo(0f)
                            shuffleT.snapTo(0f)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Xóa lịch sử rút bài", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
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
private fun TarotStatus(text: String, palette: AdaptivePalette, color: Color = palette.textSecondary) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TarotReadingRow(label: String, text: String, accent: Color, palette: AdaptivePalette) {
    Column {
        Text(label, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Text(text, color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Sân khấu: ban đầu chỉ có chồng bài (nhấp nhô nhẹ). Bấm rút -> chồng bài xáo kiểu riffle,
 * một lá rơi ra, chồng bài mờ dần rồi biến mất, chỉ còn lá bài để chạm lật quanh trục dọc.
 */
@Composable
private fun TarotStage(
    phase: TarotPhase,
    shuffleT: Animatable<Float, AnimationVector1D>,
    dealT: Animatable<Float, AnimationVector1D>,
    flipT: Animatable<Float, AnimationVector1D>,
    glintT: Animatable<Float, AnimationVector1D>,
    glintActive: Boolean,
    card: TarotCard,
    reversed: Boolean,
    theme: TarotArtTheme,
    onTapCard: () -> Unit
) {
    val painter = remember { TarotArtPainter() }
    val deckRect = remember { RectF() }
    val faceRect = remember { RectF() }
    val interaction = remember { MutableInteractionSource() }
    val gold = Color(0xFFFFE29A)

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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TAROT_CARD_H + 48.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1740), Color(0xFF0E0B26)))),
        contentAlignment = Alignment.Center
    ) {
        // Chồng bài (biến mất khi lá bài đã rơi ra)
        if (phase.ordinal <= TarotPhase.DEALING.ordinal) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (phase == TarotPhase.DEALING) (1f - dealT.value * 2.5f).coerceIn(0f, 1f) else 1f
                    }
            ) {
                val t = shuffleT.value
                val sw = sin(2f * PI.toFloat() * idle.value)
                val dw = TAROT_CARD_W.toPx()
                val dh = TAROT_CARD_H.toPx()
                val count = 7
                val env = if (phase == TarotPhase.SHUFFLING) sin(PI.toFloat() * t) else 0f
                val amp = size.width * 0.28f
                val step = 1.6.dp.toPx()
                drawIntoCanvas { c ->
                    val nc = c.nativeCanvas
                    for (i in 0 until count) {
                        val dir = if (i % 2 == 0) 1f else -1f
                        val wob = abs(sin(2f * PI.toFloat() * (t * 2.5f + i * 0.13f)))
                        val dx = dir * env * amp * wob
                        val rot = dir * env * 9f * wob + (i - 3) * 1.1f * sw
                        val lift = -i * step - env * 6.dp.toPx() * ((i * 3) % 4) + sw * 3.dp.toPx()
                        nc.save()
                        nc.translate(size.width / 2f + dx, size.height / 2f + lift)
                        nc.rotate(rot)
                        deckRect.set(-dw / 2f, -dh / 2f, dw / 2f, dh / 2f)
                        painter.drawBack(nc, deckRect)
                        nc.restore()
                    }
                }
            }
        }

        // Lá bài: bật ra từ đỉnh chồng bài, rơi xuống có nảy; chạm để lật
        if (phase.ordinal >= TarotPhase.DEALING.ordinal) {
            Box(
                modifier = Modifier
                    .size(TAROT_CARD_W, TAROT_CARD_H)
                    .graphicsLayer {
                        val d = dealT.value
                        val f = flipT.value
                        val fall = 1f - d
                        translationY = -fall * 46.dp.toPx()
                        val lift = (1f + 0.12f * fall) * (1f + 0.08f * sin(PI.toFloat() * f))
                        scaleX = lift
                        scaleY = lift
                        rotationZ = -fall * 10f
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
