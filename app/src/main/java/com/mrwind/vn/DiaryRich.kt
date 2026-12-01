package com.mrwind.vn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Ký tự rộng 0 (zero-width space): dùng làm ký tự giữ chỗ để con trỏ hiện đúng căn lề. */
private const val ZW = '\u200B'

/**
 * Ký tự đánh dấu chỗ của ảnh chèn trong bài (U+FFFC). Ảnh nằm trên một dòng riêng: [ký tự này] đứng một mình
 * giữa hai dấu xuống dòng. Mỗi bài tối đa 1 ảnh.
 */
const val DIARY_IMG_CHAR = '\uFFFC'

/** Cỡ chữ gốc của ô nhập (sp). */
const val BASE_FONT_SP = 17f

/** Cỡ chữ theo bậc (-1..3) -> hệ số phóng so với cỡ chữ gốc. */
object DiaryTextSize {
    const val MIN = -1
    const val MAX = 3
    fun scale(level: Int): Float = when (level) {
        -1 -> 0.8f
        1 -> 1.25f
        2 -> 1.5f
        3 -> 1.85f
        else -> 1f
    }
}

/** Kiểu của một ký tự. fg / bg = 0 nghĩa là mặc định. */
data class CharStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fg: Int = 0,
    val bg: Int = 0,
    val sz: Int = 0,
    val font: String = "",
    /** Căn lề của đoạn chứa ký tự: 0 trái, 1 giữa, 2 phải, 3 đều hai lề. */
    val align: Int = 0
)

/** Mã căn lề (0..3) -> TextAlign của Compose. */
fun diaryTextAlign(a: Int): TextAlign = when (a) {
    1 -> TextAlign.Center
    2 -> TextAlign.Right
    3 -> TextAlign.Justify
    else -> TextAlign.Left
}

/**
 * Bộ đệm chữ có định dạng cho ô nhập nhật kí.
 * - Mỗi ký tự có một [CharStyle]; khi gõ/xóa thì danh sách kiểu được dịch theo.
 * - Có thể bật sẵn định dạng rồi gõ (kiểu "đang gõ" = [typing]) hoặc bôi đen rồi áp dụng.
 * - Giới hạn [DiaryStore.MAX_CHARS] ký tự.
 */
class RichBuffer(initialText: String, initialRuns: List<DiaryRun>) {
    private val styles = ArrayList<CharStyle>()

    var tfv by mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
        private set

    /** Tăng mỗi khi kiểu chữ đổi (để giao diện vẽ lại). */
    var version by mutableIntStateOf(0)
        private set

    /** Tìm FontFamily theo mã font (do giao diện gán). Trả null = dùng font mặc định. */
    var fontResolver: (String) -> FontFamily? = { null }

    /** Kiểu áp dụng cho chữ sắp gõ. */
    var typing by mutableStateOf(CharStyle())
        private set

    /**
     * Căn lề của đoạn trống ở cuối bài (khi bài rỗng hoặc kết thúc bằng xuống dòng). Đoạn này chưa có
     * ký tự nào nên không lưu được trong [styles]; giữ riêng để con trỏ hiện đúng chỗ (giữa / phải).
     */
    var tailAlign by mutableIntStateOf(0)
        private set

    /**
     * Bài đã xóa hết chữ nhưng đang giữ căn lề giữa / phải: văn bản thật lúc này chỉ có đúng một
     * ký tự giữ chỗ [ZW] để con trỏ đứng đúng căn lề. Bấm xóa thêm lần nữa sẽ xóa ký tự này và về lề trái.
     * Với bên ngoài ([text], [toRuns]) bài vẫn được coi là rỗng.
     */
    private var sentinelOn = false

    // ------------------------- Hoàn tác / làm lại (undo / redo) -------------------------

    /** Ảnh chụp toàn bộ trạng thái ô nhập tại một thời điểm (chữ, vùng chọn, kiểu từng ký tự...). */
    private class Snap(
        val text: String,
        val sel: TextRange,
        val styles: List<CharStyle>,
        val tailAlign: Int,
        val sentinelOn: Boolean,
        val typing: CharStyle
    )

    private companion object {
        /** Một lần đổi làm mất từ ngần này ký tự trở lên (khi không bôi đen) bị coi là bàn phím xóa nhầm. */
        const val WIPE_MIN_DROP = 30

        /** Vùng composing dài hơn mức này thì bỏ (từ tiếng Việt bình thường ngắn hơn nhiều). */
        const val MAX_COMPOSING = 24
    }

    private val undoStack = ArrayList<Snap>()
    private val redoStack = ArrayList<Snap>()

