package com.mrwind.vn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.PorterDuffXfermode
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bản đồ Việt Nam cho widget kiểu "Việt Nam".
 *
 * Widget không vẽ được đường vẽ tự do bằng View thường, nên bản đồ được vẽ bằng Canvas thành MỘT ảnh (Bitmap)
 * rồi đưa vào ImageView của layout (VietnamRenderer lo việc đó), giống cách WindowScene làm cho kiểu "Cửa sổ".
 * Không dùng thư viện ngoài, không cần mạng: dữ liệu đọc từ assets hoặc từ bảng dự phòng ngay trong file này.
 *
 * NGUỒN DỮ LIỆU
 *   1) assets/vietnam.geojson (nếu có): đọc Polygon / MultiPolygon / Point / MultiPoint, kể cả lồng trong
 *      Feature / FeatureCollection / GeometryCollection. Tự phân loại theo TỌA ĐỘ: vùng quanh Hoàng Sa và Trường Sa
 *      được vẽ thành chấm đảo (có khung nét đứt + nhãn), phần còn lại vẽ là đất liền / đảo lớn.
 *   2) Không có file hoặc file lỗi => dùng bảng đơn giản hóa bên dưới (đường bờ thô, đủ nhận dạng ở cỡ widget).
 *
 * PHÉP CHIẾU equirectangular:  x = (lon - 102) * s * cos(15°),  y = (24 - lat) * s.
 * Muốn đổi kích thước ảnh: sửa W / H. Muốn đổi vùng nhìn thấy: sửa LAT_MIN (cạnh dưới), LON0 / LAT0 (góc trên trái).
 */
object VietnamMap {

    // Kích thước ảnh (px). Hẹp vừa đủ ôm khung Trường Sa (ít khoảng trống bên phải) để bản đồ hiển thị to hơn trong widget 4x3. Tăng = nét hơn nhưng nặng hơn.
    private const val W = 448
    private const val H = 620
    private const val PAD = 14f

    private const val LON0 = 102.0
    private const val LAT0 = 24.0
    private const val LAT_MIN = 6.2
    private val COS15 = cos(Math.toRadians(15.0))
    private val S: Double = (H - 2 * PAD) / (LAT0 - LAT_MIN)
    private val LON_MAX: Double = LON0 + (W - 2 * PAD) / (S * COS15)

    private fun px(lon: Double): Float = (PAD + (lon - LON0) * S * COS15).toFloat()
    private fun py(lat: Double): Float = (PAD + (LAT0 - lat) * S).toFloat()

    // Khung nét đứt của hai quần đảo: lon1, lat1 (trên trái), lon2, lat2 (dưới phải)
    private val HS_FRAME = doubleArrayOf(111.15, 17.05, 112.95, 15.95)
    private val TS_FRAME = doubleArrayOf(111.30, 11.90, 115.00, 6.90)

    // ---------------------------------------------------------------------------------------------
    // Ảnh bóng đất liền (res/drawable-nodpi/vietnam_map_white.png): trắng + alpha, vẽ nhuộm theo màu cần.
    // Ảnh gốc là bản đồ phẳng (kinh vĩ tuyến cách đều); căn chỉnh bằng 3 mốc: mũi Lũng Cú (đỉnh ảnh, 105,32°Đ 23,39°B),
    // mũi Cà Mau (đáy, 104,83°Đ 8,59°B), mũi Đại Lãnh (mép phải, 109,46°Đ 12,88°B) => ~58,7 px/° kinh, ~59,9 px/° vĩ.
    // Nhờ vậy chấm định vị, Hoàng Sa, Trường Sa vẫn đúng chỗ trên cùng một phép chiếu. Thiếu ảnh => vẽ bằng bảng đa giác dự phòng.
    // ---------------------------------------------------------------------------------------------
    private const val IMG_LON_REF = 104.83   // kinh độ của cột ảnh IMG_X_REF (mũi Cà Mau)
    private const val IMG_X_REF = 154.0
    private const val IMG_KX = 58.7          // px ảnh trên 1° kinh độ
    private const val IMG_LAT_TOP = 23.39    // vĩ độ của hàng ảnh đầu tiên (Lũng Cú)
    private const val IMG_KY = 59.9          // px ảnh trên 1° vĩ độ

    @Volatile private var landBmp: Bitmap? = null
    @Volatile private var landTried = false

    private fun landBitmap(context: Context): Bitmap? {
        if (landTried) return landBmp
        synchronized(this) {
            if (!landTried) {
                landBmp = try {
                    val o = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(context.resources, R.drawable.vietnam_map_white, o)
                } catch (_: Throwable) {
                    null
                }
                landTried = true
            }
        }
        return landBmp
    }

    // ---------------------------------------------------------------------------------------------
    // Dữ liệu
    // ---------------------------------------------------------------------------------------------

    private class Geo(
        val rings: List<DoubleArray>,   // đa giác tô màu: lon, lat, lon, lat...
        val hs: List<DoubleArray>,      // chấm đảo Hoàng Sa: [lon, lat]
        val ts: List<DoubleArray>,      // chấm đảo Trường Sa
        val other: List<DoubleArray>    // đảo lẻ khác (Lý Sơn, Bạch Long Vĩ...)
    )

    private class Builder {
        val rings = ArrayList<DoubleArray>()
        val hs = ArrayList<DoubleArray>()
        val ts = ArrayList<DoubleArray>()
        val other = ArrayList<DoubleArray>()

        fun inHs(lon: Double, lat: Double) = lon in 110.5..113.5 && lat in 15.5..17.5
        fun inTs(lon: Double, lat: Double) = lon in 111.0..118.5 && lat in 5.5..12.5

        fun point(lon: Double, lat: Double) {
            val p = doubleArrayOf(lon, lat)
            when {
                inHs(lon, lat) -> hs.add(p)
                inTs(lon, lat) -> ts.add(p)
                else -> other.add(p)
            }
        }

        /** Đa giác nằm trong vùng quần đảo => thu thành một chấm đảo ở tâm; còn lại là đất liền / đảo lớn. */
        fun ring(r: DoubleArray) {
            if (r.size < 6) return
            var cx = 0.0; var cy = 0.0; var n = 0
            var i = 0
            while (i + 1 < r.size) { cx += r[i]; cy += r[i + 1]; n++; i += 2 }
            cx /= n; cy /= n
            if (inHs(cx, cy) || inTs(cx, cy)) point(cx, cy) else rings.add(r)
        }
    }

    @Volatile private var cached: Geo? = null

    private fun geo(context: Context): Geo = cached ?: synchronized(this) {
        cached ?: (loadAsset(context) ?: embedded()).also { cached = it }
    }

    private fun loadAsset(context: Context): Geo? = try {
        val text = context.assets.open("vietnam.geojson").bufferedReader().use { it.readText() }
        val b = Builder()
        collect(JSONObject(text), b)
        if (b.rings.isEmpty()) null else Geo(b.rings, b.hs, b.ts, b.other)
    } catch (_: Throwable) {
        null
    }

    private fun collect(o: JSONObject, b: Builder) {
        when (o.optString("type")) {
            "FeatureCollection" -> o.optJSONArray("features")?.let { a ->
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { collect(it, b) }
            }
            "Feature" -> o.optJSONObject("geometry")?.let { collect(it, b) }
            "GeometryCollection" -> o.optJSONArray("geometries")?.let { a ->
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { collect(it, b) }
            }
            "Point" -> addPoint(o.optJSONArray("coordinates"), b)
            "MultiPoint" -> o.optJSONArray("coordinates")?.let { a ->
                for (i in 0 until a.length()) addPoint(a.optJSONArray(i), b)
            }
            "Polygon" -> o.optJSONArray("coordinates")?.let { addRing(it.optJSONArray(0), b) }
            "MultiPolygon" -> o.optJSONArray("coordinates")?.let { a ->
                for (i in 0 until a.length()) addRing(a.optJSONArray(i)?.optJSONArray(0), b)
            }
        }
    }

    private fun addPoint(c: JSONArray?, b: Builder) {
        if (c == null || c.length() < 2) return
        b.point(c.optDouble(0), c.optDouble(1))
    }

