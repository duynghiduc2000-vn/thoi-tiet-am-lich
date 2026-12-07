package com.mrwind.vn

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer

/**
 * Mã QR ngân hàng theo chuẩn VietQR (NAPAS 247, chuyển khoản tới số tài khoản).
 * Chỉ mã hóa ngân hàng + số tài khoản, KHÔNG có số tiền (người quét tự nhập). Tên chủ tài khoản chỉ để hiển thị,
 * app ngân hàng tự tra tên theo số tài khoản. Tạo hoàn toàn trong máy bằng QrCodeGen, không cần mạng.
 *
 * Danh sách [BANKS]: mã BIN theo danh sách ngân hàng chuyển nhanh NAPAS 247. Thiếu ngân hàng nào thì thêm một dòng.
 */
object BankQr {

    data class Bank(val name: String, val bin: String)

    const val MAX_ACCOUNT = 19
    const val MAX_HOLDER = 40
    private const val MIN_ACCOUNT = 6

    val BANKS: List<Bank> = listOf(
        Bank("Vietcombank", "970436"),
        Bank("VietinBank", "970415"),
        Bank("BIDV", "970418"),
        Bank("Agribank", "970405"),
        Bank("MB Bank", "970422"),
        Bank("Techcombank", "970407"),
        Bank("ACB", "970416"),
        Bank("VPBank", "970432"),
        Bank("TPBank", "970423"),
        Bank("Sacombank", "970403"),
        Bank("HDBank", "970437"),
        Bank("VIB", "970441"),
        Bank("SHB", "970443"),
        Bank("OCB", "970448"),
        Bank("MSB", "970426"),
        Bank("Eximbank", "970431"),
        Bank("SCB", "970429"),
        Bank("SeABank", "970440"),
        Bank("Bản Việt (BVBank)", "970454"),
        Bank("NCB", "970419"),
        Bank("PVcomBank", "970412"),
        Bank("BaoViet Bank", "970438"),
        Bank("LPBank", "970449"),
        Bank("KienlongBank", "970452"),
        Bank("ABBANK", "970425"),
        Bank("VietABank", "970427"),
        Bank("Nam A Bank", "970428"),
        Bank("PG Bank", "970430"),
        Bank("VietBank", "970433"),
        Bank("Saigonbank", "970400"),
        Bank("DongA Bank", "970406"),
        Bank("GPBank", "970408"),
        Bank("Bac A Bank", "970409"),
        Bank("CBBank", "970444"),
        Bank("MBV", "970414"),
        Bank("VRB", "970421"),
        Bank("Co-opBank", "970446"),
        Bank("Indovina Bank", "970434"),
        Bank("Public Bank", "970439"),
        Bank("Hong Leong Bank", "970442"),
        Bank("Shinhan Bank", "970424"),
        Bank("Woori Bank", "970457"),
        Bank("UOB", "970458"),
        Bank("Standard Chartered", "970410"),
        Bank("HSBC", "458761"),
        Bank("CIMB", "422589"),
        Bank("KBank", "668888"),
        Bank("Cake by VPBank", "546034"),
        Bank("Ubank by VPBank", "546035"),
        Bank("Timo", "963388"),
        Bank("Liobank", "963369"),
        Bank("MoMo", "971025"),
        Bank("ZaloPay", "971101"),
        Bank("Viettel Money", "971005"),
        Bank("VNPT Money", "971011")
    )

    fun find(bin: String): Bank? = BANKS.firstOrNull { it.bin == bin }

