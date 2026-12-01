package com.mrwind.vn

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Giải mã các vì sao — động cơ tính bản đồ sao (natal chart), chạy hoàn toàn offline.
 *
 * - Hành tinh: yếu tố quỹ đạo gần đúng của JPL (E.M. Standish, hiệu lực 1800–2050), sai số ~0,01–0,2°.
 * - Mặt Trăng: yếu tố quỹ đạo + 12 số hạng nhiễu loạn chính (sai số ~0,03°).
 * - Cung Mọc / Thiên Đỉnh: công thức thiên văn cầu chuẩn; 12 nhà theo hệ Placidus
 *   (vĩ độ cao > 66° tự chuyển sang hệ Nguyên cung — Whole Sign).
 * Mức chính xác này dư dùng cho chiêm tinh giải trí (không dùng cho nghiên cứu thiên văn).
 */

enum class NatalPlanet(val vi: String, val glyph: String) {
    SUN("Mặt Trời", "☉"),
    MOON("Mặt Trăng", "☽"),
    MERCURY("Sao Thủy", "☿\uFE0E"),
    VENUS("Sao Kim", "♀\uFE0E"),
    MARS("Sao Hỏa", "♂\uFE0E"),
    JUPITER("Sao Mộc", "♃"),
    SATURN("Sao Thổ", "♄"),
    URANUS("Thiên Vương", "♅"),
    NEPTUNE("Hải Vương", "♆"),
    PLUTO("Diêm Vương", "♇"),
    NODE("Nút Bắc", "☊")
}

data class NatalSign(val vi: String, val glyph: String)

val NATAL_SIGNS: List<NatalSign> = listOf(
    NatalSign("Bạch Dương", "♈\uFE0E"),
    NatalSign("Kim Ngưu", "♉\uFE0E"),
    NatalSign("Song Tử", "♊\uFE0E"),
    NatalSign("Cự Giải", "♋\uFE0E"),
    NatalSign("Sư Tử", "♌\uFE0E"),
    NatalSign("Xử Nữ", "♍\uFE0E"),
    NatalSign("Thiên Bình", "♎\uFE0E"),
    NatalSign("Bọ Cạp", "♏\uFE0E"),
    NatalSign("Nhân Mã", "♐\uFE0E"),
    NatalSign("Ma Kết", "♑\uFE0E"),
    NatalSign("Bảo Bình", "♒\uFE0E"),
    NatalSign("Song Ngư", "♓\uFE0E")
)

/** Nguyên tố của cung: 0 Lửa, 1 Đất, 2 Khí, 3 Nước (cung i -> i % 4). */
fun natalSignElement(signIndex: Int): Int = signIndex % 4

/** Tính chất của cung: 0 Tiên phong, 1 Kiên định, 2 Biến đổi (cung i -> i % 3). */
fun natalSignModality(signIndex: Int): Int = signIndex % 3

enum class NatalAspectType(val vi: String, val angle: Double, val maxOrb: Double) {
    CONJUNCTION("Hợp", 0.0, 8.0),
    SEXTILE("Lục hợp", 60.0, 5.0),
    SQUARE("Vuông", 90.0, 7.0),
    TRINE("Tam hợp", 120.0, 7.0),
    OPPOSITION("Xung", 180.0, 8.0)
}

data class NatalBirth(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    /** Múi giờ nơi sinh so với UTC (giờ), ví dụ Việt Nam hiện nay = 7.0. */
    val utcOffset: Double,
    val latitude: Double,
    /** Kinh độ, dương = Đông. */
    val longitude: Double,
    /** false = không rõ giờ sinh: chỉ tính các hành tinh (lấy 12:00), bỏ Cung Mọc và 12 nhà. */
    val timeKnown: Boolean
)

data class NatalPlanetPos(
    val planet: NatalPlanet,
    val longitude: Double,
    val retrograde: Boolean,
    /** Số nhà 1..12; 0 nếu không rõ giờ sinh. */
    val house: Int
) {
    val signIndex: Int get() = NatalAstro.signIndexOf(longitude)
}