    private fun addRing(ring: JSONArray?, b: Builder) {
        if (ring == null) return
        val out = DoubleArray(ring.length() * 2)
        var n = 0
        for (i in 0 until ring.length()) {
            val p = ring.optJSONArray(i) ?: continue
            if (p.length() < 2) continue
            out[n++] = p.optDouble(0); out[n++] = p.optDouble(1)
        }
        b.ring(out.copyOf(n))
    }

    // Bảng dự phòng (đơn giản hóa): lon, lat, lon, lat...
    private val MAINLAND = doubleArrayOf(
        102.15, 22.4, 102.4, 22.75, 102.65, 22.6, 102.95, 22.48, 103.3, 22.78, 103.6, 22.7,
        103.95, 22.5, 104.3, 22.8, 104.65, 23.1, 104.9, 23.15, 105.3, 23.38, 105.6, 23.1,
        105.95, 22.95, 106.45, 22.9, 106.7, 22.8, 107.0, 22.82, 107.35, 22.95, 107.7, 22.82,
        108.0, 22.45, 108.05, 21.95, 108.03, 21.53, 107.8, 21.5, 107.5, 21.42, 107.35, 21.2,
        107.15, 20.98, 106.9, 20.82, 106.78, 20.65, 106.58, 20.52, 106.52, 20.3, 106.28, 20.12,
        106.08, 19.95, 105.93, 19.65, 105.75, 19.3, 105.72, 18.95, 105.9, 18.6, 106.2, 18.2,
        106.45, 17.85, 106.6, 17.5, 107.0, 17.1, 107.25, 16.85, 107.7, 16.5, 108.0, 16.22,
        108.2, 16.08, 108.4, 15.85, 108.75, 15.4, 108.9, 15.1, 109.1, 14.65, 109.22, 14.1,
        109.3, 13.55, 109.3, 13.05, 109.22, 12.65, 109.25, 12.3, 109.2, 11.95, 109.15, 11.6,
        108.95, 11.3, 108.6, 11.1, 108.1, 10.9, 107.75, 10.65, 107.08, 10.33, 106.95, 10.38,
        106.85, 10.25, 106.7, 10.15, 106.55, 9.85, 106.35, 9.6, 106.05, 9.4, 105.75, 9.1,
        105.4, 8.8, 105.0, 8.6, 104.83, 8.59, 104.8, 8.85, 104.82, 9.25, 104.9, 9.7,
        105.05, 10.0, 104.8, 10.2, 104.5, 10.38, 104.6, 10.5, 104.85, 10.6, 105.05, 10.85,
        105.35, 10.95, 105.65, 11.15, 105.85, 11.48, 106.0, 11.7, 106.25, 11.78, 106.45, 11.7,
        106.7, 11.95, 106.95, 12.15, 107.25, 12.3, 107.55, 12.25, 107.6, 12.75, 107.5, 13.4,
        107.55, 13.85, 107.55, 14.4, 107.5, 14.7, 107.35, 15.05, 107.2, 15.4, 107.4, 15.85,
        107.2, 16.2, 106.95, 16.35, 106.6, 16.6, 106.7, 16.95, 106.55, 17.15, 106.25, 17.3,
        105.85, 17.65, 105.45, 18.0, 105.15, 18.35, 105.0, 18.7, 104.55, 18.95, 104.2, 19.1,
        103.9, 19.3, 104.1, 19.55, 104.4, 19.85, 104.55, 20.2, 104.0, 20.45, 103.75, 20.65,
        103.55, 20.9, 103.2, 21.2, 102.85, 21.45, 102.5, 21.9
    )
    private val PHU_QUOC = doubleArrayOf(
        103.88, 10.4, 104.02, 10.36, 104.06, 10.18, 104.0, 9.98, 103.93, 9.95, 103.84, 10.12,
        103.84, 10.3
    )
    private val CON_DAO = doubleArrayOf(
        106.55, 8.7, 106.65, 8.74, 106.72, 8.68, 106.62, 8.63
    )
    private val CAT_BA = doubleArrayOf(
        106.95, 20.82, 107.05, 20.8, 107.05, 20.72, 106.95, 20.74
    )
    private val ISLAND_DOTS = doubleArrayOf(
        109.12, 15.38, 108.52, 15.95, 107.72, 20.13, 107.34, 17.16, 108.93, 10.52, 103.47, 9.28,
        104.85, 8.43, 107.77, 20.98, 104.35, 9.7, 107.55, 21.05
    )
    private val HOANG_SA = doubleArrayOf(
        111.6, 16.53, 111.69, 16.47, 111.78, 16.53, 111.92, 16.45, 112.02, 16.39, 111.38, 16.5,
        111.58, 16.3, 111.72, 16.2, 111.85, 16.18, 112.33, 16.83, 112.55, 16.7, 112.73, 16.67
    )
    private val TRUONG_SA = doubleArrayOf(
        114.33, 11.43, 114.28, 11.05, 114.45, 10.73, 114.37, 10.18, 114.33, 9.9, 114.62, 9.68,
        114.15, 9.5, 113.95, 9.15, 113.7, 8.95, 113.5, 8.7, 113.25, 8.5, 113.05, 8.35,
        112.85, 8.6, 112.65, 8.9, 112.45, 8.65, 112.2, 8.85, 112.0, 8.55, 111.85, 8.3,
        111.75, 8.75, 112.3, 8.4, 113.2, 8.25, 113.55, 8.1, 113.9, 8.3, 114.15, 8.55,
        114.4, 8.85, 114.55, 9.2, 114.2, 10.45, 113.85, 10.6, 114.0, 10.95, 113.7, 11.2,
        113.3, 7.7, 112.7, 7.6, 112.9, 7.95, 113.95, 7.85
    )

    private fun pairs(a: DoubleArray): List<DoubleArray> =
        (0 until a.size / 2).map { doubleArrayOf(a[it * 2], a[it * 2 + 1]) }

    private fun embedded() = Geo(
        rings = listOf(MAINLAND, PHU_QUOC, CON_DAO, CAT_BA),
        hs = pairs(HOANG_SA),
        ts = pairs(TRUONG_SA),
        other = pairs(ISLAND_DOTS)
    )

    // ---------------------------------------------------------------------------------------------
    // Vẽ
    // ---------------------------------------------------------------------------------------------

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    /** Đường dẫn của một đa giác, bỏ bớt điểm sát nhau (< 0,8 px) cho nhẹ khi file geojson nhiều điểm. */
    private fun ringPath(r: DoubleArray): Path? {
        val p = Path()
        var lx = 0f; var ly = 0f; var n = 0
        var i = 0
        while (i + 1 < r.size) {
            val x = px(r[i]); val y = py(r[i + 1])
            i += 2
            if (n == 0) {
                p.moveTo(x, y); lx = x; ly = y; n++
            } else if (abs(x - lx) + abs(y - ly) >= 0.8f) {
                p.lineTo(x, y); lx = x; ly = y; n++
            }
        }
        if (n < 3) return null
        p.close()
        return p
    }

    private val HCM_REGEX = Regex(
        "(thành phố|thanh pho|tp\\.?)?\\s*h[oồ]\\s*ch[ií]\\s*minh(\\s*city)?",
        RegexOption.IGNORE_CASE
    )

    /** Mọi cách ghi "Thành phố Hồ Chí Minh" / "TP. Hồ Chí Minh" / "Ho Chi Minh City" -> "TP. HCM" (dùng cho widget). */
    fun normalizeHcm(raw: String): String = HCM_REGEX.replace(raw) { "TP. HCM" }

    /**
     * Rút gọn tên phường/xã cho widget:
     * "Phường Đông Hưng Thuận" -> "P. Đông Hưng Thuận"; "Xã Nghị Đức" -> "X. Nghị Đức".
     * Chỉ xử lý tiền tố ở đầu chuỗi nên "Thị xã Sa Pa" không bị ảnh hưởng.
     */
    fun abbreviateWard(raw: String): String =
        raw.replace(Regex("^phường\\s+", RegexOption.IGNORE_CASE), "P. ")
            .replace(Regex("^xã\\s+", RegexOption.IGNORE_CASE), "X. ")

    /** Rút gọn địa danh: "Thành phố Hồ Chí Minh" -> "TP. Hồ Chí Minh", "Thị xã Sa Pa" -> "TX. Sa Pa". Dùng chung cho cả hai kiểu Việt Nam. */
    fun shortenPlace(raw: String): String = abbreviateWard(normalizeHcm(raw).trim())
        .replace(Regex("^(thành phố|tp\\.?)\\s+", RegexOption.IGNORE_CASE), "TP. ")
        .replace(Regex("^(thị xã|tx\\.?)\\s+", RegexOption.IGNORE_CASE), "TX. ")

