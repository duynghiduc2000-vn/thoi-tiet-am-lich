package com.mrwind.vn

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Chuyển tiền ủng hộ: mở app ngân hàng qua deeplink VietQR (dl.vietqr.io). */
object DonateTransfer {
    const val ACCOUNT = "3231121997"
    const val HOLDER = "NGUYEN PHUOC DUY"
    private const val BIN = "970422" // MB Bank
    const val CODE_PRICE = 11_997L

    /** Tên trong [BankQr.BANKS] -> mã app trên Android (vietqr.io/deeplink/bank-apps). */
    private val APP_IDS = mapOf(
        "Vietcombank" to "vcb", "VietinBank" to "icb", "BIDV" to "bidv", "Agribank" to "vba",
        "MB Bank" to "mb", "Techcombank" to "tcb", "ACB" to "acb", "VPBank" to "vpb",
        "TPBank" to "tpb", "HDBank" to "hdb", "VIB" to "vib-2", "SHB" to "shb", "OCB" to "ocb",
        "Eximbank" to "eib", "SCB" to "scb", "SeABank" to "seab", "Bản Việt (BVBank)" to "timo",
        "NCB" to "ncb", "PVcomBank" to "pvcb", "BaoViet Bank" to "bvb", "LPBank" to "lpb",
        "KienlongBank" to "klb", "ABBANK" to "abb", "Nam A Bank" to "nab", "Saigonbank" to "sgicb",
        "MBV" to "mbv", "Co-opBank" to "coopbank", "Public Bank" to "pbvn", "Shinhan Bank" to "shbvn",
        "Woori Bank" to "wvn", "CIMB" to "cimb", "Cake by VPBank" to "cake"
    )

    /** App tự điền sẵn ngân hàng nhận, STK, số tiền, nội dung. */
    private val AUTOFILL = setOf("mb", "icb", "bidv", "acb", "ocb")

    fun appId(bank: String): String? = APP_IDS[bank]
    fun autofill(bank: String): Boolean = APP_IDS[bank] in AUTOFILL

    /**
     * Ghép chuỗi tay, không dùng Uri.Builder: Builder đổi "@" thành %40 và mã hóa cả "url",
     * trong khi VietQR yêu cầu giữ nguyên hai thứ này, nếu không app ngân hàng không tự điền.
     */
    fun link(appId: String, amount: Long): Uri {
        var link = "https://dl.vietqr.io/pay?app=$appId"
        if (appId in AUTOFILL) {
            link += "&am=$amount&ba=$ACCOUNT@mb&url=https://www.vietqr.io/deeplink"
        }
        return Uri.parse(link)
    }

    private fun tlv(id: String, value: String) = id + value.length.toString().padStart(2, '0') + value

    /** Chuỗi VietQR có sẵn số tiền (không kèm nội dung). */
    fun payload(amount: Long): String {
        val consumer = tlv("00", BIN) + tlv("01", ACCOUNT)
        val merchant = tlv("00", "A000000727") + tlv("01", consumer) + tlv("02", "QRIBFTTA")
        val body = tlv("00", "01") + tlv("01", "12") + tlv("38", merchant) + tlv("53", "704") +
            tlv("54", amount.toString()) + tlv("58", "VN") + "6304"
        return body + BankQr.crc16(body).toString(16).uppercase().padStart(4, '0')
    }

    fun money(amount: Long): String = "%,d".format(amount).replace(',', '.') + " đ"
}