data class NatalAspect(
    val a: NatalPlanet,
    val b: NatalPlanet,
    val type: NatalAspectType,
    /** Độ lệch so với góc chuẩn (độ). */
    val orb: Double
)

class NatalChart(
    val birth: NatalBirth,
    val planets: List<NatalPlanetPos>,
    val ascendant: Double,
    val midheaven: Double,
    /** Kinh độ hoàng đạo của đỉnh 12 nhà (phần tử 0 = nhà 1). */
    val cusps: DoubleArray,
    val hasHouses: Boolean,
    val placidus: Boolean,
    val aspects: List<NatalAspect>
) {
    fun pos(p: NatalPlanet): NatalPlanetPos = planets.first { it.planet == p }
}

object NatalAstro {
    private const val D2R = Math.PI / 180.0

    fun norm360(x: Double): Double {
        val r = x % 360.0
        return if (r < 0) r + 360.0 else r
    }

    fun signIndexOf(lon: Double): Int = (norm360(lon) / 30.0).toInt().coerceIn(0, 11)

    /** Ví dụ 12°34′ (số độ / phút trong cung). */
    fun formatInSign(lon: Double): String {
        val inSign = norm360(lon) % 30.0
        val d = inSign.toInt()
        val m = ((inSign - d) * 60.0).toInt().coerceIn(0, 59)
        return String.format(java.util.Locale.US, "%d°%02d′", d, m)
    }

