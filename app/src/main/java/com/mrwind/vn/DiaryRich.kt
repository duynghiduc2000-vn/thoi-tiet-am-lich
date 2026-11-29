package com.mrwind.vn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

/** Kiểu của một ký tự. fg / bg = 0 nghĩa là mặc định. */
data class CharStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fg: Int = 0,
    val bg: Int = 0
)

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

    /** Kiểu áp dụng cho chữ sắp gõ. */
    var typing by mutableStateOf(CharStyle())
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
                styles[i] = CharStyle(r.bold, r.italic, r.underline, r.fg, r.bg)
            }
        }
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
            applyEdit(old, nt, sel.start)
            dirty = true
            val comp = nv.composition
            val safeComp = if (comp != null && comp.end <= nt.length) comp else null
            tfv = TextFieldValue(nt, sel, safeComp)
            if (nt.length < old.length) typing = styleBefore(sel.start)
            version++
        } else {
            val selChanged = sel != tfv.selection
            val comp = nv.composition
            val safeComp = if (comp != null && comp.end <= nt.length) comp else null
            tfv = TextFieldValue(nt, sel, safeComp)
            if (selChanged && sel.collapsed) typing = styleBefore(sel.start)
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
                            background = if (st.bg != 0) Color(st.bg) else Color.Unspecified
                        ),
                        i,
                        j
                    )
                }
                i = j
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
            if (st != none) out.add(DiaryRun(i, j, st.bold, st.italic, st.underline, st.fg, st.bg))
            i = j
        }
        return out
    }

    /** Bộ biến đổi hiển thị: vẽ chữ với các kiểu đã chọn (không đổi độ dài nên ánh xạ vị trí là đồng nhất). */
    fun visualTransformation(): VisualTransformation = VisualTransformation { original ->
        TransformedText(annotated(original.text), OffsetMapping.Identity)
    }
}