@Composable
internal fun DonatePopupContent(
    palette: AdaptivePalette,
    accentColor: Color,
    buyCode: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var digits by remember { mutableStateOf("50000") }
    var codes by remember { mutableStateOf(1) }
    var bank by remember { mutableStateOf("MB Bank") }
    var showPicker by remember { mutableStateOf(false) }
    var redirecting by remember { mutableStateOf(false) }
    val amount = if (buyCode) codes * DonateTransfer.CODE_PRICE else digits.toLongOrNull() ?: 0L
    val autofill = DonateTransfer.autofill(bank)
    val appId = DonateTransfer.appId(bank)

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun amountOk(): Boolean = (amount >= 1000L).also { if (!it) toast("Nhập số tiền từ 1.000 đ") }

    fun doSave() {
        if (!amountOk()) return
        scope.launch {
            val ok = try {
                val bmp = withContext(Dispatchers.Default) {
                    BankQr.renderCard(
                        "MB Bank · " + DonateTransfer.money(amount),
                        DonateTransfer.ACCOUNT, DonateTransfer.HOLDER,
                        QrCodeGen.encode(DonateTransfer.payload(amount))
                    )
                }
                ShareCardHelper.saveToGalleryAsync(context, bmp, "QRUngHo")
            } catch (_: Exception) {
                false
            }
            toast(if (ok) "Đã lưu mã QR vào thư viện ảnh" else "Không lưu được mã QR, vui lòng thử lại")
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doSave() else toast("Cần cấp quyền lưu ảnh để tải mã QR về máy")
    }

    fun openBank() {
        if (!amountOk()) return
        if (!autofill) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("STK MB Bank", DonateTransfer.ACCOUNT))
            toast("Đã sao chép STK ${DonateTransfer.ACCOUNT}")
        }
        if (appId != null) redirecting = true
    }

    fun openInBrowser(uri: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            toast("Không mở được app ngân hàng")
        }
    }

    // Dự phòng: WebView không mở được app sau 6 giây thì chuyển sang trình duyệt
    LaunchedEffect(redirecting) {
        if (!redirecting) return@LaunchedEffect
        delay(6000)
        openInBrowser(DonateTransfer.link(appId ?: return@LaunchedEffect, amount))
        redirecting = false
    }

    if (redirecting) {
        LiquidGlassDialog(palette = palette, onDismissRequest = { redirecting = false }) {
            // Nảy nhẹ khi hiện ra
            val pop = remember { Animatable(0.7f) }
            LaunchedEffect(Unit) {
                pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            val loop = rememberInfiniteTransition(label = "redirect")
            // phase chạy 0 -> 1: ba chấm sáng lần lượt từ app sang ngân hàng
            val phase by loop.animateFloat(
                0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase"
            )
            // hai biểu tượng phập phồng luân phiên
            val pulse by loop.animateFloat(
                0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .padding(22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(
                        painter = painterResource(R.drawable.app_icon),
                        contentDescription = null,
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = 1f + 0.08f * pulse
                                scaleY = 1f + 0.08f * pulse
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { i ->
                            val distance = kotlin.math.abs(phase * 4f - 0.5f - i)
                            val glow = (1f - distance).coerceIn(0f, 1f)
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .graphicsLayer {
                                        scaleX = 0.8f + 0.5f * glow
                                        scaleY = 0.8f + 0.5f * glow
                                        alpha = 0.3f + 0.7f * glow
                                    }
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = 1.08f - 0.08f * pulse
                                scaleY = 1.08f - 0.08f * pulse
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                    ) {
                        Text(
                            (appId ?: "").substringBefore('-').uppercase().take(4),
                            color = Color(0xFF141CD6), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp
                        )
                    }
                }
                Text(
                    "Bạn đang được chuyển đến $bank\nđể thực hiện thanh toán",
                    color = palette.popupTextPrimary, fontWeight = FontWeight.Bold,
                    fontSize = 15.sp, textAlign = TextAlign.Center
                )
                // WebView ẩn: tải link VietQR ngầm để trang đó gọi app ngân hàng
                appId?.let { id ->
                    BankLinkWebView(DonateTransfer.link(id, amount)) { redirecting = false }
                }
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.82f).dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(
            if (buyCode) "Mua code" else "Donate", style = MaterialTheme.typography.headlineSmall,
            color = palette.popupTextPrimary, fontWeight = FontWeight.Bold
        )
        if (!buyCode) {
            GlassInputField(
                value = digits,
                onValueChange = { v -> digits = v.filter { it.isDigit() }.take(9) },
                accentColor = accentColor,
                palette = palette,
                inPopup = true,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Số tiền (đ)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(DonateTransfer.money(amount), color = accentColor, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val choices = if (buyCode) listOf("1 code", "2 code", "3 code") else listOf("20k", "50k", "100k")
            choices.forEachIndexed { index, label ->
                val value = listOf("20000", "50000", "100000")[index]
                val selected = if (buyCode) codes == index + 1 else digits == value
                GlassPillButton(
                    onClick = { if (buyCode) codes = index + 1 else digits = value },
                    accentColor = accentColor,
                    palette = palette,
                    style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            }
        }
        Text("Ngân hàng của bạn", color = palette.popupTextPrimary, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
        GlassPopupOutlinedButton(
            palette = palette,
            accentColor = accentColor,
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(bank, color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = accentColor)
        }
        if (!autofill) {
            Text(
                "$bank chưa hỗ trợ điền sẵn. STK sẽ được sao chép, bạn chọn ngân hàng nhận là MB Bank, " +
                    "dán STK và nhập ${DonateTransfer.money(amount)}. Hoặc lưu mã QR rồi quét từ thư viện ảnh trong app ngân hàng." +
                    if (appId == null) " Bạn tự mở app giúp mình nhé." else "",
                color = Color(0xFFFFB74D), fontSize = 12.5.sp, textAlign = TextAlign.Center
            )
            GlassPopupOutlinedButton(
                palette = palette,
                accentColor = accentColor,
                onClick = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                        PackageManager.PERMISSION_GRANTED
                    ) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else doSave()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Lưu mã QR (đã gắn số tiền)", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold) }
        }
        GlassPopupFilledButton(
            palette = palette,
            onClick = { openBank() },
            cornerRadius = 16.dp,
            containerColor = accentColor,
            contentColor = palette.onAccentText,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(
                when {
                    autofill -> "Mở $bank"
                    appId != null -> "Sao chép STK và mở app"
                    else -> "Sao chép STK"
                },
                fontWeight = FontWeight.Bold
            )
        }
        GlassPopupOutlinedButton(
            palette = palette,
            accentColor = accentColor,
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Đóng", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold) }
    }

    // Danh sách giống chỗ tạo mã QR ngân hàng
    if (showPicker) {
        var query by remember { mutableStateOf("") }
        val list = remember(query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) BankQr.BANKS else BankQr.BANKS.filter { it.name.lowercase().contains(q) }
        }
        LiquidGlassDialog(palette = palette, onDismissRequest = { showPicker = false }) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "Chọn ngân hàng", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = palette.popupTextPrimary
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
                        val selected = b.name == bank
                        Text(
                            b.name,
                            color = if (selected) accentColor else palette.popupTextPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    bank = b.name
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

/** WebView 1dp trong suốt. [onOpened] được gọi khi đã bật được app bên ngoài. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BankLinkWebView(link: Uri, onOpened: () -> Unit) {
    AndroidView(
        modifier = Modifier.size(1.dp).alpha(0f),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                // Bỏ dấu hiệu "wv" để trang xử lý giống như trên Chrome
                settings.userAgentString = settings.userAgentString.replace("; wv", "")
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val url = request.url
                        if (url.scheme == "http" || url.scheme == "https") return false
                        try {
                            val intent = if (url.scheme == "intent") {
                                Intent.parseUri(url.toString(), Intent.URI_INTENT_SCHEME).apply {
                                    addCategory(Intent.CATEGORY_BROWSABLE)
                                    component = null
                                    selector = null
                                }
                            } else {
                                Intent(Intent.ACTION_VIEW, url)
                            }
                            view.context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            onOpened()
                        } catch (_: Exception) {
                            // Không có app nhận link: để hết giờ rồi mở bằng trình duyệt
                        }
                        return true
                    }
                }
                loadUrl(link.toString())
            }
        },
        onRelease = { it.destroy() }
    )
}
