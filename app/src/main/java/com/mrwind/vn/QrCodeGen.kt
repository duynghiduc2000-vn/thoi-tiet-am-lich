package com.mrwind.vn

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/**
 * Bộ tạo mã QR tối giản (chế độ byte, mức sửa lỗi M, phiên bản 1-10) - không cần thư viện ngoài.
 * Kèm hàm vẽ mã QR "Quét để tải app" vào góc dưới bên phải của mọi thẻ ảnh chia sẻ / tải về.
 */
object QrCodeGen {

    /** Liên kết tải app được mã hoá trong QR. */
    const val DOWNLOAD_URL = "https://github.com/duynghiduc2000-vn/thoi-tiet-am-lich/releases"

    // ---------------------------------------------------------------------
    //  BẢNG THÔNG SỐ (mức sửa lỗi M)
    // ---------------------------------------------------------------------

    private val EC_PER_BLOCK = intArrayOf(0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26)

    // {số khối nhóm 1, byte dữ liệu mỗi khối nhóm 1, số khối nhóm 2, byte dữ liệu mỗi khối nhóm 2}
    private val BLOCKS = arrayOf(
        intArrayOf(0, 0, 0, 0),
        intArrayOf(1, 16, 0, 0),
        intArrayOf(1, 28, 0, 0),
        intArrayOf(1, 44, 0, 0),
        intArrayOf(2, 32, 0, 0),
        intArrayOf(2, 43, 0, 0),
        intArrayOf(4, 27, 0, 0),
        intArrayOf(4, 31, 0, 0),
        intArrayOf(2, 38, 2, 39),
        intArrayOf(3, 36, 2, 37),
        intArrayOf(4, 43, 1, 44)
    )

    private val ALIGN = arrayOf(
        intArrayOf(),
        intArrayOf(),
        intArrayOf(6, 18),
        intArrayOf(6, 22),
        intArrayOf(6, 26),
        intArrayOf(6, 30),
        intArrayOf(6, 34),
        intArrayOf(6, 22, 38),
        intArrayOf(6, 24, 42),
        intArrayOf(6, 26, 46),
        intArrayOf(6, 28, 50)
    )

    // ---------------------------------------------------------------------
    //  TRƯỜNG GALOIS GF(256) + REED-SOLOMON
    // ---------------------------------------------------------------------

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    private fun gmul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    private fun rsGenerator(deg: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until deg) {
            val nxt = IntArray(poly.size + 1)
            for (j in poly.indices) {
                nxt[j] = nxt[j] xor poly[j]
                nxt[j + 1] = nxt[j + 1] xor gmul(poly[j], EXP[i])
            }
            poly = nxt
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, gen: IntArray): IntArray {
        val deg = gen.size - 1
        val rem = IntArray(deg)
        for (b in data) {
            val f = b xor rem[0]
            for (i in 0 until deg - 1) rem[i] = rem[i + 1]
            rem[deg - 1] = 0
            for (i in 0 until deg) rem[i] = rem[i] xor gmul(gen[i + 1], f)
        }
        return rem
    }

    // ---------------------------------------------------------------------
    //  MÃ HOÁ DỮ LIỆU
    // ---------------------------------------------------------------------

    private fun dataCapacity(v: Int): Int {
        val b = BLOCKS[v]
        return b[0] * b[1] + b[2] * b[3]
    }

    private fun put(bits: ArrayList<Int>, value: Int, n: Int) {
        for (i in n - 1 downTo 0) bits.add((value shr i) and 1)
    }

    /** Trả về cặp (phiên bản, dãy codeword đã xen kẽ dữ liệu + sửa lỗi). */
    private fun encodeData(text: String): Pair<Int, IntArray> {
        val data = text.toByteArray(Charsets.UTF_8)
        var v = 1
        while (v <= 10 && data.size > dataCapacity(v) - 2) v++
        require(v <= 10) { "Nội dung QR quá dài" }
        val cap = dataCapacity(v)

        val bits = ArrayList<Int>()
        put(bits, 4, 4)                 // chế độ byte (0100)
        put(bits, data.size, 8)         // độ dài (phiên bản 1-9 dùng 8 bit)
        for (b in data) put(bits, b.toInt() and 0xFF, 8)
        put(bits, 0, minOf(4, cap * 8 - bits.size))
        while (bits.size % 8 != 0) bits.add(0)

        val cw = ArrayList<Int>()
        var i = 0
        while (i < bits.size) {
            var byte = 0
            for (k in 0 until 8) byte = (byte shl 1) or bits[i + k]
            cw.add(byte)
            i += 8
        }
        var padToggle = 0
        while (cw.size < cap) {
            cw.add(if (padToggle == 0) 0xEC else 0x11)
            padToggle = padToggle xor 1
        }

        val spec = BLOCKS[v]
        val g1 = spec[0]
        val d1 = spec[1]
        val g2 = spec[2]
        val d2 = spec[3]
        val ecn = EC_PER_BLOCK[v]
        val gen = rsGenerator(ecn)

        val blocks = ArrayList<IntArray>()
        val ecs = ArrayList<IntArray>()
        var pos = 0
        for (bi in 0 until g1 + g2) {
            val n = if (bi < g1) d1 else d2
            val blk = IntArray(n) { cw[pos + it] }
            pos += n
            blocks.add(blk)
            ecs.add(rsRemainder(blk, gen))
        }

        val out = ArrayList<Int>()
        for (k in 0 until maxOf(d1, d2)) {
            for (blk in blocks) if (k < blk.size) out.add(blk[k])
        }
        for (k in 0 until ecn) {
            for (e in ecs) out.add(e[k])
        }
        return Pair(v, out.toIntArray())
    }