    /** Loại thao tác gần nhất để gộp nhiều ký tự gõ liền nhau thành 1 bước: 0 = không gộp, 1 = gõ, 2 = xóa. */
    private var lastEditKind = 0
    private var lastEditAt = 0L
    private var groupStartAt = 0L

    /** Số bước có thể hoàn tác / làm lại (là state để giao diện tự cập nhật nút). */
    var undoCount by mutableIntStateOf(0)
        private set
    var redoCount by mutableIntStateOf(0)
        private set

    val canUndo: Boolean get() = undoCount > 0
    val canRedo: Boolean get() = redoCount > 0

    private fun snapshot() = Snap(tfv.text, tfv.selection, ArrayList(styles), tailAlign, sentinelOn, typing)

    private fun syncUndoCounts() {
        undoCount = undoStack.size
        redoCount = redoStack.size
    }

    private fun pushUndo(before: Snap) {
        undoStack.add(before)
        if (undoStack.size > 200) undoStack.removeAt(0)
        redoStack.clear()
        syncUndoCounts()
    }

    /** Ghi lại một lần đổi định dạng (đậm / màu / căn lề...) để hoàn tác được; không gộp với lúc gõ chữ. */
    private fun recordFormat() {
        pushUndo(snapshot())
        lastEditKind = 0
    }

    private fun restore(s: Snap) {
        styles.clear()
        styles.addAll(s.styles)
        sentinelOn = s.sentinelOn
        tailAlign = s.tailAlign
        typing = s.typing
        tfv = TextFieldValue(s.text, s.sel)
        hitLimit = false
        dirty = true
        lastEditKind = 0
        version++
    }

    /** Hoàn tác bước gần nhất. */
    fun undo() {
        val s = undoStack.removeLastOrNull() ?: return
        redoStack.add(snapshot())
        restore(s)
        syncUndoCounts()
    }

    /** Làm lại bước vừa hoàn tác. */
    fun redo() {
        val s = redoStack.removeLastOrNull() ?: return
        undoStack.add(snapshot())
        restore(s)
        syncUndoCounts()
    }

    /**
     * Chiều cao (sp) của dòng chứa ảnh; 0 = không có ảnh để vẽ. Giao diện gán trước khi vẽ: dòng này được kéo cao
     * bằng ảnh để chừa chỗ, ảnh thật được vẽ đè lên đúng vị trí đó.
     */
    var imageLineSp: Float = 0f

    /** Đã có thay đổi chưa lưu. */
    var dirty by mutableStateOf(false)

    /** Vừa chạm giới hạn ký tự (để hiện nhắc). */
    var hitLimit by mutableStateOf(false)
        private set

    init {
        repeat(initialText.length) { styles.add(CharStyle()) }
        for (r in initialRuns) {
            val s = r.start.coerceIn(0, initialText.length)
            val e = r.end.coerceIn(s, initialText.length)
            for (i in s until e) {
                styles[i] = CharStyle(r.bold, r.italic, r.underline, r.fg, r.bg, r.sz, r.font, r.align)
            }
        }
        // Con trỏ đang ở cuối bài: lấy căn lề của đoạn cuối làm căn lề cho chữ sắp gõ
        if (initialText.endsWith('\n')) tailAlign = styles[initialText.length - 1].align
        typing = typing.copy(align = alignAt(initialText, initialText.length))
    }

    val text: String get() = if (sentinelOn) "" else tfv.text

    private fun styleBefore(pos: Int): CharStyle {
        if (styles.isEmpty()) return CharStyle()
        val i = (pos - 1).coerceIn(0, styles.size - 1)
        return if (pos <= 0) styles[0] else styles[i]
    }

    /**
     * Bàn phím (nhất là Telex) coi chuỗi dài không có dấu cách là MỘT từ đang soạn, và đôi lúc thay cả đoạn đó
     * bằng đoạn ngắn trong một lần gọi: bài đang 357 ký tự bỗng chỉ còn vài ký tự. Chặn lần xóa đột ngột đó.
     * Không chặn khi người dùng đang bôi đen (cắt / dán đè) hay xóa dưới [WIPE_MIN_DROP] ký tự.
     */
    private fun looksLikeImeWipe(nv: TextFieldValue): Boolean {
        if (sentinelOn) return false
        val old = tfv
        if (old.text.length - nv.text.length < WIPE_MIN_DROP) return false
        return old.selection.collapsed && nv.selection.collapsed
    }