    fun julianDay(year: Int, month: Int, day: Int, hourUt: Double): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5 + hourUt / 24.0
    }

    // ---- Yếu tố quỹ đạo (Standish 1800–2050): a, da, e, de, I, dI, L, dL, ϖ, dϖ, Ω, dΩ (đơn vị /thế kỷ) ----
    private val EL = arrayOf(
        // 0 Sao Thủy
        doubleArrayOf(0.38709927, 0.00000037, 0.20563593, 0.00001906, 7.00497902, -0.00594749, 252.25032350, 149472.67411175, 77.45779628, 0.16047689, 48.33076593, -0.12534081),
        // 1 Sao Kim
        doubleArrayOf(0.72333566, 0.00000390, 0.00677672, -0.00004107, 3.39467605, -0.00078890, 181.97909950, 58517.81538729, 131.60246718, 0.00268329, 76.67984255, -0.27769418),
        // 2 Trái Đất (tâm khối Trái Đất–Mặt Trăng)
        doubleArrayOf(1.00000261, 0.00000562, 0.01671123, -0.00004392, -0.00001531, -0.01294668, 100.46457166, 35999.37244981, 102.93768193, 0.32327364, 0.0, 0.0),
        // 3 Sao Hỏa
        doubleArrayOf(1.52371034, 0.00001847, 0.09339410, 0.00007882, 1.84969142, -0.00813131, -4.55343205, 19140.30268499, -23.94362959, 0.44441088, 49.55953891, -0.29257343),
        // 4 Sao Mộc
        doubleArrayOf(5.20288700, -0.00011607, 0.04838624, -0.00013253, 1.30439695, -0.00183714, 34.39644051, 3034.74612775, 14.72847983, 0.21252668, 100.47390909, 0.20469106),
        // 5 Sao Thổ
        doubleArrayOf(9.53667594, -0.00125060, 0.05386179, -0.00050991, 2.48599187, 0.00193609, 49.95424423, 1222.49362201, 92.59887831, -0.41897216, 113.66242448, -0.28867794),
        // 6 Thiên Vương
        doubleArrayOf(19.18916464, -0.00196176, 0.04725744, -0.00004397, 0.77263783, -0.00242939, 313.23810451, 428.48202785, 170.95427630, 0.40805281, 74.01692503, 0.04240589),
        // 7 Hải Vương
        doubleArrayOf(30.06992276, 0.00026291, 0.00859048, 0.00005105, 1.77004347, 0.00035372, -55.12002969, 218.45945325, 44.96476227, -0.32241464, 131.78422574, -0.00508664),
        // 8 Diêm Vương
        doubleArrayOf(39.48211675, -0.00031596, 0.24882730, 0.00005170, 17.14001206, 0.00004818, 238.92903833, 145.20780515, 224.06891629, -0.04062942, 110.30393684, -0.01183482)
    )

    private const val EARTH = 2

    /** Tọa độ x, y nhật tâm (mặt phẳng hoàng đạo J2000) của hành tinh theo chỉ số trong EL. */
    private fun helio(idx: Int, t: Double): DoubleArray {
        val e = EL[idx]
        val a = e[0] + e[1] * t
        val ecc = e[2] + e[3] * t
        val inc = (e[4] + e[5] * t) * D2R
        val l = e[6] + e[7] * t
        val w = e[8] + e[9] * t
        val node = e[10] + e[11] * t
        var m = norm360(l - w)
        if (m > 180.0) m -= 360.0
        val mr = m * D2R
        var ea = mr + ecc * sin(mr)
        for (i in 0 until 40) {
            val d = (mr - (ea - ecc * sin(ea))) / (1.0 - ecc * cos(ea))
            ea += d
            if (abs(d) < 1e-12) break
        }
        val xp = a * (cos(ea) - ecc)
        val yp = a * sqrt(1.0 - ecc * ecc) * sin(ea)
        val om = (w - node) * D2R
        val nr = node * D2R
        val cosO = cos(om)
        val sinO = sin(om)
        val cosN = cos(nr)
        val sinN = sin(nr)
        val cosI = cos(inc)
        val x = (cosO * cosN - sinO * sinN * cosI) * xp + (-sinO * cosN - cosO * sinN * cosI) * yp
        val y = (cosO * sinN + sinO * cosN * cosI) * xp + (-sinO * sinN + cosO * cosN * cosI) * yp
        return doubleArrayOf(x, y)
    }

    private fun precessToDate(lonJ2000: Double, t: Double): Double =
        lonJ2000 + 1.396971278 * t + 0.000308889 * t * t

    private fun geoLongitude(idx: Int, t: Double): Double {
        val earth = helio(EARTH, t)
        val x: Double
        val y: Double
        if (idx < 0) { // Mặt Trời = đối diện Trái Đất
            x = -earth[0]
            y = -earth[1]
        } else {
            val p = helio(idx, t)
            x = p[0] - earth[0]
            y = p[1] - earth[1]
        }
        return norm360(precessToDate(atan2(y, x) / D2R, t))
    }

    private fun moonLongitude(jd: Double): Double {
        val d = jd - 2451543.5
        val nodeM = norm360(125.1228 - 0.0529538083 * d)
        val inc = 5.1454 * D2R
        val w = norm360(318.0634 + 0.1643573223 * d)
        val a = 60.2666
        val e = 0.054900
        val mm = norm360(115.3654 + 13.0649929509 * d)
        val ms = norm360(356.0470 + 0.9856002585 * d)
        val ws = 282.9404 + 4.70935E-5 * d
        val mr = mm * D2R
        var ea = mr + e * sin(mr) * (1.0 + e * cos(mr))
        for (i in 0 until 40) {
            val dd = (mr - (ea - e * sin(ea))) / (1.0 - e * cos(ea))
            ea += dd
            if (abs(dd) < 1e-12) break
        }
        val xv = a * (cos(ea) - e)
        val yv = a * sqrt(1.0 - e * e) * sin(ea)
        val v = atan2(yv, xv) / D2R
        val r = hypot(xv, yv)
        val vw = (v + w) * D2R
        val nr = nodeM * D2R
        val xe = r * (cos(nr) * cos(vw) - sin(nr) * sin(vw) * cos(inc))
        val ye = r * (sin(nr) * cos(vw) + cos(nr) * sin(vw) * cos(inc))
        var lon = norm360(atan2(ye, xe) / D2R)
        val ls = norm360(ms + ws)
        val lm = norm360(mm + w + nodeM)
        val dm = norm360(lm - ls)
        val f = norm360(lm - nodeM)
        fun s(x: Double) = sin(x * D2R)
        lon += -1.274 * s(mm - 2 * dm) + 0.658 * s(2 * dm) - 0.186 * s(ms) - 0.059 * s(2 * mm - 2 * dm) -
            0.057 * s(mm - 2 * dm + ms) + 0.053 * s(mm + 2 * dm) + 0.046 * s(2 * dm - ms) + 0.041 * s(mm - ms) -
            0.035 * s(dm) - 0.031 * s(mm + ms) - 0.015 * s(2 * f - 2 * dm) + 0.011 * s(mm - 4 * dm)
        return norm360(lon)
    }

    private fun longitudeAt(p: NatalPlanet, jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        return when (p) {
            NatalPlanet.SUN -> geoLongitude(-1, t)
            NatalPlanet.MOON -> moonLongitude(jd)
            NatalPlanet.MERCURY -> geoLongitude(0, t)
            NatalPlanet.VENUS -> geoLongitude(1, t)
            NatalPlanet.MARS -> geoLongitude(3, t)
            NatalPlanet.JUPITER -> geoLongitude(4, t)
            NatalPlanet.SATURN -> geoLongitude(5, t)
            NatalPlanet.URANUS -> geoLongitude(6, t)
            NatalPlanet.NEPTUNE -> geoLongitude(7, t)
            NatalPlanet.PLUTO -> geoLongitude(8, t)
            NatalPlanet.NODE -> norm360(125.04452 - 1934.136261 * t)
        }
    }

    private fun obliquity(t: Double): Double = 23.439291 - 0.013004167 * t - 1.64e-7 * t * t

    private fun localSiderealDeg(jd: Double, lonEast: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val g = 280.46061837 + 360.98564736629 * (jd - 2451545.0) + 0.000387933 * t * t - t * t * t / 38710000.0
        return norm360(g + lonEast)
    }

    private fun lonFromRa(ra: Double, eps: Double): Double {
        val r = ra * D2R
        val e = eps * D2R
        return norm360(atan2(sin(r), cos(r) * cos(e)) / D2R)
    }

    private fun decFromLon(lam: Double, eps: Double): Double =
        asin(sin(eps * D2R) * sin(lam * D2R)) / D2R

    private fun diurnalSemiArc(dec: Double, lat: Double): Double {
        val x = (-tan(lat * D2R) * tan(dec * D2R)).coerceIn(-1.0, 1.0)
        return acos(x) / D2R
    }

    private fun angDiff(a: Double, b: Double): Double = ((a - b + 540.0) % 360.0) - 180.0

    /** Đỉnh nhà 11, 12, 2, 3 theo Placidus (lặp đến khi hội tụ). */
    private fun placidusCusp(ramc: Double, eps: Double, lat: Double, frac: Double, above: Boolean): Double {
        var ra = ramc + if (above) frac * 90.0 else 180.0 - frac * 90.0
        for (i in 0 until 50) {
            val lam = lonFromRa(ra, eps)
            val dec = decFromLon(lam, eps)
            val dsa = diurnalSemiArc(dec, lat)
            val next = norm360(
                if (above) ramc + frac * dsa else ramc + 180.0 - frac * (180.0 - dsa)
            )
            val done = abs(angDiff(next, ra)) < 1e-9
            ra = next
            if (done) break
        }
        return lonFromRa(ra, eps)
    }

    fun houseOf(lon: Double, cusps: DoubleArray): Int {
        for (i in 0 until 12) {
            val start = cusps[i]
            val end = cusps[(i + 1) % 12]
            val span = norm360(end - start)
            val off = norm360(lon - start)
            if (off < span) return i + 1
        }
        return 1
    }

    fun compute(b: NatalBirth): NatalChart {
        val hourLocal = if (b.timeKnown) b.hour + b.minute / 60.0 else 12.0
        val jd = julianDay(b.year, b.month, b.day, hourLocal - b.utcOffset)
        val t = (jd - 2451545.0) / 36525.0
        val eps = obliquity(t)

        var asc = 0.0
        var mc = 270.0
        var placidus = false
        val cusps = DoubleArray(12)
        if (b.timeKnown) {
            val ramc = localSiderealDeg(jd, b.longitude)
            val er = eps * D2R
            val rr = ramc * D2R
            mc = norm360(atan2(sin(rr), cos(rr) * cos(er)) / D2R)
            asc = norm360(
                atan2(cos(rr), -(sin(rr) * cos(er) + tan(b.latitude * D2R) * sin(er))) / D2R
            )
            if (abs(b.latitude) <= 66.0) {
                placidus = true
                val c11 = placidusCusp(ramc, eps, b.latitude, 1.0 / 3.0, true)
                val c12 = placidusCusp(ramc, eps, b.latitude, 2.0 / 3.0, true)
                val c2 = placidusCusp(ramc, eps, b.latitude, 2.0 / 3.0, false)
                val c3 = placidusCusp(ramc, eps, b.latitude, 1.0 / 3.0, false)
                cusps[0] = asc
                cusps[1] = c2
                cusps[2] = c3
                cusps[3] = norm360(mc + 180.0)
                cusps[4] = norm360(c11 + 180.0)
                cusps[5] = norm360(c12 + 180.0)
                cusps[6] = norm360(asc + 180.0)
                cusps[7] = norm360(c2 + 180.0)
                cusps[8] = norm360(c3 + 180.0)
                cusps[9] = mc
                cusps[10] = c11
                cusps[11] = c12
            } else {
                val start = floor(asc / 30.0) * 30.0
                for (i in 0 until 12) cusps[i] = norm360(start + 30.0 * i)
            }
        } else {
            for (i in 0 until 12) cusps[i] = 30.0 * i
        }

        val list = NatalPlanet.values().map { p ->
            val lon = longitudeAt(p, jd)
            val retro = when (p) {
                NatalPlanet.SUN, NatalPlanet.MOON, NatalPlanet.NODE -> false
                else -> angDiff(longitudeAt(p, jd + 0.5), longitudeAt(p, jd - 0.5)) < 0.0
            }
            NatalPlanetPos(p, lon, retro, if (b.timeKnown) houseOf(lon, cusps) else 0)
        }

        val aspects = ArrayList<NatalAspect>()
        val real = list.filter { it.planet != NatalPlanet.NODE }
        for (i in real.indices) {
            for (j in i + 1 until real.size) {
                val sep = abs(angDiff(real[i].longitude, real[j].longitude))
                for (type in NatalAspectType.values()) {
                    val orb = abs(sep - type.angle)
                    if (orb <= type.maxOrb) {
                        aspects.add(NatalAspect(real[i].planet, real[j].planet, type, orb))
                        break
                    }
                }
            }
        }
        aspects.sortBy { it.orb }

        return NatalChart(b, list, asc, mc, cusps, b.timeKnown, placidus, aspects)
    }
}