    // ---------------------------------------------------------------------
    //  DỰNG MA TRẬN
    // ---------------------------------------------------------------------

    private fun maskBit(m: Int, r: Int, c: Int): Boolean = when (m) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (r / 2 + c / 3) % 2 == 0
        5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
        else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
    }

    private fun makeMatrix(v: Int, codewords: IntArray, mask: Int): Array<BooleanArray> {
        val n = 17 + 4 * v
        val m = Array(n) { BooleanArray(n) }
        val f = Array(n) { BooleanArray(n) }   // true = ô thuộc hoa văn chức năng

        fun setf(r: Int, c: Int, value: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                m[r][c] = value
                f[r][c] = true
            }
        }

        // 3 ô định vị + đường phân cách
        val corners = arrayOf(intArrayOf(0, 0), intArrayOf(0, n - 7), intArrayOf(n - 7, 0))
        for (cn in corners) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = cn[0] + dr
                    val c = cn[1] + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val inside = dr in 0..6 && dc in 0..6
                    val dark = inside && (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4))
                    setf(r, c, dark)
                }
            }
        }
        // đường timing
        for (i in 8 until n - 8) {
            setf(6, i, i % 2 == 0)
            setf(i, 6, i % 2 == 0)
        }
        // ô căn chỉnh
        val al = ALIGN[v]
        for (i in al.indices) {
            for (j in al.indices) {
                if ((i == 0 && j == 0) || (i == 0 && j == al.size - 1) || (i == al.size - 1 && j == 0)) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        setf(al[i] + dr, al[j] + dc, maxOf(Math.abs(dr), Math.abs(dc)) != 1)
                    }
                }
            }
        }
        // giữ chỗ vùng thông tin định dạng
        for (i in 0..8) {
            if (!f[8][i]) setf(8, i, false)
            if (!f[i][8]) setf(i, 8, false)
        }
        for (i in 0..7) {
            setf(8, n - 1 - i, false)
            setf(n - 1 - i, 8, false)
        }
        setf(n - 8, 8, true)   // ô tối cố định

        // thông tin phiên bản (từ phiên bản 7)
        if (v >= 7) {
            var rem = v
            for (k in 0 until 12) rem = (rem shl 1) xor ((rem shr 11) * 0x1F25)
            val vbits = (v shl 12) or rem
            for (i in 0 until 18) {
                val bit = ((vbits shr i) and 1) == 1
                val a = n - 11 + i % 3
                val b = i / 3
                setf(b, a, bit)
                setf(a, b, bit)
            }
        }

        // đặt dữ liệu theo đường zig-zag
        val total = codewords.size * 8
        var idx = 0
        var right = n - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right = 5
            for (k in 0 until n) {
                val r = if (upward) n - 1 - k else k
                for (dc in 0..1) {
                    val c = right - dc
                    if (f[r][c]) continue
                    var bit = false
                    if (idx < total) {
                        bit = ((codewords[idx / 8] shr (7 - idx % 8)) and 1) == 1
                    }
                    idx++
                    if (maskBit(mask, r, c)) bit = !bit
                    m[r][c] = bit
                }
            }
            upward = !upward
            right -= 2
        }

        // thông tin định dạng (mức sửa lỗi M = 00)
        val fmt = mask   // (00 shl 3) or mask
        var rem = fmt
        for (k in 0 until 10) rem = (rem shl 1) xor ((rem shr 9) * 0x537)
        val fbits = ((fmt shl 10) or rem) xor 0x5412
        fun gb(i: Int): Boolean = ((fbits shr i) and 1) == 1
        for (i in 0..5) m[i][8] = gb(i)
        m[7][8] = gb(6)
        m[8][8] = gb(7)
        m[8][7] = gb(8)
        for (i in 9..14) m[8][14 - i] = gb(i)
        for (i in 0..7) m[8][n - 1 - i] = gb(i)
        for (i in 8..14) m[n - 15 + i][8] = gb(i)
        m[n - 8][8] = true
        return m
    }

    /** Điểm phạt để chọn mặt nạ đẹp nhất (càng thấp càng tốt). */
    private fun penalty(m: Array<BooleanArray>): Int {
        val n = m.size
        var p = 0

        // Quy tắc 1 (chuỗi ô cùng màu) + quy tắc 3 (mẫu giống ô định vị), theo hàng rồi theo cột
        for (pass in 0..1) {
            for (a in 0 until n) {
                var run = 1
                for (b in 1 until n) {
                    val cur = if (pass == 0) m[a][b] else m[b][a]
                    val prev = if (pass == 0) m[a][b - 1] else m[b - 1][a]
                    if (cur == prev) {
                        run++
                        if (run == 5) p += 3 else if (run > 5) p += 1
                    } else {
                        run = 1
                    }
                }
                for (b in 0..n - 11) {
                    var hit1 = true
                    var hit2 = true
                    val pat1 = intArrayOf(1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0)
                    val pat2 = intArrayOf(0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1)
                    for (k in 0 until 11) {
                        val cell = if (pass == 0) m[a][b + k] else m[b + k][a]
                        val bit = if (cell) 1 else 0
                        if (bit != pat1[k]) hit1 = false
                        if (bit != pat2[k]) hit2 = false
                    }
                    if (hit1) p += 40
                    if (hit2) p += 40
                }
            }
        }
        // Quy tắc 2 (khối 2x2 cùng màu)
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                if (m[r][c] == m[r][c + 1] && m[r][c] == m[r + 1][c] && m[r][c] == m[r + 1][c + 1]) p += 3
            }
        }
        // Quy tắc 4 (cân bằng ô tối / sáng)
        var dark = 0
        for (r in 0 until n) for (c in 0 until n) if (m[r][c]) dark++
        val k = Math.abs(dark * 20 - n * n * 10) / (n * n)
        p += k * 10
        return p
    }

    /** Tạo ma trận QR (true = ô tối) cho [text]. Ném lỗi nếu nội dung dài quá phiên bản 10. */
    fun encode(text: String): Array<BooleanArray> {
        val (v, cw) = encodeData(text)
        var best: Array<BooleanArray>? = null
        var bestScore = Int.MAX_VALUE
        for (mask in 0..7) {
            val mat = makeMatrix(v, cw, mask)
            val score = penalty(mat)
            if (score < bestScore) {
                bestScore = score
                best = mat
            }
        }
        return best!!
    }

    // ---------------------------------------------------------------------
    //  VẼ QR VÀO GÓC DƯỚI BÊN PHẢI CỦA THẺ
    // ---------------------------------------------------------------------

    private val qrMatrix: Array<BooleanArray>? by lazy {
        try {
            encode(DOWNLOAD_URL)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Vẽ khung trắng bo góc chứa mã QR tải app + dòng "Quét để tải app" ở góc dưới bên phải.
     * Khung rộng ~172px, cao ~190px, cách mép phải 40px và mép dưới 36px (thẻ 1080x1350).
     * Nội dung thẻ cần kết thúc phía trên y = [canvasH] - 36 - 190 - ~14 để không bị đè.
     */
    /**
     * @param scale 1f = kích thước chuẩn (ô QR 4px). Thẻ có nhiều nội dung có thể truyền 0.75f
     * (ô QR 3px, vẫn quét được) để chừa thêm chỗ cho nội dung.
     */
    fun drawDownloadQr(canvas: Canvas, canvasW: Int, canvasH: Int, scale: Float = 1f) {
        val matrix = qrMatrix ?: return
        val n = matrix.size
        val module = 4f * scale
        val qrSize = n * module
        val pad = 12f * scale
        val captionArea = 30f * scale
        val panelW = qrSize + pad * 2
        val panelH = pad + qrSize + captionArea

        val left = canvasW - 40f - panelW
        val top = canvasH - 36f - panelH
        val panel = RectF(left, top, left + panelW, top + panelH)

        // khung trắng + viền mờ nhẹ
        canvas.drawRoundRect(
            panel, 20f * scale, 20f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            panel, 20f * scale, 20f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                alpha = 35
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
        )

        // các ô tối của QR (tắt khử răng cưa để mép ô sắc nét, dễ quét)
        val qrLeft = left + pad
        val qrTop = top + pad
        val path = Path()
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    val x = qrLeft + c * module
                    val y = qrTop + r * module
                    path.addRect(x, y, x + module, y + module, Path.Direction.CW)
                }
            }
        }
        canvas.drawPath(
            path,
            Paint().apply {
                isAntiAlias = false
                color = 0xFF111111.toInt()
                style = Paint.Style.FILL
            }
        )

        // dòng chú thích dưới QR
        val caption = "Quét để tải app"
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3A3A3A.toInt()
            textSize = 20f * scale
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val minCaptionSize = 12f * scale
        while (tp.measureText(caption) > panelW - 16f * scale && tp.textSize > minCaptionSize) tp.textSize -= 1f
        canvas.drawText(caption, left + panelW / 2f, qrTop + qrSize + 21f * scale, tp)
    }
}
