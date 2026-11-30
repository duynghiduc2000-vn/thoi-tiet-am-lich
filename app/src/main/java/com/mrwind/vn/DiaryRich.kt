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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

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

    val text: String get() = tfv.text

    private fun styleBefore(pos: Int): CharStyle {
        if (styles.isEmpty()) return CharStyle()
        val i = (pos - 1).coerceIn(0, styles.size - 1)
        return if (pos <= 0) styles[0] else styles[i]
    }

    fun onValueChange(nv: TextFieldValue) {
        val old = tfv.text
        var nt = nv.text
        var sel = nv.selection
        hitLimit = false
        if (nt.length > DiaryStore.MAX_CHARS) {
            var cut = DiaryStore.MAX_CHARS
            // Không cắt giữa một cặp ký tự đại diện (emoji)
            if (cut > 0 && Character.isHighSurrogate(nt[cut - 1])) cut--
            nt = nt.substring(0, cut)
            sel = TextRange(minOf(sel.start, nt.length), minOf(sel.end, nt.length))
            hitLimit = true
        }
        if (nt != old) {
            // Căn lề của đoạn bị xóa (tính trước khi sửa danh sách kiểu)
            var common = 0
            val maxCommon = minOf(old.length, nt.length)
            while (common < maxCommon && old[common] == nt[common]) common++
            val deletedAlign = if (nt.length < old.length) alignAt(old, common) else 0
            applyEdit(old, nt, sel.start)
            dirty = true
            val comp = nv.composition
            val safeComp = if (comp != null && comp.end <= nt.length) comp else null
            tfv = TextFieldValue(nt, sel, safeComp)
            if (nt.length < old.length) typing = styleBefore(sel.start)
            if (sel.collapsed) {
                // Con trỏ ở đoạn trống cuối bài: đoạn đó giữ căn lề của đoạn vừa gõ / vừa xóa
                if ((nt.isEmpty() || nt.endsWith('\n')) && sel.start == nt.length) {
                    tailAlign = when {
                        nt.length < old.length -> deletedAlign
                        nt.isNotEmpty() -> styles[nt.length - 1].align
                        else -> 0
                    }
                }
                typing = typing.copy(align = alignAt(nt, sel.start))
            }
            version++
        } else {
            val selChanged = sel != tfv.selection
            val comp = nv.composition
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
        val a = tfv.selection.min.coerceIn(0, styles.size)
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

    /**
     * Gọi khi bấm phím xóa. Bài đang rỗng mà vẫn còn căn lề giữ lại (sau khi xóa hết chữ):
     * lần xóa này mới đưa con trỏ về lề trái.
     */
    fun onDeleteKey() {
        if (tfv.text.isEmpty() && (tailAlign != 0 || typing.align != 0)) {
            tailAlign = 0
            typing = typing.copy(align = 0)
            version++
        }
    }

    /** Căn lề đang áp dụng (0 trái, 1 giữa, 2 phải, 3 đều hai lề). */
    fun currentAlign(): Int {
        val v = version // đọc để giao diện cập nhật khi kiểu đổi
        val t = tfv.text
        if (v < 0 || styles.size != t.length) return typing.align
        return if (hasSelection()) alignAt(t, tfv.selection.min) else typing.align
    }

    // ------------------------- Hiển thị / lưu trữ -------------------------

    fun annotated(text: String): AnnotatedString {
        if (styles.size != text.length) return AnnotatedString(text)
        val none = CharStyle()
        return AnnotatedString.Builder().apply {
            append(text)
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
                if (a != 0) addStyle(ParagraphStyle(textAlign = diaryTextAlign(a)), ps, pe)
                ps = pe
            }
        }.toAnnotatedString()
    }

    fun toRuns(): List<DiaryRun> {
        val out = ArrayList<DiaryRun>()
        val none = CharStyle()
        var i = 0
        while (i < styles.size) {
            val st = styles[i]
            var j = i + 1
            while (j < styles.size && styles[j] == st) j++
            if (st != none) out.add(DiaryRun(i, j, st.bold, st.italic, st.underline, st.fg, st.bg, st.sz, st.font, st.align))
            i = j
        }
        return out
    }

    /** Bộ biến đổi hiển thị: vẽ chữ với các kiểu đã chọn (không đổi độ dài nên ánh xạ vị trí là đồng nhất). */
    fun visualTransformation(): VisualTransformation = VisualTransformation { original ->
        val t = original.text
        val base = annotated(t)
        val align = tailAlign
        val padTail = (t.isEmpty() || t.endsWith('\n')) && (align == 1 || align == 2)
        if (!padTail) {
            TransformedText(base, OffsetMapping.Identity)
        } else {
            // Đoạn trống cuối bài: thêm một ký tự rộng 0 để đoạn có chỗ gắn căn lề, con trỏ nhờ đó
            // hiện ở giữa / sát phải thay vì dính lề trái. Không thuộc văn bản thật (ánh xạ vị trí giữ nguyên).
            val len = t.length
            val b = AnnotatedString.Builder(base)
            b.append("\u200B")
            b.addStyle(ParagraphStyle(textAlign = diaryTextAlign(align)), len, len + 1)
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