/** Nơi sinh: tên + tọa độ trung tâm tỉnh/thành. */
data class NatalPlace(val name: String, val lat: Double, val lon: Double)

val NATAL_PLACES_VN: List<NatalPlace> = listOf(
    NatalPlace("Hà Nội", 21.03, 105.85), NatalPlace("TP. Hồ Chí Minh", 10.78, 106.70),
    NatalPlace("Hải Phòng", 20.86, 106.68), NatalPlace("Đà Nẵng", 16.05, 108.20),
    NatalPlace("Cần Thơ", 10.03, 105.78), NatalPlace("An Giang", 10.38, 105.43),
    NatalPlace("Bà Rịa - Vũng Tàu", 10.35, 107.08), NatalPlace("Bắc Giang", 21.27, 106.19),
    NatalPlace("Bắc Kạn", 22.15, 105.83), NatalPlace("Bạc Liêu", 9.29, 105.72),
    NatalPlace("Bắc Ninh", 21.19, 106.07), NatalPlace("Bến Tre", 10.24, 106.38),
    NatalPlace("Bình Định", 13.78, 109.22), NatalPlace("Bình Dương", 10.99, 106.65),
    NatalPlace("Bình Phước", 11.53, 106.90), NatalPlace("Bình Thuận", 10.93, 108.10),
    NatalPlace("Cà Mau", 9.18, 105.15), NatalPlace("Cao Bằng", 22.67, 106.26),
    NatalPlace("Đắk Lắk", 12.67, 108.04), NatalPlace("Đắk Nông", 12.00, 107.69),
    NatalPlace("Điện Biên", 21.39, 103.02), NatalPlace("Đồng Nai", 10.95, 106.82),
    NatalPlace("Đồng Tháp", 10.46, 105.63), NatalPlace("Gia Lai", 13.98, 108.00),
    NatalPlace("Hà Giang", 22.82, 104.98), NatalPlace("Hà Nam", 20.54, 105.91),
    NatalPlace("Hà Tĩnh", 18.34, 105.91), NatalPlace("Hải Dương", 20.94, 106.33),
    NatalPlace("Hậu Giang", 9.78, 105.47), NatalPlace("Hòa Bình", 20.82, 105.34),
    NatalPlace("Hưng Yên", 20.65, 106.05), NatalPlace("Khánh Hòa", 12.24, 109.19),
    NatalPlace("Kiên Giang", 10.01, 105.08), NatalPlace("Kon Tum", 14.35, 108.00),
    NatalPlace("Lai Châu", 22.40, 103.46), NatalPlace("Lâm Đồng", 11.94, 108.44),
    NatalPlace("Lạng Sơn", 21.85, 106.76), NatalPlace("Lào Cai", 22.48, 103.97),
    NatalPlace("Long An", 10.54, 106.41), NatalPlace("Nam Định", 20.43, 106.18),
    NatalPlace("Nghệ An", 18.68, 105.68), NatalPlace("Ninh Bình", 20.25, 105.97),
    NatalPlace("Ninh Thuận", 11.57, 108.99), NatalPlace("Phú Thọ", 21.32, 105.40),
    NatalPlace("Phú Yên", 13.09, 109.31), NatalPlace("Quảng Bình", 17.47, 106.62),
    NatalPlace("Quảng Nam", 15.57, 108.47), NatalPlace("Quảng Ngãi", 15.12, 108.80),
    NatalPlace("Quảng Ninh", 20.95, 107.08), NatalPlace("Quảng Trị", 16.82, 107.10),
    NatalPlace("Sóc Trăng", 9.60, 105.97), NatalPlace("Sơn La", 21.33, 103.91),
    NatalPlace("Tây Ninh", 11.31, 106.10), NatalPlace("Thái Bình", 20.45, 106.34),
    NatalPlace("Thái Nguyên", 21.59, 105.84), NatalPlace("Thanh Hóa", 19.81, 105.78),
    NatalPlace("Thừa Thiên Huế", 16.46, 107.59), NatalPlace("Tiền Giang", 10.36, 106.36),
    NatalPlace("Trà Vinh", 9.95, 106.34), NatalPlace("Tuyên Quang", 21.82, 105.21),
    NatalPlace("Vĩnh Long", 10.25, 105.97), NatalPlace("Vĩnh Phúc", 21.31, 105.60),
    NatalPlace("Yên Bái", 21.72, 104.90)
)