    fun onValueChange(input: TextFieldValue) {
        if (looksLikeImeWipe(input)) {
            android.util.Log.w("RichBuffer", "Chặn xóa đột ngột ${tfv.text.length} -> ${input.text.length}, comp=${tfv.composition}")
            // Giữ nguyên chữ cũ, bỏ vùng composing để bàn phím đồng bộ lại; version++ để ô nhập vẽ lại theo chữ cũ
            tfv = TextFieldValue(tfv.text, tfv.selection)
            version++
            return
        }
        // Vùng composing quá dài (chuỗi không dấu cách) thì bỏ đi: bàn phím không còn giữ cả đoạn dài làm một từ
        val comp = input.composition
        val nv = if (comp != null && comp.length > MAX_COMPOSING) input.copy(composition = null) else input
        // Chụp trạng thái trước khi sửa chữ để có thể hoàn tác (đổi vùng chọn / con trỏ thì không tính)
        val before = if (nv.text != tfv.text) snapshot() else null
        val prevSel = tfv.selection
        onValueChangeInternal(nv)
        isolateImage()
        skipImageLine(prevSel)
        if (before != null && tfv.text != before.text) {
            val delta = tfv.text.length - before.text.length
            val kind = if (delta >= 0) 1 else 2
            val small = kotlin.math.abs(delta) <= 1
            val now = System.currentTimeMillis()
            // Gõ / xóa từng ký tự liền nhau (cách nhau < 1 giây, tối đa ~4 giây) gộp thành 1 bước; dán / xóa cả cụm là bước riêng
            val merge = small && kind == lastEditKind && now - lastEditAt < 1000L && now - groupStartAt < 4000L
            if (!merge) {
                pushUndo(before)
                groupStartAt = now
            }
            lastEditKind = if (small) kind else 0
            lastEditAt = now
        }
    }

    private fun onValueChangeInternal(nv: TextFieldValue) {
        var old = tfv.text
        var nt = nv.text
        var sel = nv.selection
        var comp = nv.composition
        hitLimit = false

        // Đang chỉ còn ký tự giữ chỗ (đã xóa hết chữ nhưng giữ căn lề)
        if (sentinelOn) {
            if (nt != old) {
                val idx = nt.indexOf(ZW)
                if (idx >= 0 && nt.length > 1) {
                    // Người dùng gõ chữ: bỏ ký tự giữ chỗ, chữ mới nhận căn lề đang giữ
                    nt = nt.removeRange(idx, idx + 1)
                    val cut = idx
                    fun adj(i: Int) = if (i > cut) i - 1 else i
                    sel = TextRange(adj(sel.start), adj(sel.end))
                    comp = comp?.let { TextRange(adj(it.start), adj(it.end)) }
                }
                styles.clear()
                old = ""
                sentinelOn = false
                tfv = TextFieldValue("", TextRange(0))
                if (nt.isEmpty()) {
                    // Xóa luôn ký tự giữ chỗ: con trỏ về lề trái
                    tailAlign = 0
                    typing = typing.copy(align = 0)
                    dirty = true
                    version++
                    return
                }
            } else if (sel.collapsed && sel.start == 0) {
                sel = TextRange(1) // luôn giữ con trỏ sau ký tự giữ chỗ
            }
        }

        if (nt.length > DiaryStore.MAX_CHARS) {
            val excess = nt.length - DiaryStore.MAX_CHARS
            // Tìm đoạn vừa chèn (khác biệt giữa bản cũ và bản mới)
            var p = 0
            val maxP = minOf(old.length, nt.length)
            while (p < maxP && old[p] == nt[p]) p++
            var sfx = 0
            while (sfx < maxP - p && old[old.length - 1 - sfx] == nt[nt.length - 1 - sfx]) sfx++
            val insEnd = nt.length - sfx
            if (insEnd - p >= excess) {
                // Bỏ phần THỪA ngay trong đoạn vừa gõ / dán (chữ mới không vào được),
                // chứ không cắt đuôi bài làm mất chữ đã viết ở cuối.
                var newCut = insEnd - excess
                if (newCut > 0 && Character.isHighSurrogate(nt[newCut - 1])) newCut--
                nt = nt.substring(0, newCut) + nt.substring(insEnd)
                sel = TextRange(newCut)
                comp = null
            } else {
                var cut = DiaryStore.MAX_CHARS
                // Không cắt giữa một cặp ký tự đại diện (emoji)
                if (cut > 0 && Character.isHighSurrogate(nt[cut - 1])) cut--
                nt = nt.substring(0, cut)
                sel = TextRange(minOf(sel.start, nt.length), minOf(sel.end, nt.length))
                comp = null
            }
            hitLimit = true
        }
        if (nt != old) {
            val wasDeletion = nt.length < old.length
            // Căn lề của đoạn bị xóa (tính trước khi sửa danh sách kiểu)
            var common = 0
            val maxCommon = minOf(old.length, nt.length)
            while (common < maxCommon && old[common] == nt[common]) common++
            val deletedAlign = if (wasDeletion) alignAt(old, common) else 0
            // Xóa hết chữ đang căn giữa / phải: giữ lại một ký tự giữ chỗ để con trỏ không nhảy về lề trái
            val makeSentinel = wasDeletion && nt.isEmpty() && (deletedAlign == 1 || deletedAlign == 2)
            if (makeSentinel) {
                nt = ZW.toString()
                sel = TextRange(1)
                comp = null
            }
            applyEdit(old, nt, sel.start)
            if (makeSentinel) {
                styles[0] = CharStyle(align = deletedAlign)
                sentinelOn = true
                tailAlign = deletedAlign
            }
            dirty = true
            val safeComp = if (comp != null && comp.end <= nt.length) comp else null
            tfv = TextFieldValue(nt, sel, safeComp)
            if (wasDeletion) typing = styleBefore(sel.start)
            if (sel.collapsed) {
                // Con trỏ ở đoạn trống cuối bài: đoạn đó giữ căn lề của đoạn vừa gõ / vừa xóa
                if (!makeSentinel && (nt.isEmpty() || nt.endsWith('\n')) && sel.start == nt.length) {
                    tailAlign = when {
                        wasDeletion -> deletedAlign
                        nt.isNotEmpty() -> styles[nt.length - 1].align
                        else -> 0
                    }
                }
                typing = typing.copy(align = alignAt(nt, sel.start))
            }
            version++
        } else {
            val selChanged = sel != tfv.selection
            val safeComp = if (comp != null && comp.end <= nt.length) comp else null
            tfv = TextFieldValue(nt, sel, safeComp)
            if (selChanged && sel.collapsed) {
                typing = styleBefore(sel.start).copy(align = alignAt(nt, sel.start))
            }
        }
    }