    /** Bỏ dấu, viết hoa, chỉ giữ chữ cái + khoảng trắng (đúng kiểu tên chủ tài khoản ngân hàng). */
    fun normalizeHolder(raw: String): String {
        val noMarks = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd').replace('Đ', 'D')
        return noMarks.uppercase()
            .filter { it in 'A'..'Z' || it == ' ' }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_HOLDER)
    }

    fun cleanAccount(raw: String): String = raw.filter { it.isDigit() }.take(MAX_ACCOUNT)

    /** Trả về (bin, số tài khoản, tên) đã làm sạch nếu ĐỦ và hợp lệ, ngược lại null. */
    fun sanitize(bin: String, account: String, holder: String): Triple<String, String, String>? {
        val acc = cleanAccount(account)
        val name = normalizeHolder(holder)
        if (find(bin.trim()) == null || acc.length < MIN_ACCOUNT || name.isEmpty()) return null
        return Triple(bin.trim(), acc, name)
    }

    private fun tlv(id: String, value: String) = id + value.length.toString().padStart(2, '0') + value

    /** CRC-16/CCITT-FALSE (đa thức 0x1021, khởi tạo 0xFFFF) theo chuẩn EMVCo. */
    fun crc16(s: String): Int {
        var crc = 0xFFFF
        for (b in s.toByteArray(Charsets.US_ASCII)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc
    }

    /** Chuỗi VietQR tĩnh (không số tiền) tới tài khoản [account] của ngân hàng có mã [bin]. */
    fun payload(bin: String, account: String): String {
        val consumer = tlv("00", bin) + tlv("01", account)
        val merchant = tlv("00", "A000000727") + tlv("01", consumer) + tlv("02", "QRIBFTTA")
        val body = tlv("00", "01") + tlv("01", "11") + tlv("38", merchant) +
            tlv("53", "704") + tlv("58", "VN") + "6304"
        return body + crc16(body).toString(16).uppercase().padStart(4, '0')
    }

    fun matrix(bin: String, account: String): Array<BooleanArray> = QrCodeGen.encode(payload(bin, account))

    /** Ảnh thẻ QR (1080 px rộng) để tải về / chia sẻ: QR + tên ngân hàng + STK + tên chủ tài khoản. */
    fun renderCard(bankName: String, account: String, holder: String, m: Array<BooleanArray>): Bitmap {
        val w = 1080
        val h = 1480
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(AndroidColor.WHITE)

        fun text(s: String, y: Float, size: Float, color: Int, bold: Boolean) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            while (p.measureText(s) > w - 120f && p.textSize > 24f) p.textSize -= 2f
            c.drawText(s, w / 2f, y, p)
        }

        text("MÃ QR CHUYỂN KHOẢN", 130f, 46f, 0xFF666666.toInt(), true)

        val quiet = 4
        val n = m.size
        val module = (840 / (n + 2 * quiet)).coerceAtLeast(4)
        val side = (n + 2 * quiet) * module
        val left = (w - side) / 2f
        val top = 190f
        val path = Path()
        for (r in 0 until n) for (col in 0 until n) if (m[r][col]) {
            val x = left + (col + quiet) * module
            val y = top + (r + quiet) * module
            path.addRect(x, y, x + module, y + module, Path.Direction.CW)
        }
        c.drawPath(path, Paint().apply { isAntiAlias = false; color = 0xFF111111.toInt(); style = Paint.Style.FILL })

        val base = top + side + 100f
        text(bankName, base, 64f, 0xFF111111.toInt(), true)
        text("STK: $account", base + 100f, 76f, 0xFF111111.toInt(), true)
        text(holder, base + 190f, 56f, 0xFF333333.toInt(), false)
        return bmp
    }
}