    /** Tọa độ hợp lệ nằm trong vùng bản đồ thì mới vẽ chấm định vị (ở nước ngoài hoặc chưa có vị trí thì bỏ qua). */
    fun isOnMap(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null || lat.isNaN() || lon.isNaN()) return false
        if (lat == 0.0 && lon == 0.0) return false
        return lat in LAT_MIN..24.5 && lon in 101.5..LON_MAX
    }

    /**
     * @param accent   màu chủ đề (mặc định app: #F08A68)
     * @param lat,lon  vị trí hiện tại (từ cache thời tiết, không cần mạng); null / ngoài bản đồ => không vẽ chấm
     * @param name     nhãn trên chấm định vị
     * @param darkText true khi widget Trong suốt + Chữ tối (nét vẽ và nhãn đổi sang tông tối cho nền sáng)
     * @param labelScale phóng nhãn địa danh + chấm định vị (1.0 = cỡ cũ). Dùng khi bản đồ hiển thị nhỏ nên nhãn bị bé (Trống đồng 2).
     */
    fun render(
        context: Context, accent: Int, lat: Double?, lon: Double?, name: String, darkText: Boolean,
        labelScale: Float = 1f,
        textColor: Int? = null // đổi màu mọi chữ trên bản đồ; null = như cũ
    ): Bitmap {
        val g = geo(context)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val ink = if (darkText) 0xFF3A2A24.toInt() else 0xFFFFD9C8.toInt()

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f; color = withAlpha(ink, 0x26)
            pathEffect = DashPathEffect(floatArrayOf(7f, 7f), 0f)
        }

        // Lưới kinh vĩ mờ nét đứt (vĩ tuyến 20/15/10, kinh tuyến 105/110)
        for (lonL in doubleArrayOf(105.0, 110.0)) c.drawLine(px(lonL), py(23.0), px(lonL), py(7.5), line)
        for (latL in doubleArrayOf(20.0, 15.0, 10.0)) c.drawLine(px(103.0), py(latL), px(LON_MAX - 0.4), py(latL), line)

        // Đất liền: màu TRẮNG (chữ tối trên nền sáng thì nâu sẫm). Ưu tiên ảnh bóng; thiếu ảnh thì vẽ đa giác.
        val landColor = if (darkText) 0xFF3A2A24.toInt() else Color.WHITE
        val small = ArrayList<FloatArray>() // đa giác quá nhỏ => vẽ thành chấm
        val img = landBitmap(context)
        if (img != null) {
            val m = Matrix().apply {
                postScale((S * COS15 / IMG_KX).toFloat(), (S / IMG_KY).toFloat())
                postTranslate(
                    (PAD + (IMG_LON_REF - IMG_X_REF / IMG_KX - LON0) * S * COS15).toFloat(),
                    (PAD + (LAT0 - IMG_LAT_TOP) * S).toFloat()
                )
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(withAlpha(landColor, 0xF2), PorterDuff.Mode.SRC_IN)
            }
            c.drawBitmap(img, m, p)
        } else {
            val land = Path()
            val tmp = RectF()
            for (r in g.rings) {
                val p = ringPath(r) ?: continue
                p.computeBounds(tmp, true)
                if (tmp.width() < 4f && tmp.height() < 4f) small.add(floatArrayOf(tmp.centerX(), tmp.centerY()))
                else land.addPath(p)
            }
            c.drawPath(land, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL; color = withAlpha(landColor, 0xF2)
            })
        }

        // Chấm đảo: đảo lẻ ven bờ, Hoàng Sa, Trường Sa
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = withAlpha(landColor, 0xF0) }
        for (p in g.other) c.drawCircle(px(p[0]), py(p[1]), 3.6f, dot)
        for (p in small) c.drawCircle(p[0], p[1], 3.2f, dot)
        for (p in g.hs) c.drawCircle(px(p[0]), py(p[1]), 3.3f, dot)
        for (p in g.ts) c.drawCircle(px(p[0]), py(p[1]), 3.3f, dot)

        // Ngôi sao đỏ ở Thủ đô Hà Nội (21,03°B 105,85°Đ), không nhãn. Muốn đổi cỡ: sửa 13f.
        drawStar(c, px(105.85), py(21.03), 13f)

        // Chấm đỏ ở TP. Hồ Chí Minh (10,78°B 106,70°Đ), không nhãn. Muốn đổi cỡ: sửa 7f.
        val hcmX = px(106.70); val hcmY = py(10.78)
        c.drawCircle(hcmX, hcmY, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFDA251D.toInt() })
        c.drawCircle(hcmX, hcmY, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f; color = Color.WHITE
        })

        // Nhãn tên hai quần đảo (không vẽ khung; hsRect / tsRect chỉ dùng để đặt nhãn)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor ?: withAlpha(ink, 0xE0); textSize = 23f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val hsRect = RectF(px(HS_FRAME[0]), py(HS_FRAME[1]), px(HS_FRAME[2]), py(HS_FRAME[3]))
        val tsRect = RectF(px(TS_FRAME[0]), py(TS_FRAME[1]), px(TS_FRAME[2]), py(TS_FRAME[3]))
        val hsLabelY = hsRect.top - 10f
        val tsLabelY = tsRect.bottom + 24f
        fun drawLabel(t: String, cx: Float, y: Float) {
            val half = label.measureText(t) / 2f
            c.drawText(t, min(max(cx, half + 4f), W - 4f - half), y, label)
        }
        drawLabel("Q.đ Hoàng Sa", hsRect.centerX(), hsLabelY)
        drawLabel("Q.đ Trường Sa", tsRect.centerX(), tsLabelY)

        // Vùng đã có chữ / khung: nhãn địa điểm tránh đè lên
        val reserved = listOf(
            RectF(hsRect.centerX() - 90f, hsLabelY - 26f, hsRect.centerX() + 90f, hsRect.bottom),
            RectF(tsRect.left, tsRect.top, tsRect.right, tsLabelY + 8f),
            // Ngôi sao Hà Nội: nhãn địa điểm không đè lên
            RectF(px(105.85) - 15f, py(21.03) - 15f, px(105.85) + 15f, py(21.03) + 15f),
            // Chấm TP. Hồ Chí Minh
            RectF(hcmX - 9f, hcmY - 9f, hcmX + 9f, hcmY + 9f)
        )

        // Chấm định vị
        if (isOnMap(lat, lon)) drawMarker(c, px(lon!!), py(lat!!), name, accent, darkText, reserved, labelScale, textColor)
        return bmp
    }

    /** Vị trí chấm định vị trên ảnh [render], tính theo tỉ lệ 0..1 của chiều ngang / dọc. */
    fun markerFraction(lat: Double, lon: Double): android.graphics.PointF =
        android.graphics.PointF(px(lon) / W, py(lat) / H)

    /** Khung chữ "Q.đ Hoàng Sa" trên ảnh [render] (tỉ lệ 0..1), để đường nối bên ngoài né ra. */
    fun hoangSaLabelFraction(): RectF {
        val label = Paint().apply {
            textSize = 23f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val half = label.measureText("Q.đ Hoàng Sa") / 2f
        val cx = min(max((px(HS_FRAME[0]) + px(HS_FRAME[2])) / 2f, half + 4f), W - 4f - half)
        val base = py(HS_FRAME[1]) - 10f
        return RectF((cx - half) / W, (base - 22f) / H, (cx + half) / W, (base + 6f) / H)
    }

    /** Sao năm cánh, một đỉnh hướng lên, tô đỏ (#DA251D) kèm viền trắng mỏng cho nổi trên đất liền trắng. */
    private fun drawStar(c: Canvas, cx: Float, cy: Float, outer: Float) {
        val inner = outer * 0.382f
        val star = Path()
        for (i in 0 until 10) {
            val ang = Math.toRadians(-90.0 + i * 36.0)
            val r = if (i % 2 == 0) outer else inner
            val x = cx + (r * Math.cos(ang)).toFloat()
            val y = cy + (r * Math.sin(ang)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        c.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.WHITE; strokeJoin = Paint.Join.ROUND
        })
        c.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFFDA251D.toInt() })
    }

    private fun drawMarker(
        c: Canvas, x: Float, y: Float, rawName: String, accent: Int, darkText: Boolean, reserved: List<RectF>,
        k: Float = 1f, textColor: Int? = null
    ) {
        // Vòng sáng bán trong suốt (hai lớp, tỏa mềm)
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                x, y, 34f * k, intArrayOf(withAlpha(accent, 0x80), withAlpha(accent, 0x40), withAlpha(accent, 0x00)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(x, y, 34f * k, halo)

        // Nhãn tên địa điểm: bo tròn, nền kính, viền màu chủ đề
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor ?: if (darkText) 0xFF1C1B1F.toInt() else Color.WHITE
            textSize = 27f * k; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        var name = shortenPlace(rawName)
        while (name.length > 3 && text.measureText(name) > 230f * k) name = name.dropLast(2).trimEnd() + "…"
        val padX = 18f * k; val padY = 11f * k
        val pw = text.measureText(name) + padX * 2
        val fm = text.fontMetrics
        val ph = (fm.descent - fm.ascent) + padY * 2

        if (name.isNotEmpty()) {
            // Thử lần lượt: phải-trên, phải-dưới, trái-trên, trái-dưới; chọn chỗ nằm gọn trong ảnh và không đè khung đảo
            val gap = 34f * k
            val candidates = listOf(
                RectF(x + gap, y - gap - ph, x + gap + pw, y - gap),
                RectF(x + gap, y + gap, x + gap + pw, y + gap + ph),
                RectF(x - gap - pw, y - gap - ph, x - gap, y - gap),
                RectF(x - gap - pw, y + gap, x - gap, y + gap + ph)
            )
            val inside = RectF(4f, 4f, W - 4f, H - 4f)
            val pill = candidates.firstOrNull { r ->
                r.left >= inside.left && r.right <= inside.right && r.top >= inside.top && r.bottom <= inside.bottom &&
                    reserved.none { RectF.intersects(it, r) }
            } ?: candidates[0].also { r ->
                // Không chỗ nào hoàn hảo: kẹp vào trong ảnh
                val dx = if (r.right > inside.right) inside.right - r.right else if (r.left < inside.left) inside.left - r.left else 0f
                val dy = if (r.top < inside.top) inside.top - r.top else if (r.bottom > inside.bottom) inside.bottom - r.bottom else 0f
                r.offset(dx, dy)
            }

            // Đường nối từ chấm tới điểm gần nhất trên nhãn
            val nx = max(pill.left, min(x, pill.right))
            val ny = max(pill.top, min(y, pill.bottom))
            val lead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3f * k; color = withAlpha(accent, 0xD0); strokeCap = Paint.Cap.ROUND
            }
            c.drawLine(x, y, nx, ny, lead)

            // Nhãn kiểu liquid glass (mô phỏng bằng gradient). Trong hơn: giảm 0x99 / 0xB3; chữ rõ hơn: tăng lên.
            val rad = ph / 2f
            fun fill(r: RectF, x1: Float, y1: Float, from: Int, to: Int) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(r.left, r.top, x1, y1, from, to, Shader.TileMode.CLAMP)
                }
                val corner = r.height() / 2f
                c.drawRoundRect(r, corner, corner, p)
            }

            // 1. Thân kính bán trong suốt, trên nhạt dưới đậm
            fill(
                pill, pill.left, pill.bottom,
                if (darkText) 0xB3FFFFFF.toInt() else 0x992A3038.toInt(),
                if (darkText) 0x8CFFFFFF.toInt() else 0xB30F1216.toInt()
            )
            // 2. Loang nhẹ màu chủ đề
            fill(pill, pill.right, pill.bottom, withAlpha(accent, 0x10), withAlpha(accent, 0x50))
            // 3. Vệt phản sáng nửa trên
            val shine = RectF(pill.left + 5f, pill.top + 3f, pill.right - 5f, pill.centerY())
            fill(shine, shine.left, shine.bottom, 0x55FFFFFF, 0x00FFFFFF)

            // 4. Viền kính: sáng góc trên trái, ánh màu chủ đề góc dưới phải
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f * k
                shader = LinearGradient(
                    pill.left, pill.top, pill.right, pill.bottom,
                    intArrayOf(0xE6FFFFFF.toInt(), 0x33FFFFFF, withAlpha(accent, 0xE6)),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
            }
            c.drawRoundRect(pill, rad, rad, rim)

            // 5. Chữ có bóng nhẹ để dễ đọc
            text.setShadowLayer(4f * k, 0f, 1.5f * k, if (darkText) 0x80FFFFFF.toInt() else 0xCC000000.toInt())
            c.drawText(name, pill.left + padX, pill.centerY() - (fm.ascent + fm.descent) / 2f, text)
        }

        // Chấm: lõi màu chủ đề, viền trắng (đất liền màu trắng nên lõi trắng sẽ chìm mất)
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = accent }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4.5f * k; color = if (darkText) 0xFF1C1B1F.toInt() else Color.WHITE
        }
        c.drawCircle(x, y, 10f * k, core)
        c.drawCircle(x, y, 10f * k, ring)
    }

    // ---------------------------------------------------------------------------------------------
    // HẢI ĐỒ ĐÊM (kiểu "Việt Nam 2")
    // Chỉ vẽ phần ART (đất liền cát -> san hô, vòng sóng đồng mức như bản đồ độ sâu, đảo lấp lánh, chấm GPS).
    // KHÔNG vẽ nền: nền (kính) là drawable của w_root nên chọn "Trong suốt" chỉ bỏ nền, art vẫn còn.
    // Cửa sổ nhìn là một dải vĩ độ N_SPAN độ, tự dịch theo vị trí GPS để chấm luôn nằm trong ảnh.
    // Muốn thấy cả nước: tăng N_SPAN lên ~17.6. Muốn sóng dày/thưa: sửa N_RINGS.
    // ---------------------------------------------------------------------------------------------
    private const val NW = 480
    private const val NH = 740
    private const val N_SPAN = 9.6
    private const val N_CORNER = 100f // bo góc phải (px ảnh) cho khớp góc thẻ widget

    // Khoảng cách các vòng sóng (px ảnh), xa -> gần bờ
    private val N_RINGS = floatArrayOf(92f, 72f, 54f, 38f, 24f, 12f)

    fun renderNight(context: Context, accent: Int, lat: Double?, lon: Double?, name: String, darkText: Boolean): Bitmap {
        val g = geo(context)
        val bmp = Bitmap.createBitmap(NW, NH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val sLat = NH / N_SPAN
        val sLon = sLat * COS15
        val onMap = isOnMap(lat, lon)
        val top: Double
        val left: Double
        if (onMap) {
            top = (lat!! + 0.80 * N_SPAN).coerceIn(N_SPAN + 6.0, 23.9)
            left = (lon!! - 0.5 * NW / sLon).coerceIn(101.0, 108.5)
        } else {
            top = 19.6; left = 105.3
        }
        fun nx(lo: Double) = ((lo - left) * sLon).toFloat()
        fun ny(la: Double) = ((top - la) * sLat).toFloat()

        // ---- 1. Vòng sóng đồng mức: đa giác bờ biển nở ra (nét tròn, nối tròn) ----
        val paths = ArrayList<Path>()
        for (r in g.rings) {
            val p = Path()
            var n = 0; var lx = 0f; var ly = 0f
            var i = 0
            while (i + 1 < r.size) {
                val x = nx(r[i]); val y = ny(r[i + 1]); i += 2
                if (n == 0) { p.moveTo(x, y); lx = x; ly = y; n++ }
                else if (abs(x - lx) + abs(y - ly) >= 1.2f) { p.lineTo(x, y); lx = x; ly = y; n++ }
            }
            if (n >= 3) { p.close(); paths.add(p) }
        }
        val waveColor = if (darkText) 0xFF2A6C80.toInt() else 0xFF6FB6C8.toInt()
        val waveAlpha = if (darkText) 0x26 else 0x22
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL_AND_STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        }
        for (d in N_RINGS) {
            ringPaint.color = withAlpha(waveColor, waveAlpha)
            ringPaint.strokeWidth = d * 2f
            for (p in paths) c.drawPath(p, ringPaint)
        }
        // Viền bọt sáng sát bờ
        ringPaint.color = withAlpha(if (darkText) 0xFF1F5A6C.toInt() else 0xFFA8DCE6.toInt(), 0x30)
        ringPaint.strokeWidth = 7f
        for (p in paths) c.drawPath(p, ringPaint)

        // ---- 2. Đất liền: bóng trắng (alpha) -> tô gradient cát (trên) -> san hô (dưới) ----
        val land = Bitmap.createBitmap(NW, NH, Bitmap.Config.ARGB_8888)
        val lc = Canvas(land)
        val img = landBitmap(context)
        if (img != null) {
            val m = Matrix().apply {
                postScale((sLon / IMG_KX).toFloat(), (sLat / IMG_KY).toFloat())
                postTranslate(
                    ((IMG_LON_REF - IMG_X_REF / IMG_KX - left) * sLon).toFloat(),
                    ((top - IMG_LAT_TOP) * sLat).toFloat()
                )
            }
            lc.drawBitmap(img, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.WHITE }
            for (p in paths) lc.drawPath(p, fill)
        }
        val sand = if (darkText) 0xFF9C7A45.toInt() else 0xFFE9D5A8.toInt()
        val mid = if (darkText) 0xFFA9764A.toInt() else 0xFFE8C99B.toInt()
        val coral = if (darkText) 0xFFC0603A.toInt() else 0xFFEDA172.toInt()
        lc.drawRect(0f, 0f, NW.toFloat(), NH.toFloat(), Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            shader = LinearGradient(0f, 0f, 0f, NH.toFloat(), intArrayOf(sand, mid, coral), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawBitmap(land, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        land.recycle()

        // ---- 3. Đảo lấp lánh. Hoàng Sa / Trường Sa vẽ nén ngang (giữ đúng vĩ độ) để luôn lọt vào ảnh ----
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = withAlpha(if (darkText) 0xFF2A6C80.toInt() else 0xFFCDEBF0.toInt(), 0xD0)
        }
        for (p in g.other) {
            val x = nx(p[0]); val y = ny(p[1])
            if (x in 0f..NW.toFloat() && y in 0f..NH.toFloat()) c.drawCircle(x, y, 2.8f, dot)
        }
        // Trả về khung bao các chấm nhìn thấy (null nếu cả cụm nằm ngoài ảnh)
        fun squeezed(list: List<DoubleArray>, anchorLon: Double, anchorX: Float, k: Double): RectF? {
            var box: RectF? = null
            for (p in list) {
                val x = (anchorX + ((p[0] - anchorLon) * sLon * k).toFloat()).coerceIn(8f, NW - 8f)
                val y = ny(p[1])
                if (y < -6f || y > NH + 6f) continue
                c.drawCircle(x, y, 3.2f, dot)
                if (y in 0f..NH.toFloat()) {
                    val b = box
                    if (b == null) box = RectF(x, y, x, y) else b.union(x, y)
                }
            }
            return box
        }
        val hsBox = squeezed(g.hs, 112.0, NW * 0.84f, 0.5)
        val tsBox = squeezed(g.ts, 113.3, NW * 0.80f, 0.5)

        // ---- 3b. Tên hai quần đảo: Hoàng Sa nằm TRÊN cụm chấm, Trường Sa nằm DƯỚI cụm chấm (như widget Việt Nam).
        // Thiếu chỗ ngang => thu nhỏ chữ (tối thiểu 15px) rồi mới cắt bằng "…". Thiếu chỗ dưới (cụm bị cắt ở đáy ảnh)
        // => đẩy nhãn lên phía trên cụm. Chip tên nơi ở né các vùng này (reserved).
        val reserved = ArrayList<RectF>()
        val ink = if (darkText) 0xFF3A2A24.toInt() else 0xFFFFD9C8.toInt()
        fun islandLabel(text: String, box: RectF?, below: Boolean) {
            if (box == null) return
            reserved.add(RectF(box.left - 12f, box.top - 12f, box.right + 12f, box.bottom + 12f))
            val limL = NW * 0.30f; val limR = NW - 6f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(ink, 0xE0); textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            var size = 23f
            p.textSize = size
            while (size > 15f && p.measureText(text) > limR - limL) { size -= 1f; p.textSize = size }
            var t = text
            while (t.length > 2 && p.measureText(t) > limR - limL) t = t.dropLast(2).trimEnd() + "…"
            val half = p.measureText(t) / 2f
            val cx = box.centerX().coerceIn(limL + half, limR - half)
            val fm = p.fontMetrics
            var baseline = if (below) box.bottom + 12f - fm.ascent else box.top - 12f - fm.descent
            if (baseline + fm.descent > NH - 4f) baseline = box.top - 12f - fm.descent   // không đủ chỗ dưới => lên trên
            if (baseline + fm.ascent < 4f) baseline = box.bottom + 12f - fm.ascent         // không đủ chỗ trên => xuống dưới
            if (baseline + fm.descent > NH - 4f || baseline + fm.ascent < 4f) return      // hết chỗ cả hai phía => bỏ nhãn
            c.drawText(t, cx, baseline, p)
            reserved.add(RectF(cx - half - 6f, baseline + fm.ascent - 4f, cx + half + 6f, baseline + fm.descent + 4f))
        }
        islandLabel("Q.đ Hoàng Sa", hsBox, below = false)
        islandLabel("Q.đ Trường Sa", tsBox, below = true)
        // Vùng cấm góc dưới trái: chip thời tiết của widget lấn sang đây (rộng hơn khi widget hẹp). Chip tên né ra.
        reserved.add(RectF(0f, NH * 0.74f, NW * 0.42f, NH.toFloat()))

        // ---- 4. Chấm GPS: vầng sáng màu chủ đề + vòng trắng, lõi xanh đêm ----
        if (onMap) {
            val x = nx(lon!!); val y = ny(lat!!)
            c.drawCircle(x, y, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    x, y, 64f, intArrayOf(withAlpha(accent, 0xB0), withAlpha(accent, 0x50), withAlpha(accent, 0x00)),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
            })
            c.drawCircle(x, y, 17f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0x55) })
            c.drawCircle(x, y, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B2A42.toInt() })
            c.drawCircle(x, y, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.5f; color = Color.WHITE
            })
            // Chip tên nơi đang ở: chỉ phần địa danh trước dấu phẩy
            drawNameChip(c, x, y, name.substringBefore(",").trim(), accent, darkText, reserved)
        }

        // ---- 5. Mờ dần ở mép trái (tan vào nền) + cắt bo góc phải khớp góc thẻ ----
        c.drawRect(0f, 0f, NW.toFloat(), NH.toFloat(), Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(0f, 0f, NW * 0.22f, 0f, 0x00FFFFFF, 0xFFFFFFFF.toInt(), Shader.TileMode.CLAMP)
        })
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        val r = N_CORNER
        val tr = Path().apply {
            moveTo(NW.toFloat(), 0f); lineTo(NW - r, 0f)
            arcTo(RectF(NW - 2 * r, 0f, NW.toFloat(), 2 * r), 270f, 90f); close()
        }
        val br = Path().apply {
            moveTo(NW.toFloat(), NH.toFloat()); lineTo(NW.toFloat(), NH - r)
            arcTo(RectF(NW - 2 * r, NH - 2 * r, NW.toFloat(), NH.toFloat()), 0f, 90f); close()
        }
        c.drawPath(tr, clear); c.drawPath(br, clear)
        return bmp
    }


    /** Chip tên trên bản đồ, kiểu ô lõm của Bento (nền tối, vạch sáng mép trên, bóng đáy, viền mảnh) + nối về chấm GPS. */
    private fun drawNameChip(
        c: Canvas, x: Float, y: Float, rawName: String, accent: Int, darkText: Boolean, reserved: List<RectF>,
        s: Float = 1f, minX: Float = NW * 0.24f, maxX: Float = NW - 8f, maxY: Float = NH.toFloat()
    ): RectF? {
        if (rawName.isEmpty()) return null
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkText) 0xFF1C1B1F.toInt() else Color.WHITE
            textSize = 30f * s; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        var name = shortenPlace(rawName)
        // Dài quá: thu nhỏ chữ (tối thiểu 24px) rồi mới cắt bằng "…"
        while (text.textSize > 24f * s && text.measureText(name) > 215f * s) text.textSize -= 1f
        while (name.length > 3 && text.measureText(name) > 215f * s) name = name.dropLast(2).trimEnd() + "…"
        val padX = 22f * s; val padY = 13f * s
        val fm = text.fontMetrics
        val pw = text.measureText(name) + padX * 2
        val ph = (fm.descent - fm.ascent) + padY * 2
        val gap = 36f * s

        // Thử nhiều vị trí quanh chấm: gần trước, xa dần sau (phía trên trước, rồi phía dưới, rồi hai bên).
        // Mỗi vị trí được kẹp vào trong ảnh; chọn vị trí đầu tiên KHÔNG chạm vùng cấm (nhãn quần đảo, cụm chấm đảo,
        // góc chip thời tiết, chính chấm GPS). Không có chỗ nào hoàn toàn trống thì chọn chỗ chạm ít nhất.
        val blocked = ArrayList<RectF>(reserved).apply { add(RectF(x - 22f, y - 22f, x + 22f, y + 22f)) }
        fun clamped(r: RectF) = RectF(r).apply {
            val dx = if (right > maxX) maxX - right else if (left < minX) minX - left else 0f
            val dy = if (top < 6f) 6f - top else if (bottom > maxY - 6f) maxY - 6f - bottom else 0f
            offset(dx, dy)
        }
        fun overlap(r: RectF): Float = blocked.sumOf { o ->
            val w = min(r.right, o.right) - max(r.left, o.left)
            val h = min(r.bottom, o.bottom) - max(r.top, o.top)
            if (w > 0f && h > 0f) (w * h).toDouble() else 0.0
        }.toFloat()
        val cands = ArrayList<RectF>()
        for (g in floatArrayOf(gap, gap * 2f, gap * 3f)) {
            cands.add(RectF(x + g, y - g - ph, x + g + pw, y - g))              // trên, lệch phải
            cands.add(RectF(x - pw / 2f, y - g - ph, x + pw / 2f, y - g))        // trên, giữa
            cands.add(RectF(x - g - pw, y - g - ph, x - g, y - g))              // trên, lệch trái
            cands.add(RectF(x + g, y + g, x + g + pw, y + g + ph))              // dưới, lệch phải
            cands.add(RectF(x - pw / 2f, y + g, x + pw / 2f, y + g + ph))        // dưới, giữa
            cands.add(RectF(x - g - pw, y + g, x - g, y + g + ph))              // dưới, lệch trái
        }
        cands.add(RectF(x + gap, y - ph / 2f, x + gap + pw, y + ph / 2f))        // bên phải chấm
        cands.add(RectF(x - gap - pw, y - ph / 2f, x - gap, y + ph / 2f))        // bên trái chấm
        val placed = cands.map { clamped(it) }
        val pill = placed.firstOrNull { overlap(it) == 0f } ?: placed.minByOrNull { overlap(it) }!!

        // Đường nối từ chấm tới điểm gần nhất trên chip
        val nx = max(pill.left, min(x, pill.right)); val ny = max(pill.top, min(y, pill.bottom))
        c.drawLine(x, y, nx, ny, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3.5f; strokeCap = Paint.Cap.ROUND; color = withAlpha(accent, 0xD0)
        })

        val rad = pill.height() / 2f
        fun grad(r: RectF, y1: Float, from: Int, to: Int) {
            c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(r.left, r.top, r.left, y1, from, to, Shader.TileMode.CLAMP)
            })
        }
        // 1. Nền ô lõm (tối hơn nền; chữ tối thì kính trắng)
        grad(pill, pill.bottom,
            if (darkText) 0xB8FFFFFF.toInt() else 0x8C0E161D.toInt(),
            if (darkText) 0x99FFFFFF.toInt() else 0xB3080D12.toInt())
        // 2. Loang nhẹ màu chủ đề ở nửa dưới (nhấn kính)
        grad(pill, pill.bottom, withAlpha(accent, 0x00), withAlpha(accent, 0x44))
        // 3. Vạch sáng mảnh ở mép trên
        val shine = RectF(pill.left + 6f, pill.top + 3f, pill.right - 6f, pill.top + pill.height() * 0.45f)
        grad(shine, shine.bottom, 0x4DFFFFFF, 0x00FFFFFF)
        // 4. Viền mảnh
        c.drawRoundRect(pill, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = if (darkText) 0x40000000 else 0x4DFFFFFF
        })
        text.setShadowLayer(3f, 0f, 1.5f, if (darkText) 0x66FFFFFF else 0xB3000000.toInt())
        c.drawText(name, pill.left + padX, pill.centerY() - (fm.ascent + fm.descent) / 2f, text)
        return pill
    }

    // =============================================================================================
    // BẢN ĐỒ NHIỆT ĐỘ (kiểu "Việt Nam 3")
    // Cùng phép chiếu equirectangular + cùng ảnh bóng đất liền (vietnam_map_white.png) như các kiểu khác,
    // chỉ khác tỉ lệ và khung ảnh. Đơn vị TU = số px ảnh trên 1dp (ảnh cao 650px ~ widget cao 250dp) để cỡ chữ 11,
    // bán kính 5, thanh chú giải 6x110... đặt đúng theo dp. Đổi cỡ bản đồ: sửa T_S (px/độ vĩ).
    // Thứ tự vẽ: đáy 8% -> lớp nhiệt (hình tròn bán kính 2° kinh độ, làm mờ Gaussian, cắt theo đất liền)
    //  -> viền -> quần đảo -> nhãn số -> ghim vị trí -> chú giải.
    // =============================================================================================
    private const val TW = 420
    private const val TH = 650
    private const val TU = 2.6f
    // Bản đồ thu nhỏ ~13% (T_S 29,5 -> 25,7) và đẩy sang phải để chừa chỗ cho chip sự kiện/việc cần làm bên trái.
    // T_PADL: mép trái bản đồ (Hà Tiên ~ x=118 ảnh, cách mép chip ~8dp). T_PADT: khoảng trống trên (đỉnh Lũng Cú
    // -> mép trên chip địa điểm) = khoảng trống dưới (nhãn "Trường Sa" -> thanh chú giải), cùng ~39px.
    private const val T_PADL = 56f
    private const val T_PADT = 49f
    private const val T_S = 25.7
    private const val T_DS = 4              // lớp nhiệt tính ở độ phân giải 1/4 rồi phóng lên (blur nhanh, mượt hơn)
    private val T_SLON: Double = T_S * COS15

    private fun tx(lon: Double): Float = (T_PADL + (lon - LON0) * T_SLON).toFloat()
    private fun ty(lat: Double): Float = (T_PADT + (LAT0 - lat) * T_S).toFloat()

    // Bảng màu nhiệt độ: nội suy tuyến tính giữa các mốc; <15° giữ xanh lạnh, >=35° đỏ
    private val T_STOP_T = doubleArrayOf(15.0, 22.0, 27.0, 32.0, 35.0)
    private val T_STOP_C = intArrayOf(
        0xFF4DA3FF.toInt(), 0xFF4DE0C0.toInt(), 0xFFFFD84D.toInt(), 0xFFFF9340.toInt(), 0xFFFF4D4D.toInt()
    )

    private fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun ch(s: Int): Int {
            val x = (a shr s) and 0xFF
            val y = (b shr s) and 0xFF
            return x + ((y - x) * f).roundToInt()
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun tempColor(t: Double): Int {
        if (t.isNaN() || t <= T_STOP_T.first()) return T_STOP_C.first()
        if (t >= T_STOP_T.last()) return T_STOP_C.last()
        var i = 0
        while (i < T_STOP_T.size - 2 && t > T_STOP_T[i + 1]) i++
        val f = ((t - T_STOP_T[i]) / (T_STOP_T[i + 1] - T_STOP_T[i])).toFloat()
        return lerpColor(T_STOP_C[i], T_STOP_C[i + 1], f)
    }

    // Bảng màu LƯỢNG MƯA (mm, bản đồ mưa của Việt Nam 3): 0 xám nhạt -> mưa nhẹ xanh nhạt -> vừa xanh đậm -> to tím. >= 20 mm giữ tím.
    private val R_STOP_T = doubleArrayOf(0.0, 1.0, 5.0, 12.0, 20.0)
    private val R_STOP_C = intArrayOf(
        0xFF8A97A6.toInt(), 0xFF7FD6FF.toInt(), 0xFF2E8BFF.toInt(), 0xFF2A4FD8.toInt(), 0xFF9B4DFF.toInt()
    )

    fun rainColor(mm: Double): Int {
        if (mm.isNaN() || mm <= R_STOP_T.first()) return R_STOP_C.first()
        if (mm >= R_STOP_T.last()) return R_STOP_C.last()
        var i = 0
        while (i < R_STOP_T.size - 2 && mm > R_STOP_T[i + 1]) i++
        val f = ((mm - R_STOP_T[i]) / (R_STOP_T[i + 1] - R_STOP_T[i])).toFloat()
        return lerpColor(R_STOP_C[i], R_STOP_C[i + 1], f)
    }

    /** "0 mm", "0,4 mm", "12 mm": dưới 10 mm lấy 1 số lẻ, từ 10 mm làm tròn. */
    private fun rainText(mm: Double): String = when {
        mm < 0.05 -> "0 mm"
        mm < 10.0 -> String.format(java.util.Locale("vi", "VN"), "%.1f mm", mm)
        else -> "${mm.roundToInt()} mm"
    }

    private class HeatDot(val x: Float, val y: Float, val color: Int)

    /** Một lượt box blur theo một đường (ARGB nhân alpha sẵn, ngoài ảnh coi là trong suốt). */
    private fun boxBlurLine(src: IntArray, dst: IntArray, start: Int, stride: Int, n: Int, r: Int) {
        val win = 2 * r + 1
        var sa = 0; var sr = 0; var sg = 0; var sb = 0
        for (k in 0..min(r, n - 1)) {
            val p = src[start + k * stride]
            sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
        }
        for (i in 0 until n) {
            dst[start + i * stride] = ((sa / win) shl 24) or ((sr / win) shl 16) or ((sg / win) shl 8) or (sb / win)
            val add = i + r + 1
            if (add < n) {
                val p = src[start + add * stride]
                sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            val rem = i - r
            if (rem >= 0) {
                val p = src[start + rem * stride]
                sa -= p ushr 24; sr -= (p shr 16) and 0xFF; sg -= (p shr 8) and 0xFF; sb -= p and 0xFF
            }
        }
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        for (y in 0 until h) boxBlurLine(px, tmp, y * w, 1, w, r)
        for (x in 0 until w) boxBlurLine(tmp, px, x, w, h, r)
    }

    /** Vẽ các hình tròn bán kính 2° kinh độ rồi làm mờ cả nhóm (độ lệch ~ 1/3 bán kính; 3 lượt box blur ~ Gaussian). */
    private fun heatBitmap(dots: List<HeatDot>): Bitmap {
        val lw = (TW + T_DS - 1) / T_DS
        val lh = (TH + T_DS - 1) / T_DS
        val rr = (2.0 * T_SLON / T_DS).toFloat()
        val sigma = rr / 3f
        val px = IntArray(lw * lh)
        for (d in dots) {
            val cx = d.x / T_DS
            val cy = d.y / T_DS
            val x0 = max(0, (cx - rr).toInt()); val x1 = min(lw - 1, (cx + rr).toInt() + 1)
            val y0 = max(0, (cy - rr).toInt()); val y1 = min(lh - 1, (cy + rr).toInt() + 1)
            for (yy in y0..y1) for (xx in x0..x1) {
                val dx = xx + 0.5f - cx
                val dy = yy + 0.5f - cy
                if (dx * dx + dy * dy <= rr * rr) px[yy * lw + xx] = d.color or (0xFF shl 24)
            }
        }
        val boxW = sqrt(4f * sigma * sigma + 1f)
        val r = max(1, (boxW.toInt() - 1) / 2)
        repeat(3) { boxBlur(px, lw, lh, r) }
        // Bỏ nhân alpha trước khi đưa vào Bitmap
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            if (a == 0) { px[i] = 0; continue }
            val rch = min(255, (((p shr 16) and 0xFF) * 255 + a / 2) / a)
            val gch = min(255, (((p shr 8) and 0xFF) * 255 + a / 2) / a)
            val bch = min(255, ((p and 0xFF) * 255 + a / 2) / a)
            px[i] = (a shl 24) or (rch shl 16) or (gch shl 8) or bch
        }
        return Bitmap.createBitmap(px, lw, lh, Bitmap.Config.ARGB_8888)
    }

    private fun ringPathT(r: DoubleArray): Path? {
        val p = Path()
        var lx = 0f; var ly = 0f; var n = 0
        var i = 0
        while (i + 1 < r.size) {
            val x = tx(r[i]); val y = ty(r[i + 1])
            i += 2
            if (n == 0) { p.moveTo(x, y); lx = x; ly = y; n++ }
            else if (abs(x - lx) + abs(y - ly) >= 0.8f) { p.lineTo(x, y); lx = x; ly = y; n++ }
        }
        if (n < 3) return null
        p.close()
        return p
    }

    /** Mặt nạ đất liền (trắng + alpha) theo phép chiếu của kiểu này; dùng cho đáy, cắt lớp nhiệt và viền. */
    private fun landMaskT(context: Context, g: Geo): Bitmap {
        val m = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888)
        val mc = Canvas(m)
        val img = landBitmap(context)
        if (img != null) {
            val mat = Matrix().apply {
                postScale((T_SLON / IMG_KX).toFloat(), (T_S / IMG_KY).toFloat())
                postTranslate(
                    (T_PADL + (IMG_LON_REF - IMG_X_REF / IMG_KX - LON0) * T_SLON).toFloat(),
                    (T_PADT + (LAT0 - IMG_LAT_TOP) * T_S).toFloat()
                )
            }
            mc.drawBitmap(img, mat, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.WHITE }
            for (r in g.rings) ringPathT(r)?.let { mc.drawPath(it, fill) }
        }
        return m
    }

    /**
     * @param accent   màu chủ đề (đường nối + ánh chip tên)
     * @param name     tên nơi đang ở cho chip trên bản đồ (chỉ phần trước dấu phẩy)
     * @param points   điểm đo cả nước (rỗng = chưa từng có dữ liệu => chỉ vẽ hình bản đồ trắng mờ, không lớp nhiệt / nhãn số / chú giải)
     * @param lat,lon  vị trí người dùng (null hoặc ngoài bản đồ => không ghim)
     * @param userTemp nhiệt độ hiện tại tại vị trí người dùng (null => ghim không nhãn, không vào lớp nhiệt)
     * @param darkText true khi widget Trong suốt + Chữ tối (nét và chữ đổi sang tông tối)
     * @param rain     true = BẢN ĐỒ MƯA: cùng hình nhưng tô theo lượng mưa (TempPoint.rain, mm), nhãn ghim "x mm",
     *                 chú giải "0 mm - 20+ mm". Lượng mưa ở ghim lấy theo điểm đo gần nhất. false = bản đồ nhiệt như cũ.
     */
    fun renderTemperature(
        context: Context, accent: Int, points: List<TempPoint>, lat: Double?, lon: Double?, userTemp: Double?,
        name: String, darkText: Boolean, rain: Boolean = false
    ): Bitmap {
        val g = geo(context)
        val bmp = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val ink = if (darkText) 0xFF1C1B1F.toInt() else Color.WHITE
        val hasData = points.isNotEmpty()

        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f * TU
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            color = ink
            setShadowLayer(3f, 0f, 1f, if (darkText) 0x66FFFFFF else 0x66000000)
        }
        val fm = txt.fontMetrics
        val textH = fm.descent - fm.ascent
        val baseOff = -(fm.ascent + fm.descent) / 2f

        // ---- Hình học chú giải (tính trước để các nhãn né ra) ----
        val barW = 110f * TU
        val barH = 6f * TU
        val legRight = TW - 14f * TU
        val legLeft = legRight - barW
        val legLabelBase = TH - 12f * TU
        val legBarBottom = legLabelBase + fm.ascent - 3f * TU
        val legBarTop = legBarBottom - barH
        val maxBottom = if (hasData) legBarTop - 6f else TH - 4f

        val userX = if (lon != null) tx(lon) else 0f
        val userY = if (lat != null) ty(lat) else 0f
        val onMap = isOnMap(lat, lon) && userX in 6f..(TW - 6f) && userY in 6f..maxBottom

        // Giá trị tại ghim: nhiệt độ hiện tại, hoặc (bản đồ mưa) lượng mưa của điểm đo gần nhất
        val userVal: Double? = if (!rain) userTemp else if (onMap && lat != null && lon != null && hasData) {
            points.minByOrNull { p ->
                val dy = p.lat - lat
                val dx = (p.lon - lon) * COS15
                dx * dx + dy * dy
            }?.rain
        } else null
        fun colorOf(v: Double): Int = if (rain) rainColor(v) else tempColor(v)

        // ---- 1. Mặt nạ + đáy: hình Việt Nam trắng 8% ----
        val mask = landMaskT(context, g)
        c.drawBitmap(mask, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(withAlpha(ink, 0x14), PorterDuff.Mode.SRC_IN)
        })

        // ---- 2. Lớp nhiệt: tròn bán kính 2° -> Gaussian blur -> cắt theo đường viền đất liền ----
        if (hasData) {
            val dots = ArrayList<HeatDot>()
            for (p in points.sortedByDescending { it.lat }) dots.add(HeatDot(tx(p.lon), ty(p.lat), colorOf(if (rain) p.rain else p.temp)))
            if (onMap && userVal != null) dots.add(HeatDot(userX, userY, colorOf(userVal)))
            val small = heatBitmap(dots)
            val layer = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888)
            val lc = Canvas(layer)
            lc.drawBitmap(
                small, Matrix().apply { setScale(T_DS.toFloat(), T_DS.toFloat()) },
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            lc.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
            c.drawBitmap(layer, 0f, 0f, Paint().apply { alpha = 0xF2 })
            small.recycle(); layer.recycle()
        }

        // ---- 3. Viền trắng mảnh 85%, nối nét bo tròn (mở rộng mặt nạ theo 12 hướng rồi trừ chính mặt nạ) ----
        run {
            val ring = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888)
            val rc = Canvas(ring)
            val tint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            }
            val rw = 0.8f * TU
            for (k in 0 until 12) {
                val a = Math.PI * 2 * k / 12
                rc.drawBitmap(mask, (cos(a) * rw).toFloat(), (sin(a) * rw).toFloat(), tint)
            }
            rc.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
            c.drawBitmap(ring, 0f, 0f, Paint().apply {
                colorFilter = PorterDuffColorFilter(withAlpha(ink, 0xD9), PorterDuff.Mode.SRC_IN)
            })
            ring.recycle()
        }
        mask.recycle()

        // ---- Công cụ đặt nhãn: né nhau, né chú giải, kẹp trong ảnh ----
        val taken = ArrayList<RectF>()
        if (hasData) taken.add(RectF(legLeft - 6f, legBarTop - 6f, legRight + 6f, TH.toFloat()))
        fun fit(r: RectF): RectF {
            val dx = if (r.left < 4f) 4f - r.left else if (r.right > TW - 4f) TW - 4f - r.right else 0f
            val dy = if (r.top < 4f) 4f - r.top else if (r.bottom > maxBottom) maxBottom - r.bottom else 0f
            return RectF(r).apply { offset(dx, dy) }
        }
        fun place(cands: List<RectF>): RectF {
            val fitted = cands.map { fit(it) }
            return fitted.firstOrNull { r -> taken.none { RectF.intersects(it, r) } } ?: fitted[0]
        }
        fun putText(t: String, r: RectF, paint: Paint) {
            c.drawText(t, r.left, r.centerY() + baseOff, paint)
            taken.add(RectF(r).apply { inset(-3f, -3f) })
        }

        // ---- 4. Quần đảo: chấm trắng 75%, nhãn cỡ 11 trắng 70%, không tô nhiệt ----
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = withAlpha(ink, 0xBF) }
        val islandPaint = Paint(txt).apply { color = withAlpha(ink, 0xB3) }
        fun boxOf(list: List<DoubleArray>): RectF? {
            var b: RectF? = null
            for (p in list) {
                val x = tx(p[0]); val y = ty(p[1])
                if (x < 0f || x > TW || y < 0f || y > TH) continue
                c.drawCircle(x, y, 1.2f * TU, dotPaint)
                val cur = b
                if (cur == null) b = RectF(x, y, x, y) else cur.union(x, y)
            }
            return b
        }
        fun islandLabel(text: String, box: RectF?, below: Boolean) {
            if (box == null) return
            taken.add(RectF(box).apply { inset(-8f, -8f) })
            val w = islandPaint.measureText(text)
            val cx = box.centerX().coerceIn(4f + w / 2f, TW - 4f - w / 2f)
            var top = if (below) box.bottom + 8f else box.top - 8f - textH
            if (top + textH > maxBottom) top = box.top - 8f - textH      // hết chỗ dưới => lên trên cụm chấm
            val r = RectF(cx - w / 2f, top, cx + w / 2f, top + textH)
            putText(text, r, islandPaint)
        }
        islandLabel("Hoàng Sa", boxOf(g.hs), below = false)
        islandLabel("Trường Sa", boxOf(g.ts), below = true)

        // ---- 5. Nhãn số: nhãn vị trí người dùng trước (ưu tiên), rồi 3 thành phố ----
        run {
            if (hasData && onMap && userVal != null) {
                val t = if (rain) rainText(userVal) else "${userVal.roundToInt()}°"
                val w = txt.measureText(t)
                val gap = 9f * TU
                val x = userX; val y = userY
                val r = place(listOf(
                    RectF(x + gap, y - textH / 2f, x + gap + w, y + textH / 2f),
                    RectF(x - gap - w, y - textH / 2f, x - gap, y + textH / 2f),
                    RectF(x - w / 2f, y - gap - textH, x + w / 2f, y - gap),
                    RectF(x - w / 2f, y + gap, x + w / 2f, y + gap + textH)
                ))
                putText(t, r, txt)
            }
            // Chip tên nơi đang ở (kiểu ô lõm giống Việt Nam 2) + đường nối về ghim; né nhãn, quần đảo, chú giải
            if (onMap) {
                drawNameChip(
                    c, userX, userY, name.substringBefore(",").trim(), accent, darkText, taken,
                    s = TU / 2.96f, minX = TW * 0.10f, maxX = TW - 8f, maxY = maxBottom + 6f
                )?.let { taken.add(RectF(it).apply { inset(-3f, -3f) }) }
            }
            // Đã bỏ chấm + nhiệt độ của 3 thành phố lớn (Hà Nội, Đà Nẵng, TP.HCM): bản đồ chỉ hiện nhiệt độ nơi đang ở.
            // Muốn bật lại: lấy vòng lặp for (name in listOf(NationalTemps.NAME_HANOI, ...)) từ bản cũ.
        }

        // ---- 6. Ghim vị trí: chấm trắng r5 viền nền đậm + vòng sóng r6 -> r20 mờ dần.
        // RemoteViews chỉ nhận ảnh tĩnh nên vẽ 3 "khung hình" của sóng lan chồng lên nhau (không lặp 2,4 giây được). ----
        if (onMap) {
            val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * TU }
            for (ph in floatArrayOf(0.15f, 0.5f, 0.85f)) {
                wave.color = withAlpha(ink, (0x99 * (1f - ph)).toInt())
                c.drawCircle(userX, userY, (6f + 14f * ph) * TU, wave)
            }
            c.drawCircle(userX, userY, 5f * TU, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF16132E.toInt() })
            c.drawCircle(userX, userY, 3.3f * TU, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        // ---- 7. Chú giải: thanh bo tròn cao 6, dài 110, đúng dải màu; hai đầu "15°" và "35°" ----
        if (hasData) {
            val legStopT = if (rain) R_STOP_T else T_STOP_T
            val legStopC = if (rain) R_STOP_C else T_STOP_C
            val legMin = legStopT.first()
            val legSpan = legStopT.last() - legMin
            val pos = FloatArray(legStopT.size) { ((legStopT[it] - legMin) / legSpan).toFloat() }
            c.drawRoundRect(
                RectF(legLeft, legBarTop, legRight, legBarBottom), barH / 2f, barH / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(legLeft, 0f, legRight, 0f, legStopC, pos, Shader.TileMode.CLAMP)
                }
            )
            val legPaint = Paint(txt).apply { color = withAlpha(ink, 0xCC) }
            c.drawText(if (rain) "0 mm" else "15°", legLeft, legLabelBase, legPaint.apply { textAlign = Paint.Align.LEFT })
            c.drawText(if (rain) "20+ mm" else "35°", legRight, legLabelBase, legPaint.apply { textAlign = Paint.Align.RIGHT })
        }
        return bmp
    }

}