    private fun applyEdit(old: String, nt: String, cursor: Int) {
        var p = 0
        val maxP = minOf(old.length, nt.length)
        while (p < maxP && old[p] == nt[p]) p++
        var s = 0
        while (s < maxP - p && old[old.length - 1 - s] == nt[nt.length - 1 - s]) s++
        var removeStart = p
        var removeEnd = old.length - s
        var insertEnd = nt.length - s

        // Chèn thuần túy: căn theo vị trí con trỏ để chữ mới nhận đúng kiểu
        if (nt.length > old.length && removeEnd == removeStart) {
            val k = nt.length - old.length
            val cs = (cursor - k).coerceIn(0, old.length)
            if (old.substring(0, cs) + nt.substring(cs, cs + k) + old.substring(cs) == nt) {
                removeStart = cs
                removeEnd = cs
                insertEnd = cs + k
            }
        } else if (nt.length < old.length && insertEnd == removeStart) {
            // Xóa thuần túy
            val k = old.length - nt.length
            val cs = cursor.coerceIn(0, nt.length)
            if (old.substring(0, cs) + old.substring(cs + k) == nt) {
                removeStart = cs
                removeEnd = cs + k
                insertEnd = cs
            }
        }

        removeEnd = removeEnd.coerceAtMost(styles.size)
        removeStart = removeStart.coerceAtMost(removeEnd)
        for (i in removeEnd - 1 downTo removeStart) styles.removeAt(i)
        val inserted = (insertEnd - removeStart).coerceAtLeast(0)
        val st = typing
        repeat(inserted) { styles.add(removeStart.coerceAtMost(styles.size), st) }
        // Giữ độ dài đồng bộ tuyệt đối với văn bản
        while (styles.size > nt.length) styles.removeAt(styles.size - 1)
        while (styles.size < nt.length) styles.add(st)
    }

    // ------------------------- Áp dụng định dạng -------------------------

    private fun hasSelection(): Boolean = !tfv.selection.collapsed

    private fun updateRange(transform: (CharStyle) -> CharStyle) {
        recordFormat()
        val a =tfv.selection.min.coerceIn(0, styles.size)
        val b = tfv.selection.max.coerceIn(0, styles.size)
        for (i in a until b) styles[i] = transform(styles[i])
        dirty = true
        version++
    }