/** Ba ô nhập (chọn ngân hàng, STK, tên chủ tài khoản). Chỉ hiện khi đang sửa. */
@Composable
internal fun BankQrEditor(
    bankBin: String,
    onBankBin: (String) -> Unit,
    account: String,
    onAccount: (String) -> Unit,
    holder: String,
    onHolder: (String) -> Unit,
    accentColor: Color,
    palette: AdaptivePalette
) {
    var showPicker by remember { mutableStateOf(false) }
    val bank = BankQr.find(bankBin)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassInputCard(
            palette = palette,
            accentColor = accentColor,
            cornerRadius = 14.dp,
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Text(
                    bank?.name ?: "Chọn ngân hàng",
                    color = if (bank != null) palette.textPrimary else palette.textSecondary,
                    fontWeight = if (bank != null) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = accentColor)
            }
        }
        GlassInputField(
            value = account,
            onValueChange = { onAccount(BankQr.cleanAccount(it)) },
            accentColor = accentColor,
            palette = palette,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            label = { Text("Số tài khoản (STK)") },
            modifier = Modifier.fillMaxWidth()
        )
        GlassInputField(
            value = holder,
            onValueChange = { onHolder(it.take(BankQr.MAX_HOLDER)) },
            accentColor = accentColor,
            palette = palette,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            label = { Text("Tên chủ tài khoản") },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showPicker) {
        var query by remember { mutableStateOf("") }
        val list = remember(query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) BankQr.BANKS else BankQr.BANKS.filter { it.name.lowercase().contains(q) }
        }
        LiquidGlassDialog(palette = palette, onDismissRequest = { showPicker = false }) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "Chọn ngân hàng",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.popupTextPrimary
                )
                Spacer(Modifier.height(10.dp))
                GlassInputField(
                    value = query,
                    onValueChange = { query = it },
                    accentColor = accentColor,
                    palette = palette,
                    inPopup = true,
                    singleLine = true,
                    label = { Text("Tìm ngân hàng") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(list) { b ->
                        val sel = b.bin == bankBin
                        Text(
                            b.name,
                            color = if (sel) accentColor else palette.popupTextPrimary,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onBankBin(b.bin)
                                    showPicker = false
                                }
                                .padding(horizontal = 6.dp, vertical = 13.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Mã QR + tên ngân hàng, STK, tên chủ tài khoản + nút Tải ảnh / Chia sẻ. Hiện khi đã Lưu. */
@Composable
internal fun BankQrDisplay(
    bankBin: String,
    account: String,
    holder: String,
    accentColor: Color,
    palette: AdaptivePalette
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bank = BankQr.find(bankBin)
    val matrix = remember(bankBin, account) { try { BankQr.matrix(bankBin, account) } catch (_: Exception) { null } }
    var busy by remember { mutableStateOf(false) }

    suspend fun buildBitmap(): Bitmap? = matrix?.let {
        withContext(Dispatchers.Default) { BankQr.renderCard(bank?.name ?: "", account, holder, it) }
    }

    fun doSave() {
        if (busy) return
        scope.launch {
            busy = true
            val ok = try {
                val bmp = buildBitmap()
                bmp != null && ShareCardHelper.saveToGalleryAsync(context, bmp, "QRNganHang")
            } catch (_: Exception) {
                false
            }
            busy = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu ảnh mã QR vào thư viện" else "Không lưu được ảnh, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doSave()
        else Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải mã QR về máy", Toast.LENGTH_LONG).show()
    }

    fun save() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else doSave()
    }

    fun share() {
        if (busy) return
        scope.launch {
            busy = true
            val ok = try {
                val bmp = buildBitmap()
                bmp != null && CardSharer.share(context, bmp, "QRNganHang")
            } catch (_: Exception) {
                false
            }
            busy = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (matrix != null) {
            // Nền trắng + vùng trắng quanh mã (quiet zone) để app ngân hàng quét dễ
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .padding(18.dp)
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val n = matrix.size
                    val cell = size.minDimension / n
                    for (r in 0 until n) for (c in 0 until n) if (matrix[r][c]) {
                        drawRect(
                            color = Color(0xFF111111),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell + 0.6f, cell + 0.6f)
                        )
                    }
                }
            }
        } else {
            Text("Không tạo được mã QR. Hãy bấm Sửa và kiểm tra lại thông tin.", color = palette.textSecondary)
        }
        Text(bank?.name ?: "", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = accentColor)
        Text("STK: $account", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
        Text(holder, fontSize = 14.sp, color = palette.textPrimary, textAlign = TextAlign.Center)

        if (matrix != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                GlassPillButton(
                    onClick = { save() },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.GLASS,
                    enabled = !busy,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) { Text(if (busy) "Đang tạo..." else "Tải ảnh", fontWeight = FontWeight.Bold) }
                GlassPillButton(
                    onClick = { share() },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.GLASS,
                    enabled = !busy,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) { Text(if (busy) "Đang tạo..." else "Chia sẻ", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