    /** Bật/tắt một cờ (đậm / nghiêng / gạch chân) cho vùng bôi đen, hoặc cho chữ sắp gõ. */
    fun toggle(get: (CharStyle) -> Boolean, set: (CharStyle, Boolean) -> CharStyle) {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            val b = tfv.selection.max.coerceIn(0, styles.size)
            var all = b > a
            for (i in a until b) if (!get(styles[i])) { all = false; break }
            updateRange { set(it, !all) }
        } else {
            typing = set(typing, !get(typing))
            version++
        }
    }

    fun isActive(get: (CharStyle) -> Boolean): Boolean {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            val b = tfv.selection.max.coerceIn(0, styles.size)
            if (b <= a) return false
            for (i in a until b) if (!get(styles[i])) return false
            return true
        }
        return get(typing)
    }

    fun setFg(color: Int) {
        if (hasSelection()) updateRange { it.copy(fg = color) } else { typing = typing.copy(fg = color); version++ }
    }

    fun setBg(color: Int) {
        if (hasSelection()) updateRange { it.copy(bg = color) } else { typing = typing.copy(bg = color); version++ }
    }

    fun setFont(id: String) {
        if (hasSelection()) updateRange { it.copy(font = id) } else { typing = typing.copy(font = id); version++ }
    }

    /** Mã font đang áp dụng ("" = mặc định). */
    fun currentFont(): String {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            if (a < styles.size) return styles[a].font
        }
        return typing.font
    }

    /** Gỡ font [id] khỏi toàn bộ chữ (khi font bị xóa): chữ đó về font mặc định. */
    fun clearFont(id: String) {
        var changed = false
        for (i in styles.indices) {
            if (styles[i].font == id) {
                styles[i] = styles[i].copy(font = "")
                changed = true
            }
        }
        if (typing.font == id) typing = typing.copy(font = "")
        if (changed) dirty = true
        version++
    }

    /** Vẽ lại (ví dụ sau khi danh sách font thay đổi). */
    fun refreshStyles() {
        version++
    }

    fun setSize(level: Int) {
        val l = level.coerceIn(DiaryTextSize.MIN, DiaryTextSize.MAX)
        if (hasSelection()) updateRange { it.copy(sz = l) } else { typing = typing.copy(sz = l); version++ }
    }

    /** Bậc cỡ chữ đang áp dụng (theo vùng bôi đen hoặc chữ sắp gõ). */
    fun currentSize(): Int {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            if (a < styles.size) return styles[a].sz
        }
        return typing.sz
    }

    /** Có đoạn chữ nào đổi cỡ không (để ô nhập bỏ chiều cao dòng cố định). */
    val hasSized: Boolean
        get() {
            val v = version // đọc để giao diện cập nhật khi kiểu đổi
            return v >= 0 && (styles.any { it.sz != 0 } || typing.sz != 0)
        }

    /** Màu chữ / màu nền đang áp dụng (để hiện chấm màu trên thanh công cụ). */
    fun currentFg(): Int {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            if (a < styles.size) return styles[a].fg
        }
        return typing.fg
    }

    fun currentBg(): Int {
        if (hasSelection()) {
            val a = tfv.selection.min.coerceIn(0, styles.size)
            if (a < styles.size) return styles[a].bg
        }
        return typing.bg
    }

    // ------------------------- Căn lề (theo đoạn) -------------------------
    // Một đoạn = các ký tự giữa hai dấu xuống dòng. Căn lề của đoạn = căn lề của ký tự đầu đoạn.

    private fun paragraphStart(text: String, pos: Int): Int {
        var i = pos.coerceIn(0, text.length)
        while (i > 0 && text[i - 1] != '\n') i--
        return i
    }

    /** Cuối đoạn chứa [pos] (đã gồm dấu xuống dòng của đoạn đó). */
    private fun paragraphEnd(text: String, pos: Int): Int {
        var i = pos.coerceIn(0, text.length)
        while (i < text.length && text[i] != '\n') i++
        return if (i < text.length) i + 1 else i
    }

    private fun alignAt(text: String, pos: Int): Int {
        if (styles.size != text.length) return typing.align
        val ls = paragraphStart(text, pos)
        if (ls < text.length) return styles[ls].align
        // Đoạn trống ở cuối bài (bài rỗng hoặc vừa bấm Enter)
        return tailAlign
    }

    /** Đặt căn lề cho các đoạn đang chứa con trỏ / vùng bôi đen, và cho chữ sắp gõ. */
    fun setAlign(a: Int) {
        val v = a.coerceIn(0, 3)
        val t = tfv.text
        recordFormat()
        if (sentinelOn) {
            // Chỉ có ký tự giữ chỗ: đổi sang giữa / phải thì giữ, sang trái / đều thì bỏ ký tự giữ chỗ
            if (v == 1 || v == 2) {
                styles[0] = styles[0].copy(align = v)
            } else {
                styles.clear()
                sentinelOn = false
                tfv = TextFieldValue("", TextRange(0))
            }
            tailAlign = v
            typing = typing.copy(align = v)
            dirty = true
            version++
            return
        }
        if (t.isEmpty() && (v == 1 || v == 2)) {
            // Bài rỗng mà chọn căn giữa / phải: đặt ký tự giữ chỗ để con trỏ nhảy đúng chỗ ngay
            styles.clear()
            styles.add(CharStyle(align = v))
            sentinelOn = true
            tfv = TextFieldValue(ZW.toString(), TextRange(1))
            tailAlign = v
            typing = typing.copy(align = v)
            dirty = true
            version++
            return
        }
        if (styles.size == t.length) {
            val sel = tfv.selection
            val first = paragraphStart(t, sel.min)
            val lastPos = if (sel.collapsed) sel.min else sel.max - 1
            val last = paragraphEnd(t, lastPos)
            for (i in first until minOf(last, styles.size)) styles[i] = styles[i].copy(align = v)
        }
        // Đoạn trống cuối bài cũng đổi theo (để con trỏ nhảy đúng chỗ)
        if (t.isEmpty() || t.endsWith('\n')) {
            val sel = tfv.selection
            val touchesTail = if (sel.collapsed) paragraphStart(t, sel.min) >= t.length else sel.max >= t.length
            if (touchesTail) tailAlign = v
        }
        typing = typing.copy(align = v)
        dirty = true
        version++
    }

    /** Căn lề đang áp dụng (0 trái, 1 giữa, 2 phải, 3 đều hai lề). */
    fun currentAlign(): Int {
        val v = version // đọc để giao diện cập nhật khi kiểu đổi
        val t = tfv.text
        if (v < 0 || styles.size != t.length) return typing.align
        return if (hasSelection()) alignAt(t, tfv.selection.min) else typing.align
    }

    // ------------------------- Ảnh chèn trong bài (tối đa 1) -------------------------

    /** Bài đang có ảnh chèn (ký tự [DIARY_IMG_CHAR] còn trong chữ). */
    val hasImage: Boolean get() = tfv.text.indexOf(DIARY_IMG_CHAR) >= 0

    /** Vị trí ký tự ảnh trong chữ (-1 = không có). */
    val imageIndex: Int get() = tfv.text.indexOf(DIARY_IMG_CHAR)

    /** Đoạn chữ cần cắt để bỏ ảnh: ký tự ảnh + dấu xuống dòng đi kèm (để không thừa dòng trống). */
    private fun imageCut(t: String): Pair<Int, Int>? {
        val i = t.indexOf(DIARY_IMG_CHAR)
        if (i < 0) return null
        return when {
            i + 1 < t.length && t[i + 1] == '\n' -> i to i + 2
            i > 0 && t[i - 1] == '\n' -> i - 1 to i + 1
            else -> i to i + 1
        }
    }

    /**
     * Chèn ảnh tại con trỏ (thay vùng đang bôi đen nếu có): ảnh luôn nằm trên dòng riêng, con trỏ nhảy xuống dòng sau ảnh.
     * Trả về false nếu đã có ảnh hoặc chèn vào sẽ vượt giới hạn ký tự.
     */
    fun insertImageAtCursor(): Boolean {
        if (hasImage) return false
        val t = if (sentinelOn) "" else tfv.text
        val sel = if (sentinelOn) TextRange(0) else tfv.selection
        val start = sel.min.coerceIn(0, t.length)
        val end = sel.max.coerceIn(start, t.length)
        val head = t.substring(0, start)
        val tail = t.substring(end)
        val nlBefore = head.isNotEmpty() && !head.endsWith('\n')
        val nlAfter = tail.isEmpty() || tail[0] != '\n'
        val ins = (if (nlBefore) "\n" else "") + DIARY_IMG_CHAR + (if (nlAfter) "\n" else "")
        val nt = head + ins + tail
        if (nt.length > DiaryStore.MAX_CHARS) return false
        val afterIns = start + ins.length
        onValueChange(TextFieldValue(nt, TextRange(afterIns)))
        // Chèn ngay trước một dấu xuống dòng có sẵn: đưa con trỏ qua dấu đó, xuống hẳn dòng sau ảnh
        val cursor = if (nlAfter) afterIns else afterIns + 1
        if (cursor != afterIns && cursor <= tfv.text.length) {
            tfv = TextFieldValue(tfv.text, TextRange(cursor))
        }
        typing = styleBefore(cursor).copy(align = alignAt(tfv.text, cursor))
        return true
    }

    /** Gỡ ảnh khỏi bài (hoàn tác được). */
    fun removeImage() {
        val t = tfv.text
        val c = imageCut(t) ?: return
        onValueChange(TextFieldValue(t.removeRange(c.first, c.second), TextRange(c.first)))
    }

    /**
     * Con trỏ không bao giờ đứng trên dòng chứa ảnh: dòng đó được kéo cao bằng cả bức ảnh nên con trỏ (và chữ gõ vào)
     * sẽ bị vẽ chồng lên ảnh hoặc nhảy lên / xuống bất ngờ. Nếu con trỏ rơi vào dòng ảnh thì đẩy sang dòng liền kề:
     * vừa di chuyển lên thì về cuối dòng phía trên, còn lại thì xuống đầu dòng phía dưới ảnh.
     */
    private fun skipImageLine(prev: TextRange) {
        if (sentinelOn) return
        var t = tfv.text
        val i = t.indexOf(DIARY_IMG_CHAR)
        if (i < 0 || styles.size != t.length) return
        val sel = tfv.selection
        if (!sel.collapsed) return
        val c = sel.start
        if (c != i && c != i + 1) return
        val goUp = c < prev.start && i > 0 && t[i - 1] == '\n'
        val target: Int
        if (goUp) {
            target = i - 1
        } else {
            // Ảnh nằm cuối bài (chưa có dòng nào dưới ảnh): thêm một dòng trống để con trỏ có chỗ đứng
            if (i + 1 >= t.length) {
                t += "\n"
                styles.add(CharStyle())
                version++
            }
            target = i + 2
        }
        tfv = TextFieldValue(t, TextRange(target.coerceIn(0, t.length)))
        typing = styleBefore(tfv.selection.start).copy(align = alignAt(t, tfv.selection.start))
    }

    /** Giữ ảnh luôn đứng riêng một dòng: nếu người dùng gõ chữ dính vào ảnh thì tự tách dòng. */
    private fun isolateImage() {
        if (sentinelOn) return
        val t = tfv.text
        val i = t.indexOf(DIARY_IMG_CHAR)
        if (i < 0 || styles.size != t.length) return
        val needAfter = i + 1 < t.length && t[i + 1] != '\n'
        val needBefore = i > 0 && t[i - 1] != '\n'
        if (!needAfter && !needBefore) return
        val sb = StringBuilder(t)
        var a = tfv.selection.start
        var b = tfv.selection.end
        if (needAfter) {
            sb.insert(i + 1, '\n')
            styles.add(i + 1, CharStyle())
            if (a >= i + 1) a++
            if (b >= i + 1) b++
        }
        if (needBefore) {
            sb.insert(i, '\n')
            styles.add(i, CharStyle())
            if (a > i) a++
            if (b > i) b++
        }
        tfv = TextFieldValue(sb.toString(), TextRange(a, b))
        version++
    }

    /** Chữ để tạo thẻ / chia sẻ: bỏ ảnh chèn (và dòng trống thừa do ảnh để lại). */
    fun plainText(): String {
        if (sentinelOn) return ""
        val t = tfv.text
        val c = imageCut(t) ?: return t
        return t.removeRange(c.first, c.second)
    }

    /** Định dạng của [plainText] (đã dịch vị trí cho khớp sau khi bỏ ảnh). */
    fun plainRuns(): List<DiaryRun> {
        if (sentinelOn) return emptyList()
        val c = imageCut(tfv.text) ?: return runsOf(styles)
        return runsOf(styles.filterIndexed { idx, _ -> idx < c.first || idx >= c.second })
    }

    // ------------------------- Hiển thị / lưu trữ -------------------------

    private fun hasAnyAlign(): Boolean = tailAlign != 0 || styles.any { it.align != 0 }

    /**
     * [paraMode] = true: mỗi đoạn là một đoạn riêng của Compose (có ParagraphStyle riêng) và dấu xuống
     * dòng được vẽ thành ký tự rộng 0. Nếu để nguyên dấu xuống dòng thì mỗi đoạn bị thừa một dòng trống
     * (vừa có ngắt đoạn, vừa có ngắt dòng). Độ dài văn bản không đổi nên vị trí con trỏ giữ nguyên.
     */
    fun annotated(text: String, paraMode: Boolean = false): AnnotatedString {
        if (styles.size != text.length) return AnnotatedString(text)
        val none = CharStyle()
        val imgIdx = if (imageLineSp > 0f) text.indexOf(DIARY_IMG_CHAR) else -1
        return AnnotatedString.Builder().apply {
            // Ký tự ảnh không vẽ ra (ảnh thật được vẽ đè lên dòng này); thay bằng ký tự rộng 0 cùng độ dài
            append((if (paraMode) text.replace('\n', ZW) else text).replace(DIARY_IMG_CHAR, ZW))
            var i = 0
            while (i < styles.size) {
                val st = styles[i]
                var j = i + 1
                while (j < styles.size && styles[j] == st) j++
                if (st != none) {
                    addStyle(
                        SpanStyle(
                            fontWeight = if (st.bold) FontWeight.Bold else null,
                            fontStyle = if (st.italic) FontStyle.Italic else null,
                            textDecoration = if (st.underline) TextDecoration.Underline else null,
                            color = if (st.fg != 0) Color(st.fg) else Color.Unspecified,
                            background = if (st.bg != 0) Color(st.bg) else Color.Unspecified,
                            fontFamily = if (st.font.isNotEmpty()) fontResolver(st.font) else null,
                            fontSize = if (st.sz != 0) (BASE_FONT_SP * DiaryTextSize.scale(st.sz)).sp else TextUnit.Unspecified
                        ),
                        i,
                        j
                    )
                }
                i = j
            }
            // Căn lề theo đoạn (phạm vi đoạn gồm cả dấu xuống dòng ở cuối)
            var ps = 0
            while (ps < text.length) {
                val nl = text.indexOf('\n', ps)
                val pe = if (nl < 0) text.length else nl + 1
                val a = styles[ps].align
                val imgPara = imgIdx in ps until pe
                if (paraMode || a != 0 || imgPara) {
                    addStyle(
                        ParagraphStyle(
                            textAlign = diaryTextAlign(a),
                            // Dòng chứa ảnh được kéo cao bằng ảnh để chừa chỗ
                            lineHeight = if (imgPara) imageLineSp.sp else TextUnit.Unspecified,
                            // Mặc định Compose cắt phần dư của dòng đầu/cuối (Trim.Both) nên dòng ảnh bị co thành 1 hàng mỏng.
                            // Trim.None giữ nguyên toàn bộ chiều cao đã kéo để chừa đủ chỗ cho ảnh.
                            lineHeightStyle = if (imgPara) LineHeightStyle(
                                LineHeightStyle.Alignment.Center,
                                LineHeightStyle.Trim.None
                            ) else null
                        ),
                        ps,
                        pe
                    )
                }
                ps = pe
            }
        }.toAnnotatedString()
    }

    fun toRuns(): List<DiaryRun> = if (sentinelOn) emptyList() else runsOf(styles)

    private fun runsOf(list: List<CharStyle>): List<DiaryRun> {
        val out = ArrayList<DiaryRun>()
        val none = CharStyle()
        var i = 0
        while (i < list.size) {
            val st = list[i]
            var j = i + 1
            while (j < list.size && list[j] == st) j++
            if (st != none) out.add(DiaryRun(i, j, st.bold, st.italic, st.underline, st.fg, st.bg, st.sz, st.font, st.align))
            i = j
        }
        return out
    }

    /**
     * Bộ biến đổi hiển thị: vẽ chữ với các kiểu đã chọn. Vị trí con trỏ giữ nguyên (độ dài không đổi);
     * riêng đoạn trống cuối bài được thêm một ký tự rộng 0 ở phần hiển thị.
     */
    fun visualTransformation(): VisualTransformation = VisualTransformation { original ->
        val t = original.text
        val paraMode = t.isNotEmpty() && styles.size == t.length &&
            (hasAnyAlign() || (imageLineSp > 0f && t.indexOf(DIARY_IMG_CHAR) >= 0))
        val base = annotated(t, paraMode)
        if (!(paraMode && t.endsWith('\n'))) {
            TransformedText(base, OffsetMapping.Identity)
        } else {
            // Đoạn trống cuối bài (vừa bấm Enter): chưa có ký tự nào để gắn căn lề, nên thêm một ký tự
            // rộng 0 vào phần hiển thị. Con trỏ nhờ đó hiện đúng căn lề; không thuộc văn bản thật.
            val len = t.length
            val b = AnnotatedString.Builder(base)
            b.append(ZW.toString())
            b.addStyle(ParagraphStyle(textAlign = diaryTextAlign(tailAlign)), len, len + 1)
            if (typing.sz != 0) {
                b.addStyle(SpanStyle(fontSize = (BASE_FONT_SP * DiaryTextSize.scale(typing.sz)).sp), len, len + 1)
            }
            TransformedText(
                b.toAnnotatedString(),
                object : OffsetMapping {
                    override fun originalToTransformed(offset: Int): Int = offset
                    override fun transformedToOriginal(offset: Int): Int = offset.coerceAtMost(len)
                }
            )
        }
    }
}
