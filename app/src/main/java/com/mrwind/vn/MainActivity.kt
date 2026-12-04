package com.mrwind.vn

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.HapticFeedbackConstants
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.SideEffect
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val FEEDBACK_EMAIL = "duynghiduc12@gmail.com"
private const val DEFAULT_BG_MUSIC_VOLUME = 0.25f
private const val CONTACT_FACEBOOK_URL = "https://www.facebook.com/share/1JGhc8m62i/"
private const val CONTACT_XIAOMI_COMMUNITY_URL = "https://new.c.mi.com/vn/user/69262e0d27ba478accf81225d37774a7/"
private const val CONTACT_DONATE_MBBANK_TEXT = "Ủng hộ anh ấy một cốc cà hê qua MBBank: 3231121997"

private val FOOD_AND_DRINK_OPTIONS = listOf(
    "Bún bò Huế",
    "Bánh canh xương",
    "Bánh canh chả cá",
    "Mì xào bò",
    "Mì xào giòn",
    "Cơm tấm sườn bì chả",
    "Bánh canh cá lóc",
    "Bánh bông lan trứng muối",
    "Hủ tiếu nam vang",
    "Pizza",
    "Bánh xèo",
    "Bánh mì thịt",
    "Bánh mì ốp la",
    "Xôi mặn",
    "Xôi đậu (kèm muối mè)",
    "Xôi xoài",
    "Bánh giầy kẹp chả",
    "Kem",
    "Cơm phần công ty",
    "Cơm chay",
    "Mì chay",
    "Bún chay",
    "Phở chay",
    "Phở bò",
    "Phở gà",
    "Phở heo",
    "Xiên bẩn",
    "Trà sữa",
    "Bún đậu mắm tôm",
    "Trà chanh",
    "Trà đào",
    "Trà vải",
    "Trà đường",
    "Bánh kem",
    "Chả cá lã vọng",
    "Cơm gà",
    "Cơm gà xối mỡ",
    "Cơm gà rô ti",
    "Bún thịt xào",
    "Bánh bột lọc trần",
    "Bánh Quai Dạc",
    "Bánh Căn Phan Thiết",
    "Mì Quảng miền Trung",
    "Mì Quảng Phan Thiết",
    "Bánh đa cua",
    "Mì gói",
    "Heo quay da giòn",
    "Bò né",
    "Bò quanh lửa hồng",
    "Bánh mì bơ Campuchia",
    "Chè",
    "Trà xanh",
    "Dép (Troll)",
    "Gạch ống (Troll)",
    "Thùng phi (Troll)",
    "Mì cay 7 cấp độ",
    "Mì tương đen",
    "Bánh đồng xu",
    "Lạp xưởng nướng đá",
    "Trứng vịt lột",
    "Bánh đa trộn",
    "Mì ý",
    "Bánh bao",
    "Ăn cháo đá bát",
    "Ăn dầm nằm dề",
    "Trái cây lắc muối ớt",
    "Bánh ướt lòng gà",
    "Ghẹ sữa chiên giòn",
    "Trứng gà nướng",
    "Bánh tráng nướng Phan Thiết",
    "Bánh tráng kẹp Đà Lạt",
    "Bún thịt nướng",
    "Gà chiên giòn",
    "Lagu thịt vịt",
    "Cơm cà ri",
    "Dorayaki",
    "Tokbokki",
    "Cháo thịt bằm",
    "Cháo lòng",
    "Cháo thịt bò",
    "Cháo gà",
    "Cháo trai",
    "Bò Bít tết",
    "Bánh chưng rán",
    "Trái cây tô",
    "Dokki",
    "Haidilao Hot Pot",
    "Tát (Troll)",
    "Bún nước tương",
    "Cơm chiên cá mặn",
    "Tổ yến",
    "Rau má đậu xanh cốt dừa",
    "Mì vịt tiềm",
    "Mì xá xíu",
    "Cơm bò lúc lắc",
    "Heo sữa quay",
    "Vịt nướng lu",
    "Vịt quay",
    "Cơm hến",
    "Bún ốc",
    "Ốc (Hải sản các loại)",
    "Mochi",
    "Chân gà sốt thái",
    "Bánh tráng trộn",
    "Lẩu",
    "Buffet"
)

private val FOOD_ENJOYMENT_WISHES = listOf(
    "Chúc bạn có một bữa ăn thật ngon miệng và nạp đầy năng lượng nhé!",
    "Ăn uống vui vẻ nha, nhớ thưởng thức chậm rãi cho thật đã!",
    "Chúc món này hợp khẩu vị của bạn và mang lại thật nhiều niềm vui hôm nay!",
    "Nạp năng lượng xong rồi lại tiếp tục ngày mới thật rạng rỡ nhé!",
    "Chúc bạn ăn ngon, uống đã, tâm trạng phơi phới suốt cả ngày!",
    "Một lựa chọn quá chuẩn bài, chúc bạn thưởng thức thật trọn vẹn!",
    "Chúc bạn có một bữa ngon hết sảy và thật nhiều năng lượng tích cực!",
    "Ăn ngon miệng nhé bạn ơi, nhớ uống thêm nước cho cân bằng nha!",
    "Chúc bạn có phút giây ăn uống thư giãn và thật nhiều niềm vui!",
    "Hốc nhanh rồi còn đi làm nhé!",
    "Chúc bạn ăn ngon và mau lên kí!",
    "Món này ngon nè, mình cùng thèm!",
    "Nhanh nhanh đớp thôi!",
    "Ăn nhanh chóng lớn nhé!",
    "Mồm thì chê, mà tay thì bốc!",
    "Chọn món này là đúng bài luôn, ngon tuyệt cú mèo 🐱",
    "Alo alo, món ngon đến đây!",
    "Bạn chọn món này đi! Siêu siêu ngon luôn á!",
    "Chảy nước miếng kìa! Đi ăn lẹ thôi!!!",
    "Ăn nhanh còn bán mình cho tư bản nữa kìa!",
    "Chúc bữa này của bạn thơm ngon tròn vị và ấm lòng hết mức!"
)

private data class FoodChoiceResult(
    val itemName: String,
    val wishText: String
)

private val DAILY_WARM_MESSAGES = listOf(
    "Chúc bạn hôm nay thật nhẹ nhàng, bình yên và gặp nhiều điều dễ thương",
    "Mỗi ngày mới là một cơ hội nhỏ để mỉm cười nhiều hơn một chút",
    "Mong rằng hôm nay mọi việc của bạn đều trôi chảy, êm ái và như ý",
    "Nhớ hít thở sâu, làm chậm lại một nhịp và thương bản thân thêm chút nhé",
    "Chúc bạn một ngày tràn đầy năng lượng lành và những tin vui nho nhỏ",
    "Dù bận rộn đến đâu cũng đừng quên dành cho mình một khoảng nghỉ dịu dàng",
    "Hy vọng hôm nay có ai đó hoặc điều gì đó khiến lòng bạn ấm lên",
    "Chúc bạn bước ra đường gặp gió mát, về nhà thấy lòng nhẹ tênh",
    "Những cố gắng thầm lặng của bạn rồi sẽ nở hoa vào đúng lúc đẹp nhất",
    "Hôm nay hãy cho phép bản thân vui vẻ mà không cần lý do gì cả",
    "Chúc bạn một ngày nhiều tiếng cười, ít âu lo và đủ đầy sự an yên",
    "Từng bước nhỏ vững vàng hôm nay chính là nền móng cho ngày mai rực rỡ",
    "Mong hôm nay của bạn ngọt ngào như một ly trà ấm giữa chiều se lạnh",
    "Chúc bạn giữ được sự lạc quan trong trẻo dù ngày hôm nay có ra sao",
    "Mỗi nụ cười của bạn đều có sức mạnh làm ngày hôm nay đẹp hơn",
    "Chúc bạn làm việc hiệu quả mà vẫn giữ được tinh thần thư thái",
    "Nếu hôm nay hơi mệt, hãy nghỉ ngơi một chút rồi đi tiếp thật nhẹ nhàng",
    "Chúc bạn luôn được bao quanh bởi những người tử tế và chân thành",
    "Ngày mới bắt đầu rồi, chúc bạn đón nhận mọi điều bằng tâm thế thật vui",
    "Mong rằng hôm nay bạn sẽ tìm thấy niềm vui từ những điều giản dị nhất",
    "Chúc bạn sức khỏe dồi dào, tâm hồn sáng trong và nhiều niềm tin",
    "Đừng khắt khe với chính mình quá nhé, hôm nay bạn đã cố gắng rất tốt rồi",
    "Chúc bạn có một ngày thật suôn sẻ, gặp đúng người và làm đúng việc",
    "Ánh nắng dịu dàng đang chờ bạn, chúc một ngày mới thật nhiều hứng khởi",
    "Chúc bạn mọi dự định hôm nay đều thuận buồm xuôi gió",
    "Một ngày bình thường cũng có thể trở nên đặc biệt nếu lòng mình đủ vui",
    "Chúc bạn luôn giữ được nụ cười rạng rỡ trên môi suốt cả ngày dài",
    "Mong hôm nay mang đến cho bạn thật nhiều bình an và sự nhẹ nhõm",
    "Chúc bạn đi đến đâu cũng gặp may mắn và những cái gật đầu thiện cảm",
    "Hãy tận hưởng từng khoảnh khắc nhỏ xinh của ngày hôm nay bạn nhé",
    "Chúc bạn có những phút giây thư giãn thật trọn vẹn sau giờ làm việc",
    "Mọi chuyện rồi sẽ ổn thôi, chúc bạn giữ vững niềm tin và sự bình tĩnh",
    "Chúc bạn hôm nay ăn ngon, ngủ sâu và có thật nhiều năng lượng tích cực",
    "Một lời chúc ấm áp gửi tới bạn cho một ngày mới tràn ngập yêu thương",
    "Chúc bạn biến những điều nhỏ bé hôm nay thành kỷ niệm đáng nhớ",
    "Chúc bạn luôn tự tin, vững vàng và tỏa sáng theo cách riêng của mình",
    "Ngày hôm nay là món quà đẹp, chúc bạn mở ra thật nhiều điều bất ngờ vui",
    "Chúc bạn gác lại muộn phiền và đón nhận ngày mới với trái tim rộng mở",
    "Mong rằng mọi nỗ lực của bạn hôm nay đều được đền đáp xứng đáng",
    "Chúc bạn một ngày thật êm đềm, nhẹ bước và nhiều niềm vui bất chợt",
    "Hãy tin rằng điều tốt đẹp luôn đang trên đường tìm đến với bạn",
    "Chúc bạn hôm nay có thật nhiều khoảnh khắc đáng yêu và ấm áp",
    "Dù hôm nay trôi qua thế nào, bạn vẫn xứng đáng được yêu thương và trân trọng",
    "Chúc bạn khởi đầu ngày mới thật tươi tắn và khép lại thật bình yên",
    "Mong hôm nay của bạn nhẹ như mây trôi và sáng như nắng sớm",
    "Chúc bạn luôn giữ được sự ấm áp trong tim để sưởi ấm cả ngày dài",
    "Một ngày mới với thật nhiều hy vọng tốt lành đang chờ bạn phía trước",
    "Chúc bạn hôm nay chạm tay vào đâu cũng thấy thuận lợi và vui vẻ",
    "Cảm ơn bạn vì đã bước qua ngày hôm nay thật kiên cường và dịu dàng",
    "Chúc bạn một ngày tràn ngập niềm vui, may mắn và những cái ôm ấm áp"
)

private val CHEERFUL_END_ICONS = listOf(
    "🌸", "☀️", "🌻", "✨", "🍀",
    "🌈", "🌼", "🌷", "☀️", "💛",
    "🦋", "🌿", "🎉", "🌟", "🍃"
)

private fun dailyWarmMessageForToday(calendar: Calendar): String {
    val year = calendar.get(Calendar.YEAR)
    val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
    val daySeed = year * 1000 + dayOfYear
    val msgRng = Random(daySeed * 31 + 7)
    val iconRng = Random(daySeed * 97 + 19)

    val message = DAILY_WARM_MESSAGES[msgRng.nextInt(DAILY_WARM_MESSAGES.size)]
    val icon = CHEERFUL_END_ICONS[iconRng.nextInt(CHEERFUL_END_ICONS.size)]
    return "$message $icon"
}

private data class DailyLuckyData(
    val dateKey: String,
    val numberText: String,
    val colorName: String,
    val colorHex: Long,
    val tasks: List<String>
)

private data class LuckyColorOption(
    val name: String,
    val hex: Long
)

private val LUCKY_COLOR_OPTIONS = listOf(
    LuckyColorOption("Xanh ngọc trời", 0xFF4FC3F7L),
    LuckyColorOption("Xanh ngọc bích", 0xFF26A69AL),
    LuckyColorOption("Xanh bạc hà mát", 0xFF4DB6ACL),
    LuckyColorOption("Xanh dương đại dương", 0xFF29B6F6L),
    LuckyColorOption("Xanh coban dịu", 0xFF5C6BC0L),
    LuckyColorOption("Xanh pastel trời", 0xFF81D4FAL),
    LuckyColorOption("Xanh lá rừng", 0xFF66BB6AL),
    LuckyColorOption("Xanh chanh tươi", 0xFF9CCC65L),
    LuckyColorOption("Xanh rêu non", 0xFF8BC34AL),
    LuckyColorOption("Xanh mint pastel", 0xFFA5D6A7L),
    LuckyColorOption("Vàng nắng ấm", 0xFFFFD54FL),
    LuckyColorOption("Vàng chanh nhẹ", 0xFFFFEE58L),
    LuckyColorOption("Hổ phách mật ong", 0xFFFFB74DL),
    LuckyColorOption("Cam đào dịu", 0xFFFF8A65L),
    LuckyColorOption("Cam quýt rực rỡ", 0xFFFFA726L),
    LuckyColorOption("San hô ấm", 0xFFFF7043L),
    LuckyColorOption("Hồng phấn ngọt", 0xFFF48FB1L),
    LuckyColorOption("Hồng san hô", 0xFFF06292L),
    LuckyColorOption("Hồng dâu pastel", 0xFFF8BBD0L),
    LuckyColorOption("Tím oải hương", 0xFFBA68C8L),
    LuckyColorOption("Tím hoa cà", 0xFF9575CDL),
    LuckyColorOption("Tím tử đinh hương", 0xFFCE93D8L),
    LuckyColorOption("Đỏ gạch ấm", 0xFFEF5350L),
    LuckyColorOption("Trắng ngà ngọc trai", 0xFFF5F5F5L)
)

private val LUCKY_SUGGESTED_TASKS = listOf(
    "Pha một ly nước ấm, trà hoặc cà phê và nghỉ giải lao 10 phút",
    "Dọn gọn bàn làm việc, góc học tập hoặc không gian quanh mình",
    "Gửi một tin nhắn hỏi thăm người thân, bạn cũ hoặc đồng nghiệp",
    "Ra ngoài hít thở không khí trong lành và đi bộ nhẹ 10–15 phút",
    "Đọc vài trang sách yêu thích trước khi đi ngủ",
    "Ghi lại 1–2 điều nhỏ khiến bạn thấy vui hoặc biết ơn hôm nay",
    "Uống đủ nước và sắp xếp lại danh sách việc ưu tiên trong ngày",
    "Nghe một bản nhạc hoặc playlist chill để thư giãn đầu óc",
    "Duỗi người, giãn cơ vai gáy sau khi ngồi lâu một chỗ",
    "Kiểm tra lại điện thoại, xóa bớt ảnh/file rác cho nhẹ bộ nhớ",
    "Tự thưởng cho mình một món ăn nhẹ hoặc món uống ngon miệng",
    "Lên kế hoạch nhỏ cho ngày mai để hôm nay bớt áp lực hơn",
    "Chụp một bức ảnh lưu giữ khoảnh khắc đẹp hoặc bầu trời hôm nay",
    "Ngồi yên lặng nhắm mắt thư giãn 5 phút giữa giờ bận rộn",
    "Xem lại một mục tiêu cá nhân và hoàn thành một bước nhỏ nhất",
    "Dọn sạch giỏ rác hoặc sắp xếp lại các thư mục trên máy/điện thoại",
    "Chăm sóc cây xanh, thú cưng hoặc lau chùi mặt bàn gọn gàng",
    "Viết vài dòng nhật ký ngắn về cảm xúc hiện tại của bạn",
    "Tắt thông báo không cần thiết trong 30 phút để tập trung trọn vẹn",
    "Học thêm một mẹo nhỏ, từ vựng mới hoặc kiến thức thú vị",
    "Chuẩn bị sẵn quần áo hoặc đồ dùng cần thiết cho buổi tiếp theo",
    "Mỉm cười và nói lời cảm ơn chân thành với ai đó hôm nay",
    "Kiểm tra chi tiêu nhỏ trong ngày để giữ cân bằng ngân sách",
    "Ngâm chân nước ấm hoặc rửa mặt bằng nước mát cho tỉnh táo",
    "Thử một góc ngồi mới hoặc mở cửa sổ đón ánh sáng tự nhiên",
    "Hoàn thành dứt điểm một việc lặt vặt bạn đã trì hoãn trước đó",
    "Xem một video hài ngắn hoặc nội dung nhẹ nhàng giúp giải trí",
    "Gọi điện ngắn hỏi thăm gia đình nếu đang ở xa",
    "Sắp xếp lại tủ sách hoặc kệ đồ để dễ tìm khi cần",
    "Tập vài động tác hít thở sâu 4-7-8 để giữ tâm trạng bình tĩnh",
    "Lau sạch màn hình điện thoại, kính mắt hoặc bàn phím",
    "Tự khen bản thân vì một điều tốt bạn đã làm trong tuần này",
    "Nghe một podcast ngắn về chủ đề bạn quan tâm",
    "Đi ngủ sớm hơn thường lệ một chút để hồi phục năng lượng",
    "Khởi động nhẹ hoặc vươn vai ngay khi vừa thức dậy",
    "Dành 15 phút làm một việc hoàn toàn vì sở thích cá nhân"
)

private object DailyLuckyHelper {
    private const val PREFS_NAME = "daily_lucky_prefs"
    private const val KEY_DATE = "lucky_date_key"
    private const val KEY_NUMBER = "lucky_number_text"
    private const val KEY_COLOR_NAME = "lucky_color_name"
    private const val KEY_COLOR_HEX = "lucky_color_hex"
    private const val KEY_TASKS = "lucky_tasks_joined"

    fun todayKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }
        return fmt.format(Date(TrueTime.now()))
    }

    fun getTodayLuckyIfExists(context: Context): DailyLuckyData? {
        val today = todayKey()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_DATE, null) ?: return null
        if (savedDate != today) return null

        val numberText = prefs.getString(KEY_NUMBER, null) ?: return null
        val colorName = prefs.getString(KEY_COLOR_NAME, null) ?: return null
        val colorHex = prefs.getLong(KEY_COLOR_HEX, 0L)
        val rawTasks = prefs.getString(KEY_TASKS, "") ?: ""
        val tasks = rawTasks.split("||").map { it.trim() }.filter { it.isNotEmpty() }
        if (colorHex == 0L || tasks.isEmpty()) return null

        return DailyLuckyData(
            dateKey = savedDate,
            numberText = numberText,
            colorName = colorName,
            colorHex = colorHex,
            tasks = tasks.take(2)
        )
    }

    fun getOrCreateTodayLucky(context: Context): DailyLuckyData {
        getTodayLuckyIfExists(context)?.let { return it }

        val today = todayKey()
        val rng = Random(System.nanoTime())
        val number = rng.nextInt(1, 100)
        val numberText = number.toString().padStart(2, '0')
        val color = LUCKY_COLOR_OPTIONS[rng.nextInt(LUCKY_COLOR_OPTIONS.size)]
        val taskCount = rng.nextInt(1, 3)
        val pickedTasks = LUCKY_SUGGESTED_TASKS.shuffled(rng).take(taskCount)

        val data = DailyLuckyData(
            dateKey = today,
            numberText = numberText,
            colorName = color.name,
            colorHex = color.hex,
            tasks = pickedTasks
        )

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DATE, data.dateKey)
            .putString(KEY_NUMBER, data.numberText)
            .putString(KEY_COLOR_NAME, data.colorName)
            .putLong(KEY_COLOR_HEX, data.colorHex)
            .putString(KEY_TASKS, data.tasks.joinToString("||"))
            .commit()

        return data
    }
}

/** Vị trí + kích thước cửa sổ Activity trên màn hình (để đổi toạ độ màn hình -> toạ độ cửa sổ). */
private fun Context.activityWindowInfo(): Pair<IntOffset, IntSize> {
    var c: Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) {
            val decor = c.window.decorView
            val loc = IntArray(2)
            decor.getLocationOnScreen(loc)
            return IntOffset(loc[0], loc[1]) to IntSize(decor.width, decor.height)
        }
        c = c.baseContext
    }
    return IntOffset.Zero to IntSize.Zero
}

/**
 * Đặt thẻ tên NGAY TRÊN ĐẦU nút (căn giữa theo nút), cách nút một khoảng nhỏ,
 * và luôn giữ thẻ nằm trọn trong màn hình (nút ở góc cũng không bị cắt).
 * Toạ độ nút được truyền vào là toạ độ trong cửa sổ Activity nên đúng cả khi nút
 * nằm bên trong một Popup khác (thẻ sổ xuống).
 */
private class TooltipAboveAnchorPositionProvider(
    private val anchor: IntRect,
    private val activityWindowSize: IntSize,
    private val gapPx: Int,
    private val edgeMarginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val winW = if (activityWindowSize.width > 0) activityWindowSize.width else windowSize.width
        val centeredX = anchor.left + (anchor.width - popupContentSize.width) / 2
        val maxX = (winW - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val x = centeredX.coerceIn(edgeMarginPx, maxX)

        val aboveY = anchor.top - popupContentSize.height - gapPx
        val y = if (aboveY >= edgeMarginPx) aboveY else anchor.bottom + gapPx
        return IntOffset(x, y)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CircleActionTooltipWrapper(
    tooltipText: String,
    palette: AdaptivePalette,
    accentColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressFeedback: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressFeedback && pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 650f),
        label = "circleActionPress"
    )
    var showTooltip by remember { mutableStateOf(false) }
    var tooltipAnchor by remember { mutableStateOf<IntRect?>(null) }
    var windowSize by remember { mutableStateOf(IntSize.Zero) }
    val anchorCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnClick by rememberUpdatedState(onClick)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .onGloballyPositioned { anchorCoordinates[0] = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        kotlinx.coroutines.coroutineScope {
                            // Phân biệt nhấn giữ (hiện thẻ tên) và chạm nhanh (bấm nút)
                            var longPressed = false
                            val timerJob = launch {
                                delay(260L)
                                longPressed = true
                                val coords = anchorCoordinates[0]
                                if (coords != null && coords.isAttached) {
                                    val topLeft = coords.localToScreen(Offset.Zero)
                                    val (origin, size) = context.activityWindowInfo()
                                    val left = topLeft.x.roundToInt() - origin.x
                                    val top = topLeft.y.roundToInt() - origin.y
                                    tooltipAnchor = IntRect(
                                        left = left,
                                        top = top,
                                        right = left + coords.size.width,
                                        bottom = top + coords.size.height
                                    )
                                    windowSize = size
                                    showTooltip = true
                                }
                            }
                            val released = tryAwaitRelease()
                            pressed = false
                            timerJob.cancel()
                            showTooltip = false
                            if (released && !longPressed && currentEnabled) {
                                currentOnClick()
                            }
                        }
                    }
                )
            }
    ) {
        if (pressFeedback) {
            // Chỉ thu nhỏ phần hiển thị (graphicsLayer), không đổi bố cục và không đẩy nút bên cạnh
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            ) {
                content()
            }
        } else {
            content()
        }

        val anchor = tooltipAnchor
        if (showTooltip && anchor != null && tooltipText.isNotBlank()) {
            val positionProvider = remember(anchor, windowSize) {
                TooltipAboveAnchorPositionProvider(
                    anchor = anchor,
                    activityWindowSize = windowSize,
                    gapPx = with(density) { 10.dp.roundToPx() },
                    edgeMarginPx = with(density) { 8.dp.roundToPx() }
                )
            }
            Popup(
                popupPositionProvider = positionProvider,
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    clippingEnabled = false
                )
            ) {
                LiquidGlassPopupSurface(
                    palette = palette,
                    cornerRadius = 16.dp,
                    fillWidth = false,
                    shadowElevation = 10.dp,
                    modifier = Modifier.width(112.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tooltipText,
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 250,
                                velocity = 28.dp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBarQuickMenuButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(35.dp)
            .popPressClickable(onClick = onClick)
            .glassSurface(
                opaqueBase = true,
                palette = palette,
                accentColor = accentColor,
                cornerRadius = 12.dp,
                borderColor = accentColor.copy(alpha = if (isExpanded) 0.90f else 0.45f)
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val w = size.width
                val h = size.height
                val strokeW = 1.8.dp.toPx()
                val ys = listOf(h * 0.24f, h * 0.50f, h * 0.76f)
                ys.forEach { y ->
                    drawLine(
                        color = accentColor,
                        start = Offset(w * 0.14f, y),
                        end = Offset(w * 0.86f, y),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBarShareCardButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Chia sẻ thẻ thời tiết",
    modifier: Modifier = Modifier
) {
    val iconScale: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "share_card_idle")
        iconScale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "share_card_idle_scale"
        ).value
    } else {
        iconScale = 1f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🖼️",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBarLiXiButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Lắc lì xì",
    modifier: Modifier = Modifier
) {
    val tilt: Float
    val scale: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_lixi_anim")
        tilt = transition.animateFloat(
            initialValue = -12f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lixi_btn_tilt"
        ).value
        scale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lixi_btn_scale"
        ).value
    } else {
        tilt = 0f
        scale = 1f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = Color(0xFFE53935).copy(alpha = 0.60f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🧧",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = tilt
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBarXamButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Rút xăm đầu năm",
    modifier: Modifier = Modifier
) {
    val tilt: Float
    val scale: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_xam_anim")
        tilt = transition.animateFloat(
            initialValue = -12f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "xam_btn_tilt"
        ).value
        scale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "xam_btn_scale"
        ).value
    } else {
        tilt = 0f
        scale = 1f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = Color(0xFFF9A825).copy(alpha = 0.60f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🎋",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = tilt
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBarCheckInButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Điểm danh & huy hiệu",
    modifier: Modifier = Modifier
) {
    val scale: Float
    val tilt: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_checkin_anim")
        scale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "checkin_btn_scale"
        ).value
        tilt = transition.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "checkin_btn_tilt"
        ).value
    } else {
        scale = 1f
        tilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = Color(0xFFFF8A3D).copy(alpha = 0.60f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "📅",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = tilt
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBarFoodChoiceButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Gợi ý món ăn",
    modifier: Modifier = Modifier
) {
    val scale: Float
    val tilt: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_food_choice_anim")
        scale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "food_btn_scale"
        ).value
        tilt = transition.animateFloat(
            initialValue = -7f,
            targetValue = 7f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "food_btn_tilt"
        ).value
    } else {
        scale = 1f
        tilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🍽️",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = tilt
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBarLuckyButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    isRolling: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Số may mắn",
    modifier: Modifier = Modifier
) {
    val iconScale: Float
    val iconTilt: Float
    if (isRolling) {
        val transition = rememberInfiniteTransition(label = "top_lucky_btn_pulse")
        iconScale = transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lucky_btn_scale"
        ).value
        iconTilt = transition.animateFloat(
            initialValue = -12f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lucky_btn_tilt"
        ).value
    } else if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_lucky_idle_anim")
        iconScale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lucky_idle_scale"
        ).value
        iconTilt = transition.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "lucky_idle_tilt"
        ).value
    } else {
        iconScale = 1f
        iconTilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        enabled = !isRolling,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = if (isRolling) 0.85f else 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🍀",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                        rotationZ = iconTilt
                    }
                )
            }
        }
    }
}

// ============================================================
// LẮC LÌ XÌ (chỉ xuất hiện từ mùng 1 đến mùng 5 Tết = 1..5 tháng Giêng Âm lịch)
// ============================================================

/** Bật true để thử tính năng ngoài dịp Tết. NHỚ ĐỂ false khi phát hành. */
private const val LIXI_FORCE_SHOW_FOR_TESTING = false
private const val LIXI_FIRST_DAY = 1
private const val LIXI_LAST_DAY = 5
/** Ngưỡng lực lắc (đơn vị g; 1g = đứng yên). Thấp hơn = nhạy hơn. */
private const val LIXI_SHAKE_THRESHOLD_G = 2.4f

private val LIXI_AMOUNTS = listOf(5_000, 10_000, 20_000, 30_000, 40_000, 50_000, 100_000, 200_000)

/**
 * Trọng số (tổng = 100 => cũng là % xác suất) tương ứng từng mốc ở LIXI_AMOUNTS.
 * Mốc càng nhỏ càng dễ ra (5.000đ nhiều nhất); 50.000đ / 100.000đ / 200.000đ hiếm.
 * Muốn chỉnh tỉ lệ chỉ cần sửa dãy số này (giữ nguyên số phần tử).
 */
private val LIXI_WEIGHTS = listOf(32, 24, 16, 11, 8, 5, 3, 1)

private fun pickLiXiAmount(): Int {
    var r = Random.nextInt(LIXI_WEIGHTS.sum())
    for (i in LIXI_AMOUNTS.indices) {
        r -= LIXI_WEIGHTS[i]
        if (r < 0) return LIXI_AMOUNTS[i]
    }
    return LIXI_AMOUNTS.first()
}

private val LIXI_WISHES = listOf(
    "Chúc mừng năm mới, vạn sự như ý, an khang thịnh vượng!",
    "Năm mới phát tài phát lộc, tiền vào như nước!",
    "Sức khỏe dồi dào, gia đình sum vầy, hạnh phúc trọn vẹn!",
    "Mã đáo thành công, công danh rạng rỡ, năm mới thắng lớn!",
    "Xuân sang tài lộc đầy nhà, vui vẻ cả năm, bình an cả đời!",
    "Ăn Tết thật no, đón xuân thật vui, năm mới đổi đời nhé!",
    "Chúc bạn tiền vào như nước sông Đà, tiền ra nhỏ giọt như cà phê phin!",
    "Năm mới ít deadline, nhiều lương thưởng, thêm thật nhiều niềm vui!",
    "Một năm mới tràn đầy năng lượng, tình yêu và may mắn!",
    "Cung chúc tân xuân, phúc lộc thọ khang ninh!",
    "Năm mới càng ngày càng xinh đẹp, giàu có và bình an!",
    "Chúc bạn năm mới mọi điều ước đều thành sự thật!",
    "Tết đến xuân về, tiền đầy túi, vui đầy nhà!",
    "Năm mới gặp nhiều quý nhân, làm đâu thắng đó!",
    "Chúc bạn năm mới cười thật nhiều, lo thật ít, lộc thật đầy!",
    "Xuân này hơn hẳn xuân qua, phúc lộc đầy nhà, vạn sự hanh thông!",
    "Chúc bạn một năm nhiều niềm vui bất ngờ và những tin vui nối tiếp!",
    "Đầu năm khai lộc, cả năm thuận buồm xuôi gió!",
    "Năm mới bình an, tâm an, thân khỏe, việc thành!",
    "Chúc bạn lì xì đầu năm hên cả năm, nhận lộc không ngừng nghỉ!"
)

private fun liXiLuckyNote(amount: Int): String = when {
    amount >= 200_000 -> "Siêu đại lộc! Cả năm hên không đếm xuể!"
    amount >= 100_000 -> "Đại lộc! Bạn là con cưng của may mắn!"
    amount >= 50_000 -> "Trúng lớn rồi, hên quá!"
    amount >= 40_000 -> "Lộc vào như nước, hên ghê!"
    amount >= 30_000 -> "Lộc lớn dần rồi nhé!"
    amount >= 20_000 -> "Tài lộc đang gõ cửa!"
    amount >= 10_000 -> "Lộc đầu năm đã đến!"
    else -> "Lộc nhỏ, vui to!"
}

private fun formatLiXiAmount(amount: Int): String =
    amount.toString().reversed().chunked(3).joinToString(".").reversed() + "đ"

private data class LiXiResult(val amount: Int, val wish: String)

// ===================== RÚT XĂM ĐẦU NĂM (mùng 1..5 Tết, cùng điều kiện với lì xì) =====================

private val XAM_GRADE_NAMES = listOf("Đại cát", "Thượng cát", "Trung cát", "Tiểu cát", "Bình", "Cần thận trọng")
private val XAM_GRADE_COLORS = listOf(
    Color(0xFFF9A825), Color(0xFF43A047), Color(0xFF26A69A),
    Color(0xFF42A5F5), Color(0xFF90A4AE), Color(0xFFEF6C00)
)
private val XAM_DOMAINS = listOf("Công danh", "Tài lộc", "Tình duyên", "Sức khỏe")
private val XAM_DIRECTIONS = listOf("Đông", "Tây", "Nam", "Bắc", "Đông Bắc", "Đông Nam", "Tây Bắc", "Tây Nam")
private val XAM_LUCKY_COLORS = listOf("Đỏ", "Vàng", "Xanh lá", "Xanh dương", "Hồng", "Trắng", "Tím", "Cam")

private data class XamVerse(val grade: Int, val line1: String, val line2: String)

private data class XamResult(
    val number: Int,
    val grade: Int,
    val line1: String,
    val line2: String,
    val overview: String,
    val readings: List<Pair<String, String>>,
    val advice: String,
    val direction: String,
    val color: String
)

/**
 * 100 quẻ xăm (mỗi quẻ một câu thơ lục bát riêng) chia theo 6 mức: 8 Đại cát, 16 Thượng cát, 24 Trung cát,
 * 24 Tiểu cát, 18 Bình, 10 Cần thận trọng. Mỗi chuỗi là "câu 6 | câu 8".
 */
private val XAM_VERSES_BY_GRADE: List<List<String>> = listOf(
    // 0 - Đại cát
    listOf(
        "Xuân sang hoa nở đầy sân|Lộc vàng gõ cửa, quý nhân đến cùng",
        "Rồng bay phượng múa đón xuân|Công thành danh toại, muôn phần hanh thông",
        "Mai vàng rực rỡ trước hiên|Trăm điều như ý, ngàn duyên đủ đầy",
        "Gió xuân thổi đến nhà ta|Vàng son đầy cửa, thuận hòa trong ngoài",
        "Dê vàng đón Tết vào nhà|Phúc lành theo bước, đậm đà niềm vui",
        "Trời quang mây tạnh sáng ngời|Vạn sự tốt lành, người người mến thương",
        "Nước xuôi thuyền chạy thuận dòng|Bến vàng đã đến, thỏa lòng ước mơ",
        "Đầu năm gặp vận hanh thông|Cầu gì được nấy, thong dong cả mùa"
    ),
    // 1 - Thượng cát
    listOf(
        "Gió xuân đưa lối bình an|Làm ăn thuận lợi, muôn ngàn niềm vui",
        "Tết về rộn rã khắp nơi|Cười vang tiếng pháo, đón lời chúc xuân",
        "Trước sân đào thắm nở hoa|Quý nhân nâng đỡ, nhà ta thêm vui",
        "Đường xa có bạn đồng hành|Gian nan rồi sẽ thành danh thôi mà",
        "Mây tan trời rạng sớm mai|Bao điều may mắn lâu dài đón chờ",
        "Lúa xuân xanh mướt đồng quê|Mùa màng bội thu nặng nề niềm vui",
        "Hoa đào chúm chím đầu cành|Duyên lành đang đến nên thành đôi ta",
        "Mưa xuân lất phất nhẹ nhàng|Gieo bao hạt giống sẽ càng nở hoa",
        "Tiếng cười vang khắp xóm làng|Công việc suôn sẻ vững vàng bước đi",
        "Bánh chưng xanh biếc thơm lừng|Sum vầy một mái vui mừng khôn nguôi",
        "Cả nhà quây quần ấm no|Năm mới bình yên chẳng lo chẳng sầu",
        "Quán xuân đông khách ra vào|Buôn bán thuận lợi ngày nào cũng vui",
        "Học hành chăm chỉ ngày đêm|Thi cử đỗ đạt êm đềm lối đi",
        "Một lòng tin tưởng vào mình|Mọi điều rồi sẽ hiển vinh một ngày",
        "Bạn bè bốn phương tìm về|Cùng nhau chung sức thỏa thuê ước nguyện",
        "Khách xa đến chốn quê nhà|Mang theo may mắn vào ra thuận hòa"
    ),
    // 2 - Trung cát
    listOf(
        "Việc nhỏ làm kỹ mới thành|Ân cần từng bước việc lành sẽ nên",
        "Đừng vội đừng nóng trong lòng|Chậm mà chắc chắn thong dong đến nơi",
        "Kiên trì từng bước mỗi ngày|Quả ngọt rồi sẽ trao tay đúng mùa",
        "Gặp người giúp sức giữa đường|Biết ơn đáp nghĩa tình thương vẹn bền",
        "Tiền tài đến chậm mà bền|Giữ gìn từng đồng vững nền mai sau",
        "Hôm nay mây phủ xa xa|Mai sau nắng đẹp nở hoa khắp vùng",
        "Lời hay ý đẹp nói ra|Lòng người cởi mở nhà nhà đón chào",
        "Biết đủ thì lòng thảnh thơi|Nhìn xa trông rộng gặp thời vẫn vui",
        "Bạn cũ gặp lại đầu năm|Chuyện xưa nhắc lại tình thâm vẹn tròn",
        "Đi xa nhớ gửi lời nhà|Về quê đón Tết mẹ cha vui vầy",
        "Thương người rồi sẽ được thương|Gieo nhân hiền hậu mở đường phúc ban",
        "Thời gian là bạn tri âm|Cứ chăm gieo hạt rồi tâm an lành",
        "Giữ lời hứa với bạn bè|Uy tín gây dựng đường về rộng thênh",
        "Ăn xong chén mứt ngọt lành|Lòng thêm hy vọng mong thành điều xưa",
        "Xin chớ so đo hơn thua|Nhường nhau một bước nắng mưa cũng hòa",
        "Chợ xuân đông đúc vui sao|Mua may bán đắt lời cao đầy tay",
        "Sức khỏe là của quý đầu|Ăn ngon ngủ kỹ ưu sầu nhẹ tênh",
        "Chân thành trao một nụ cười|Nhận về thiện cảm rạng ngời chốn xa",
        "Một lời nhắn nhủ mẹ cha|Bình tâm đón Tết thuận hòa trong nhà",
        "Đường lên phía trước còn dài|Nhưng nhờ ý chí tương lai sáng ngời",
        "Nắng chiều rọi xuống mái hiên|Bình yên một chốn bao phiền muộn tan",
        "Trà thơm một chén sớm mai|Lòng nhẹ như gió ngày dài thảnh thơi",
        "Trăng rằm tỏa sáng đêm xuân|Lòng người đoàn tụ muôn phần an vui",
        "Hoa mai vàng thắm bên thềm|Gặp điều may mắn ấm êm lòng người"
    ),
    // 3 - Tiểu cát
    listOf(
        "Việc tuy nhỏ nhưng có duyên|Biết tiến biết lùi bình yên đủ đầy",
        "Tiền tài tuy ít mà đều|Dành dụm chắt chiu thêm nhiều niềm vui",
        "Có chút may mắn trong tay|Giữ cho cẩn thận ngày ngày bình an",
        "Chuyến đi nho nhỏ đầu xuân|Mang về kỷ niệm muôn phần thú vui",
        "Cầu duyên chưa vội đến nơi|Cứ yêu thương mãi rồi người đến thôi",
        "Việc học còn nhiều gian nan|Siêng năng chăm chỉ hân hoan sẽ về",
        "Sức khỏe cần nghỉ ngơi thêm|Bớt thức bớt nghĩ êm đềm lòng ta",
        "Gặp người xa lạ trên đường|Cười chào thân thiện vấn vương nhẹ nhàng",
        "Hôm nay chưa tỏ lòng nhau|Đợi thêm ít bữa trước sau cũng thành",
        "Lộc nhỏ cũng đáng nâng niu|Chắt chiu từng chút ít nhiều cũng vui",
        "Công việc đang chờ thời cơ|Kiên nhẫn thêm chút ước mơ sẽ gần",
        "Gió nhẹ lay động cành mai|Tin vui nho nhỏ ghé ngay cửa nhà",
        "Bạn bè góp chút tấm lòng|Việc không quá khó thong dong hoàn thành",
        "Đừng ngại bước chân đầu tiên|Đường xa thành gần bình yên dần dần",
        "Một cành lộc nhỏ đầu xuân|Hái về may mắn muôn phần đủ đầy",
        "Biết cười trước cả gian nan|Rồi ra cũng sẽ bình an mà thôi",
        "Hợp tác cùng bạn thân quen|Chia nhau lợi ích bình yên cả hai",
        "Chiều xuân nắng nhạt chân trời|Hoàng hôn rồi cũng rạng ngời ngày sau",
        "Chút phiền muộn thoáng qua thôi|Mở lòng đón gió tìm nơi an lành",
        "Quanh mình có người tử tế|Cứ tin điều thiện đừng e ngại gì",
        "Bước chân nhẹ giữa phố đông|Gặp may bất chợt mở lòng đón xuân",
        "Chăm chút cho cả gia đình|Mái nhà ấm áp thanh bình dài lâu",
        "Nụ cười tươi chốn sớm mai|Mang theo may mắn đủ đầy cả năm",
        "Chén trà đầu năm thơm nồng|Chuyện vui chuyện thật ấm lòng người xa"
    ),
    // 4 - Bình
    listOf(
        "Mọi sự cứ để tự nhiên|Không quá thuận lợi cũng yên ổn lòng",
        "Năm mới chớ vội hơn thua|Trước sau rồi cũng đến mùa gặt vui",
        "Ngày thường như những ngày thường|Bình bình đạm đạm tình thương vẫn đầy",
        "Đứng trước ngã rẽ cuộc đời|Nghe lòng mình nói rạng ngời hướng đi",
        "Của tiền chỉ đủ vừa lòng|Lòng đủ thì thấy mênh mông cả trời",
        "Công việc ổn định như xưa|Cứ làm cho tốt đợi chưa tới giờ",
        "Chuyện tình chưa rõ đầu đuôi|Thong thả mà đợi tuổi đời còn xuân",
        "Sức khỏe vẫn giữ như thường|Đi bộ mỗi sáng hướng dương mỉm cười",
        "Bạn bè chẳng gặp cũng thương|Một lời thăm hỏi dặm đường cũng gần",
        "Mưa nắng thất thường đầu năm|Cứ yên tâm bước âm thầm gặp may",
        "Bước qua cửa ngõ đầu xuân|Không đòi hỏi nhiều muôn phần nhẹ nhàng",
        "Mọi điều tùy duyên mà thôi|Gặp thì mừng đón mất thời chẳng than",
        "Bình thường là phúc lớn rồi|Nhà yên cửa ấm ngồi cười bên nhau",
        "Đi qua một năm dài lâu|Thêm điều trải nghiệm thêm màu tương lai",
        "Con đường phía trước mờ sương|Cứ đi rồi sẽ thấy đường dần ra",
        "Đừng so mình với người ta|Mỗi người một nẻo một nhà một duyên",
        "Nghỉ ngơi cũng là tiến lên|Dưỡng sức đầu năm bền bền về sau",
        "Hôm nay yên ả bình thường|Mai kia sẽ có chuyện thương chuyện vui"
    ),
    // 5 - Cần thận trọng
    listOf(
        "Chớ vội tin lời đường mật|Kiểm tra kỹ lưỡng mới thật yên lòng",
        "Tiền bạc chớ nên tiêu hoang|Giữ ví giữ túi vững vàng đầu năm",
        "Đi xa nhớ giữ gìn thân|Chậm chân một chút muôn phần bình an",
        "Lời ra nhớ giữ nhẹ nhàng|Nhún nhường một chút sẽ càng bình an",
        "Chớ tham việc lớn quá tay|Lượng sức mà làm thấy ngay lối về",
        "Sức khỏe cần giữ cho mình|Ăn uống điều độ an bình mới lâu",
        "Giận dữ làm hỏng việc lành|Hít sâu một hơi nhẹ tênh lòng mình",
        "Việc chưa chắc chớ ký tên|Đọc kỹ điều khoản bình yên về sau",
        "Đêm khuya chớ thức quá lâu|Ngủ ngon dậy sớm ưu sầu cũng tan",
        "Cẩn thận lửa đỏ trong nhà|Bếp xuân nhớ tắt hiền hòa thêm vui"
    )
)

/** Bộ 100 quẻ, xáo trộn theo hạt giống cố định => "Xăm số N" luôn ứng với cùng một câu thơ. */
private val XAM_DECK: List<XamVerse> by lazy {
    XAM_VERSES_BY_GRADE
        .flatMapIndexed { grade, list ->
            list.map { s ->
                val parts = s.split("|")
                XamVerse(grade, parts[0].trim(), parts[1].trim())
            }
        }
        .shuffled(Random(2027))
}

/** Lời luận chung theo mức xăm: [mức][câu]. */
private val XAM_OVERVIEWS: List<List<String>> = listOf(
    listOf(
        "Quẻ đại cát: vận khí đầu năm rất vượng, làm gì cũng có quý nhân phù trợ.",
        "Trời thuận, đất hòa, người giúp: năm mới mở ra nhiều cơ hội hiếm có.",
        "Phúc đức dày, lộc xuân đến sớm, đây là quẻ nên mạnh dạn hành động.",
        "Một quẻ rạng rỡ: điều ấp ủ lâu nay có cơ hội thành sự thật.",
        "Vận xuân hanh thông, tâm sáng việc thành, cả năm nhiều tin vui."
    ),
    listOf(
        "Quẻ thượng cát: vận tốt, đi đâu cũng gặp thuận lợi, chỉ cần bền lòng.",
        "Gió xuân thuận chiều, việc làm có kết quả nếu bạn kiên trì.",
        "Năm mới nhiều điềm lành, cẩn trọng thêm chút nữa là trọn vẹn.",
        "Phúc lộc đang đến gần, người quanh bạn là điểm tựa vững.",
        "Đây là quẻ đẹp, đủ đầy và nhiều hy vọng, nên tin vào bước đi của mình."
    ),
    listOf(
        "Quẻ trung cát: vận khí khá tốt, kết quả đến từ sự bền bỉ của bạn.",
        "Không quá rực rỡ nhưng vững vàng, càng đi càng thấy thuận.",
        "Có thuận có nghịch, nhưng nghịch chỉ nhẹ và đều qua được.",
        "Vận xuân đang lên dần, nên tích lũy và chuẩn bị.",
        "Quẻ cho thấy năm nay thành quả đến từ sự chăm chỉ và tử tế."
    ),
    listOf(
        "Quẻ tiểu cát: lộc nhỏ nhưng chắc, hợp với người biết đủ và biết chờ.",
        "Vận khí nhẹ nhàng, may mắn đến từng chút một.",
        "Chưa phải năm bứt phá, nhưng là năm bình yên để gây dựng.",
        "Có điều tốt xen kẽ vài điều cần cân nhắc, nhìn chung vẫn thuận.",
        "Quẻ nhắc bạn trân trọng những niềm vui nhỏ ngay trước mắt."
    ),
    listOf(
        "Quẻ bình: không tốt không xấu, kết quả tùy vào cách bạn chọn.",
        "Vận khí trung tính, nên giữ tâm bình thản và quan sát.",
        "Năm nay hợp với việc chậm lại, nhìn rõ trước khi bước.",
        "Mọi việc ở mức bình thường, hãy tạo nên điều đặc biệt bằng chính nỗ lực.",
        "Quẻ nhắc rằng bình thường cũng là một phúc lớn."
    ),
    listOf(
        "Quẻ nhắc nhở: không phải điềm xấu, mà là lời khuyên nên thận trọng hơn.",
        "Vận khí có chút thử thách, nhưng cẩn thận thì mọi việc đều yên.",
        "Quẻ này giống tiếng chuông báo: chậm lại, kiểm tra kỹ rồi hãy đi tiếp.",
        "Có đôi điều chưa thuận, bình tĩnh và chuẩn bị sẽ biến khó thành dễ.",
        "Hãy xem đây là lời nhắc để chăm lo bản thân và người thân chu đáo hơn."
    )
)

/** Lời bàn theo lĩnh vực: [mức][lĩnh vực theo XAM_DOMAINS][câu]. */
private val XAM_READINGS: List<List<List<String>>> = listOf(
    // 0 - Đại cát
    listOf(
        listOf(
            "Có cơ hội thăng tiến hoặc được ghi nhận xứng đáng.",
            "Dự định mới dễ thành, nên chủ động nắm bắt thời cơ.",
            "Quý nhân xuất hiện đúng lúc, giúp bạn tiến nhanh.",
            "Thi cử, phỏng vấn, đàm phán đều có kết quả tốt.",
            "Công việc thuận buồm xuôi gió, danh tiếng được lan xa."
        ),
        listOf(
            "Tài lộc dồi dào, có nguồn thu bất ngờ.",
            "Đầu tư vừa sức dễ sinh lời, nhưng vẫn nên giữ kỷ luật.",
            "Làm ăn buôn bán phát đạt, khách quen khách mới đều đông.",
            "Lộc đến từ nhiều hướng, tiền vào đều như nước.",
            "Có thể nhận thưởng hoặc món quà đáng giá trong năm."
        ),
        listOf(
            "Duyên lành đang gõ cửa, người độc thân dễ gặp ý trung nhân.",
            "Tình cảm đang có thêm gắn kết, gia đình êm ấm vui vầy.",
            "Hôn nhân hạnh phúc, có tin vui về con cái hoặc cưới hỏi.",
            "Người ấy hiểu và thương bạn nhiều hơn bạn nghĩ.",
            "Mối quan hệ cũ có thể nối lại theo hướng tốt đẹp."
        ),
        listOf(
            "Sức khỏe tốt, tinh thần phấn chấn cả năm.",
            "Thể lực dồi dào, rất hợp bắt đầu thói quen vận động mới.",
            "Bệnh cũ thuyên giảm, tâm trạng thanh thản.",
            "Ăn ngon ngủ yên, cơ thể đầy năng lượng.",
            "Nhớ giữ nhịp sống điều độ để phúc khí bền lâu."
        )
    ),
    // 1 - Thượng cát
    listOf(
        listOf(
            "Công việc ổn định, có cơ hội học thêm hoặc đổi vị trí tốt hơn.",
            "Nỗ lực của bạn dần được cấp trên và đồng nghiệp công nhận.",
            "Dự án đang làm sẽ về đích suôn sẻ.",
            "Thích hợp để mở rộng mối quan hệ và học hỏi.",
            "Gặp chút trở ngại nhỏ nhưng nhanh chóng qua đi."
        ),
        listOf(
            "Thu nhập tăng đều, chi tiêu nên có kế hoạch.",
            "Buôn bán thuận lợi, lãi vừa phải nhưng chắc chắn.",
            "Có cơ hội hợp tác mang lại lợi ích lâu dài.",
            "Tiền bạc dư dả hơn năm trước, đừng quên để dành.",
            "Khoản chi lớn nên cân nhắc kỹ, nhưng nhìn chung vẫn tốt."
        ),
        listOf(
            "Tình cảm êm đềm, hai bên thêm hiểu nhau.",
            "Người đang tìm hiểu có thể tiến thêm một bước.",
            "Gia đình hòa thuận, con cháu sum vầy.",
            "Một cuộc gặp gỡ đầu năm có thể thành duyên.",
            "Biết lắng nghe sẽ giữ được hạnh phúc lâu dài."
        ),
        listOf(
            "Sức khỏe ổn định, nên duy trì vận động nhẹ mỗi ngày.",
            "Tinh thần tốt, ngủ nghỉ đúng giờ sẽ càng khỏe.",
            "Ăn uống cân bằng giúp bạn giữ phong độ cả năm.",
            "Cơ thể dẻo dai, chỉ cần tránh thức khuya kéo dài.",
            "Nên khám sức khỏe định kỳ để yên tâm hơn."
        )
    ),
    // 2 - Trung cát
    listOf(
        listOf(
            "Công việc tiến triển chậm mà chắc, đừng nóng vội.",
            "Cần thêm chút kiên nhẫn, kết quả sẽ không phụ bạn.",
            "Hợp tác với đồng nghiệp sẽ hiệu quả hơn làm một mình.",
            "Có cơ hội nhỏ, hãy nắm bắt thay vì chờ cơ hội lớn.",
            "Nên hoàn thiện việc dang dở trước khi bắt đầu việc mới."
        ),
        listOf(
            "Tài lộc ở mức khá, tiết kiệm đều sẽ có dư.",
            "Thu nhập đều đặn, hạn chế chi tiêu theo cảm hứng.",
            "Có thể có khoản thu nhỏ bất ngờ, nên giữ lại một phần.",
            "Chớ vay mượn quá sức, giữ tài chính gọn gàng.",
            "Làm ăn ổn định, chăm khách quen sẽ có lợi."
        ),
        listOf(
            "Tình cảm bình ổn, một chút quan tâm sẽ làm mọi thứ ngọt hơn.",
            "Hãy nói ra điều trong lòng, đừng để người kia phải đoán.",
            "Người độc thân nên mở lòng với các buổi gặp gỡ bạn bè.",
            "Gia đình có thể bàn một việc chung, nên bình tĩnh trao đổi.",
            "Nhường nhịn đúng lúc sẽ giữ hạnh phúc lâu dài."
        ),
        listOf(
            "Sức khỏe khá, chú ý giữ ấm và ăn uống điều độ.",
            "Hãy dành thời gian nghỉ ngơi sau những ngày vui Tết.",
            "Có thể hơi mệt nếu thức khuya, nên ngủ đủ giấc.",
            "Uống đủ nước, vận động nhẹ để giữ tinh thần thoải mái.",
            "Tránh ăn uống quá đà trong những ngày Tết."
        )
    ),
    // 3 - Tiểu cát
    listOf(
        listOf(
            "Công việc ổn, chưa có đột phá nhưng không có sóng gió.",
            "Nên củng cố nền tảng và kỹ năng trước khi tiến xa.",
            "Nên nghe góp ý của người đi trước.",
            "Việc nhỏ làm tốt sẽ mở ra việc lớn.",
            "Thay đổi lớn nên chờ thêm thời điểm thích hợp."
        ),
        listOf(
            "Tài lộc vừa đủ, tích cóp đều tay sẽ có của để dành.",
            "Hạn chế đầu tư mạo hiểm, ưu tiên an toàn.",
            "Chi tiêu có kế hoạch, lộc nhỏ thành lộc lớn.",
            "Có thể nhận được món quà nhỏ ý nghĩa.",
            "Làm thêm việc phụ nhẹ nhàng sẽ có thêm thu nhập."
        ),
        listOf(
            "Tình cảm không ồn ào nhưng bền, hợp với sự quan tâm giản dị.",
            "Nên dành thời gian chất lượng bên người thân.",
            "Duyên đến chậm, đừng ép buộc, hãy chờ đúng người.",
            "Một lời xin lỗi đúng lúc có thể hóa giải hiểu lầm.",
            "Bạn bè có thể là người mang đến duyên lành."
        ),
        listOf(
            "Sức khỏe bình thường, chú ý giấc ngủ và ăn uống.",
            "Nên đi bộ nhẹ nhàng mỗi ngày để tinh thần nhẹ nhõm.",
            "Tránh lo nghĩ quá nhiều, hãy nghỉ ngơi hợp lý.",
            "Giữ ấm khi thời tiết đổi, tránh cảm vặt.",
            "Nên bổ sung rau xanh, trái cây sau những bữa ăn Tết."
        )
    ),
    // 4 - Bình
    listOf(
        listOf(
            "Công việc giữ nhịp ổn định, chưa nên thay đổi lớn.",
            "Nên tích lũy kinh nghiệm hơn là mong thăng tiến nhanh.",
            "Cần cẩn thận với giấy tờ, thời hạn và cam kết.",
            "Có thể phải làm việc kiên nhẫn hơn dự tính.",
            "Hãy hoàn thành tốt phần việc của mình, kết quả sẽ đến."
        ),
        listOf(
            "Tài chính ổn, chi tiêu nên có kế hoạch rõ ràng.",
            "Không nên chạy theo lời hứa lãi cao nhanh chóng.",
            "Thu nhập đều, tránh vay mượn không cần thiết.",
            "Giữ quỹ dự phòng sẽ giúp bạn yên tâm.",
            "Cân đối thu chi mỗi tháng là cách tốt nhất."
        ),
        listOf(
            "Tình cảm bình lặng, cần thêm chút bất ngờ nhỏ.",
            "Đừng để công việc lấn át thời gian bên người thương.",
            "Người độc thân cứ sống vui, duyên sẽ đến vào lúc thích hợp.",
            "Hiểu lầm nhỏ có thể xảy ra, hãy giao tiếp rõ ràng.",
            "Gia đình cần một buổi trò chuyện chân thành."
        ),
        listOf(
            "Sức khỏe ở mức trung bình, hãy giữ nếp sinh hoạt đều.",
            "Chú ý chế độ ăn và giấc ngủ, đừng để mệt kéo dài.",
            "Nên thư giãn bằng sở thích lành mạnh.",
            "Tập thể dục nhẹ giúp tinh thần ổn định.",
            "Hạn chế đồ uống có cồn và thức khuya."
        )
    ),
    // 5 - Cần thận trọng
    listOf(
        listOf(
            "Tránh quyết định vội vàng, nên hỏi ý kiến người đáng tin.",
            "Kiểm tra kỹ hợp đồng, giấy tờ, kế hoạch trước khi tiến hành.",
            "Hạn chế xung đột nơi công sở, giữ thái độ hòa nhã.",
            "Cần kiên nhẫn, kết quả đến muộn nhưng sẽ đến.",
            "Nên học hỏi thêm trước khi nhận trách nhiệm mới."
        ),
        listOf(
            "Hạn chế chi tiêu lớn, tránh cho vay hoặc đứng ra bảo lãnh.",
            "Không nên đầu tư theo phong trào, hãy tìm hiểu kỹ.",
            "Giữ chặt ví tiền và thông tin cá nhân khi đi đông người.",
            "Nên chuẩn bị quỹ dự phòng cho những việc bất ngờ.",
            "Chi tiêu tiết kiệm đầu năm sẽ giúp cả năm vững vàng."
        ),
        listOf(
            "Dễ phát sinh hiểu lầm, nên nói chuyện nhẹ nhàng, rõ ràng.",
            "Đừng nóng giận, một lời dịu dàng giá trị hơn ngàn lý lẽ.",
            "Cần dành thời gian lắng nghe người thân nhiều hơn.",
            "Người độc thân chưa nên vội vàng, hãy tìm hiểu kỹ.",
            "Tha thứ cho nhau là cách giữ gìn hạnh phúc."
        ),
        listOf(
            "Cần chú ý sức khỏe, đừng thức khuya hay ăn uống quá độ.",
            "Nên đi khám nếu cảm thấy mệt kéo dài.",
            "Cẩn thận khi di chuyển đường xa, nhớ tuân thủ giao thông.",
            "Giữ ấm cơ thể và nghỉ ngơi đủ giấc.",
            "Giảm căng thẳng bằng cách trò chuyện hoặc đi dạo."
        )
    )
)

/** Lời khuyên đầu năm theo mức xăm: [mức][câu]. */
private val XAM_ADVICE: List<List<String>> = listOf(
    listOf(
        "Mạnh dạn bắt đầu điều bạn đã cân nhắc từ lâu.",
        "Giữ khiêm tốn khi gặp thuận lợi, phúc sẽ đi xa.",
        "Chia sẻ niềm vui với người thân, lộc sẽ nhân đôi.",
        "Làm một việc thiện nhỏ đầu năm để giữ phúc lâu dài.",
        "Viết ra ba mục tiêu cho năm nay và bắt tay làm ngay.",
        "Cảm ơn những người đã giúp bạn, quý nhân sẽ còn đến."
    ),
    listOf(
        "Kiên trì với kế hoạch hiện tại, đừng đổi ý quá sớm.",
        "Dành thời gian cho gia đình trong những ngày Tết.",
        "Học một kỹ năng mới, cơ hội sẽ đến cùng kỹ năng đó.",
        "Nói lời cảm ơn nhiều hơn, người xung quanh sẽ giúp bạn nhiều hơn.",
        "Giữ lời hứa nhỏ, uy tín sẽ thành lộc lớn.",
        "Đón năm mới bằng một nụ cười và một lời chúc chân thành."
    ),
    listOf(
        "Lập kế hoạch nhỏ cho từng tháng và làm từng bước.",
        "Đừng so sánh với người khác, hãy so với chính mình hôm qua.",
        "Giữ thói quen tốt, đó là lộc dài hạn.",
        "Dọn dẹp góc làm việc và góc nhà để đón thêm may mắn.",
        "Gọi điện hỏi thăm một người bạn lâu ngày chưa gặp.",
        "Bình tĩnh trước việc bất ngờ, mọi chuyện sẽ ổn."
    ),
    listOf(
        "Biết đủ là chìa khóa của bình an.",
        "Làm một việc nhỏ mỗi ngày, cuối năm sẽ thấy khác biệt.",
        "Đừng ngại hỏi nhờ giúp đỡ khi cần.",
        "Giữ nụ cười, vận may sẽ tìm đến.",
        "Sắp xếp lại lịch trình để có thời gian cho bản thân.",
        "Tránh tranh cãi vô ích, giữ năng lượng cho việc quan trọng."
    ),
    listOf(
        "Chậm một nhịp để nhìn rõ hơn, chẳng thiệt gì.",
        "Giữ lòng bình thản, việc đến sẽ có cách giải quyết.",
        "Làm điều bạn có thể kiểm soát và buông điều không thể.",
        "Dành thời gian cho một sở thích bạn bỏ quên lâu rồi.",
        "Cẩn thận trong lời nói, tránh làm tổn thương người khác.",
        "Mỗi tối viết ra một điều biết ơn."
    ),
    listOf(
        "Chậm lại, kiểm tra kỹ, việc gì cũng bớt sai sót.",
        "Giữ bình tĩnh khi gặp chuyện, đừng quyết định lúc đang giận.",
        "Bảo vệ sức khỏe trước, mọi thứ khác sẽ đến sau.",
        "Nói lời tử tế và làm việc thiện nhỏ để hóa giải điều không vui.",
        "Dành thời gian cho gia đình, bình an là lộc lớn nhất.",
        "Chuẩn bị sớm, đừng để mọi việc dồn vào phút cuối."
    )
)

/** Rút một quẻ ngẫu nhiên: số + thơ cố định, phần luận giải chọn ngẫu nhiên theo mức xăm. */
private fun drawXam(): XamResult {
    val idx = Random.nextInt(XAM_DECK.size)
    val verse = XAM_DECK[idx]
    val g = verse.grade
    return XamResult(
        number = idx + 1,
        grade = g,
        line1 = verse.line1,
        line2 = verse.line2,
        overview = XAM_OVERVIEWS[g].random(),
        readings = XAM_DOMAINS.mapIndexed { d, label -> label to XAM_READINGS[g][d].random() },
        advice = XAM_ADVICE[g].random(),
        direction = XAM_DIRECTIONS.random(),
        color = XAM_LUCKY_COLORS.random()
    )
}

/** Hôm nay (giờ Việt Nam) có phải mùng 1..5 tháng Giêng Âm lịch (không nhuận) không. */
private fun isLiXiSeasonNow(): Boolean {
    if (LIXI_FORCE_SHOW_FOR_TESTING) return true
    return try {
        val c = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val lunar = LunarCalendar.convertSolarToLunar(
            c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
        )
        !lunar.isLeap && lunar.month == 1 && lunar.day in LIXI_FIRST_DAY..LIXI_LAST_DAY
    } catch (_: Exception) {
        false
    }
}

private data class CoinTossOutcome(
    val isYes: Boolean,
    val faceLabel: String,
    val message: String
)

private enum class DailyMoodType(
    val id: String,
    val label: String,
    val emoji: String
) {
    HAPPY("happy", "Vui", "😄"),
    SAD("sad", "Buồn", "😔"),
    CRYING("crying", "Muốn khóc", "🥲"),
    SICK("sick", "Bệnh", "🤒"),
    IN_LOVE("in_love", "Đang yêu", "🥰"),
    ANGRY("angry", "Tức giận", "😠"),
    CALM("calm", "Thản nhiên", "😌"),
    ANXIOUS("anxious", "Lo lắng", "😰"),
    TIRED("tired", "Mệt mỏi", "😫"),
    SURPRISED("surprised", "Ngạc nhiên", "😲"),
    OVERWHELMED("overwhelmed", "Vỡ òa", "🤩"),
    STRESSED("stressed", "Căng thẳng", "😣");

    companion object {
        fun fromId(id: String?): DailyMoodType? = entries.firstOrNull { it.id == id }
    }
}

private data class DailyMoodState(
    val dateKey: String,
    val selectedMoodId: String?,
    val previousMoodId: String?
)

private object DailyMoodHelper {
    private const val PREFS_NAME = "daily_mood_prefs"
    private const val KEY_DATE = "mood_date_key"
    private const val KEY_SELECTED = "mood_selected_id"
    private const val KEY_PREVIOUS = "mood_previous_id"

    fun todayKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }
        return fmt.format(Date(TrueTime.now()))
    }

    fun loadOrResetToday(context: Context): DailyMoodState {
        val today = todayKey()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_DATE, null)
        if (savedDate != today) {
            prefs.edit()
                .putString(KEY_DATE, today)
                .remove(KEY_SELECTED)
                .remove(KEY_PREVIOUS)
                .commit()
            return DailyMoodState(dateKey = today, selectedMoodId = null, previousMoodId = null)
        }
        val selected = prefs.getString(KEY_SELECTED, null)
        val previous = prefs.getString(KEY_PREVIOUS, null)
        return DailyMoodState(dateKey = today, selectedMoodId = selected, previousMoodId = previous)
    }

    fun selectMoodForToday(context: Context, newMood: DailyMoodType): DailyMoodState {
        val current = loadOrResetToday(context)
        val nextPrevious = current.selectedMoodId ?: current.previousMoodId
        val updated = DailyMoodState(
            dateKey = current.dateKey,
            selectedMoodId = newMood.id,
            previousMoodId = nextPrevious
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DATE, updated.dateKey)
            .putString(KEY_SELECTED, updated.selectedMoodId)
            .putString(KEY_PREVIOUS, updated.previousMoodId)
            .commit()
        return updated
    }
}

// ============================================================
// NHẬT KÝ TÂM TRẠNG (lưu lịch sử cảm xúc theo giờ, biểu đồ, đánh giá theo tháng)
// ============================================================

private const val MOOD_TZ_ID = "Asia/Ho_Chi_Minh"

private data class MoodLogEntry(
    val dateKey: String,
    val hour: Int,
    val minute: Int,
    val moodId: String,
    val weatherCode: Int
)

private object MoodLogHelper {
    private const val PREFS_NAME = "mood_log_prefs"
    private const val KEY_ENTRIES = "mood_log_entries"
    private const val MAX_ENTRIES = 3000

    fun loadAll(context: Context): List<MoodLogEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<MoodLogEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    MoodLogEntry(
                        dateKey = o.getString("d"),
                        hour = o.getInt("h"),
                        minute = o.optInt("m", 0),
                        moodId = o.getString("id"),
                        weatherCode = o.optInt("w", -1)
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addEntry(context: Context, mood: DailyMoodType, weatherCode: Int) {
        val cal = trueCalendar(TimeZone.getTimeZone(MOOD_TZ_ID))
        val newEntry = MoodLogEntry(
            dateKey = DailyMoodHelper.todayKey(),
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            moodId = mood.id,
            weatherCode = weatherCode
        )
        val all = loadAll(context).toMutableList()
        all.add(newEntry)
        val kept = if (all.size > MAX_ENTRIES) all.takeLast(MAX_ENTRIES) else all
        val arr = JSONArray()
        for (e in kept) {
            val o = JSONObject()
            o.put("d", e.dateKey)
            o.put("h", e.hour)
            o.put("m", e.minute)
            o.put("id", e.moodId)
            o.put("w", e.weatherCode)
            arr.put(o)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, arr.toString())
            .apply()
    }
}

/** Điểm tâm trạng từ 1 (nặng nề) đến 5 (rất vui) để vẽ biểu đồ và thống kê. */
private fun moodScoreOf(mood: DailyMoodType): Int = when (mood) {
    DailyMoodType.HAPPY, DailyMoodType.IN_LOVE, DailyMoodType.OVERWHELMED -> 5
    DailyMoodType.CALM -> 4
    DailyMoodType.SURPRISED -> 3
    DailyMoodType.SAD, DailyMoodType.SICK, DailyMoodType.TIRED,
    DailyMoodType.ANXIOUS, DailyMoodType.STRESSED -> 2
    DailyMoodType.CRYING, DailyMoodType.ANGRY -> 1
}

private fun moodScoreOfId(id: String): Int {
    val mood = DailyMoodType.fromId(id) ?: return 3
    return moodScoreOf(mood)
}

private fun moodScoreColor(score: Double): Color = when {
    score >= 3.5 -> Color(0xFF4CAF50)
    score >= 2.5 -> Color(0xFFFFC107)
    else -> Color(0xFFEF5350)
}

private fun moodIsRainCode(code: Int): Boolean =
    code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)

private fun moodFmt1(value: Double): String =
    String.format(Locale.US, "%.1f", value).replace('.', ',')

private fun moodParseDateKey(dateKey: String): Triple<Int, Int, Int>? {
    if (dateKey.length < 10) return null
    val y = dateKey.substring(0, 4).toIntOrNull() ?: return null
    val m = dateKey.substring(5, 7).toIntOrNull() ?: return null
    val d = dateKey.substring(8, 10).toIntOrNull() ?: return null
    return Triple(y, m, d)
}

private fun moodFormatDateKey(y: Int, m: Int, d: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", y, m, d)

private fun moodShiftDateKey(dateKey: String, deltaDays: Int): String {
    val parsed = moodParseDateKey(dateKey) ?: return dateKey
    val cal = trueCalendar(TimeZone.getTimeZone(MOOD_TZ_ID))
    cal.clear()
    cal.set(parsed.first, parsed.second - 1, parsed.third)
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return moodFormatDateKey(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

private fun moodShiftMonthKey(monthKey: String, deltaMonths: Int): String {
    val y = monthKey.substring(0, 4).toIntOrNull() ?: return monthKey
    val m = monthKey.substring(5, 7).toIntOrNull() ?: return monthKey
    val total = y * 12 + (m - 1) + deltaMonths
    return String.format(Locale.US, "%04d-%02d", total / 12, total % 12 + 1)
}

private fun moodMonthDayKeys(monthKey: String): List<String> {
    val y = monthKey.substring(0, 4).toIntOrNull() ?: return emptyList()
    val m = monthKey.substring(5, 7).toIntOrNull() ?: return emptyList()
    val cal = trueCalendar(TimeZone.getTimeZone(MOOD_TZ_ID))
    cal.clear()
    cal.set(y, m - 1, 1)
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    return (1..days).map { d -> moodFormatDateKey(y, m, d) }
}

private fun moodDateLabel(dateKey: String): String {
    val parsed = moodParseDateKey(dateKey) ?: return dateKey
    val cal = trueCalendar(TimeZone.getTimeZone(MOOD_TZ_ID))
    cal.clear()
    cal.set(parsed.first, parsed.second - 1, parsed.third)
    val names = listOf("Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy")
    val dayName = names[(cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
    return dayName + ", " + String.format(
        Locale.US, "%02d/%02d/%04d", parsed.third, parsed.second, parsed.first
    )
}

private fun moodMonthLabel(monthKey: String): String {
    if (monthKey.length < 7) return monthKey
    return "Tháng " + monthKey.substring(5, 7).trimStart('0') + "/" + monthKey.substring(0, 4)
}

private fun moodShortDay(dateKey: String): String {
    if (dateKey.length < 10) return dateKey
    return dateKey.substring(8, 10) + "/" + dateKey.substring(5, 7)
}

private fun moodPickChartRemark(entries: List<MoodLogEntry>): String {
    if (entries.isEmpty()) {
        return listOf(
            "Biểu đồ đang trống. Chạm vào nút cảm xúc mỗi ngày để mình vẽ nên bức tranh tâm trạng của bạn nhé!",
            "Chưa có dữ liệu để vẽ biểu đồ. Hôm nay bạn đang cảm thấy thế nào?",
            "Khoảng thời gian này chưa có cảm xúc nào được ghi lại."
        ).random()
    }
    val avg = entries.map { moodScoreOfId(it.moodId) }.average()
    val pool = when {
        avg >= 3.8 -> listOf(
            "Đường tâm trạng của bạn đang nghiêng về phía nắng ấm. Giữ nhịp này nhé! ☀️",
            "Nhiều chấm xanh quá! Hãy nhớ điều gì đã khiến bạn vui để lặp lại nó.",
            "Biểu đồ khá tươi sáng, có vẻ bạn đang chăm sóc bản thân rất tốt.",
            "Những ngày rực rỡ chiếm phần lớn. Tâm trạng đẹp cũng là thành quả của bạn đó!"
        )
        avg >= 3.0 -> listOf(
            "Biểu đồ lên xuống nhẹ nhàng, đó là nhịp rất tự nhiên của một con người.",
            "Có ngày chênh vênh, có ngày dịu dàng. Bạn đang đi qua tất cả rất ổn.",
            "Tâm trạng cũng như thời tiết, thay đổi là chuyện bình thường. 🌤️",
            "Nhìn chung bạn khá cân bằng. Hãy trân trọng những ngày chấm xanh nhé!"
        )
        avg >= 2.4 -> listOf(
            "Biểu đồ hơi trầm một chút. Hãy dành cho bản thân thêm vài khoảnh khắc nhẹ nhàng nhé.",
            "Có vài ngày khá nặng nề, nhưng dốc nào rồi cũng có đoạn bằng. Cố lên bạn!",
            "Thử làm một điều nhỏ bạn thích mỗi ngày, đường biểu đồ sẽ dần ấm lên đấy. 🌱"
        )
        else -> listOf(
            "Giai đoạn này có vẻ khá mệt mỏi. Bạn đã rất kiên cường khi vẫn ghi lại cảm xúc của mình.",
            "Nhiều chấm đỏ nhưng bạn không đơn độc đâu. Hãy chia sẻ với một người bạn tin tưởng nhé.",
            "Nếu cảm giác nặng nề kéo dài, đừng ngại tìm sự hỗ trợ từ người thân hoặc chuyên gia. 💛",
            "Hãy nghỉ ngơi, ăn ngon và ngủ đủ. Ngày mai có thể nhẹ nhàng hơn bạn nghĩ."
        )
    }
    return pool.random()
}

private fun moodPickReviewSummary(avg: Double): String {
    val pool = when {
        avg >= 3.8 -> listOf(
            "Tháng này thật rực rỡ! Phần lớn thời gian bạn vui vẻ và tràn đầy năng lượng. Hãy giữ thói quen tốt này sang tháng sau nhé. 🌟",
            "Một tháng nhiều niềm vui! Bạn xứng đáng được tự thưởng cho mình một điều gì đó nhỏ xinh.",
            "Tâm trạng của bạn tháng này rất đẹp. Hãy ghi nhớ những điều đã khiến bạn hạnh phúc để còn lặp lại nhé."
        )
        avg >= 3.0 -> listOf(
            "Một tháng khá cân bằng, có lúc vui có lúc trầm, nhưng nhìn chung bạn giữ được nhịp của mình rất tốt.",
            "Tháng này có đủ sắc màu: nắng có, mây cũng có. Bạn đã đi qua tất cả thật vững vàng. 🌤️",
            "Tâm trạng của bạn tháng này ổn định. Hãy thêm vào mỗi ngày một niềm vui nhỏ để tháng sau còn tươi hơn nhé."
        )
        avg >= 2.4 -> listOf(
            "Tháng này có vẻ hơi nặng nề một chút. Không sao cả, ai cũng có những khoảng trầm. Hãy nhẹ nhàng với bản thân nhé.",
            "Bạn đã trải qua vài ngày không dễ dàng. Hãy dành thời gian làm điều mình thích để nạp lại năng lượng. 🌱",
            "Tháng này tâm trạng hơi chùng xuống. Thử ra ngoài đi dạo, nghe một bản nhạc hay hoặc gọi cho người thân xem sao nhé."
        )
        else -> listOf(
            "Tháng này có vẻ khá mệt mỏi với bạn. Cảm ơn bạn đã kiên trì ghi lại cảm xúc. Hãy chăm sóc bản thân thật nhiều nhé. 💛",
            "Một tháng nhiều áp lực. Bạn không cần phải gồng một mình, hãy chia sẻ với người bạn tin tưởng.",
            "Nếu những cảm giác nặng nề cứ kéo dài, hãy cân nhắc trò chuyện với người thân hoặc chuyên gia. Bạn xứng đáng được hỗ trợ."
        )
    }
    return pool.random()
}

private fun moodRainInsight(entries: List<MoodLogEntry>): String {
    val rainy = entries.filter { moodIsRainCode(it.weatherCode) }
    val dry = entries.filter { it.weatherCode >= 0 && !moodIsRainCode(it.weatherCode) }
    if (rainy.size < 2 || dry.size < 2) {
        return "🌧️ Chưa đủ dữ liệu để so sánh tâm trạng của bạn giữa lúc trời mưa và lúc không mưa."
    }
    val rainAvg = rainy.map { moodScoreOfId(it.moodId) }.average()
    val dryAvg = dry.map { moodScoreOfId(it.moodId) }.average()
    val diff = rainAvg - dryAvg
    val numbers = "(" + moodFmt1(rainAvg) + " so với " + moodFmt1(dryAvg) + " điểm)"
    return when {
        diff <= -0.4 -> "🌧️ Lúc trời mưa, tâm trạng của bạn thường kém hơn bình thường $numbers."
        diff >= 0.4 -> "🌧️ Thú vị nhé: lúc trời mưa tâm trạng của bạn lại tốt hơn bình thường $numbers."
        else -> "🌧️ Thời tiết mưa hay không mưa dường như ít ảnh hưởng đến tâm trạng của bạn $numbers."
    }
}

@Composable
private fun MoodArrowButton(
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        enabled = enabled,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(0.dp),
        labelTextStyle = false,
        modifier = Modifier.size(36.dp)
    ) {
        Text(
            text = symbol,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodNavRow(
    label: String,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MoodArrowButton("‹", canPrev, onPrev, palette, accent)
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = palette.popupTextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .clipToBounds()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 900,
                    velocity = 24.dp
                )
        )
        MoodArrowButton("›", canNext, onNext, palette, accent)
    }
}

/** Nút có chữ tự chạy (marquee) khi chữ dài hơn ô, không dùng dấu "...". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodMarqueeButton(
    text: String,
    onClick: () -> Unit,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = palette.popupTextPrimary,
        palette = palette,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = modifier.height(46.dp)
    ) {
        Text(
            text = text,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 900,
                    velocity = 24.dp
                )
        )
    }
}

@Composable
private fun MoodModePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = accent,
        palette = palette,
        style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(vertical = 9.dp),
        labelTextStyle = false,
        modifier = modifier
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = if (selected) palette.onAccentText else palette.popupTextPrimary,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
        )
    }
}

@Composable
private fun MoodLineChart(
    values: List<Double?>,
    xLabels: List<String>,
    palette: AdaptivePalette,
    accent: Color
) {
    val gridColor = palette.popupTextSecondary.copy(alpha = 0.18f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .height(140.dp)
                    .padding(end = 6.dp)
            ) {
                Text("😄", fontSize = 13.sp)
                Text("😐", fontSize = 13.sp)
                Text("😫", fontSize = 13.sp)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(140.dp)
            ) {
                val w = size.width
                val h = size.height
                val padX = 8.dp.toPx()
                val padY = 8.dp.toPx()
                for (level in 1..5) {
                    val y = padY + (h - 2 * padY) * (5 - level) / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                val n = values.size
                fun xAt(i: Int): Float =
                    if (n <= 1) w / 2f else padX + (w - 2 * padX) * i / (n - 1).toFloat()
                fun yAt(v: Double): Float =
                    padY + (h - 2 * padY) * ((5.0 - v) / 4.0).toFloat()

                val path = Path()
                var started = false
                values.forEachIndexed { i, v ->
                    if (v != null) {
                        if (!started) {
                            path.moveTo(xAt(i), yAt(v))
                            started = true
                        } else {
                            path.lineTo(xAt(i), yAt(v))
                        }
                    }
                }
                if (started) {
                    drawPath(
                        path = path,
                        color = accent,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
                values.forEachIndexed { i, v ->
                    if (v != null) {
                        drawCircle(
                            color = moodScoreColor(v),
                            radius = 4.dp.toPx(),
                            center = Offset(xAt(i), yAt(v))
                        )
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 26.dp, top = 4.dp)
        ) {
            xLabels.forEach { label ->
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = palette.popupTextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodDayScreen(
    entries: List<MoodLogEntry>,
    todayKey: String,
    earliestKey: String,
    viewDateKey: String,
    onDateChange: (String) -> Unit,
    onOpenChart: () -> Unit,
    onOpenReview: () -> Unit,
    onBackToPicker: () -> Unit,
    onClose: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    var selectedHour by remember(viewDateKey) { mutableStateOf<Int?>(null) }
    val dayEntries = remember(entries, viewDateKey) {
        entries.filter { it.dateKey == viewDateKey }.sortedBy { it.hour * 60 + it.minute }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Nhật ký tâm trạng",
            style = MaterialTheme.typography.titleMedium,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        MoodNavRow(
            label = moodDateLabel(viewDateKey),
            canPrev = viewDateKey > earliestKey,
            canNext = viewDateKey < todayKey,
            onPrev = { onDateChange(moodShiftDateKey(viewDateKey, -1)) },
            onNext = { onDateChange(moodShiftDateKey(viewDateKey, 1)) },
            palette = palette,
            accent = accent
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Tâm trạng theo giờ",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.popupTextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        for (rowIdx in 0 until 4) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (colIdx in 0 until 6) {
                    val hour = rowIdx * 6 + colIdx
                    val last = dayEntries.lastOrNull { it.hour == hour }
                    val mood = if (last != null) DailyMoodType.fromId(last.moodId) else null
                    val isSelected = selectedHour == hour
                    // Ô giờ: chỉ đổi nền/viền (graphicsLayer), không đổi kích thước nên không đẩy ô bên cạnh
                    GlassPillButton(
                        onClick = { selectedHour = if (isSelected) null else hour },
                        accentColor = accent,
                        palette = palette,
                        style = if (isSelected) GlassPillStyle.SOFT else GlassPillStyle.GLASS,
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(vertical = 6.dp),
                        labelTextStyle = false,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02dh", hour),
                                fontSize = 10.sp,
                                color = palette.popupTextSecondary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mood?.emoji ?: "·",
                                fontSize = 20.sp,
                                color = palette.popupTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (rowIdx < 3) {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        val sel = selectedHour
        val detailText = when {
            sel != null -> {
                val list = dayEntries.filter { it.hour == sel }
                if (list.isEmpty()) {
                    String.format(Locale.US, "%02dh: chưa ghi cảm xúc nào.", sel)
                } else {
                    list.joinToString(separator = "  •  ") { e ->
                        String.format(Locale.US, "%02d:%02d ", e.hour, e.minute) +
                            (DailyMoodType.fromId(e.moodId)?.label ?: "")
                    }
                }
            }
            dayEntries.isEmpty() -> "Ngày này bạn chưa ghi lại cảm xúc nào."
            else -> "Chạm vào một ô giờ để xem chi tiết (đã ghi ${dayEntries.size} lần)."
        }
        Text(
            text = detailText,
            fontSize = 12.5.sp,
            color = palette.popupTextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MoodMarqueeButton(
                text = "Biểu đồ tâm trạng theo tháng",
                onClick = onOpenChart,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            MoodMarqueeButton(
                text = "Đánh giá cảm xúc theo tháng",
                onClick = onOpenReview,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MoodMarqueeButton(
                text = "Quay về",
                onClick = onBackToPicker,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            MoodMarqueeButton(
                text = "Đóng",
                onClick = onClose,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodChartScreen(
    entries: List<MoodLogEntry>,
    todayKey: String,
    earliestKey: String,
    chartMode: Int,
    onChartModeChange: (Int) -> Unit,
    monthKey: String,
    onMonthChange: (String) -> Unit,
    onBack: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    val dayKeys = remember(chartMode, monthKey, todayKey) {
        if (chartMode == 0) {
            (6 downTo 0).map { back -> moodShiftDateKey(todayKey, -back) }
        } else {
            moodMonthDayKeys(monthKey)
        }
    }
    val periodEntries = remember(entries, dayKeys) {
        val keySet = dayKeys.toSet()
        entries.filter { it.dateKey in keySet }
    }
    val values: List<Double?> = remember(periodEntries, dayKeys) {
        dayKeys.map { dk ->
            val list = periodEntries.filter { it.dateKey == dk }
            if (list.isEmpty()) null else list.map { moodScoreOfId(it.moodId) }.average()
        }
    }
    val xLabels = remember(dayKeys, chartMode) {
        if (chartMode == 0) {
            dayKeys.map { moodShortDay(it) }
        } else {
            listOf(1, 8, 15, 22, dayKeys.size).distinct().map { it.toString() }
        }
    }
    val remark = remember(chartMode, monthKey, periodEntries.size) {
        moodPickChartRemark(periodEntries)
    }
    val counts = remember(periodEntries) {
        periodEntries.groupingBy { it.moodId }.eachCount().toList()
            .sortedByDescending { it.second }
            .take(5)
    }
    val maxCount = counts.firstOrNull()?.second ?: 1

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Biểu đồ tâm trạng",
            style = MaterialTheme.typography.titleMedium,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MoodModePill(
                text = "Tuần",
                selected = chartMode == 0,
                onClick = { onChartModeChange(0) },
                palette = palette,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            MoodModePill(
                text = "Tháng",
                selected = chartMode == 1,
                onClick = { onChartModeChange(1) },
                palette = palette,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (chartMode == 1) {
            MoodNavRow(
                label = moodMonthLabel(monthKey),
                canPrev = monthKey > earliestKey.substring(0, 7),
                canNext = monthKey < todayKey.substring(0, 7),
                onPrev = { onMonthChange(moodShiftMonthKey(monthKey, -1)) },
                onNext = { onMonthChange(moodShiftMonthKey(monthKey, 1)) },
                palette = palette,
                accent = accent
            )
        } else {
            Text(
                text = "7 ngày gần nhất",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.popupTextPrimary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        MoodLineChart(
            values = values,
            xLabels = xLabels,
            palette = palette,
            accent = accent
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = remark,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            color = accent,
            textAlign = TextAlign.Center
        )

        if (counts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Số lần ghi nhận từng cảm xúc",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.popupTextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            counts.forEach { pair ->
                val mood = DailyMoodType.fromId(pair.first)
                if (mood != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Text(text = mood.emoji, fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mood.label,
                            fontSize = 12.sp,
                            color = palette.popupTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier
                                .width(74.dp)
                                .clipToBounds()
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    repeatDelayMillis = 900,
                                    velocity = 24.dp
                                )
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(accent.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(pair.second.toFloat() / maxCount.toFloat())
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(accent)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pair.second.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.popupTextPrimary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(26.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        MoodMarqueeButton(
            text = "Quay lại",
            onClick = onBack,
            palette = palette,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodReviewScreen(
    entries: List<MoodLogEntry>,
    todayKey: String,
    earliestKey: String,
    monthKey: String,
    onMonthChange: (String) -> Unit,
    onBack: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    val monthEntries = remember(entries, monthKey) {
        entries.filter { it.dateKey.startsWith(monthKey) }
    }
    val total = monthEntries.size
    val scores = remember(monthEntries) { monthEntries.map { moodScoreOfId(it.moodId) } }
    val avg = if (scores.isEmpty()) 0.0 else scores.average()
    val summary = remember(monthKey, total) { moodPickReviewSummary(avg) }
    val rainInsight = remember(monthEntries) { moodRainInsight(monthEntries) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Đánh giá cảm xúc",
            style = MaterialTheme.typography.titleMedium,
            color = palette.popupTextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        MoodNavRow(
            label = moodMonthLabel(monthKey),
            canPrev = monthKey > earliestKey.substring(0, 7),
            canNext = monthKey < todayKey.substring(0, 7),
            onPrev = { onMonthChange(moodShiftMonthKey(monthKey, -1)) },
            onNext = { onMonthChange(moodShiftMonthKey(monthKey, 1)) },
            palette = palette,
            accent = accent
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (total == 0) {
            Text(
                text = "Tháng này bạn chưa ghi lại cảm xúc nào. Hãy chạm vào nút cảm xúc mỗi ngày để có bản đánh giá nhé!",
                fontSize = 13.sp,
                color = palette.popupTextPrimary,
                textAlign = TextAlign.Center
            )
        } else {
            val topPair = monthEntries.groupingBy { it.moodId }.eachCount().toList()
                .maxByOrNull { it.second }
            val topMood = if (topPair != null) DailyMoodType.fromId(topPair.first) else null
            val dayAvgs = monthEntries.groupBy { it.dateKey }.entries.map { e ->
                e.key to e.value.map { moodScoreOfId(it.moodId) }.average()
            }
            val bestDay = dayAvgs.maxByOrNull { it.second }
            val worstDay = dayAvgs.minByOrNull { it.second }
            val posCount = scores.count { it >= 4 }
            val negCount = scores.count { it <= 2 }
            val posPercent = (100.0 * posCount / total).roundToInt()
            val negPercent = (100.0 * negCount / total).roundToInt()
            val neuPercent = (100 - posPercent - negPercent).coerceAtLeast(0)

            if (topMood != null && topPair != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(2.dp, accent.copy(alpha = 0.65f), CircleShape)
                ) {
                    Text(text = topMood.emoji, fontSize = 38.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Cảm xúc nổi bật trong tháng",
                    fontSize = 12.sp,
                    color = palette.popupTextSecondary
                )
                Text(
                    text = topMood.label + " (" + topPair.second.toString() + " lần)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            GlassInputCard(
                palette = palette,
                accentColor = accent,
                cornerRadius = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Đã ghi nhận $total lần trong ${dayAvgs.size} ngày",
                        fontSize = 12.5.sp,
                        color = palette.popupTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Điểm tâm trạng trung bình: " + moodFmt1(avg) + "/5",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.popupTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "😊 Tích cực $posPercent%  •  😐 Bình thường $neuPercent%  •  😣 Tiêu cực $negPercent%",
                        fontSize = 12.5.sp,
                        color = palette.popupTextPrimary
                    )
                    if (bestDay != null && worstDay != null &&
                        dayAvgs.size >= 2 && bestDay.second != worstDay.second
                    ) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "☀️ Ngày tươi sáng nhất: " + moodShortDay(bestDay.first) +
                                "  •  ☁️ Ngày nặng nề nhất: " + moodShortDay(worstDay.first),
                            fontSize = 12.5.sp,
                            color = palette.popupTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = rainInsight,
                        fontSize = 12.5.sp,
                        color = palette.popupTextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = summary,
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                color = accent,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        MoodMarqueeButton(
            text = "Quay lại",
            onClick = onBack,
            palette = palette,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Nội dung pop-up "Nhật ký tâm trạng".
 * screen: 1 = nhật ký theo giờ, 2 = biểu đồ, 3 = đánh giá theo tháng.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MoodJournalPopupContent(
    screen: Int,
    onScreenChange: (Int) -> Unit,
    onBackToPicker: () -> Unit,
    palette: AdaptivePalette,
    accent: Color
) {
    val context = LocalContext.current
    val shownHolder = remember { IntArray(1) { 1 } }
    if (screen != 0) shownHolder[0] = screen
    val shown = shownHolder[0]

    val entries = remember { MoodLogHelper.loadAll(context) }
    val todayKey = remember { DailyMoodHelper.todayKey() }
    val earliestKey = remember(entries) { entries.minOfOrNull { it.dateKey } ?: todayKey }
    var viewDateKey by remember { mutableStateOf(todayKey) }
    var viewMonthKey by remember { mutableStateOf(todayKey.substring(0, 7)) }
    var chartMode by remember { mutableIntStateOf(1) }
    val scrollState = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.80f).dp

    LaunchedEffect(shown) {
        scrollState.scrollTo(0)
    }

    LiquidGlassPopupSurface(palette = palette) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(scrollState)
                .padding(20.dp)
        ) {
            when (shown) {
                2 -> MoodChartScreen(
                    entries = entries,
                    todayKey = todayKey,
                    earliestKey = earliestKey,
                    chartMode = chartMode,
                    onChartModeChange = { chartMode = it },
                    monthKey = viewMonthKey,
                    onMonthChange = { viewMonthKey = it },
                    onBack = { onScreenChange(1) },
                    palette = palette,
                    accent = accent
                )
                3 -> MoodReviewScreen(
                    entries = entries,
                    todayKey = todayKey,
                    earliestKey = earliestKey,
                    monthKey = viewMonthKey,
                    onMonthChange = { viewMonthKey = it },
                    onBack = { onScreenChange(1) },
                    palette = palette,
                    accent = accent
                )
                else -> MoodDayScreen(
                    entries = entries,
                    todayKey = todayKey,
                    earliestKey = earliestKey,
                    viewDateKey = viewDateKey,
                    onDateChange = { viewDateKey = it },
                    onOpenChart = {
                        viewMonthKey = viewDateKey.substring(0, 7)
                        onScreenChange(2)
                    },
                    onOpenReview = {
                        viewMonthKey = viewDateKey.substring(0, 7)
                        onScreenChange(3)
                    },
                    onBackToPicker = onBackToPicker,
                    onClose = { onScreenChange(0) },
                    palette = palette,
                    accent = accent
                )
            }
        }
    }
}

@Composable
private fun AnimatedMoodIcon(
    mood: DailyMoodType,
    isActive: Boolean,
    fontSize: androidx.compose.ui.unit.TextUnit = 24.sp,
    modifier: Modifier = Modifier
) {
    val scale: Float
    val tilt: Float
    val offsetY: Float

    if (!isActive) {
        scale = 1f
        tilt = 0f
        offsetY = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "mood_anim_${mood.id}")
        when (mood) {
            DailyMoodType.HAPPY -> {
                scale = transition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "happy_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -8f,
                    targetValue = 8f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "happy_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = 0f,
                    targetValue = -3.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "happy_y"
                ).value
            }
            DailyMoodType.SAD -> {
                scale = transition.animateFloat(
                    initialValue = 0.95f,
                    targetValue = 1.02f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sad_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -5f,
                    targetValue = 2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sad_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1f,
                    targetValue = 2.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sad_y"
                ).value
            }
            DailyMoodType.CRYING -> {
                scale = transition.animateFloat(
                    initialValue = 0.95f,
                    targetValue = 1.06f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "cry_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -6f,
                    targetValue = 6f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "cry_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1f,
                    targetValue = 2.2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "cry_y"
                ).value
            }
            DailyMoodType.SICK -> {
                scale = transition.animateFloat(
                    initialValue = 0.93f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sick_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -9f,
                    targetValue = 9f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sick_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1.5f,
                    targetValue = 1.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "sick_y"
                ).value
            }
            DailyMoodType.IN_LOVE -> {
                scale = transition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.15f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "love_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -7f,
                    targetValue = 7f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "love_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = 1f,
                    targetValue = -2.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "love_y"
                ).value
            }
            DailyMoodType.ANGRY -> {
                scale = transition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "angry_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -10f,
                    targetValue = 10f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "angry_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1.5f,
                    targetValue = 1.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "angry_y"
                ).value
            }
            DailyMoodType.CALM -> {
                scale = transition.animateFloat(
                    initialValue = 0.96f,
                    targetValue = 1.05f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "calm_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -3.5f,
                    targetValue = 3.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "calm_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "calm_y"
                ).value
            }
            DailyMoodType.ANXIOUS -> {
                scale = transition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "anx_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -9f,
                    targetValue = 9f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "anx_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -2f,
                    targetValue = 2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "anx_y"
                ).value
            }
            DailyMoodType.TIRED -> {
                scale = transition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.01f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "tired_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -7f,
                    targetValue = 3f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1750, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "tired_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -1f,
                    targetValue = 3.2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "tired_y"
                ).value
            }
            DailyMoodType.SURPRISED -> {
                scale = transition.animateFloat(
                    initialValue = 0.95f,
                    targetValue = 1.18f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "surprised_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -5f,
                    targetValue = 5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "surprised_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = 1f,
                    targetValue = -4.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "surprised_y"
                ).value
            }
            DailyMoodType.OVERWHELMED -> {
                scale = transition.animateFloat(
                    initialValue = 0.93f,
                    targetValue = 1.20f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "overwhelmed_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -11f,
                    targetValue = 11f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 440, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "overwhelmed_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = 1.5f,
                    targetValue = -4f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "overwhelmed_y"
                ).value
            }
            DailyMoodType.STRESSED -> {
                scale = transition.animateFloat(
                    initialValue = 0.95f,
                    targetValue = 1.07f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "stressed_scale"
                ).value
                tilt = transition.animateFloat(
                    initialValue = -11f,
                    targetValue = 11f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "stressed_tilt"
                ).value
                offsetY = transition.animateFloat(
                    initialValue = -2f,
                    targetValue = 2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "stressed_y"
                ).value
            }
        }
    }

    Text(
        text = mood.emoji,
        fontSize = fontSize,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationZ = tilt
            translationY = offsetY.dp.toPx()
        }
    )
}

@Composable
private fun Row2CoinTossButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Tung đồng xu",
    modifier: Modifier = Modifier
) {
    val coinScale: Float
    val coinTilt: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "row2_coin_toss_idle")
        coinScale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1080, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "coin_idle_scale"
        ).value
        coinTilt = transition.animateFloat(
            initialValue = -8f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1220, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "coin_idle_tilt"
        ).value
    } else {
        coinScale = 1f
        coinTilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "🪙",
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = coinScale
                        scaleY = coinScale
                        rotationZ = coinTilt
                    }
                )
            }
        }
    }
}

@Composable
private fun Row2MoodButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    selectedMood: DailyMoodType?,
    onClick: () -> Unit,
    tooltipText: String = "Cảm xúc hiện tại",
    modifier: Modifier = Modifier
) {
    var randomIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive, selectedMood) {
        if (!isActive || selectedMood != null) return@LaunchedEffect
        while (true) {
            randomIdx = Random.nextInt(DailyMoodType.entries.size)
            delay(550L)
        }
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                if (selectedMood != null) {
                    AnimatedMoodIcon(
                        mood = selectedMood,
                        isActive = isActive,
                        fontSize = 16.sp
                    )
                } else {
                    val staticMood = DailyMoodType.entries[randomIdx.coerceIn(0, DailyMoodType.entries.lastIndex)]
                    Text(
                        text = staticMood.emoji,
                        fontSize = 16.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    WEATHER("Trang chủ", Icons.Default.Home),
    MONTH_GRID("Lịch", Icons.Default.CalendarMonth),
    CALENDAR("Tính năng", Icons.Default.Build),
    REMINDERS("Nhắc nhở", Icons.Default.Notifications),
    JOURNAL("Nhật kí", Icons.Default.Book),
    SETTINGS("Cài đặt", Icons.Default.Settings)
}

/** Thứ tự các mục (key trong LazyColumn) của từng tab — dùng để cuộn tới đúng vị trí khi tìm kiếm. */
private val MAIN_TAB_ITEM_KEYS: Map<MainTab, List<String>> = mapOf(
    MainTab.WEATHER to listOf("top_bento_editorial"),
    MainTab.MONTH_GRID to listOf("month_calendar_section"),
    MainTab.CALENDAR to listOf(
        "lunar_and_age_row_section",
        "good_bad_day_section",
        "tuvi_canchi_section",
        "tarot_section",
        "natal_chart_section"
    ),
    MainTab.REMINDERS to listOf("todo_section", "birthday_and_holiday_row_section", "weather_alert_section"),
    MainTab.JOURNAL to listOf("diary_tab"),
    MainTab.SETTINGS to listOf(
        "accent_color_section",
        "app_and_widget_appearance_row_section",
        "location_and_signature_section",
        "font_scale_section",
        "backup_restore_section",
        "bug_report_section",
        "bottom_contact_button_row"
    )
)

/** Các nút ở thanh trên cùng: nằm trong menu ba gạch (≡) hoặc nằm riêng trên thanh. */
private enum class QuickToolAction(val inMenu: Boolean, val emoji: String? = null) {
    FOOD(true),
    LUCKY(true),
    COIN(true),
    OPTIMIZE(true),
    SHARE_CARD(true),
    LIXI(true, "🧧"),
    XAM(true, "🎋"),
    CHECKIN(true, "📅"),
    MOOD(false, "😊"),
    GREETING(false, "🌤️")
}

private data class FeatureSearchTarget(
    val label: String,
    val tab: MainTab,
    val section: ExpandableSection?,
    val itemKey: String,
    val keywords: List<String> = emptyList(),
    val action: QuickToolAction? = null
)

private val FEATURE_SEARCH_TARGETS: List<FeatureSearchTarget> = listOf(
    FeatureSearchTarget(
        "Cập nhật thời tiết", MainTab.WEATHER, null, "top_bento_editorial",
        listOf("đồng bộ thời tiết", "làm mới", "xem trước widget", "thời tiết")
    ),
    FeatureSearchTarget(
        "Ghim Widget", MainTab.WEATHER, null, "top_bento_editorial",
        listOf("widget", "ghim", "ra màn hình chính")
    ),
    FeatureSearchTarget(
        "Hôm nay cần biết", MainTab.WEATHER, ExpandableSection.TODAY_INFO, "top_bento_editorial",
        listOf("hôm nay", "tổng hợp", "tóm tắt", "chia sẻ thẻ", "ngày tốt xấu", "hoàng đạo", "giờ hoàng đạo", "hắc đạo", "giờ tốt", "thông tin hữu ích", "việc cần làm", "sinh nhật sắp tới")
    ),
    FeatureSearchTarget(
        "Lịch tháng", MainTab.MONTH_GRID, null, "month_calendar_section",
        listOf("lịch", "lịch tháng", "lịch âm", "tờ lịch", "xé lịch", "rằm", "mùng 1", "ngày giỗ", "ngày lễ", "hoàng đạo", "xem ngày")
    ),
    FeatureSearchTarget(
        "Tra cứu lịch âm", MainTab.CALENDAR, ExpandableSection.LUNAR_LOOKUP, "lunar_and_age_row_section",
        listOf("tra cứu", "lịch âm", "đổi ngày", "âm lịch", "dương lịch")
    ),
    FeatureSearchTarget(
        "Tính tuổi", MainTab.CALENDAR, ExpandableSection.AGE_CALC, "lunar_and_age_row_section",
        listOf("tuổi", "bao nhiêu tuổi", "sinh nhật")
    ),
    FeatureSearchTarget(
        "Xem ngày lành để", MainTab.CALENDAR, ExpandableSection.GOOD_BAD_DAY, "good_bad_day_section",
        listOf("ngày tốt / xấu theo việc", "ngày lành", "ngày tốt", "ngày xấu", "khai trương", "ký kết", "xem ngày", "lịch sử đã xem")
    ),
    FeatureSearchTarget(
        "Tử vi hôm nay", MainTab.CALENDAR, ExpandableSection.TUVI_CANCHI, "tuvi_canchi_section",
        listOf("tử vi / can chi hằng ngày", "tử vi", "tu vi", "can chi", "hằng ngày", "tuổi", "mệnh", "ngũ hành", "con giáp", "giờ hợp tuổi", "xem tuổi", "xóa ngày sinh", "giới tính", "sao chiếu mệnh")
    ),
    FeatureSearchTarget(
        "Tarot hôm nay", MainTab.CALENDAR, ExpandableSection.TAROT, "tarot_section",
        listOf("tarot", "bói bài", "rút bài", "lá bài", "xem bài", "bài tarot", "tình cảm", "tiền tài", "công việc", "ẩn chính", "ẩn phụ", "xáo bài")
    ),
    FeatureSearchTarget(
        "Giải mã bản đồ sao", MainTab.CALENDAR, ExpandableSection.NATAL_CHART, "natal_chart_section",
        listOf("giải mã các vì sao", "giải mã bản đồ sao", "vì sao", "bản đồ sao", "chiêm tinh", "cung hoàng đạo", "cung mọc", "mặt trăng", "mặt trời", "natal", "horoscope", "hoàng đạo", "sao chiếu", "giờ sinh", "nơi sinh")
    ),
    FeatureSearchTarget(
        "Việc cần làm hôm nay", MainTab.REMINDERS, ExpandableSection.TODO, "todo_section",
        listOf("công việc", "todo", "việc cần làm", "ghi chú", "nhắc việc")
    ),
    FeatureSearchTarget(
        "Nhắc ngày sinh nhật", MainTab.REMINDERS, ExpandableSection.BIRTHDAY, "birthday_and_holiday_row_section",
        listOf("sinh nhật", "ngày sinh")
    ),
    FeatureSearchTarget(
        "Nhắc ngày lễ & kỷ niệm", MainTab.REMINDERS, ExpandableSection.HOLIDAY, "birthday_and_holiday_row_section",
        listOf("ngày lễ", "kỷ niệm", "ngày giỗ", "sự kiện âm lịch", "rằm", "mùng 1", "tết")
    ),
    FeatureSearchTarget(
        "Cảnh báo thời tiết thông minh", MainTab.REMINDERS, null, "weather_alert_section",
        listOf("cảnh báo", "mưa", "áo mưa", "nắng nóng", "uv", "tia cực tím", "thông báo thời tiết")
    ),
    FeatureSearchTarget(
        "Màu chủ đề", MainTab.SETTINGS, ExpandableSection.ACCENT_COLOR, "accent_color_section",
        listOf("màu", "chủ đề", "màu sắc", "theme")
    ),
    FeatureSearchTarget(
        "Giao diện, Hiệu ứng & Nhạc nền ứng dụng", MainTab.SETTINGS, ExpandableSection.APP_APPEARANCE_AUDIO,
        "app_and_widget_appearance_row_section",
        listOf("giao diện", "hiệu ứng", "nhạc nền", "âm thanh", "sáng tối", "chế độ tối", "dark mode", "nhạc")
    ),
    FeatureSearchTarget(
        "Giao diện, đồng hồ và nền Widget", MainTab.SETTINGS, ExpandableSection.CLOCK_THEME_BG,
        "app_and_widget_appearance_row_section",
        listOf("đồng hồ", "nền widget", "giao diện widget", "hh:mm", "giờ")
    ),
    FeatureSearchTarget(
        "Vị trí cập nhật thời tiết & Chữ ký trên Widget", MainTab.SETTINGS, ExpandableSection.LOCATION_SIGNATURE,
        "location_and_signature_section",
        listOf("vị trí", "gps", "chữ ký", "chữ kí", "địa điểm", "thành phố")
    ),
    FeatureSearchTarget(
        "Kích cỡ chữ trên Widget", MainTab.SETTINGS, ExpandableSection.FONT_SCALE, "font_scale_section",
        listOf("cỡ chữ", "kích thước chữ", "font", "phông chữ", "chữ")
    ),
    FeatureSearchTarget(
        "Sao lưu và khôi phục", MainTab.SETTINGS, ExpandableSection.BACKUP_RESTORE, "backup_restore_section",
        listOf("sao lưu", "khôi phục", "chuyển máy", "đổi điện thoại", "xuất file", "nhập file", "backup", "restore", "dữ liệu")
    ),
    FeatureSearchTarget(
        "Báo cáo lỗi và đề xuất", MainTab.SETTINGS, ExpandableSection.BUG_REPORT, "bug_report_section",
        listOf("báo lỗi", "góp ý", "đề xuất", "phản hồi", "email", "feedback")
    ),
    FeatureSearchTarget(
        "Tải xuống phiên bản mới", MainTab.SETTINGS, null, "bottom_contact_button_row",
        listOf("tải xuống", "cập nhật ứng dụng", "phiên bản", "download")
    ),
    FeatureSearchTarget(
        "Thông tin liên hệ", MainTab.SETTINGS, null, "bottom_contact_button_row",
        listOf("liên hệ", "tác giả", "thông tin", "ủng hộ", "donate", "facebook")
    ),
    FeatureSearchTarget(
        "Gợi ý món ăn", MainTab.WEATHER, null, "",
        listOf("món ăn", "ăn gì", "uống gì", "thức uống", "đồ uống", "ăn uống", "chọn món", "bữa ăn"),
        QuickToolAction.FOOD
    ),
    FeatureSearchTarget(
        "Số may mắn", MainTab.WEATHER, null, "",
        listOf("may mắn", "con số", "quay số", "số hôm nay", "xổ số"),
        QuickToolAction.LUCKY
    ),
    FeatureSearchTarget(
        "Tung đồng xu", MainTab.WEATHER, null, "",
        listOf("đồng xu", "tung xu", "sấp ngửa", "có hay không", "quyết định", "may rủi"),
        QuickToolAction.COIN
    ),
    FeatureSearchTarget(
        "Tối ưu hóa ứng dụng", MainTab.WEATHER, null, "",
        listOf("tối ưu", "tối ưu pin", "tiết kiệm pin", "pin", "chạy nền", "đồng bộ", "báo thức"),
        QuickToolAction.OPTIMIZE
    ),
    FeatureSearchTarget(
        "Chia sẻ thẻ thời tiết", MainTab.WEATHER, null, "",
        listOf("chia sẻ", "thẻ thời tiết", "ảnh thời tiết", "gửi thời tiết", "share", "tạo thẻ", "lưu ảnh"),
        QuickToolAction.SHARE_CARD
    ),
    FeatureSearchTarget(
        "Cảm xúc hiện tại", MainTab.WEATHER, null, "",
        listOf("cảm xúc", "tâm trạng", "nhật ký tâm trạng", "biểu đồ tâm trạng", "đánh giá cảm xúc", "emoji", "mood", "vui", "buồn"),
        QuickToolAction.MOOD
    ),
    FeatureSearchTarget(
        "Chào ngày mới", MainTab.WEATHER, null, "",
        listOf("chào", "lời chào", "lời chúc", "chúc", "chào buổi sáng", "chào buổi tối", "ngày mới", "ngủ ngon"),
        QuickToolAction.GREETING
    ),
    FeatureSearchTarget(
        "Lắc lì xì", MainTab.WEATHER, null, "",
        listOf("lì xì", "li xi", "lắc", "tết", "mừng tuổi", "tiền lì xì", "phong bao", "bao đỏ", "lộc", "mùng 1"),
        QuickToolAction.LIXI
    ),
    FeatureSearchTarget(
        "Rút xăm đầu năm", MainTab.WEATHER, null, "",
        listOf("xăm", "rút xăm", "xin xăm", "xin quẻ", "quẻ", "lắc xăm", "bói", "vận may", "tết", "mùng 1", "đầu năm", "xam"),
        QuickToolAction.XAM
    ),
    FeatureSearchTarget(
        "Điểm danh & Huy hiệu", MainTab.WEATHER, null, "",
        listOf(
            "điểm danh", "diem danh", "huy hiệu", "sưu tập", "check-in", "checkin", "chuỗi ngày",
            "thành tích", "badge", "lịch điểm danh", "vua cảm xúc", "sành ăn", "food reviewer"
        ),
        QuickToolAction.CHECKIN
    )
)

private fun normalizeForSearch(input: String): String {
    val lowered = input.trim().lowercase(Locale("vi", "VN"))
    val decomposed = java.text.Normalizer.normalize(lowered, java.text.Normalizer.Form.NFD)
    return decomposed
        .replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd')
        .replace(Regex("\\s+"), " ")
}

/**
 * Tìm các tính năng chứa từ khóa (không phân biệt dấu / hoa thường). Chỉ cần gõ 1 từ có trong tên
 * hoặc từ khóa liên quan. Kết quả sắp xếp theo độ khớp (khớp tên trước, từ khóa sau).
 */
private fun searchFeatures(query: String, includeLiXi: Boolean = false): List<FeatureSearchTarget> {
    val q = normalizeForSearch(query)
    if (q.isBlank()) return emptyList()
    val tokens = q.split(" ").filter { it.isNotBlank() }
    val scored = ArrayList<Pair<Int, FeatureSearchTarget>>()
    for (t in FEATURE_SEARCH_TARGETS) {
        // Lắc lì xì và rút xăm chỉ tìm được trong mùng 1..5 Tết
        if ((t.action == QuickToolAction.LIXI || t.action == QuickToolAction.XAM) && !includeLiXi) continue
        val label = normalizeForSearch(t.label)
        val keywords = t.keywords.map { normalizeForSearch(it) }
        val haystack = (listOf(label) + keywords).joinToString(" | ")
        val labelWords = label.split(" ", "/", "&", ",").filter { it.isNotBlank() }
        val score = when {
            label == q || keywords.any { it == q } -> 6
            label.startsWith(q) -> 5
            labelWords.any { it.startsWith(q) } -> 4
            label.contains(q) -> 3
            keywords.any { it.contains(q) } -> 2
            tokens.size > 1 && tokens.all { haystack.contains(it) } -> 1
            else -> 0
        }
        if (score > 0) scored.add(score to t)
    }
    return scored.sortedByDescending { it.first }.map { it.second }
}

@Composable
private fun TopBarSearchButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(35.dp)
            .popPressClickable(onClick = onClick)
            .glassSurface(
                opaqueBase = true,
                palette = palette,
                accentColor = accentColor,
                cornerRadius = 12.dp,
                borderColor = accentColor.copy(alpha = if (isExpanded) 0.90f else 0.45f)
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Tìm tính năng",
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun FeatureSearchCard(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    results: List<FeatureSearchTarget>,
    onPick: (FeatureSearchTarget) -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    originFraction: Float = 0.62f
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) {
            delay(180)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }
    val cardShape = RoundedCornerShape(22.dp)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) +
            scaleIn(
                initialScale = 0.5f,
                transformOrigin = TransformOrigin(originFraction, 0f),
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            ) +
            slideInVertically(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            ) { fullHeight -> -fullHeight / 5 },
        exit = fadeOut(tween(200, easing = FastOutSlowInEasing)) +
            scaleOut(
                targetScale = 0.5f,
                transformOrigin = TransformOrigin(originFraction, 0f),
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            ) +
            slideOutVertically(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            ) { fullHeight -> -fullHeight / 6 },
        modifier = modifier
    ) {
        Surface(
            shape = cardShape,
            color = Color.Transparent,
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardBg)
                .background(palette.liquidGlassBrush)
                .border(1.2.dp, palette.liquidGlassBorder, cardShape)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text(
                    "Tìm tính năng",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                GlassInputField(
                    value = query,
                    onValueChange = onQueryChange,
                    accentColor = accentColor,
                    palette = palette,
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Gõ 1 từ khóa (VD: tuổi, màu, nhắc...)",
                            color = palette.textSecondary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onSearch) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Tìm kiếm",
                                tint = accentColor
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                if (results.isNotEmpty()) {
                    Text(
                        if (results.size == 1) "Tìm thấy 1 tính năng — bấm để mở"
                        else "Tìm thấy ${results.size} tính năng — bấm vào tính năng bạn muốn",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(results, key = { it.label }) { target ->
                            val resultShape = RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(resultShape)
                                    .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.60f else 0.40f))
                                    .background(palette.liquidGlassBrush)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.30f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .border(1.1.dp, palette.liquidGlassBorder, resultShape)
                                    .clickable { onPick(target) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            target.label,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (target.action == null) "Trong tab ${target.tab.label}"
                                            else if (target.action.inMenu) "Nút trong menu ba gạch (≡) ở thanh trên"
                                            else "Nút ở thanh trên cùng",
                                            fontSize = 11.5.sp,
                                            color = accentColor
                                        )
                                    }
                                    val rowEmoji = target.action?.emoji
                                    if (rowEmoji != null) {
                                        Text(text = rowEmoji, fontSize = 17.sp)
                                    } else {
                                        Icon(
                                            imageVector = if (target.action != null) Icons.Default.Menu else target.tab.icon,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Icon tĩnh khi chưa chọn; khi tab được chọn thì chuyển động nhẹ nhàng. */
@Composable
private fun AnimatedTabIcon(
    tab: MainTab,
    tint: Color,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    if (!active) {
        Icon(imageVector = tab.icon, contentDescription = tab.label, tint = tint, modifier = modifier)
        return
    }
    val transition = rememberInfiniteTransition(label = "tab_icon_${tab.name}")
    when (tab) {
        MainTab.WEATHER -> {
            // Ngôi nhà nhún nhẹ lên xuống
            val bob by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "home_bob"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer {
                    translationY = -3.dp.toPx() * bob
                    val sc = 1f + 0.05f * bob
                    scaleX = sc
                    scaleY = sc
                }
            )
        }
        MainTab.MONTH_GRID -> {
            // Tờ lịch lật nhẹ như sắp xé, rồi nghỉ một nhịp
            val flip by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2200
                        0f at 0
                        -38f at 260
                        0f at 620
                        0f at 2200
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "calendar_flip"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    rotationX = flip
                    cameraDistance = 12f * density
                }
            )
        }
        MainTab.CALENDAR -> {
            // Cờ lê xoay qua lại nhẹ nhàng
            val swing by transition.animateFloat(
                initialValue = -16f,
                targetValue = 16f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "wrench_swing"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer { rotationZ = swing }
            )
        }
        MainTab.REMINDERS -> {
            // Chuông lắc rồi nghỉ một nhịp
            val ring by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2000
                        0f at 0
                        14f at 160
                        -12f at 320
                        9f at 480
                        -6f at 640
                        3f at 800
                        0f at 960
                        0f at 2000
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "bell_ring"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.1f)
                    rotationZ = ring
                }
            )
        }
        MainTab.JOURNAL -> {
            // Cuốn sách mở bìa ra, giữ một nhịp rồi khép lại
            val open by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 2600
                        0f at 0
                        -58f at 420
                        -58f at 1000
                        0f at 1500
                        0f at 2600
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "book_open"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.12f, 0.5f)
                    rotationY = open
                    cameraDistance = 14f * density
                    val sc = 1f + 0.08f * (abs(open) / 58f)
                    scaleX = sc
                    scaleY = sc
                }
            )
        }
        MainTab.SETTINGS -> {
            // Bánh răng quay chậm
            val rot by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(6000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "gear_rotate"
            )
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = modifier.graphicsLayer { rotationZ = rot }
            )
        }
    }
}

@Composable
private fun MainBottomTabBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    animateIcons: Boolean = true,
    hapticEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tabs = MainTab.entries
    val lastIndex = tabs.size - 1
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(selected.ordinal.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var userInteracted by remember { mutableStateOf(false) }
    var areaWidthPx by remember { mutableFloatStateOf(0f) }
    // Tab đang hiện nhãn tên (khi nhấn giữ biểu tượng)
    var labelIndex by remember { mutableStateOf<Int?>(null) }
    // Tab gần nhất lần rung gần đây khi kéo (để chỉ rung khi kéo sang tab khác)
    var lastTickIndex by remember { mutableStateOf(-1) }
    val tabWidthPx = if (areaWidthPx > 0f) areaWidthPx / tabs.size else 1f
    val capsule = RoundedCornerShape(50)
    val snapSpec = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)

    // Rung rất nhẹ khi chạm hoặc kéo qua từng tab
    fun tick() {
        if (hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    LaunchedEffect(selected) {
        if (!dragging) pos.animateTo(selected.ordinal.toFloat(), snapSpec)
    }

    // Nhãn tên tự ẩn sau một lúc
    LaunchedEffect(labelIndex) {
        if (labelIndex != null) {
            delay(1600L)
            labelIndex = null
        }
    }

    fun posFromX(x: Float): Float =
        (x / tabWidthPx - 0.5f).coerceIn(0f, lastIndex.toFloat())

    fun commitToNearest() {
        val idx = pos.value.roundToInt().coerceIn(0, lastIndex)
        dragging = false
        userInteracted = true
        scope.launch { pos.animateTo(idx.toFloat(), snapSpec) }
        onSelect(tabs[idx])
    }

    val sheenTop = if (palette.isDark) 0.07f else 0.35f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 12.dp, shape = capsule)
            .clip(capsule)
            .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.60f else 0.40f))
            .background(palette.liquidGlassBrush)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = sheenTop), Color.Transparent)
                )
            )
            .border(1.dp, palette.liquidGlassBorder, capsule)
            .padding(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .onSizeChanged { areaWidthPx = it.width.toFloat() }
                .pointerInput(tabWidthPx) {
                    detectTapGestures(
                        onTap = { offset ->
                            val idx = (offset.x / tabWidthPx).toInt().coerceIn(0, lastIndex)
                            labelIndex = null
                            userInteracted = true
                            tick()
                            scope.launch { pos.animateTo(idx.toFloat(), snapSpec) }
                            onSelect(tabs[idx])
                        },
                        onLongPress = { offset ->
                            val idx = (offset.x / tabWidthPx).toInt().coerceIn(0, lastIndex)
                            if (hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            labelIndex = idx
                        }
                    )
                }
                .pointerInput(tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            labelIndex = null
                            lastTickIndex = posFromX(offset.x).roundToInt()
                            tick()
                            scope.launch { pos.snapTo(posFromX(offset.x)) }
                        },
                        onDragEnd = { commitToNearest() },
                        onDragCancel = { commitToNearest() },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val p = posFromX(change.position.x)
                            val idx = p.roundToInt()
                            if (idx != lastTickIndex) {
                                lastTickIndex = idx
                                tick()
                            }
                            scope.launch { pos.snapTo(p) }
                        }
                    )
                }
        ) {
            // Viên kính (hình viên thuốc) trượt theo ngón tay / theo tab đang chọn
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((pos.value * tabWidthPx).roundToInt(), 0) }
                    .width(with(density) { tabWidthPx.toDp() })
                    .height(36.dp)
                    .padding(horizontal = 2.dp)
                    .clip(capsule)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.55f),
                                accentColor.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(0.8.dp, Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.55f), capsule)
            )

            // Chỉ còn biểu tượng; nhấn giữ để xem tên tab
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { i, tab ->
                    val prox = (1f - abs(pos.value - i)).coerceIn(0f, 1f)
                    val tint = androidx.compose.ui.graphics.lerp(
                        palette.textPrimary.copy(alpha = 0.72f),
                        accentColor,
                        prox
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        AnimatedTabIcon(
                            tab = tab,
                            tint = tint,
                            active = animateIcons && userInteracted && tab == selected,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    val sc = 1f + 0.14f * prox
                                    scaleX = sc
                                    scaleY = sc
                                }
                        )
                    }
                }
            }

            // Nhãn tên nổi phía trên tab khi nhấn giữ
            val li = labelIndex
            if (li != null) {
                val gapPx = with(density) { 12.dp.roundToPx() }
                Popup(
                    popupPositionProvider = object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect,
                            windowSize: IntSize,
                            layoutDirection: LayoutDirection,
                            popupContentSize: IntSize
                        ): IntOffset {
                            val cx = anchorBounds.left + ((li + 0.5f) * tabWidthPx).roundToInt()
                            val x = (cx - popupContentSize.width / 2)
                                .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                            val y = anchorBounds.top - popupContentSize.height - gapPx
                            return IntOffset(x, y)
                        }
                    },
                    properties = PopupProperties(focusable = false)
                ) {
                    LiquidGlassPopupSurface(
                        palette = palette,
                        cornerRadius = 18.dp,
                        fillWidth = false,
                        shadowElevation = 10.dp
                    ) {
                        Text(
                            tabs[li].label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.popupTextPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ghi nhớ riêng (không phụ thuộc BirthdayHelper) việc người dùng đã bấm nút xác nhận
 * ("Tuyệt vời, đã nhớ!" / "Đã rõ!") ở một pop-up nhắc trong hôm nay. Bấm X thì không ghi.
 * [kind]: "birthday", "holiday", "rammung1".
 */
// Sinh nhật: dấu xác nhận gồm cả danh sách người có sinh nhật hôm nay, để thêm người MỚI vẫn hiện pop-up.
private fun popupAckStamp(context: Context, kind: String): String =
    if (kind == "birthday") BirthdayHelper.birthdayDayToken(context)
    else BirthdayHelper.todayDateKey().toString()

private fun isPopupAckedToday(context: Context, kind: String): Boolean =
    context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
        .getString("popup_ack_day_$kind", null) == popupAckStamp(context, kind)

private fun ackPopupToday(context: Context, kind: String) {
    context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString("popup_ack_day_$kind", popupAckStamp(context, kind))
        .apply()
}

@Composable
private fun TodayInfoRow(
    emoji: String,
    label: String,
    text: String,
    palette: AdaptivePalette,
    accent: Color,
    onClick: (() -> Unit)?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 11.sp,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                color = palette.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private enum class ExpandableSection {
    TODAY_INFO,
    APP_APPEARANCE_AUDIO,
    CLOCK_THEME_BG,
    ACCENT_COLOR,
    LOCATION_SIGNATURE,
    FONT_SCALE,
    TODO,
    LUNAR_LOOKUP,
    TUVI_CANCHI,
    TAROT,
    NATAL_CHART,
    AGE_CALC,
    GOOD_BAD_DAY,
    BIRTHDAY,
    HOLIDAY,
    BACKUP_RESTORE,
    BUG_REPORT
}

private enum class BatteryWarningTarget {
    TOP_WEATHER_BG,
    BG_MUSIC,
    CARD_BOUNCE,
    GPS_ON_OPEN
}

private enum class FeedbackCategory(val label: String) {
    BUG("Báo cáo lỗi"),
    SUGGESTION("Đề xuất")
}

internal data class AdaptivePalette(
    val isDark: Boolean,
    val screenBg: Color,
    val screenBrush: Brush,
    val cardBg: Color,
    val liquidGlassBrush: Brush,
    val liquidGlassBorder: Brush,
    val popupBrush: Brush,
    val popupBorder: Brush,
    val popupBoxBg: Color,
    val popupTextPrimary: Color,
    val popupTextSecondary: Color,
    val subtleBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val onAccentText: Color
)

private fun buildAdaptivePalette(isDark: Boolean, accentColor: Color): AdaptivePalette {
    return if (isDark) {
        val screenBg = Color(0xFF09090B)
        AdaptivePalette(
            isDark = true,
            screenBg = screenBg,
            screenBrush = Brush.verticalGradient(
                listOf(
                    accentColor.copy(alpha = 0.09f),
                    Color(0xFF09090B),
                    Color(0xFF050507)
                )
            ),
            cardBg = Color(0xFF121215),
            liquidGlassBrush = Brush.linearGradient(
                listOf(
                    Color(0xFF232B3A).copy(alpha = 0.78f),
                    Color(0xFF14171F).copy(alpha = 0.68f),
                    accentColor.copy(alpha = 0.14f),
                    Color(0xFF0D0F14).copy(alpha = 0.80f)
                )
            ),
            liquidGlassBorder = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.28f),
                    accentColor.copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.08f)
                )
            ),
            popupBrush = Brush.verticalGradient(
                listOf(
                    Color(0xFF1B1D24).copy(alpha = 0.97f),
                    Color(0xFF131419).copy(alpha = 0.98f),
                    accentColor.copy(alpha = 0.10f)
                )
            ),
            popupBorder = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    accentColor.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.12f)
                )
            ),
            popupBoxBg = Color(0xFF22242D).copy(alpha = 0.96f),
            popupTextPrimary = Color(0xFFFAFAFA),
            popupTextSecondary = Color(0xFFD4D4D8),
            subtleBg = Color(0xFF1B1B20),
            textPrimary = Color(0xFFFAFAFA),
            textSecondary = Color(0xFFA1A1AA),
            border = Color.White.copy(alpha = 0.10f),
            onAccentText = Color(0xFF09090B)
        )
    } else {
        val screenBg = Color(0xFFF4F5F7)
        AdaptivePalette(
            isDark = false,
            screenBg = screenBg,
            screenBrush = Brush.verticalGradient(
                listOf(
                    accentColor.copy(alpha = 0.08f),
                    Color(0xFFF4F5F7),
                    Color(0xFFECEEF2)
                )
            ),
            cardBg = Color(0xFFFFFFFF),
            liquidGlassBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.88f),
                    accentColor.copy(alpha = 0.10f),
                    Color(0xFFF3F6FA).copy(alpha = 0.76f)
                )
            ),
            liquidGlassBorder = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.90f),
                    accentColor.copy(alpha = 0.25f),
                    Color.Black.copy(alpha = 0.08f)
                )
            ),
            popupBrush = Brush.verticalGradient(
                listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.98f),
                    Color(0xFFF8F9FB).copy(alpha = 0.99f),
                    accentColor.copy(alpha = 0.07f)
                )
            ),
            popupBorder = Brush.linearGradient(
                listOf(
                    accentColor.copy(alpha = 0.45f),
                    Color.Black.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.95f)
                )
            ),
            popupBoxBg = Color(0xFFECEEF3).copy(alpha = 0.96f),
            popupTextPrimary = Color(0xFF09090B),
            popupTextSecondary = Color(0xFF3F3F46),
            subtleBg = Color(0xFFF1F3F6),
            textPrimary = Color(0xFF09090B),
            textSecondary = Color(0xFF52525B),
            border = Color.Black.copy(alpha = 0.08f),
            onAccentText = Color(0xFF09090B)
        )
    }
}

private fun isDaytimeWindow(hourOfDay: Int): Boolean {
    return hourOfDay in 6..17
}

private fun buildCrescentMoonPath(
    outerCenter: Offset,
    outerRadius: Float,
    innerCenter: Offset,
    innerRadius: Float
): Path {
    val outerPath = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = outerCenter.x - outerRadius,
                top = outerCenter.y - outerRadius,
                right = outerCenter.x + outerRadius,
                bottom = outerCenter.y + outerRadius
            )
        )
    }
    val innerPath = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = innerCenter.x - innerRadius,
                top = innerCenter.y - innerRadius,
                right = innerCenter.x + innerRadius,
                bottom = innerCenter.y + innerRadius
            )
        )
    }
    return Path().apply {
        op(outerPath, innerPath, androidx.compose.ui.graphics.PathOperation.Difference)
    }
}

private fun buildSoftCloudPath(baseX: Float, baseY: Float, scale: Float): Path {
    return Path().apply {
        moveTo(baseX + 6f * scale, baseY + 11f * scale)
        cubicTo(
            baseX + 1f * scale, baseY + 11f * scale,
            baseX - 1f * scale, baseY + 5.5f * scale,
            baseX + 3.5f * scale, baseY + 3.5f * scale
        )
        cubicTo(
            baseX + 3.5f * scale, baseY - 0.5f * scale,
            baseX + 8.5f * scale, baseY - 1.5f * scale,
            baseX + 11.2f * scale, baseY + 1.5f * scale
        )
        cubicTo(
            baseX + 13.5f * scale, baseY - 2.2f * scale,
            baseX + 19.5f * scale, baseY - 1.8f * scale,
            baseX + 21.2f * scale, baseY + 2.4f * scale
        )
        cubicTo(
            baseX + 25.2f * scale, baseY + 2.8f * scale,
            baseX + 25.8f * scale, baseY + 7.8f * scale,
            baseX + 22.5f * scale, baseY + 9.8f * scale
        )
        cubicTo(
            baseX + 21.8f * scale, baseY + 11.4f * scale,
            baseX + 18.8f * scale, baseY + 11.6f * scale,
            baseX + 16.5f * scale, baseY + 10.6f * scale
        )
        cubicTo(
            baseX + 14.5f * scale, baseY + 12.2f * scale,
            baseX + 10.2f * scale, baseY + 12.2f * scale,
            baseX + 8.2f * scale, baseY + 10.7f * scale
        )
        cubicTo(
            baseX + 7.2f * scale, baseY + 11.1f * scale,
            baseX + 6.5f * scale, baseY + 11f * scale,
            baseX + 6f * scale, baseY + 11f * scale
        )
        close()
    }
}

@Composable
private fun BatteryOptimizationIconGlyph(
    tint: Color,
    isAnimated: Boolean,
    modifier: Modifier = Modifier
) {
    val pulseScale: Float
    if (isAnimated) {
        val transition = rememberInfiniteTransition(label = "battery_opt_glyph_pulse")
        pulseScale = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bolt_pulse"
        ).value
    } else {
        pulseScale = 1f
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
        }
    ) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.085f

        val bodyLeft = w * 0.24f
        val bodyTop = h * 0.26f
        val bodyWidth = w * 0.52f
        val bodyHeight = h * 0.54f
        drawRoundRect(
            color = tint,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
            style = Stroke(width = strokeW, join = StrokeJoin.Round)
        )

        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.40f, h * 0.15f),
            size = Size(w * 0.20f, h * 0.08f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )

        val boltPath = Path().apply {
            moveTo(w * 0.53f, h * 0.35f)
            lineTo(w * 0.41f, h * 0.55f)
            lineTo(w * 0.51f, h * 0.55f)
            lineTo(w * 0.47f, h * 0.71f)
            lineTo(w * 0.60f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.50f)
            close()
        }
        drawPath(path = boltPath, color = tint)
    }
}

@Composable
private fun TopBarBatteryOptimizeButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    isOptimizing: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Tối ưu hóa ứng dụng",
    modifier: Modifier = Modifier
) {
    val ringRotation: Float
    if (isOptimizing) {
        val transition = rememberInfiniteTransition(label = "top_battery_opt_spin")
        ringRotation = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "opt_ring_rotation"
        ).value
    } else {
        ringRotation = 0f
    }

    val idleTilt: Float
    if (!isOptimizing && isActive) {
        val transition = rememberInfiniteTransition(label = "top_battery_idle_tilt")
        idleTilt = transition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "battery_idle_tilt"
        ).value
    } else {
        idleTilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        enabled = !isOptimizing,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = if (isOptimizing) 0.80f else 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                if (isOptimizing) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        rotate(degrees = ringRotation) {
                            drawArc(
                                color = accentColor,
                                startAngle = 0f,
                                sweepAngle = 115f,
                                useCenter = false,
                                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                                size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
                BatteryOptimizationIconGlyph(
                    tint = accentColor,
                    isAnimated = isOptimizing || isActive,
                    modifier = Modifier
                        .size(19.dp)
                        .graphicsLayer {
                            rotationZ = idleTilt
                        }
                )
            }
        }
    }
}

@Composable
private fun TopBarDayNightIndicator(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit = {},
    tooltipText: String = "Chào ngày mới",
    modifier: Modifier = Modifier
) {
    var isDay by remember {
        val h = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.HOUR_OF_DAY)
        mutableStateOf(isDaytimeWindow(h))
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        while (true) {
            val h = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).get(Calendar.HOUR_OF_DAY)
            isDay = isDaytimeWindow(h)
            delay(60_000L)
        }
    }

    val moonGoldColor = Color(0xFFFFCA63)
    val cloudIceBlueColor = Color(0xFFB5E3F2)

    val sunSpin: Float
    val moonTilt: Float
    val cloudGlidePx: Float
    val cloudBobPx: Float

    if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "day_night_top_badge")
        sunSpin = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sun_spin"
        ).value
        moonTilt = infiniteTransition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "moon_tilt"
        ).value
        cloudGlidePx = infiniteTransition.animateFloat(
            initialValue = -2.4f,
            targetValue = 2.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cloud_glide"
        ).value
        cloudBobPx = infiniteTransition.animateFloat(
            initialValue = -0.8f,
            targetValue = 0.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cloud_bob"
        ).value
    } else {
        sunSpin = 0f
        moonTilt = 0f
        cloudGlidePx = 0f
        cloudBobPx = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(35.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    opaqueBase = true,
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = if (isDay) Color(0xFFFFB74D).copy(alpha = 0.45f) else moonGoldColor.copy(alpha = 0.45f)
                )
        ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            if (isDay) {
                Text(
                    text = "☀️",
                    fontSize = 17.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.rotate(sunSpin * 0.15f)
                )
            } else {
                Canvas(modifier = Modifier.size(27.dp)) {
                    val w = size.width
                    val h = size.height

                    rotate(
                        degrees = moonTilt - 18f,
                        pivot = Offset(w * 0.56f, h * 0.44f)
                    ) {
                        val moonPath = buildCrescentMoonPath(
                            outerCenter = Offset(w * 0.56f, h * 0.44f),
                            outerRadius = w * 0.34f,
                            innerCenter = Offset(w * 0.68f, h * 0.35f),
                            innerRadius = w * 0.28f
                        )
                        drawPath(
                            path = moonPath,
                            color = moonGoldColor
                        )
                    }

                    val dx = cloudGlidePx.dp.toPx()
                    val dy = cloudBobPx.dp.toPx()
                    translate(left = dx, top = dy) {
                        val cloudScale = w / 28f
                        val cloudPath = buildSoftCloudPath(
                            baseX = w * 0.04f,
                            baseY = h * 0.48f,
                            scale = cloudScale
                        )
                        drawPath(
                            path = cloudPath,
                            color = cloudIceBlueColor
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BottomContactCircleButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Thông tin",
    modifier: Modifier = Modifier
) {
    val gentleScale: Float
    val gentleTilt: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "bottom_contact_icon_anim")
        gentleScale = transition.animateFloat(
            initialValue = 0.93f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "contact_icon_scale"
        ).value
        gentleTilt = transition.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "contact_icon_tilt"
        ).value
    } else {
        gentleScale = 1f
        gentleTilt = 0f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(36.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Thông tin liên hệ",
                    tint = accentColor,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = gentleScale
                            scaleY = gentleScale
                            rotationZ = gentleTilt
                        }
                )
            }
        }
    }
}

@Composable
private fun BottomDownloadCircleButton(
    palette: AdaptivePalette,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    tooltipText: String = "Tải xuống",
    modifier: Modifier = Modifier
) {
    val bobY: Float
    val pulse: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "bottom_download_icon_anim")
        bobY = transition.animateFloat(
            initialValue = -1.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "download_icon_bob"
        ).value
        pulse = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "download_icon_pulse"
        ).value
    } else {
        bobY = 0f
        pulse = 1f
    }

    CircleActionTooltipWrapper(
        tooltipText = tooltipText,
        palette = palette,
        accentColor = accentColor,
        onClick = onClick,
        pressFeedback = true,
        modifier = modifier.size(36.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSurface(
                    palette = palette,
                    accentColor = accentColor,
                    cornerRadius = 12.dp,
                    borderColor = accentColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Tải về phiên bản mới",
                    tint = accentColor,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            translationY = bobY.dp.toPx()
                            scaleX = pulse
                            scaleY = pulse
                        }
                )
            }
        }
    }
}


private val GREETINGS_MORNING = listOf(
    "Chúc bạn một buổi sáng tràn đầy năng lượng và niềm vui!",
    "Mặt trời lên rồi, dậy thôi nào, thế giới đang chờ bạn tỏa sáng!",
    "Hít thở thật sâu, mỉm cười và đón chào buổi sáng rực rỡ.",
    "Chúc bạn một ngày bình yên, an lành và nhiều niềm vui nhỏ bé.",
    "Chúc bạn ngày mới không nhầm người, không nhầm đường, không nhầm deadline.",
    "Sáng nay trời đẹp lắm, chỉ thiếu động lực thôi.",
    "Dậy đi, ước mơ không tự hoàn thành đâu!",
    "Sáng rồi đó, cố gắng lên… tối còn ngủ tiếp."
)

private val GREETINGS_NOON = listOf(
    "Nghỉ tay ăn trưa thôi, chúc bạn ăn ngon miệng và nạp đầy năng lượng cho buổi chiều hiệu quả.",
    "Chúc bạn có giờ nghỉ trưa thư giãn, ngủ một giấc thật êm để chiều bứt phá công việc.",
    "Buổi trưa vui vẻ nhé! Chúc bạn ăn ngon và giữ tinh thần thật thoải mái.",
    "Trưa rồi, gác lại việc nào, ăn trưa ngon miệng và nạp pin thôi!",
    "Bỏ bữa trưa là \"kẻ thù\" của năng lượng và sức khỏe đó, đi ăn ngay thôi!",
    "Chúc bạn buổi trưa ăn ngon, ngủ ngon, chiều làm việc \"nhẹ như lông hồng\"."
)

private val GREETINGS_AFTERNOON = listOf(
    "Chúc bạn buổi chiều thật vui vẻ và nhiều năng lượng nhé!",
    "Chúc một buổi chiều nhẹ nhàng, bình an và đầy niềm vui!",
    "Chúc buổi chiều vui vẻ, mạnh khỏe, công việc suôn sẻ và vạn sự bình an.",
    "Cười lên rồi đón buổi chiều nào, mong mọi cố gắng hôm nay đều xứng đáng!",
    "Cố gắng lên, xíu nữa thôi là tan làm rồi!",
    "Buổi chiều tốt lành! Chúc công việc của bạn diễn ra thật suôn sẻ và hiệu quả.",
    "Chúc bạn buổi chiều làm việc tập trung, nhiều cảm hứng và đạt mục tiêu đề ra."
)

private val GREETINGS_EVENING = listOf(
    "Chúc bạn có một buổi tối bình yên và gác lại mọi mệt mỏi sau ngày dài.",
    "Buổi tối ấm áp nhé, nhớ ăn uống đầy đủ và nghỉ ngơi sớm.",
    "Mong tối nay của bạn thật nhẹ nhàng, nhiều niềm vui.",
    "Giờ này không ra đường tìm người yêu đi, còn vào đây làm gì 😁",
    "Có phải bạn không có người yêu nên giờ này mới tìm đến mình, phải không? 😁",
    "Phố lên đèn, lòng xuống nhịp. Chúc buổi tối bình an.",
    "Một ly trà, một bản nhạc, một buổi tối dịu êm.",
    "Hôm nay khép lại, dịu dàng nghỉ ngơi thôi."
)

private val GREETINGS_NIGHT = listOf(
    "Chúc bạn ngủ ngon!",
    "Khuya rồi, không ngủ đi còn vào đây làm gì?",
    "Thức khuya làm bạn không còn xinh đẹp nữa đấy, đi ngủ đi!",
    "Cất điện thoại rồi đi ngủ sớm đi nhé, bạn yêu!",
    "Muốn mai trễ làm hay gì mà giờ này còn thức?",
    "Bỏ lại lo âu, ngủ một giấc thật sâu nào.",
    "Chúc bạn đêm an lành và nhiều mơ đẹp.",
    "Ngủ ngon nhé, hẹn gặp lại vào sáng mai.",
    "Người yêu bạn ngủ rồi, bạn cũng ngủ đi thôi? Hay bạn không có người yêu? 😁😁😁",
    "Người yêu đang chờ bạn trong mơ kìa, ngủ đi!!!!!",
    "Xía, bạn không ngủ, thì mình ngủ đây. Bye bye 👋👋👋!"
)

/** Chọn ngẫu nhiên 1 câu chúc theo khung giờ hiện tại (giờ Việt Nam). */
private fun pickRandomGreetingForNow(): String {
    val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val pool = when {
        minutesOfDay in (6 * 60) until (11 * 60) -> GREETINGS_MORNING          // 06:00 - 10:59
        minutesOfDay in (11 * 60) until (14 * 60) -> GREETINGS_NOON            // 11:00 - 13:59
        minutesOfDay in (14 * 60) until (18 * 60) -> GREETINGS_AFTERNOON       // 14:00 - 17:59
        minutesOfDay in (18 * 60) until (21 * 60 + 30) -> GREETINGS_EVENING    // 18:00 - 21:29
        else -> GREETINGS_NIGHT                                                // 21:30 - 05:59
    }
    return pool.random()
}

/** Lưu ảnh mã QR ủng hộ vào thư viện ảnh của máy (Pictures/ThoiTietAmLich). Trả về true nếu thành công. */
private fun saveDonateQrToGallery(context: Context): Boolean {
    return try {
        val drawable = ContextCompat.getDrawable(context, R.drawable.donate_qr) ?: return false
        val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 1024
        val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 1024
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)

        val fileName = "QR_UngHo_ThoiTietAmLich.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = android.content.ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ThoiTietAmLich")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            try {
                val stream = resolver.openOutputStream(uri) ?: throw java.io.IOException("Không mở được luồng ghi")
                stream.use { out ->
                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) {
                        throw java.io.IOException("Không ghi được ảnh")
                    }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                return false
            }
        } else {
            // Android 9 trở xuống: ghi thẳng vào thư mục Pictures (cần quyền ghi bộ nhớ)
            val dir = java.io.File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "ThoiTietAmLich"
            )
            if (!dir.exists() && !dir.mkdirs()) return false
            val file = java.io.File(dir, fileName)
            java.io.FileOutputStream(file).use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            android.media.MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf("image/png"),
                null
            )
        }
        true
    } catch (e: Exception) {
        false
    }
}

private fun openExternalUrlSafely(context: Context, url: String) {
    val uri = Uri.parse(url)
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Liên kết", url))
        Toast.makeText(
            context,
            "Không mở được trình duyệt. Đã sao chép liên kết vào bộ nhớ tạm.",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private enum class WeatherFxKind { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, THUNDER }

private fun weatherFxKind(code: Int): WeatherFxKind = when (code) {
    0 -> WeatherFxKind.CLEAR
    1, 2 -> WeatherFxKind.PARTLY
    3 -> WeatherFxKind.CLOUDY
    45, 48 -> WeatherFxKind.FOG
    51, 53, 55, 56, 57 -> WeatherFxKind.DRIZZLE
    61, 63, 65, 66, 67, 80, 81, 82 -> WeatherFxKind.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherFxKind.SNOW
    95, 96, 99 -> WeatherFxKind.THUNDER
    else -> WeatherFxKind.PARTLY
}

// Số ngẫu nhiên "cố định" theo (i, salt) -> vị trí hạt không nhảy giữa các khung hình
internal fun fxRand(i: Int, salt: Int): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177.toInt()
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 65535f
}

private fun fxFract(v: Float): Float = v - floor(v)

private const val FX_TWO_PI = (2.0 * PI).toFloat()

// (dx, dy, bán kính) của các cụm mây, đơn vị tương đối
private val FX_CLOUD_PUFFS = arrayOf(
    floatArrayOf(-0.95f, 0.18f, 0.55f),
    floatArrayOf(-0.45f, -0.14f, 0.78f),
    floatArrayOf(0.22f, -0.22f, 0.88f),
    floatArrayOf(0.90f, 0.10f, 0.62f),
    floatArrayOf(0.05f, 0.20f, 0.92f)
)

private fun DrawScope.fxSoftCloud(cx: Float, cy: Float, s: Float, color: Color) {
    val unit = 36.dp.toPx() * s
    for (p in FX_CLOUD_PUFFS) {
        val c = Offset(cx + p[0] * unit, cy + p[1] * unit)
        val r = p[2] * unit
        drawCircle(
            brush = Brush.radialGradient(
                0f to color,
                0.55f to color.copy(alpha = color.alpha * 0.8f),
                1f to color.copy(alpha = 0f),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
    }
}

private fun DrawScope.fxClouds(t: Float, count: Int, isDark: Boolean, stormy: Boolean, yRange: Float) {
    val w = size.width
    val h = size.height
    val margin = 210.dp.toPx()
    val color = when {
        stormy && isDark -> Color(0xFFB0BEC5).copy(alpha = 0.13f)
        stormy -> Color(0xFF455A64).copy(alpha = 0.20f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color(0xFF78909C).copy(alpha = 0.16f)
    }
    for (i in 0 until count) {
        val lap = 1 + (i % 2) // số vòng trôi qua màn hình trong 60s
        val x = fxFract(fxRand(i, 1) + t * lap) * (w + margin * 2f) - margin
        val y = h * (0.03f + yRange * fxRand(i, 2))
        val s = 0.75f + fxRand(i, 3) * 0.85f
        fxSoftCloud(x, y, s, color)
    }
}

private fun DrawScope.fxSun(t: Float, isDark: Boolean, partly: Boolean, hd: Boolean = false) {
    val w = size.width
    val base = minOf(w * 0.30f, size.height * 0.9f)
    val c = Offset(w * 0.82f, base * 0.28f)
    val pulse = 1f + 0.06f * sin(FX_TWO_PI * t * 12f)
    val amber = if (isDark) Color(0xFFFFCA28) else Color(0xFFFFB300)
    val glowA = (if (isDark) 0.20f else 0.30f) * (if (partly) 0.8f else 1f) * (if (hd) 1.3f else 1f)
    val glowR = base * 1.5f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            0f to amber.copy(alpha = glowA),
            0.4f to amber.copy(alpha = glowA * 0.45f),
            1f to amber.copy(alpha = 0f),
            center = c,
            radius = glowR
        ),
        radius = glowR,
        center = c
    )
    val coreR = base * 0.30f
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFFFFF59D).copy(alpha = 0.85f),
            0.8f to Color(0xFFFFCA28).copy(alpha = 0.55f),
            1f to amber.copy(alpha = 0f),
            center = c,
            radius = coreR
        ),
        radius = coreR,
        center = c
    )
    val rayCount = if (hd) 22 else 14
    val rayColor = amber.copy(alpha = if (isDark) 0.16f else 0.24f)
    val strokeW = 2.4.dp.toPx()
    for (i in 0 until rayCount) {
        val ang = (i.toFloat() / rayCount + t * 12f / rayCount) * FX_TWO_PI
        val r1 = base * 0.42f
        val r2 = base * (if (i % 2 == 0) 0.95f else 0.72f) * pulse
        drawLine(
            color = rayColor,
            start = Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
            end = Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
    if (hd) {
        // Vòng hào quang thở nhẹ quanh mặt trời
        for (k in 0 until 2) {
            val ringR = base * (0.62f + 0.22f * k) * (1f + 0.04f * sin(FX_TWO_PI * (t * 12f + 0.5f * k)))
            drawCircle(
                color = Color(0xFFFFE082).copy(alpha = if (isDark) 0.16f - 0.05f * k else 0.22f - 0.07f * k),
                radius = ringR,
                center = c,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
        // Chuỗi đốm sáng "lens flare" kéo từ mặt trời vào giữa màn hình
        val tx = w * 0.45f
        val ty = size.height * 0.40f
        val flareColors = arrayOf(Color(0xFFFFE082), Color(0xFFFFAB91), Color(0xFF80DEEA))
        for (k in 0 until 3) {
            val f = 0.30f + 0.28f * k
            val breathe = 0.5f + 0.5f * sin(FX_TWO_PI * (t * (6 + 3 * k) + 0.3f * k))
            drawCircle(
                color = flareColors[k].copy(alpha = (if (isDark) 0.07f else 0.11f) * (0.4f + 0.6f * breathe)),
                radius = (10f + 9f * (2 - k)).dp.toPx(),
                center = Offset(c.x + (tx - c.x) * f, c.y + (ty - c.y) * f)
            )
        }
    }
}

private fun DrawScope.fxDustMotes(t: Float, accent: Color, isDark: Boolean) {
    val w = size.width
    val h = size.height
    for (i in 0 until 16) {
        val lap = 1 + (i % 2)
        val fx = fxFract(fxRand(i, 1) + t * lap)
        val x = fx * w
        val y = fxRand(i, 2) * h * 0.85f + sin(FX_TWO_PI * (t * (4 + i % 4) + fxRand(i, 3))) * 10.dp.toPx()
        val edge = sin(PI.toFloat() * fx)
        val r = (1.4f + fxRand(i, 4) * 1.8f).dp.toPx()
        drawCircle(
            color = accent.copy(alpha = (if (isDark) 0.22f else 0.26f) * edge),
            radius = r,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.fxMoon(t: Float, isDark: Boolean, hd: Boolean = false) {
    val w = size.width
    val r = minOf(w * 0.075f, size.height * 0.3f)
    // Hạ mặt trăng xuống dưới hàng nút trên đầu để nhìn rõ hơn, nhưng vẫn nằm trên dòng chữ lời chào
    // (đáy mặt trăng cách chữ ~30px). Khung nhỏ (thẻ xem trước) thì kẹp lại để không tràn khỏi khung.
    val cy = (r * 3.9f).coerceAtMost(size.height - r * 1.2f).coerceAtLeast(r)
    val c = Offset(w * 0.80f, cy)

    // Nháy sáng 1 lần rồi nghỉ: vòng lặp 60s chia 4 chu kỳ (mỗi 15s), chỉ ~0,6s đầu mỗi chu kỳ là sáng.
    // Dùng chung đồng hồ animation sẵn có của hiệu ứng nền -> không thêm vòng lặp nào mới.
    // HD: nháy dày hơn (mỗi 7,5s), độ dài nháy vẫn ~0,6s
    val phase = fxFract(t * (if (hd) 8f else 4f))
    val flashLen = if (hd) 0.08f else 0.04f
    val flash = if (phase < flashLen) sin(PI.toFloat() * phase / flashLen) else 0f

    val tint = if (isDark) Color(0xFFFFF3C4) else Color(0xFFFFD54F)
    // Khi nháy: vẫn là màu vàng, chỉ đậm và sáng hơn (không tắt)
    val moonColor = androidx.compose.ui.graphics.lerp(tint, Color(0xFFFFCA28), 0.55f * flash)

    val glowR = r * (if (hd) 4.2f else 3.6f) * (1f + 0.10f * flash)
    val glowBoost = (1f + 1.6f * flash) * (if (hd) 1.25f else 1f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to moonColor.copy(alpha = ((if (isDark) 0.22f else 0.26f) * glowBoost).coerceAtMost(0.75f)),
            0.45f to moonColor.copy(alpha = ((if (isDark) 0.08f else 0.10f) * glowBoost).coerceAtMost(0.40f)),
            1f to moonColor.copy(alpha = 0f),
            center = c,
            radius = glowR
        ),
        radius = glowR,
        center = c
    )
    val moon = buildCrescentMoonPath(
        outerCenter = c,
        outerRadius = r,
        innerCenter = Offset(c.x + r * 0.48f, c.y - r * 0.18f),
        innerRadius = r * 0.86f
    )
    val baseAlpha = if (isDark) 0.88f else 0.80f
    drawPath(path = moon, color = moonColor.copy(alpha = baseAlpha + (1f - baseAlpha) * flash))
    if (hd) {
        // Hai vòng hào quang mảnh + tia sáng chéo lóe lên khi nháy
        val breathe = 1f + 0.04f * sin(FX_TWO_PI * t * 8f)
        drawCircle(
            color = moonColor.copy(alpha = 0.10f + 0.22f * flash),
            radius = r * 2.0f * breathe,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = moonColor.copy(alpha = 0.06f + 0.12f * flash),
            radius = r * 2.8f * breathe,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
        if (flash > 0.02f) {
            val tip = Offset(c.x - r * 0.62f, c.y - r * 0.70f)
            val arm = r * 1.25f * flash
            val sw = 1.4.dp.toPx()
            val a = 0.85f * flash
            drawLine(Color.White.copy(alpha = a), Offset(tip.x - arm, tip.y), Offset(tip.x + arm, tip.y), sw, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = a), Offset(tip.x, tip.y - arm), Offset(tip.x, tip.y + arm), sw, StrokeCap.Round)
        }
    }
}

private fun DrawScope.fxStars(t: Float, isDark: Boolean, count: Int, shooting: Boolean, hd: Boolean = false) {
    val w = size.width
    val h = size.height
    val baseColor = if (isDark) Color.White else Color(0xFF3949AB)
    for (i in 0 until count) {
        val x = fxRand(i, 1) * w
        val y = fxRand(i, 2) * h * 0.55f
        val n = 10 + (i % 3) * 10
        val tw = 0.5f + 0.5f * sin(FX_TWO_PI * (t * n + fxRand(i, 3)))
        val a = (if (isDark) 0.75f else 0.40f) * (0.3f + 0.7f * tw)
        val r = (0.7f + fxRand(i, 4) * 1.1f).dp.toPx()
        // HD: một số sao ngả màu vàng ấm / xanh lạnh cho rực rỡ
        val color = if (hd && isDark) {
            when (i % 4) {
                1 -> Color(0xFFFFE0A3)
                2 -> Color(0xFFB3D4FF)
                else -> baseColor
            }
        } else {
            baseColor
        }
        drawCircle(color = color.copy(alpha = a), radius = r, center = Offset(x, y))
        if (i % (if (hd) 3 else 6) == 0) {
            val arm = r * (if (hd) 5.0f else 3.4f)
            val sw = 0.8.dp.toPx()
            drawLine(color.copy(alpha = a * 0.6f), Offset(x - arm, y), Offset(x + arm, y), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = a * 0.6f), Offset(x, y - arm), Offset(x, y + arm), sw, StrokeCap.Round)
        }
    }
    if (shooting) {
        val rate = if (hd) 5f else 3f
        val f = fxFract(t * rate)
        if (f < 0.07f) {
            val idx = floor(t * rate).toInt()
            val u = f / 0.07f
            val x0 = w * (0.10f + 0.55f * fxRand(idx, 7))
            val y0 = h * (0.02f + 0.12f * fxRand(idx, 8))
            val dx = w * 0.30f
            val dy = dx * 0.5f
            val hx = x0 + dx * u
            val hy = y0 + dy * u
            val fade = sin(PI.toFloat() * u)
            val tdx = dx * 0.35f
            val tdy = dy * 0.35f
            if (hd) {
                drawCircle(color = baseColor.copy(alpha = fade * 0.55f), radius = 2.4.dp.toPx(), center = Offset(hx, hy))
            }
            for (k in 0 until 6) {
                drawLine(
                    color = baseColor.copy(alpha = fade * 0.7f * (1f - k / 6f)),
                    start = Offset(hx - tdx * k / 6f, hy - tdy * k / 6f),
                    end = Offset(hx - tdx * (k + 1) / 6f, hy - tdy * (k + 1) / 6f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

// ===== Các hiệu ứng riêng của mức HD (chỉ vẽ khi bật HD). Mọi chuyển động dùng t * (số nguyên) -> lặp liền mạch. =====

// Sao lớn 4 cánh nhấp nháy có quầng sáng
private fun DrawScope.fxStarBursts(t: Float, isDark: Boolean, count: Int) {
    val w = size.width
    val h = size.height
    val warm = if (isDark) Color(0xFFFFF3C4) else Color(0xFFFFB300)
    val cool = if (isDark) Color.White else Color(0xFF3949AB)
    for (i in 0 until count) {
        val x = (0.06f + fxRand(i, 61) * 0.88f) * w
        val y = (0.04f + fxRand(i, 62) * 0.50f) * h
        val n = 6 + (i % 3) * 3
        val env = 0.5f + 0.5f * sin(FX_TWO_PI * (t * n + fxRand(i, 63)))
        val a = (if (isDark) 0.80f else 0.50f) * (0.15f + 0.85f * env)
        val color = if (i % 2 == 0) cool else warm
        val arm = (7f + fxRand(i, 64) * 8f).dp.toPx() * (0.5f + 0.5f * env)
        val sw = 1.1.dp.toPx()
        drawCircle(color = color.copy(alpha = a * 0.22f), radius = arm * 0.75f, center = Offset(x, y))
        drawLine(color.copy(alpha = a), Offset(x - arm, y), Offset(x + arm, y), sw, StrokeCap.Round)
        drawLine(color.copy(alpha = a), Offset(x, y - arm), Offset(x, y + arm), sw, StrokeCap.Round)
        val d = arm * 0.45f
        drawLine(color.copy(alpha = a * 0.6f), Offset(x - d, y - d), Offset(x + d, y + d), sw * 0.8f, StrokeCap.Round)
        drawLine(color.copy(alpha = a * 0.6f), Offset(x - d, y + d), Offset(x + d, y - d), sw * 0.8f, StrokeCap.Round)
        drawCircle(color = Color.White.copy(alpha = a), radius = sw * 1.4f, center = Offset(x, y))
    }
}

// Cực quang mờ trôi chậm ở phía trên (chỉ ban đêm, giao diện tối)
private fun DrawScope.fxAurora(t: Float, strength: Float) {
    val w = size.width
    val colors = arrayOf(Color(0xFF26C6DA), Color(0xFF7E57C2), Color(0xFFEC407A))
    for (i in 0 until 3) {
        val cx = w * (0.22f + 0.28f * i) + w * 0.07f * sin(FX_TWO_PI * (t * (2 + i) + i / 3f))
        val cy = size.height * (0.10f + 0.05f * i) + 6.dp.toPx() * sin(FX_TWO_PI * (t * 3 + i * 0.37f))
        val rad = w * 0.55f
        val pulse = 0.75f + 0.25f * sin(FX_TWO_PI * (t * 4 + i * 0.21f))
        scale(scaleX = 1f, scaleY = 0.30f, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to colors[i].copy(alpha = 0.13f * strength * pulse),
                    1f to colors[i].copy(alpha = 0f),
                    center = Offset(cx, cy),
                    radius = rad
                ),
                radius = rad,
                center = Offset(cx, cy)
            )
        }
    }
}

// Đốm sáng mờ (bokeh) bay chậm từ dưới lên, hiện dần rồi tan
private fun DrawScope.fxBokeh(t: Float, accent: Color, isDark: Boolean, count: Int) {
    val w = size.width
    val h = size.height
    val tints = arrayOf(accent, if (isDark) Color(0xFFFFF3C4) else Color(0xFFFFB300), if (isDark) Color(0xFFB3D4FF) else Color(0xFF5C6BC0))
    for (i in 0 until count) {
        val f = fxFract(fxRand(i, 71) + t * (1 + i % 2))
        val x = fxRand(i, 72) * w + sin(FX_TWO_PI * (t * (2 + i % 3) + fxRand(i, 73))) * 14.dp.toPx()
        val y = h * (1.05f - 1.10f * f)
        val env = sin(PI.toFloat() * f)
        val r = (6f + fxRand(i, 74) * 14f).dp.toPx()
        val color = tints[i % 3]
        drawCircle(color = color.copy(alpha = (if (isDark) 0.07f else 0.09f) * env), radius = r, center = Offset(x, y))
        drawCircle(
            color = color.copy(alpha = (if (isDark) 0.16f else 0.18f) * env),
            radius = r,
            center = Offset(x, y),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

// Lấp lánh kiểu "ánh chớp": mỗi tia chỉ hiện ~22% chu kỳ rồi tắt hẳn (không vẽ gì) -> rất nhẹ.
// Chỉ dùng drawLine/drawCircle màu đặc, không tạo Brush/Path mới mỗi khung hình.
internal fun DrawScope.fxGlints(
    t: Float,
    color: Color,
    count: Int,
    yFrac: Float,
    xMin: Float = 0f,
    maxArmDp: Float = 6f,
    salt: Int = 100
) {
    val w = size.width
    val h = size.height
    val sw = 1.dp.toPx()
    for (i in 0 until count) {
        val period = 6 + (i % 4) * 2 // số nguyên -> lặp liền mạch trong 60s
        val v = t * period + fxRand(i, salt + 3)
        val f = fxFract(v)
        if (f > 0.22f) continue
        // đổi vị trí sau mỗi lần chớp; lấy dư theo period để không nhảy ở mép vòng lặp
        val idx = ((floor(v).toInt() % period) + period) % period
        val u = f / 0.22f
        val env = sin(PI.toFloat() * u)
        val x = (xMin + fxRand(i * 31 + idx, salt + 1) * (1f - xMin)) * w
        val y = fxRand(i * 31 + idx, salt + 2) * h * yFrac
        val arm = (2f + fxRand(i, salt + 4) * maxArmDp).dp.toPx() * (0.55f + 0.45f * env)
        val c = color.copy(alpha = color.alpha * env)
        drawLine(c, Offset(x - arm, y), Offset(x + arm, y), sw, StrokeCap.Round)
        drawLine(c, Offset(x, y - arm), Offset(x, y + arm), sw, StrokeCap.Round)
        drawCircle(c, radius = sw * 1.3f, center = Offset(x, y))
    }
}

// Gợn nước nhỏ loang ra ở phần dưới màn hình khi mưa
private fun DrawScope.fxRipples(t: Float, isDark: Boolean, count: Int) {
    val w = size.width
    val h = size.height
    val base = if (isDark) Color(0xFFB3E5FC) else Color(0xFF0277BD)
    val sw = 1.dp.toPx()
    val maxR = 13.dp.toPx()
    for (i in 0 until count) {
        val period = 8 + (i % 3) * 2
        val v = t * period + fxRand(i, 61)
        val f = fxFract(v)
        val idx = ((floor(v).toInt() % period) + period) % period
        val x = fxRand(i * 29 + idx, 62) * w
        val y = h * (0.80f + 0.18f * fxRand(i * 29 + idx, 63))
        val r = maxR * (0.15f + 0.85f * f)
        drawOval(
            color = base.copy(alpha = 0.26f * (1f - f)),
            topLeft = Offset(x - r, y - r * 0.22f),
            size = Size(r * 2f, r * 0.44f),
            style = Stroke(width = sw)
        )
    }
}

private fun DrawScope.fxRain(t: Float, isDark: Boolean, count: Int, heavy: Boolean, storm: Boolean) {
    val w = size.width
    val h = size.height
    val base = if (isDark) Color(0xFFB3E5FC) else Color(0xFF0277BD)
    val slant = if (storm) 0.34f else 0.18f
    for (i in 0 until count) {
        val layer = i % 3 // 0 xa, 1 giữa, 2 gần
        val len = (when (layer) { 0 -> 9f; 1 -> 15f; else -> 22f } + fxRand(i, 5) * 4f).dp.toPx()
        val speedN = when (layer) { 0 -> 55; 1 -> 75; else -> 100 }
        val y = fxFract(fxRand(i, 1) + t * speedN) * (h + len * 2f) - len
        val x0 = fxRand(i, 2) * (w + h * slant)
        val x = x0 - y * slant
        val a = (0.10f + 0.07f * layer) * (if (heavy) 1.25f else 1f)
        drawLine(
            color = base.copy(alpha = a),
            start = Offset(x, y),
            end = Offset(x - slant * len, y + len),
            strokeWidth = (0.8f + 0.5f * layer).dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    drawRect(
        brush = Brush.verticalGradient(
            0.70f to Color.Transparent,
            1.0f to base.copy(alpha = 0.10f)
        )
    )
}

private fun DrawScope.fxSnow(t: Float, isDark: Boolean, count: Int) {
    val w = size.width
    val h = size.height
    val color = if (isDark) Color.White else Color(0xFF64B5F6)
    for (i in 0 until count) {
        val layer = i % 3
        val r = (when (layer) { 0 -> 1.3f; 1 -> 2.2f; else -> 3.6f } + fxRand(i, 5) * 0.8f).dp.toPx()
        val fallN = when (layer) { 0 -> 6; 1 -> 9; else -> 12 }
        val swayN = 4 + layer
        val y = fxFract(fxRand(i, 1) + t * fallN) * (h + r * 4f) - r * 2f
        val x = fxRand(i, 2) * w + sin(FX_TWO_PI * (t * swayN + fxRand(i, 3))) * (10 + 10 * layer).dp.toPx()
        val a = (if (isDark) 0.35f else 0.30f) + 0.18f * layer
        val c = Offset(x, y)
        if (layer == 2) {
            val soft = r * 2.2f
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = a),
                    1f to color.copy(alpha = 0f),
                    center = c,
                    radius = soft
                ),
                radius = soft,
                center = c
            )
        } else {
            drawCircle(color = color.copy(alpha = a), radius = r, center = c)
        }
    }
    drawRect(
        brush = Brush.verticalGradient(
            0.80f to Color.Transparent,
            1.0f to color.copy(alpha = if (isDark) 0.07f else 0.14f)
        )
    )
}

private fun DrawScope.fxFog(t: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(color = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFFB0BEC5).copy(alpha = 0.12f))
    val color = if (isDark) Color(0xFFCFD8DC).copy(alpha = 0.10f) else Color(0xFF90A4AE).copy(alpha = 0.20f)
    for (b in 0 until 5) {
        val n = 2 + b % 2
        val shift = sin(FX_TWO_PI * (t * n + fxRand(b, 1))) * w * 0.12f
        val cy = h * (0.12f + b * 0.19f)
        val r = (46f + 18f * fxRand(b, 2)).dp.toPx()
        for (p in -1..6) {
            val c = Offset(p * w / 5f + shift, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color,
                    1f to color.copy(alpha = 0f),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )
        }
    }
}

private fun DrawScope.fxLightning(t: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    val f = fxFract(t * 8f)
    val idx = floor(t * 8f).toInt()
    val env = when {
        f < 0.015f -> f / 0.015f
        f < 0.07f -> 1f - (f - 0.015f) / 0.055f
        f in 0.10f..0.14f -> 0.55f * (1f - (f - 0.10f) / 0.04f)
        else -> 0f
    }
    if (env <= 0.01f) return
    drawRect(color = Color.White.copy(alpha = (if (isDark) 0.14f else 0.20f) * env))
    if (f >= 0.14f) return

    val steps = 8
    val segH = h * 0.5f / steps
    var x = w * (0.18f + 0.64f * fxRand(idx, 11))
    var y = 0f
    val bolt = Path().apply { moveTo(x, y) }
    val fork = Path()
    for (k in 0 until steps) {
        x += (fxRand(idx, 20 + k) - 0.5f) * w * 0.12f
        y += segH
        bolt.lineTo(x, y)
        if (k == 3) {
            fork.moveTo(x, y)
            var fx = x
            var fy = y
            for (j in 0 until 3) {
                fx += (0.25f + fxRand(idx, 40 + j) * 0.2f) * w * 0.08f * (if (fxRand(idx, 50) > 0.5f) 1f else -1f)
                fy += segH * 0.8f
                fork.lineTo(fx, fy)
            }
        }
    }
    val glow = Color(0xFFE1BEE7).copy(alpha = 0.22f * env)
    val core = Color.White.copy(alpha = 0.85f * env)
    drawPath(bolt, glow, style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(fork, glow, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(bolt, core, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(fork, core, style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun TopWeatherCanvasEffect(
    weatherCode: Int,
    accentColor: Color,
    isDark: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    fullScreen: Boolean = false,
    /** true: mức HD (lấp lánh, rực rỡ hơn). false: mức Thường (hiệu ứng gốc). */
    hd: Boolean = false
) {
    // Một vòng lặp 60s; mọi phần tử dùng t * (số nguyên) nên lặp liền mạch, không giật
    // Đọc State ngay trong khối vẽ -> chỉ vẽ lại Canvas, không recompose cả composable mỗi khung hình
    val idleProgress = remember { mutableStateOf(0.25f) }
    val progressState = if (isActive) {
        val transition = rememberInfiniteTransition(label = "top_weather_canvas")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "weather_progress"
        )
    } else {
        idleProgress
    }

    val kind = remember(weatherCode) { weatherFxKind(weatherCode) }
    val heavy = remember(weatherCode) { weatherCode in intArrayOf(65, 67, 82, 75, 86, 99) }
    val isDay = remember { isDaytimeWindow(trueCalendar().get(Calendar.HOUR_OF_DAY)) }
    val countScale = if (fullScreen) 1f else 0.6f

    Box(modifier = if (fullScreen) modifier else modifier.clip(RoundedCornerShape(28.dp))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progressState.value
            val sparkleWarm = if (isDark) Color(0xFFFFF3C4).copy(alpha = 0.85f) else Color(0xFFFFB300).copy(alpha = 0.75f)
            val sparkleCool = if (isDark) Color.White.copy(alpha = 0.80f) else Color(0xFF3949AB).copy(alpha = 0.55f)

            // 1) Bầu trời: mặt trời / mặt trăng + sao
            when (kind) {
                WeatherFxKind.CLEAR, WeatherFxKind.PARTLY -> {
                    if (isDay) {
                        fxSun(t, isDark, partly = kind == WeatherFxKind.PARTLY, hd = hd)
                        fxDustMotes(t, accentColor, isDark)
                        fxGlints(t, sparkleWarm, (10 * countScale).toInt().coerceAtLeast(6), yFrac = 0.45f, xMin = 0.30f, maxArmDp = 7f)
                        if (hd) {
                            fxGlints(t, sparkleWarm, (12 * countScale).toInt().coerceAtLeast(6), yFrac = 0.70f, maxArmDp = 12f, salt = 700)
                        }
                    } else {
                        if (hd && isDark) fxAurora(t, if (kind == WeatherFxKind.CLEAR) 1f else 0.7f)
                        fxStars(t, isDark, (if (kind == WeatherFxKind.CLEAR) 40 else 24) * (if (hd) 2 else 1), shooting = kind == WeatherFxKind.CLEAR, hd = hd)
                        fxMoon(t, isDark, hd = hd)
                        fxGlints(t, sparkleCool, (12 * countScale).toInt().coerceAtLeast(7), yFrac = 0.55f, maxArmDp = 8f, salt = 200)
                        if (hd) {
                            fxStarBursts(t, isDark, (8 * countScale).toInt().coerceAtLeast(5))
                            fxGlints(t, sparkleCool, (14 * countScale).toInt().coerceAtLeast(7), yFrac = 0.85f, maxArmDp = 12f, salt = 800)
                        }
                    }
                }
                else -> Unit
            }

            // 2) Mây theo từng loại thời tiết
            when (kind) {
                WeatherFxKind.PARTLY -> fxClouds(t, 3, isDark, stormy = false, yRange = 0.22f)
                WeatherFxKind.CLOUDY -> {
                    fxClouds(t, 6, isDark, stormy = false, yRange = 0.35f)
                    fxGlints(t, sparkleCool, (6 * countScale).toInt().coerceAtLeast(4), yFrac = 0.40f, maxArmDp = 5f, salt = 300)
                }
                WeatherFxKind.DRIZZLE, WeatherFxKind.RAIN -> {
                    drawRect(Color(0xFF263238).copy(alpha = if (isDark) 0.08f else 0.05f))
                    fxClouds(t, 6, isDark, stormy = true, yRange = 0.30f)
                }
                WeatherFxKind.THUNDER -> {
                    drawRect(Color(0xFF1A237E).copy(alpha = if (isDark) 0.12f else 0.08f))
                    fxClouds(t, 7, isDark, stormy = true, yRange = 0.30f)
                }
                WeatherFxKind.SNOW -> fxClouds(t, 4, isDark, stormy = false, yRange = 0.22f)
                else -> Unit
            }

            // 3) Hiện tượng chính
            when (kind) {
                WeatherFxKind.FOG -> {
                    fxFog(t, isDark)
                    fxGlints(t, sparkleCool, (6 * countScale).toInt().coerceAtLeast(4), yFrac = 0.8f, maxArmDp = 5f, salt = 400)
                }
                WeatherFxKind.DRIZZLE -> {
                    fxRain(t, isDark, (30 * countScale).toInt(), heavy = false, storm = false)
                    fxRipples(t, isDark, (5 * countScale).toInt().coerceAtLeast(3))
                }
                WeatherFxKind.RAIN -> {
                    fxRain(t, isDark, ((if (heavy) 90 else 60) * countScale).toInt(), heavy = heavy, storm = false)
                    fxRipples(t, isDark, ((if (heavy) 10 else 7) * countScale).toInt().coerceAtLeast(3))
                }
                WeatherFxKind.THUNDER -> {
                    fxRain(t, isDark, (90 * countScale).toInt(), heavy = true, storm = true)
                    fxRipples(t, isDark, (8 * countScale).toInt().coerceAtLeast(3))
                    fxLightning(t, isDark)
                }
                WeatherFxKind.SNOW -> {
                    fxSnow(t, isDark, ((if (heavy) 80 else 50) * countScale).toInt())
                    fxGlints(t, sparkleCool, (12 * countScale).toInt().coerceAtLeast(7), yFrac = 0.95f, maxArmDp = 6f, salt = 500)
                }
                else -> Unit
            }

            // 4) Mức HD: đốm sáng bay (bokeh) cho mọi thời tiết + lấp lánh thêm cho mưa / tuyết / mây
            if (hd) {
                fxBokeh(t, accentColor, isDark, (9 * countScale).toInt().coerceAtLeast(5))
                when (kind) {
                    WeatherFxKind.SNOW -> fxGlints(t, sparkleCool, (14 * countScale).toInt().coerceAtLeast(7), yFrac = 0.95f, maxArmDp = 11f, salt = 900)
                    WeatherFxKind.DRIZZLE, WeatherFxKind.RAIN, WeatherFxKind.THUNDER ->
                        fxGlints(t, sparkleCool, (8 * countScale).toInt().coerceAtLeast(5), yFrac = 0.90f, maxArmDp = 8f, salt = 600)
                    WeatherFxKind.CLOUDY, WeatherFxKind.FOG ->
                        fxGlints(t, sparkleCool, (8 * countScale).toInt().coerceAtLeast(5), yFrac = 0.80f, maxArmDp = 9f, salt = 650)
                    else -> Unit
                }
            }

            if (!fullScreen) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to (if (isDark) Color(0xFF09090B) else Color(0xFFF4F5F7))
                    )
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassVolumeSlider(
    volume: Float,
    accentColor: Color,
    palette: AdaptivePalette,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val clamped = volume.coerceIn(0f, 1f)
    val percent = (clamped * 100f).roundToInt()

    val glassFill = remember(palette.isDark, accentColor) {
        if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color(0xFF283244).copy(alpha = 0.72f),
                    Color(0xFF171C26).copy(alpha = 0.62f),
                    accentColor.copy(alpha = 0.18f),
                    Color(0xFF11151D).copy(alpha = 0.75f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.14f),
                    Color(0xFFEFF4FA).copy(alpha = 0.82f)
                )
            )
        }
    }

    val glassBorder = remember(palette.isDark, accentColor) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.95f),
                accentColor.copy(alpha = 0.48f),
                Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.65f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glassFill)
            .border(1.2.dp, glassBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Âm lượng nhạc nền",
                    fontSize = 12.5.sp,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.border(
                        width = 0.8.dp,
                        color = accentColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(999.dp)
                    )
                ) {
                    Text(
                        text = "$percent%",
                        fontSize = 11.5.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val thumbSize = 20.dp
            val trackHeight = 6.dp

            BoxWithConstraints(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val thumbPx = with(density) { thumbSize.toPx() }
                            val usableWidth = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val ratio = ((offset.x - thumbPx / 2f) / usableWidth).coerceIn(0f, 1f)
                            currentOnVolumeChange(ratio)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val thumbPx = with(density) { thumbSize.toPx() }
                            val usableWidth = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val ratio = ((change.position.x - thumbPx / 2f) / usableWidth).coerceIn(0f, 1f)
                            currentOnVolumeChange(ratio)
                        }
                    }
            ) {
                val maxWidthPx = with(density) { maxWidth.toPx() }
                val thumbPx = with(density) { thumbSize.toPx() }
                val usableWidthPx = (maxWidthPx - thumbPx).coerceAtLeast(1f)
                val thumbOffsetPx = (clamped * usableWidthPx).roundToInt()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(
                            if (palette.isDark) Color.White.copy(alpha = 0.14f)
                            else Color.Black.copy(alpha = 0.12f)
                        )
                )

                Box(
                    modifier = Modifier
                        .width(with(density) { (thumbOffsetPx + thumbPx / 2f).toDp() })
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accentColor.copy(alpha = 0.72f),
                                    accentColor
                                )
                            )
                        )
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(thumbOffsetPx, 0) }
                        .size(thumbSize)
                        .shadow(elevation = 4.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.2.dp, Color.White, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
            }
        }
    }
}

/**
 * Giờ chuẩn lấy từ internet (SNTP, dự phòng đọc header Date của HTTPS).
 * Sau khi đồng bộ, giờ được tính bằng SystemClock.elapsedRealtime() nên đổi giờ trên máy không ảnh hưởng.
 */
object TrueTime {
    @Volatile private var baseServerMs = 0L
    @Volatile private var baseElapsed = 0L
    @Volatile var synced = false
        private set

    fun now(): Long =
        if (synced) baseServerMs + (android.os.SystemClock.elapsedRealtime() - baseElapsed)
        else System.currentTimeMillis()

    /** true = đã lấy được giờ thật từ internet. Thất bại thì giữ nguyên mốc cũ. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        val result = querySntp("time.google.com")
            ?: querySntp("pool.ntp.org")
            ?: queryHttpDate("https://www.google.com")
        if (result != null) {
            baseServerMs = result.first
            baseElapsed = result.second
            synced = true
            true
        } else false
    }

    private fun querySntp(host: String): Pair<Long, Long>? = try {
        java.net.DatagramSocket().use { socket ->
            socket.soTimeout = 2500
            val buf = ByteArray(48)
            buf[0] = 0x1B
            val addr = java.net.InetAddress.getByName(host)
            val sentElapsed = android.os.SystemClock.elapsedRealtime()
            socket.send(java.net.DatagramPacket(buf, buf.size, addr, 123))
            val resp = java.net.DatagramPacket(ByteArray(48), 48)
            socket.receive(resp)
            val recvElapsed = android.os.SystemClock.elapsedRealtime()
            val d = resp.data
            if ((d[1].toInt() and 0xFF) == 0) return@use null // kiss-of-death
            var secs = 0L
            for (i in 40..43) secs = (secs shl 8) or (d[i].toLong() and 0xFF)
            var frac = 0L
            for (i in 44..47) frac = (frac shl 8) or (d[i].toLong() and 0xFF)
            if (secs == 0L) return@use null
            if (secs and 0x80000000L == 0L) secs += 0x100000000L // sau năm 2036
            val transmitMs = (secs - 2208988800L) * 1000L + (frac * 1000L shr 32)
            val rtt = recvElapsed - sentElapsed
            Pair(transmitMs + rtt / 2, recvElapsed)
        }
    } catch (_: Exception) {
        null
    }

    private fun queryHttpDate(url: String): Pair<Long, Long>? = try {
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        conn.requestMethod = "HEAD"
        conn.connectTimeout = 3000
        conn.readTimeout = 3000
        conn.connect()
        val dateMs = conn.date
        val recvElapsed = android.os.SystemClock.elapsedRealtime()
        conn.disconnect()
        if (dateMs > 0L) Pair(dateMs, recvElapsed) else null
    } catch (_: Exception) {
        null
    }
}

/** Thay cho Calendar.getInstance(tz): lịch đã đặt sẵn theo giờ chuẩn internet. */
fun trueCalendar(tz: TimeZone = TimeZone.getDefault()): Calendar =
    Calendar.getInstance(tz).apply { timeInMillis = TrueTime.now() }

/** Kiểm tra nhanh máy có đang nối mạng ra internet không (không tốn request). */
private fun hasInternetNow(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
    return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/**
 * Bắt buộc có internet:
 * - Mở app mà không có mạng -> pop-up. Bấm OK: có mạng thì vào tiếp, không thì thoát app.
 * - Đang dùng app mà mất mạng đột ngột -> cũng hiện pop-up tương tự (giữ nguyên màn hình bên dưới).
 */
@Composable
fun InternetGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf(TrueTime.synced) }
    var showDialog by remember { mutableStateOf(false) }
    var rechecking by remember { mutableStateOf(false) }
    val lostSignal = remember { kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED) }

    // Kiểm tra lúc mở app
    LaunchedEffect(Unit) {
        if (!ready) {
            if (TrueTime.sync()) ready = true else showDialog = true
        }
    }

    // Theo dõi mất mạng khi đang dùng app (+ kiểm tra lại mỗi lần quay lại app)
    DisposableEffect(ready) {
        if (!ready) return@DisposableEffect onDispose {}
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onLost(network: android.net.Network) {
                lostSignal.trySend(Unit)
            }
            override fun onUnavailable() {
                lostSignal.trySend(Unit)
            }
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                caps: android.net.NetworkCapabilities
            ) {
                if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    lostSignal.trySend(Unit)
                }
            }
        }
        try { cm?.registerDefaultNetworkCallback(callback) } catch (_: Exception) {}
        val lifecycle = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        val observer = object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onResume(owner: androidx.lifecycle.LifecycleOwner) {
                if (!hasInternetNow(context)) lostSignal.trySend(Unit)
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            try { cm?.unregisterNetworkCallback(callback) } catch (_: Exception) {}
            lifecycle?.removeObserver(observer)
        }
    }

    // Xử lý tín hiệu mất mạng: chờ 3 giây (tránh báo nhầm khi Wi-Fi <-> 4G chuyển mạng), rồi kiểm tra thật
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        for (signal in lostSignal) {
            if (showDialog || rechecking) continue
            delay(3000L)
            if (showDialog || rechecking) continue
            if (!hasInternetNow(context) && !TrueTime.sync()) {
                showDialog = true
            }
        }
    }

    // Khi đang dùng app: lặng lẽ đồng bộ lại giờ mỗi 10 phút (lỗi thì giữ mốc cũ)
    LaunchedEffect(ready) {
        if (ready) {
            while (true) {
                delay(10 * 60_000L)
                TrueTime.sync()
            }
        }
    }

    if (ready) {
        content()
    } else {
        Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Black) {
            if (!showDialog) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text("Đang kiểm tra kết nối...", color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }

    if (showDialog) {
        // Màn chặn mất mạng nằm ngoài giao diện chính nên tự dựng bảng màu tối với màu nhấn vàng của app
        val gateAccent = Color(0xFFFFD54F)
        val gatePalette = remember { buildAdaptivePalette(true, gateAccent) }
        LiquidGlassDialog(
            palette = gatePalette,
            onDismissRequest = {},
            dismissOnBackPress = false,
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
                        .clip(CircleShape)
                        .background(gateAccent.copy(alpha = 0.18f))
                        .border(1.5.dp, gateAccent.copy(alpha = 0.7f), CircleShape)
                ) {
                    Text("📡", fontSize = 30.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Không có kết nối",
                    color = gatePalette.popupTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ứng dụng cần có kết nối internet để hoạt động.",
                    color = gatePalette.popupTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                GlassPopupButton(
                    text = if (rechecking) "Đang kiểm tra..." else "OK",
                    enabled = !rechecking,
                    palette = gatePalette,
                    accent = gateAccent,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        rechecking = true
                        scope.launch {
                            if (TrueTime.sync()) {
                                ready = true
                                showDialog = false
                            } else {
                                activity?.finishAffinity()
                            }
                            rechecking = false
                        }
                    }
                )
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLogger.install(this)
        CrashLogger.showPending(this)

        WeatherService.scheduleTwoHourlySync(this)
        BirthdayHelper.runDailyBackgroundReminders(this)
        ManualEventHelper.ensureChannel(this)
        ManualEventHelper.rescheduleAll(this)
        WeatherLunarWidget.updateAllWidgets(this)
        val initialTasks = TodoHelper.ensureCurrentDayOrReset(this)
        TodoHelper.scheduleAllTodayAlarms(this, initialTasks)
        intent?.getStringExtra(TodoHelper.EXTRA_TASK_ID)?.let { taskId ->
            TodoHelper.setPendingPopupTaskId(this, taskId, commitNow = true)
        }

        setContent {
            InternetGate { ThoiTietAmLichApp() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(TodoHelper.EXTRA_TASK_ID)?.let { taskId ->
            TodoHelper.setPendingPopupTaskId(this, taskId, commitNow = true)
        }
        BirthdayHelper.runDailyBackgroundReminders(this)
    }
}

internal data class AccentOption(
    val name: String,
    val colorInt: Int
)

internal val ACCENT_OPTIONS = listOf(
    AccentOption("Xanh ngọc trời", 0xFF4FC3F7.toInt()),
    AccentOption("Xanh ngọc bích", 0xFF26A69A.toInt()),
    AccentOption("Xanh dương đậm", 0xFF29B6F6.toInt()),
    AccentOption("Xanh coban", 0xFF5C6BC0.toInt()),
    AccentOption("Xanh bạc hà", 0xFF4DB6AC.toInt()),
    AccentOption("Xanh lá rừng", 0xFF66BB6A.toInt()),
    AccentOption("Xanh chanh", 0xFF9CCC65.toInt()),
    AccentOption("Vàng nắng", 0xFFFFD54F.toInt()),
    AccentOption("Hổ phách ấm", 0xFFFFB74D.toInt()),
    AccentOption("Cam hoàng hôn", 0xFFFF8A65.toInt()),
    AccentOption("Đỏ san hô", 0xFFEF5350.toInt()),
    AccentOption("Hồng san hô", 0xFFF06292.toInt()),
    AccentOption("Hồng phấn", 0xFFF48FB1.toInt()),
    AccentOption("Tím oải hương", 0xFFBA68C8.toInt()),
    AccentOption("Tím hoa cà", 0xFF9575CD.toInt()),
    AccentOption("Đỏ cherry", 0xFFFF1744.toInt()),
    AccentOption("Be cát", 0xFFD7B98E.toInt()),
    AccentOption("Xanh lục bảo", 0xFF26C281.toInt()),
    AccentOption("Vàng kim", 0xFFD4AF37.toInt()),
    AccentOption("Cam cháy", 0xFFF57C00.toInt()),
    AccentOption("Hồng fuchsia", 0xFFE040FB.toInt()),
    AccentOption("Nâu cà phê", 0xFFA1887F.toInt()),
    AccentOption("Xám xanh", 0xFF90A4AE.toInt()),
    AccentOption("Xám lông chuột", 0xFF9E9E9E.toInt()),
    AccentOption("Trắng ngà", 0xFFF5F5F5.toInt())
)

private data class LunarResultPopupData(
    val solarLabel: String,
    val lunarSummary: String
)

private data class AgeResultPopupData(
    val birthLabel: String,
    val currentLabel: String,
    val ageSummary: String
)

private data class AgeCalculationResult(
    val years: Int,
    val months: Int,
    val currentLabel: String
) {
    val summary: String
        get() = "$years tuổi $months tháng"
}

private data class PreviewDayChip(
    val dayLabel: String,
    val icon: String
)

private fun forecastEmojiForCode(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55, 56, 57 -> "🌦️"
    61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
    71, 73, 75, 77, 85, 86 -> "❄️"
    95, 96, 99 -> "⛈️"
    else -> "🌤️"
}

private fun shortWeekdayVi(calendar: Calendar): String = when (calendar.get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY -> "T2"
    Calendar.TUESDAY -> "T3"
    Calendar.WEDNESDAY -> "T4"
    Calendar.THURSDAY -> "T5"
    Calendar.FRIDAY -> "T6"
    Calendar.SATURDAY -> "T7"
    Calendar.SUNDAY -> "CN"
    else -> ""
}

private fun resolvePreviewSevenDays(context: Context, fallbackCode: Int): List<PreviewDayChip> {
    val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    val defaultIcon = forecastEmojiForCode(fallbackCode)
    val fallback = (1..7).map { offset ->
        val c = trueCalendar(tz).apply { add(Calendar.DAY_OF_MONTH, offset) }
        PreviewDayChip(dayLabel = shortWeekdayVi(c), icon = defaultIcon)
    }
    val raw = try {
        AppPrefs.getNextSevenDaysForecast(context)
    } catch (_: Exception) {
        emptyList()
    }
    if (raw.isEmpty()) return fallback
    return (0..6).map { idx ->
        val item = raw.getOrNull(idx)?.toString()?.trim().orEmpty()
        if (item.isEmpty()) return@map fallback[idx]
        val parts = item.split("|")
        if (parts.size >= 2) {
            PreviewDayChip(
                dayLabel = parts[0].trim().ifEmpty { fallback[idx].dayLabel },
                icon = parts[1].trim().ifEmpty { fallback[idx].icon }
            )
        } else {
            val tokens = item.split(" ").filter { it.isNotBlank() }
            if (tokens.size >= 2) PreviewDayChip(tokens[0], tokens[1]) else fallback[idx]
        }
    }
}

private fun calculateAgeFromNow(birthDay: Int, birthMonth: Int, birthYear: Int): AgeCalculationResult {
    val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    val birthCal = trueCalendar(tz).apply {
        isLenient = false
        set(Calendar.YEAR, birthYear)
        set(Calendar.MONTH, birthMonth - 1)
        set(Calendar.DAY_OF_MONTH, birthDay)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    birthCal.timeInMillis

    val nowCal = trueCalendar(tz)
    val curYear = nowCal.get(Calendar.YEAR)
    val curMonth = nowCal.get(Calendar.MONTH) + 1
    val curDay = nowCal.get(Calendar.DAY_OF_MONTH)

    val birthTotalMonths = birthYear * 12 + birthMonth
    val curTotalMonths = curYear * 12 + curMonth
    if (curTotalMonths < birthTotalMonths || (curTotalMonths == birthTotalMonths && curDay < birthDay)) {
        throw IllegalArgumentException("Ngày sinh lớn hơn ngày hiện tại")
    }

    var totalMonths = curTotalMonths - birthTotalMonths
    if (curDay < birthDay) {
        totalMonths -= 1
    }
    val safeMonths = totalMonths.coerceAtLeast(0)
    val years = safeMonths / 12
    val months = safeMonths % 12
    val currentLabel =
        "${curDay.toString().padStart(2, '0')}/${curMonth.toString().padStart(2, '0')}/$curYear"

    return AgeCalculationResult(
        years = years,
        months = months,
        currentLabel = currentLabel
    )
}

private val CAN_NAMES = arrayOf(
    "Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
)

private val CHI_NAMES = arrayOf(
    "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
)

private fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
    val a = (14 - mm) / 12
    val y = yy + 4800 - a
    val m = mm + 12 * a - 3
    var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    if (jd < 2299161) {
        jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
    }
    return jd
}

private fun newMoonDayNumber(k: Int, timeZoneOffset: Double = 7.0): Int {
    val t = k / 1236.85
    val t2 = t * t
    val t3 = t2 * t
    val dr = Math.PI / 180.0
    var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
    jd1 += 0.00033 * Math.sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
    val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
    val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
    val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
    var c1 = (0.1734 - 0.000393 * t) * Math.sin(m * dr) + 0.0021 * Math.sin(2 * m * dr)
    c1 = c1 - 0.4068 * Math.sin(mpr * dr) + 0.0161 * Math.sin(2 * mpr * dr)
    c1 = c1 - 0.0004 * Math.sin(3 * mpr * dr)
    c1 = c1 + 0.0104 * Math.sin(2 * f * dr) - 0.0051 * Math.sin((m + mpr) * dr)
    c1 = c1 - 0.0074 * Math.sin((m - mpr) * dr) + 0.0004 * Math.sin((2 * f + m) * dr)
    c1 = c1 - 0.0004 * Math.sin((2 * f - m) * dr) - 0.0006 * Math.sin((2 * f + mpr) * dr)
    c1 = c1 + 0.0010 * Math.sin((2 * f - mpr) * dr) + 0.0005 * Math.sin((mpr + 2 * m) * dr)
    val deltat = if (t < -11) {
        0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t3 * t
    } else {
        -0.000278 + 0.000265 * t + 0.000262 * t2
    }
    val jdNew = jd1 + c1 - deltat
    return floor(jdNew + 0.5 + timeZoneOffset / 24.0).toInt()
}

private fun sunLongitude(jdn: Double, timeZoneOffset: Double = 7.0): Double {
    val t = (jdn - 2451545.0 - timeZoneOffset / 24.0) / 36525.0
    val t2 = t * t
    val dr = Math.PI / 180.0
    val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
    val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
    var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * Math.sin(dr * m)
    dl += (0.019993 - 0.000101 * t) * Math.sin(dr * 2 * m) + 0.000290 * Math.sin(dr * 3 * m)
    var l = l0 + dl
    l *= dr
    l -= Math.PI * 2 * floor(l / (Math.PI * 2))
    return l
}

private fun sunMajorTerm(dayNumber: Int, timeZoneOffset: Double = 7.0): Int {
    return floor(sunLongitude(dayNumber - 0.5, timeZoneOffset) / Math.PI * 6).toInt()
}

private fun lunarMonth11(yy: Int, timeZoneOffset: Double = 7.0): Int {
    val off = jdFromDate(31, 12, yy) - 2415021
    val k = floor(off / 29.530588853).toInt()
    var nm = newMoonDayNumber(k, timeZoneOffset)
    val sunLong = sunMajorTerm(nm, timeZoneOffset)
    if (sunLong >= 9) {
        nm = newMoonDayNumber(k - 1, timeZoneOffset)
    }
    return nm
}

private fun leapMonthOffset(a11: Int, timeZoneOffset: Double = 7.0): Int {
    val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
    var last = 0
    var i = 1
    var arc = sunMajorTerm(newMoonDayNumber(k + i, timeZoneOffset), timeZoneOffset)
    do {
        last = arc
        i++
        arc = sunMajorTerm(newMoonDayNumber(k + i, timeZoneOffset), timeZoneOffset)
    } while (arc != last && i < 14)
    return i - 1
}

private fun canChiDay(jd: Int): String {
    val can = CAN_NAMES[(jd + 9) % 10]
    val chi = CHI_NAMES[(jd + 1) % 12]
    return "$can $chi"
}

private fun canChiMonth(lunarMonth: Int, lunarYear: Int): String {
    val monthCanIndex = (lunarYear * 12 + lunarMonth + 3) % 10
    val monthChiIndex = (lunarMonth + 1) % 12
    return "${CAN_NAMES[(monthCanIndex + 10) % 10]} ${CHI_NAMES[(monthChiIndex + 12) % 12]}"
}

private fun canChiYear(lunarYear: Int): String {
    val yearCanIndex = (lunarYear + 6) % 10
    val yearChiIndex = (lunarYear + 8) % 12
    return "${CAN_NAMES[(yearCanIndex + 10) % 10]} ${CHI_NAMES[(yearChiIndex + 12) % 12]}"
}

private fun convertSolarToLunarSummary(day: Int, month: Int, year: Int): String {
    val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
        isLenient = false
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
    }
    cal.timeInMillis

    val timeZoneOffset = 7.0
    val dayNumber = jdFromDate(day, month, year)
    val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
    var monthStart = newMoonDayNumber(k + 1, timeZoneOffset)
    if (monthStart > dayNumber) {
        monthStart = newMoonDayNumber(k, timeZoneOffset)
    }
    var a11 = lunarMonth11(year, timeZoneOffset)
    var b11 = a11
    var lunarYear: Int
    if (a11 >= monthStart) {
        lunarYear = year
        a11 = lunarMonth11(year - 1, timeZoneOffset)
    } else {
        lunarYear = year + 1
        b11 = lunarMonth11(year + 1, timeZoneOffset)
    }
    val lunarDay = dayNumber - monthStart + 1
    val diff = floor((monthStart - a11) / 29.0).toInt()
    var lunarLeap = false
    var lunarMonth = diff + 11
    if (b11 - a11 > 365) {
        val leapOff = leapMonthOffset(a11, timeZoneOffset)
        if (diff >= leapOff) {
            lunarMonth = diff + 10
            if (diff == leapOff) {
                lunarLeap = true
            }
        }
    }
    if (lunarMonth > 12) {
        lunarMonth -= 12
    }
    // Hiệu chỉnh năm âm cho tháng 11, 12 (và tháng Chạp đầu năm dương trước Tết)
    if (lunarMonth >= 11 && diff < 4) {
        lunarYear -= 1
    }

    val leapText = if (lunarLeap) " (nhuận)" else ""
    val dCanChi = canChiDay(dayNumber)
    val mCanChi = canChiMonth(lunarMonth, lunarYear)
    val yCanChi = canChiYear(lunarYear)

    return "Âm lịch: Ngày $lunarDay/$lunarMonth/$lunarYear$leapText • Ngày $dCanChi • Tháng $mCanChi • Năm $yCanChi"
}

// =====================================================================================
//  TỬ VI / CAN CHI HẰNG NGÀY — thẻ ở tab "Tính năng"
//  - Nhập ngày tháng năm sinh (dương lịch) 1 lần, lưu trong SharedPreferences "tuvi_canchi_prefs".
//  - Mỗi ngày mở thẻ là tự tính lại theo ngày hôm nay (can chi ngày, ngũ hành, tuổi hợp/xung...).
//  - Có nút xóa ngày sinh để nhập ngày sinh mới.
//  - Nội dung dựa trên quy tắc can chi / ngũ hành nạp âm, mang tính tham khảo.
// =====================================================================================

private data class LunarParts(
    val day: Int,
    val month: Int,
    val year: Int,
    val leap: Boolean,
    val jd: Int
)

/** Đổi dương lịch -> âm lịch (cùng thuật toán với [convertSolarToLunarSummary]) nhưng trả về số liệu thô. */
private fun solarToLunarParts(day: Int, month: Int, year: Int): LunarParts {
    val timeZoneOffset = 7.0
    val dayNumber = jdFromDate(day, month, year)
    val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
    var monthStart = newMoonDayNumber(k + 1, timeZoneOffset)
    if (monthStart > dayNumber) {
        monthStart = newMoonDayNumber(k, timeZoneOffset)
    }
    var a11 = lunarMonth11(year, timeZoneOffset)
    var b11 = a11
    var lunarYear: Int
    if (a11 >= monthStart) {
        lunarYear = year
        a11 = lunarMonth11(year - 1, timeZoneOffset)
    } else {
        lunarYear = year + 1
        b11 = lunarMonth11(year + 1, timeZoneOffset)
    }
    val lunarDay = dayNumber - monthStart + 1
    val diff = floor((monthStart - a11) / 29.0).toInt()
    var lunarLeap = false
    var lunarMonth = diff + 11
    if (b11 - a11 > 365) {
        val leapOff = leapMonthOffset(a11, timeZoneOffset)
        if (diff >= leapOff) {
            lunarMonth = diff + 10
            if (diff == leapOff) lunarLeap = true
        }
    }
    if (lunarMonth > 12) lunarMonth -= 12
    // Hiệu chỉnh năm âm cho tháng 11, 12 (và tháng Chạp đầu năm dương trước Tết)
    if (lunarMonth >= 11 && diff < 4) lunarYear -= 1
    return LunarParts(lunarDay, lunarMonth, lunarYear, lunarLeap, dayNumber)
}

/** 30 cặp nạp âm theo vòng Lục thập hoa giáp (mỗi nạp âm ứng với 2 năm/ngày liền nhau). */
private val NAP_AM_NAMES = arrayOf(
    "Hải Trung Kim", "Lư Trung Hỏa", "Đại Lâm Mộc", "Lộ Bàng Thổ", "Kiếm Phong Kim",
    "Sơn Đầu Hỏa", "Giản Hạ Thủy", "Thành Đầu Thổ", "Bạch Lạp Kim", "Dương Liễu Mộc",
    "Tuyền Trung Thủy", "Ốc Thượng Thổ", "Tích Lịch Hỏa", "Tùng Bách Mộc", "Trường Lưu Thủy",
    "Sa Trung Kim", "Sơn Hạ Hỏa", "Bình Địa Mộc", "Bích Thượng Thổ", "Kim Bạch Kim",
    "Phúc Đăng Hỏa", "Thiên Hà Thủy", "Đại Dịch Thổ", "Thoa Xuyến Kim", "Tang Đố Mộc",
    "Đại Khê Thủy", "Sa Trung Thổ", "Thiên Thượng Hỏa", "Thạch Lựu Mộc", "Đại Hải Thủy"
)

private val ZODIAC_ANIMALS = arrayOf(
    "Chuột", "Trâu", "Hổ", "Mèo", "Rồng", "Rắn", "Ngựa", "Dê", "Khỉ", "Gà", "Chó", "Heo"
)
private val ZODIAC_EMOJIS = arrayOf(
    "🐭", "🐂", "🐯", "🐱", "🐲", "🐍", "🐴", "🐐", "🐵", "🐔", "🐶", "🐷"
)
private val WEEKDAY_NAMES_VN = arrayOf(
    "", "Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy"
)

/** Thứ tự tương sinh: Kim → Thủy → Mộc → Hỏa → Thổ → Kim. */
private val ELEMENT_SINH_ORDER = listOf("Kim", "Thủy", "Mộc", "Hỏa", "Thổ")

/** Thứ tự tương khắc: Kim → Mộc → Thổ → Thủy → Hỏa → Kim. */
private val ELEMENT_KHAC_ORDER = listOf("Kim", "Mộc", "Thổ", "Thủy", "Hỏa")

private fun napAmOfSexagenary(n: Int): String = NAP_AM_NAMES[(((n % 60) + 60) % 60) / 2]

private fun elementOfNapAm(napAm: String): String = napAm.substringAfterLast(' ')

private fun elementGenerates(a: String, b: String): Boolean {
    val i = ELEMENT_SINH_ORDER.indexOf(a)
    return i >= 0 && ELEMENT_SINH_ORDER[(i + 1) % 5] == b
}

private fun elementOvercomes(a: String, b: String): Boolean {
    val i = ELEMENT_KHAC_ORDER.indexOf(a)
    return i >= 0 && ELEMENT_KHAC_ORDER[(i + 1) % 5] == b
}

private fun chiHourLabel(chiIdx: Int): String {
    val start = (chiIdx * 2 + 23) % 24
    val end = (chiIdx * 2 + 1) % 24
    return "${CHI_NAMES[chiIdx]} (${start}h–${end}h)"
}

private fun elementLuckyColors(element: String): String = when (element) {
    "Kim" -> "Trắng, xám, ghi (hợp) • Vàng, nâu (tương sinh)"
    "Mộc" -> "Xanh lá (hợp) • Xanh dương, đen (tương sinh)"
    "Thủy" -> "Xanh dương, đen (hợp) • Trắng, xám (tương sinh)"
    "Hỏa" -> "Đỏ, cam, hồng, tím (hợp) • Xanh lá (tương sinh)"
    else -> "Vàng, nâu (hợp) • Đỏ, cam, hồng (tương sinh)"
}

private fun elementLuckyNumbers(element: String): String = when (element) {
    "Kim" -> "4, 9"
    "Mộc" -> "3, 8"
    "Thủy" -> "1, 6"
    "Hỏa" -> "2, 7"
    else -> "5, 0"
}

/** Quan hệ giữa chi của ngày và chi của tuổi: 0 trùng, 1 lục hợp, 2 tam hợp, 3 xung, 4 hại, 5 bình thường. */
private fun chiRelationType(ownChi: Int, dayChi: Int): Int = when {
    ownChi == dayChi -> 0
    (ownChi + dayChi) % 12 == 1 -> 1
    ownChi % 4 == dayChi % 4 -> 2
    (dayChi - ownChi + 12) % 12 == 6 -> 3
    (ownChi + dayChi) % 12 == 7 -> 4
    else -> 5
}

private data class TuViBirth(val day: Int, val month: Int, val year: Int, val isMale: Boolean)

private data class DailyTuVi(
    val todayLabel: String,
    val lunarLabel: String,
    val dayCanChi: String,
    val monthCanChi: String,
    val yearCanChi: String,
    val ownerCanChi: String,
    val ownerZodiac: String,
    val ownerNapAm: String,
    val dayNapAm: String,
    val chiRelationText: String,
    val elementRelationText: String,
    val stars: Int,
    val verdict: String,
    val advice: String,
    val luckyHours: String,
    val avoidHours: String,
    val luckyColors: String,
    val luckyNumbers: String,
    val lunarAge: Int,
    val starName: String,
    val starNote: String
)

/** Cửu diệu (9 sao chiếu mệnh): thứ tự khác nhau giữa nam và nữ, tính theo tuổi âm (tuổi mụ). */
private val CUU_DIEU_MALE = arrayOf(
    "La Hầu", "Thổ Tú", "Thủy Diệu", "Thái Bạch", "Thái Dương", "Vân Hán", "Kế Đô", "Thái Âm", "Mộc Đức"
)
private val CUU_DIEU_FEMALE = arrayOf(
    "Kế Đô", "Vân Hán", "Mộc Đức", "Thái Âm", "Thổ Tú", "La Hầu", "Thái Dương", "Thái Bạch", "Thủy Diệu"
)

private fun cuuDieuNote(star: String): String = when (star) {
    "La Hầu" -> "xấu: dễ thị phi, giấy tờ, nên cẩn trọng lời nói."
    "Thổ Tú" -> "xấu nhẹ: dễ trì trệ, hao tốn, nên giữ gìn sức khỏe."
    "Thủy Diệu" -> "bình thường: thuận tài lộc nhưng nên giữ lời ăn tiếng nói."
    "Thái Bạch" -> "xấu: dễ hao tài, nên tính toán chi tiêu."
    "Thái Dương" -> "tốt: thuận lợi công danh, dễ có quý nhân giúp."
    "Vân Hán" -> "xấu nhẹ: dễ vướng thị phi, cần kiên nhẫn."
    "Kế Đô" -> "xấu: dễ phiền muộn, nên chú ý sức khỏe."
    "Thái Âm" -> "tốt: thuận tài lộc, tình cảm êm đềm."
    else -> "tốt: may mắn, thuận lợi sức khỏe và tình cảm."
}

private fun computeDailyTuVi(birth: TuViBirth, todayKey: Int): DailyTuVi {
    val td = todayKey % 100
    val tm = (todayKey / 100) % 100
    val ty = todayKey / 10000

    // --- Người xem (theo NĂM ÂM LỊCH của ngày sinh) ---
    val birthLunar = solarToLunarParts(birth.day, birth.month, birth.year)
    val ownChi = ((birthLunar.year + 8) % 12 + 12) % 12
    val ownNapAm = napAmOfSexagenary(birthLunar.year - 4)
    val ownElement = elementOfNapAm(ownNapAm)
    val ownCanChiYear = canChiYear(birthLunar.year)

    // --- Hôm nay ---
    val today = solarToLunarParts(td, tm, ty)
    val dayChi = (today.jd + 1) % 12
    val dayNapAm = napAmOfSexagenary(today.jd - 11)
    val dayElement = elementOfNapAm(dayNapAm)

    val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
        set(ty, tm - 1, td)
    }
    val weekday = WEEKDAY_NAMES_VN[cal.get(Calendar.DAY_OF_WEEK)]
    val todayLabel = "$weekday, ${td.toString().padStart(2, '0')}/${tm.toString().padStart(2, '0')}/$ty"
    val leapText = if (today.leap) " (nhuận)" else ""
    val lunarLabel = "Âm lịch: ${today.day}/${today.month}/${today.year}$leapText"

    val ownChiName = CHI_NAMES[ownChi]
    val dayChiName = CHI_NAMES[dayChi]

    // --- Điểm số: bắt đầu từ 3 sao, cộng/trừ theo chi và ngũ hành ---
    var score = 3
    val relType = chiRelationType(ownChi, dayChi)
    val chiText = when (relType) {
        0 -> "Ngày $dayChiName trùng tuổi $ownChiName: bình hòa nhưng dễ nhạy cảm, nên giữ tâm thế ổn định."
        1 -> { score += 2; "Ngày $dayChiName lục hợp với tuổi $ownChiName: thuận lợi, dễ được giúp đỡ, hợp gặp gỡ và hợp tác." }
        2 -> { score += 1; "Ngày $dayChiName tam hợp với tuổi $ownChiName: hanh thông, hợp làm việc nhóm và bàn bạc." }
        3 -> { score -= 2; "Ngày $dayChiName xung với tuổi $ownChiName: dễ xáo trộn hoặc bất đồng, nên cẩn trọng." }
        4 -> { score -= 1; "Ngày $dayChiName lục hại với tuổi $ownChiName: dễ hiểu lầm nhỏ, cẩn trọng lời nói." }
        else -> "Ngày $dayChiName không hợp cũng không xung với tuổi $ownChiName: một ngày bình thường."
    }

    val elementText = when {
        dayElement == ownElement ->
            "Hành ngày ($dayElement) cùng hành với mệnh bạn ($ownElement): bình hòa."
        elementGenerates(dayElement, ownElement) -> {
            score += 1
            "Hành ngày ($dayElement) sinh hành mệnh ($ownElement): được hỗ trợ, thuận lợi."
        }
        elementGenerates(ownElement, dayElement) ->
            "Mệnh $ownElement sinh hành ngày ($dayElement): dễ tốn sức vì người khác, nên giữ sức."
        elementOvercomes(dayElement, ownElement) -> {
            score -= 1
            "Hành ngày ($dayElement) khắc mệnh $ownElement: dễ gặp trở ngại, nên làm chậm và chắc."
        }
        else ->
            "Mệnh $ownElement khắc hành ngày ($dayElement): bạn chủ động, kiểm soát được tình hình."
    }

    val stars = score.coerceIn(1, 5)
    val verdict = when (stars) {
        5 -> "Rất tốt"
        4 -> "Tốt"
        3 -> "Bình thường"
        2 -> "Cần thận trọng"
        else -> "Nên cẩn trọng"
    }
    val adviceOptions = when (stars) {
        5 -> listOf(
            "Ngày rất thuận lợi: hãy chủ động bắt đầu việc quan trọng, gặp gỡ đối tác hoặc chốt quyết định bạn đã cân nhắc kỹ.",
            "Năng lượng hôm nay đang nâng đỡ bạn. Hợp để đề xuất ý tưởng, ký kết hoặc hẹn gặp người quan trọng.",
            "Mọi thứ khá xuôi chèo, đừng bỏ lỡ những cơ hội nhỏ xuất hiện trong ngày."
        )
        4 -> listOf(
            "Ngày tốt, công việc và các mối quan hệ nhìn chung thuận lợi. Giữ nhịp đều và tập trung vào việc ưu tiên.",
            "Hôm nay hợp để hoàn thành việc tồn đọng và kết nối với người thân, đồng nghiệp.",
            "Vận khí khá ổn, có thể thử điều mới nhưng vẫn nên tính toán kỹ."
        )
        3 -> listOf(
            "Ngày bình thường, không quá nổi bật. Hợp với việc quen thuộc và hoàn thiện công việc dang dở.",
            "Một ngày nhẹ nhàng: sắp xếp lại kế hoạch, chăm sóc sức khỏe và dành thời gian cho bản thân.",
            "Không có điểm nhấn lớn, hãy giữ sự đều đặn và đừng vội đặt cược vào việc mạo hiểm."
        )
        2 -> listOf(
            "Ngày cần thận trọng hơn: tránh quyết định vội, kiểm tra kỹ giấy tờ, lời nói và chi tiêu.",
            "Nên chậm lại một nhịp, ưu tiên việc nhỏ, chắc chắn và hạn chế tranh luận không cần thiết.",
            "Dễ có chút trục trặc, chuẩn bị phương án dự phòng sẽ giúp bạn yên tâm hơn."
        )
        else -> listOf(
            "Ngày nên giữ bình tĩnh và chậm lại: hạn chế tranh cãi, hoãn việc lớn nếu có thể, ưu tiên nghỉ ngơi.",
            "Hôm nay hãy kiên nhẫn, tránh ký kết hay chi tiêu lớn, dành thời gian cho việc nhẹ nhàng.",
            "Vận khí kém thuận, giữ lời nói ôn hòa và đừng để cảm xúc dẫn dắt quyết định."
        )
    }
    val advice = adviceOptions[((today.jd % 3) + 3) % 3]

    // --- Giờ hợp / giờ nên tránh theo chi của tuổi ---
    val luckyHours = (0..11)
        .filter { h ->
            val t = chiRelationType(ownChi, h)
            t == 1 || t == 2
        }
        .joinToString(", ") { chiHourLabel(it) }
    val avoidHours = (0..11)
        .filter { chiRelationType(ownChi, it) == 3 }
        .joinToString(", ") { chiHourLabel(it) }

    // --- Sao chiếu mệnh năm nay (cần giới tính + tuổi âm) ---
    val lunarAge = (today.year - birthLunar.year + 1).coerceAtLeast(1)
    val starName = (if (birth.isMale) CUU_DIEU_MALE else CUU_DIEU_FEMALE)[(lunarAge - 1) % 9]

    return DailyTuVi(
        todayLabel = todayLabel,
        lunarLabel = lunarLabel,
        dayCanChi = canChiDay(today.jd),
        monthCanChi = canChiMonth(today.month, today.year),
        yearCanChi = canChiYear(today.year),
        ownerCanChi = ownCanChiYear,
        ownerZodiac = "${ZODIAC_EMOJIS[ownChi]} ${ZODIAC_ANIMALS[ownChi]}",
        ownerNapAm = ownNapAm,
        dayNapAm = dayNapAm,
        chiRelationText = chiText,
        elementRelationText = elementText,
        stars = stars,
        verdict = verdict,
        advice = advice,
        luckyHours = luckyHours,
        avoidHours = avoidHours,
        luckyColors = elementLuckyColors(ownElement),
        luckyNumbers = elementLuckyNumbers(ownElement),
        lunarAge = lunarAge,
        starName = starName,
        starNote = cuuDieuNote(starName)
    )
}

private fun buildTuViCardData(daily: DailyTuVi, isMale: Boolean): TuViCardData {
    val verdictColor = when (daily.stars) {
        5, 4 -> 0xFF2E9E5B.toInt()
        3 -> 0xFFC98A1B.toInt()
        2 -> 0xFFD9661F.toInt()
        else -> 0xFFC0392B.toInt()
    }
    return TuViCardData(
        dateLabel = daily.todayLabel,
        lunarLabel = "${daily.lunarLabel} • Ngày ${daily.dayCanChi}",
        ownerLine = "${if (isMale) "Nam" else "Nữ"} • Tuổi ${daily.ownerCanChi} ${daily.ownerZodiac} • Mệnh ${daily.ownerNapAm}",
        stars = daily.stars,
        verdict = daily.verdict,
        verdictColor = verdictColor,
        advice = daily.advice,
        rows = listOf(
            "Can chi" to "Ngày ${daily.dayCanChi} • Tháng ${daily.monthCanChi} • Năm ${daily.yearCanChi}",
            "Ngày và tuổi" to "${daily.chiRelationText} ${daily.elementRelationText}",
            "Sao chiếu mệnh năm nay" to "${daily.starName} (${daily.lunarAge} tuổi âm lịch) — ${daily.starNote}",
            "Giờ hợp tuổi" to daily.luckyHours,
            "Giờ nên tránh" to daily.avoidHours,
            "Màu & số hợp mệnh" to "${daily.luckyColors} • Số ${daily.luckyNumbers}"
        )
    )
}

private object TuViCanChiStore {
    private const val PREFS_NAME = "tuvi_canchi_prefs"
    private const val KEY_DAY = "birth_day"
    private const val KEY_MONTH = "birth_month"
    private const val KEY_YEAR = "birth_year"
    private const val KEY_MALE = "birth_is_male"

    fun load(context: Context): TuViBirth? {
        return try {
            val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val d = p.getInt(KEY_DAY, 0)
            val m = p.getInt(KEY_MONTH, 0)
            val y = p.getInt(KEY_YEAR, 0)
            if (d in 1..31 && m in 1..12 && y in 1900..2200) TuViBirth(d, m, y, p.getBoolean(KEY_MALE, true)) else null
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, birth: TuViBirth) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_DAY, birth.day)
                .putInt(KEY_MONTH, birth.month)
                .putInt(KEY_YEAR, birth.year)
                .putBoolean(KEY_MALE, birth.isMale)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        } catch (_: Exception) {
        }
    }
}

/** Màn chờ "Đang xem tử vi cho bạn…" hiện ~2 giây trước khi lộ thông tin tử vi. */
@Composable
private fun TuViLoadingPanel(accentColor: Color, palette: AdaptivePalette) {
    val infinite = rememberInfiniteTransition(label = "tuvi_loading")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "tuvi_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tuvi_pulse"
    )
    val dotsPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "tuvi_dots"
    )
    // Ba ngôi sao nhấp nháy lần lượt
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "tuvi_twinkle"
    )
    val dots = ".".repeat(dotsPhase.toInt().coerceIn(0, 2) + 1).padEnd(3, '\u2007')

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp)
            .padding(vertical = 8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val d = kotlin.math.abs(twinkle - i).let { if (it > 1.5f) 3f - it else it }
                val a = (1f - d).coerceIn(0.25f, 1f)
                Text(
                    "★",
                    fontSize = 14.sp,
                    color = accentColor.copy(alpha = a),
                    modifier = Modifier.graphicsLayer {
                        scaleX = 0.8f + 0.4f * a
                        scaleY = 0.8f + 0.4f * a
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "☯",
            fontSize = 44.sp,
            color = accentColor,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
                .rotate(spin)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Đang xem tử vi cho bạn$dots",
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TuViCanChiSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var birth by remember { mutableStateOf(TuViCanChiStore.load(context)) }
    var dayText by remember { mutableStateOf("") }
    var monthText by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var genderChoice by remember { mutableStateOf<AuspiciousGender?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var isSavingCard by remember { mutableStateOf(false) }

    val todayKey = run {
        val c = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }
    // Hoạt ảnh "Đang xem tử vi…" ~2 giây chỉ hiện 1 lần cho mỗi (ngày sinh + giới tính) trong ngày.
    // - Xem lại đúng ngày sinh + giới tính đã xem hôm nay (kể cả xóa rồi nhập lại, hay tắt app): hiện thông tin ngay.
    // - Ngày sinh mới, hoặc cùng ngày sinh nhưng khác giới tính: hiện lại hoạt ảnh.
    // - Sang ngày mới: danh sách đã xem được làm mới.
    val loadingPrefs = remember { context.getSharedPreferences("tuvi_loading", Context.MODE_PRIVATE) }
    fun birthKeyOf(b: TuViBirth) = "${b.day}-${b.month}-${b.year}-${if (b.isMale) "M" else "F"}"
    var seenKeys by remember(todayKey) {
        mutableStateOf(
            if (loadingPrefs.getInt("shown_day", 0) == todayKey) {
                loadingPrefs.getStringSet("seen_keys", null)?.toSet()
                    // Tương thích bản cũ: đã xem hôm nay nhưng chưa lưu khóa -> coi như đã xem ngày sinh hiện tại
                    ?: birth?.let { setOf(birthKeyOf(it)) }
                    ?: emptySet()
            } else {
                emptySet()
            }
        )
    }
    val currentBirthKey = birth?.let { birthKeyOf(it) }
    val showLoading = expanded && currentBirthKey != null && currentBirthKey !in seenKeys
    LaunchedEffect(expanded, todayKey, currentBirthKey) {
        // Chỉ tính là "đã xem" khi thật sự có thông tin tử vi để xem (đã nhập ngày sinh)
        if (expanded && currentBirthKey != null && currentBirthKey !in seenKeys) {
            delay(2000)
            val updated = seenKeys + currentBirthKey
            loadingPrefs.edit()
                .putInt("shown_day", todayKey)
                .putStringSet("seen_keys", updated)
                .apply()
            seenKeys = updated
        }
    }

    val daily = remember(birth, todayKey) {
        birth?.let { b ->
            try {
                computeDailyTuVi(b, todayKey)
            } catch (_: Exception) {
                null
            }
        }
    }

    // Lưu thẻ ảnh về thư viện (nền do app tự tạo, mỗi lần lưu một nền khác)
    fun renderAndSaveTuViCard() {
        val d = daily ?: return
        val b = birth ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderTuViAsync(context, buildTuViCardData(d, b.isMale))
                ShareCardHelper.saveToGalleryAsync(context, bmp, "TuViCanChi")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ tử vi vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val tuViStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderAndSaveTuViCard()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    fun saveTuViCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            tuViStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveTuViCard()
        }
    }

    // Chia sẻ thẻ tử vi qua các ứng dụng khác (Zalo, Messenger...) bằng bảng chia sẻ của hệ thống
    fun shareTuViCard() {
        val d = daily ?: return
        val b = birth ?: return
        if (isSavingCard) return
        scope.launch {
            isSavingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderTuViAsync(context, buildTuViCardData(d, b.isMale))
                CardSharer.share(context, bmp, "TuViCanChi")
            } catch (e: Exception) {
                false
            }
            isSavingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    CollapsibleSectionCard(
        title = "Tử vi hôm nay",
        badgeText = daily?.let { "${it.stars}/5 ★" } ?: "Chưa nhập",
        accentColor = accentColor,
        palette = palette,
        bounceEnabled = bounceEnabled,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier
    ) {
        val currentBirth = birth
        if (currentBirth == null || daily == null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Nhập ngày, tháng, năm sinh (dương lịch) một lần. Từ đó mỗi ngày bạn chỉ cần mở thẻ này để xem tử vi và can chi của ngày hôm nay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ModernTextField(
                        value = dayText,
                        onValueChange = {
                            dayText = it.filter { ch -> ch.isDigit() }.take(2)
                            formError = null
                        },
                        label = "Ngày sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = monthText,
                        onValueChange = {
                            monthText = it.filter { ch -> ch.isDigit() }.take(2)
                            formError = null
                        },
                        label = "Tháng sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                    ModernTextField(
                        value = yearText,
                        onValueChange = {
                            yearText = it.filter { ch -> ch.isDigit() }.take(4)
                            formError = null
                        },
                        label = "Năm sinh",
                        accentColor = accentColor,
                        palette = palette,
                        marqueeLabel = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Chọn giới tính",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(AuspiciousGender.MALE, AuspiciousGender.FEMALE).forEach { g ->
                            val isSel = genderChoice == g
                            val iconTint = if (isSel) palette.onAccentText else accentColor
                            GlassPillButton(
                                onClick = {
                                    genderChoice = g
                                    formError = null
                                },
                                accentColor = accentColor,
                                palette = palette,
                                style = if (isSel) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(0.dp),
                                labelTextStyle = false,
                                modifier = Modifier.size(46.dp)
                            ) {
                                GenderSymbolIcon(
                                    gender = g,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                if (formError != null) {
                    Text(
                        formError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                GlassPillButton(
                    onClick = {
                        val d = dayText.toIntOrNull() ?: 0
                        val m = monthText.toIntOrNull() ?: 0
                        val y = yearText.toIntOrNull() ?: 0
                        val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
                        val curYear = trueCalendar(tz).get(Calendar.YEAR)
                        if (y !in 1900..curYear || m !in 1..12 || d !in 1..31) {
                            formError = "Vui lòng nhập ngày sinh hợp lệ (1900–$curYear)."
                            return@GlassPillButton
                        }
                        val chosenGender = genderChoice
                        if (chosenGender == null) {
                            formError = "Vui lòng chọn giới tính."
                            return@GlassPillButton
                        }
                        try {
                            val cal = trueCalendar(tz).apply {
                                isLenient = false
                                set(Calendar.YEAR, y)
                                set(Calendar.MONTH, m - 1)
                                set(Calendar.DAY_OF_MONTH, d)
                            }
                            if (cal.timeInMillis > TrueTime.now()) {
                                formError = "Ngày sinh không thể ở tương lai."
                                return@GlassPillButton
                            }
                            val newBirth = TuViBirth(d, m, y, chosenGender == AuspiciousGender.MALE)
                            TuViCanChiStore.save(context, newBirth)
                            birth = newBirth
                            formError = null
                        } catch (_: Exception) {
                            formError = "Ngày tháng năm sinh không tồn tại."
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Lưu ngày sinh & xem tử vi", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        } else if (showLoading) {
            TuViLoadingPanel(accentColor, palette)
        } else {
            val stars = "★".repeat(daily.stars) + "☆".repeat(5 - daily.stars)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // --- Thông tin người xem ---
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GenderSymbolIcon(
                            gender = if (currentBirth.isMale) AuspiciousGender.MALE else AuspiciousGender.FEMALE,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Tuổi ${daily.ownerCanChi} ${daily.ownerZodiac}",
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        "Mệnh ${daily.ownerNapAm} • Sinh ${currentBirth.day.toString().padStart(2, '0')}/" +
                            "${currentBirth.month.toString().padStart(2, '0')}/${currentBirth.year} (dương lịch)",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                HorizontalDivider(color = palette.border)

                // --- Can chi hôm nay ---
                Column {
                    Text(
                        "Hôm nay • ${daily.todayLabel}",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "${daily.lunarLabel} • Ngày ${daily.dayCanChi} (${daily.dayNapAm})",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        "Tháng ${daily.monthCanChi} • Năm ${daily.yearCanChi}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider(color = palette.border)

                // --- Tử vi hôm nay ---
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Tử vi hôm nay",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "$stars  ${daily.verdict}",
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        daily.advice,
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "• ${daily.chiRelationText}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• ${daily.elementRelationText}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Năm nay bạn ${daily.lunarAge} tuổi (âm lịch), sao chiếu mệnh là ${daily.starName} — ${daily.starNote}",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider(color = palette.border)

                // --- Giờ, màu, số ---
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column {
                        Text(
                            "Giờ hợp tuổi",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            daily.luckyHours,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column {
                        Text(
                            "Giờ nên tránh (xung tuổi)",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            daily.avoidHours,
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column {
                        Text(
                            "Màu hợp mệnh",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            daily.luckyColors,
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column {
                        Text(
                            "Con số hợp mệnh",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            daily.luckyNumbers,
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Text(
                    "Nội dung dựa trên can chi và ngũ hành, mang tính tham khảo.",
                    color = palette.textSecondary.copy(alpha = 0.75f),
                    fontSize = 11.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassPillButton(
                        onClick = { saveTuViCard() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.SOLID,
                        enabled = !isSavingCard,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isSavingCard) "Đang tạo..." else "Tải ảnh",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                    }
                    GlassPillButton(
                        onClick = { shareTuViCard() },
                        accentColor = accentColor,
                        palette = palette,
                        style = GlassPillStyle.GLASS,
                        enabled = !isSavingCard,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Chia sẻ",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                GlassPillButton(
                    onClick = {
                        TuViCanChiStore.clear(context)
                        birth = null
                        dayText = ""
                        monthText = ""
                        yearText = ""
                        genderChoice = null
                        formError = null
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
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Xóa ngày sinh để nhập lại",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun sendFeedbackViaMail(
    context: Context,
    category: FeedbackCategory,
    message: String,
    locationName: String,
    isDark: Boolean
) {
    // Phiên bản đọc thẳng từ versionName trong build.gradle (không cần sửa ở nơi khác)
    val appVersion = UpdateHelper.installedVersionName(context).ifBlank { "?" }
    val subject = "[Thời tiết & Âm lịch] ${category.label} (v$appVersion)"
    val body = buildString {
        appendLine("Loại phản hồi: ${category.label}")
        appendLine("Phiên bản app: $appVersion")
        appendLine("Địa điểm hiện tại: $locationName")
        appendLine("Chế độ nền: ${if (isDark) "Tối" else "Sáng"}")
        appendLine("Thiết bị: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        appendLine("----------------------------------------")
        appendLine(message.trim())
    }

    val mailUri = Uri.parse(
        "mailto:${Uri.encode(FEEDBACK_EMAIL)}" +
            "?subject=${Uri.encode(subject)}" +
            "&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, mailUri)
    try {
        context.startActivity(Intent.createChooser(intent, "Gửi qua ứng dụng Email"))
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Phản hồi Thời tiết & Âm lịch", "To: $FEEDBACK_EMAIL\nSubject: $subject\n\n$body"))
        Toast.makeText(
            context,
            "Không tìm thấy app Mail. Đã sao chép nội dung tới $FEEDBACK_EMAIL vào bộ nhớ tạm.",
            Toast.LENGTH_LONG
        ).show()
    }
}

@Composable
private fun WidgetClockText(
    showSeconds: Boolean,
    isActive: Boolean,
    fontSize: androidx.compose.ui.unit.TextUnit,
    color: Color
) {
    var clockText by remember(showSeconds) {
        val fmt = SimpleDateFormat(if (showSeconds) "HH:mm:ss" else "HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }
        mutableStateOf(fmt.format(Date(TrueTime.now())))
    }

    LaunchedEffect(showSeconds, isActive) {
        val fmt = SimpleDateFormat(if (showSeconds) "HH:mm:ss" else "HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        }
        clockText = fmt.format(Date(TrueTime.now()))
        if (!isActive) return@LaunchedEffect
        while (true) {
            val nowMs = TrueTime.now()
            val waitMs = if (showSeconds) {
                1_000L - (nowMs % 1_000L).coerceIn(0L, 999L)
            } else {
                60_000L - (nowMs % 60_000L).coerceIn(0L, 59_999L)
            }
            delay(waitMs.coerceAtLeast(250L))
            clockText = fmt.format(Date(TrueTime.now()))
        }
    }

    Text(
        clockText,
        fontSize = fontSize,
        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        letterSpacing = (fontSize.value * -0.04f).sp,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun WidgetPreviewBox(
    weather: WeatherCache,
    solarToday: String,
    lunarSummary: String,
    widgetBgMode: Int,
    accentColor: Color,
    showSeconds: Boolean,
    isClockActive: Boolean,
    showWeatherEffect: Boolean,
    showLunarDate: Boolean,
    showSolarDate: Boolean,
    showLocationName: Boolean,
    showSevenDayForecast: Boolean,
    sevenDayChips: List<PreviewDayChip>,
    showSignature: Boolean,
    signature: String,
    clockScale: Int,
    lunarScale: Int,
    solarScale: Int,
    sigScale: Int,
    isDarkApp: Boolean,
    modifier: Modifier = Modifier
) {
    val effectiveDarkBg = when (widgetBgMode) {
        0 -> true
        1 -> false
        3 -> true
        4 -> true
        else -> isDarkApp
    }

    val bgBrush = remember(widgetBgMode, isDarkApp, accentColor) {
        when (widgetBgMode) {
            0 -> Brush.linearGradient(
                listOf(
                    Color(0xFF18181C),
                    accentColor.copy(alpha = 0.14f),
                    Color(0xFF101013)
                )
            )
            1 -> Brush.linearGradient(
                listOf(
                    Color(0xFFFFFFFF),
                    accentColor.copy(alpha = 0.08f),
                    Color(0xFFF1F3F6)
                )
            )
            2 -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            3 -> {
                // Giống widget thật: kính tối + màu chủ đề đã làm tối phủ chéo từ trên-trái xuống dưới-phải
                fun mixColor(a: Color, b: Color, t: Float) = Color(
                    red = a.red + (b.red - a.red) * t,
                    green = a.green + (b.green - a.green) * t,
                    blue = a.blue + (b.blue - a.blue) * t,
                    alpha = 1f
                )
                val glassBase = Color(0xFF181E29)
                val topLeft = mixColor(glassBase, mixColor(accentColor, Color.Black, 0.20f), 0.47f).copy(alpha = 0.82f)
                val bottomRight = mixColor(glassBase, mixColor(accentColor, Color.Black, 0.55f), 0.45f).copy(alpha = 0.78f)
                Brush.linearGradient(listOf(topLeft, bottomRight))
            }
            4 -> Brush.linearGradient(
                listOf(
                    Color(0xFF263552).copy(alpha = 0.85f),
                    Color(0xFF1A2438).copy(alpha = 0.72f),
                    accentColor.copy(alpha = 0.18f),
                    Color(0xFF0D1320).copy(alpha = 0.78f)
                )
            )
            else -> if (isDarkApp) {
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1B1B20),
                        accentColor.copy(alpha = 0.12f),
                        Color(0xFF111115)
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color(0xFFFFFFFF),
                        accentColor.copy(alpha = 0.08f),
                        Color(0xFFF3F4F7)
                    )
                )
            }
        }
    }

    // Màu chữ giống widget thật: trắng / xám nhạt (nền tối), #111827 / #374151 (nền sáng)
    val primaryText = if (effectiveDarkBg) Color.White else Color(0xFF111827)
    val secondaryText = if (effectiveDarkBg) Color(0xFFE5E7EB) else Color(0xFF374151)
    val chipBg = if (effectiveDarkBg) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    val borderColor = remember(widgetBgMode, effectiveDarkBg, accentColor) {
        when {
            widgetBgMode == 2 -> accentColor.copy(alpha = 0.55f)
            widgetBgMode == 4 -> Color(0xFF90CAF9).copy(alpha = 0.55f)
            effectiveDarkBg -> Color.White.copy(alpha = 0.16f)
            else -> Color.Black.copy(alpha = 0.12f)
        }
    }

    // Widget dùng đơn vị dp cho cỡ chữ (không theo cỡ chữ hệ thống) -> quy dp sang sp để giống hệt
    val dens = LocalDensity.current
    fun dpText(v: Float) = with(dens) { v.dp.toSp() }
    // Khung xem trước dùng cỡ chữ CỐ ĐỊNH (không đổi theo thanh trượt cỡ chữ) để luôn đủ chỗ cho 7 ô dự báo
    val clockSp = dpText(40f)
    val lunarSp = dpText(11.5f)
    val solarSp = dpText(13f)
    val sigSp = dpText(10.5f)

    val effectIsDay = remember { WeatherEffectPainter.isDaytimeNow() }
    val sans = androidx.compose.ui.text.font.FontFamily.SansSerif

    // Chuẩn hoá văn bản giống widget
    val lunarText = remember(lunarSummary) {
        lunarSummary.replace(" - ", "\n").replace("Ngày ", "N. ").replace("Âm:", "Âm lịch:")
    }
    val shortLocation = remember(weather.locationName) {
        val t = weather.locationName.trim()
        t.substringBefore(",").trim().ifEmpty { t }
    }
    val tempEmoji = if (weather.weatherCode == 0 && !effectIsDay) "🌙" else forecastEmojiForCode(weather.weatherCode)

    // Nền viên nhiệt độ & ô dự báo giống drawable của widget
    val pillShape = RoundedCornerShape(24.dp)
    val pillBase = if (effectiveDarkBg) Color(0x590B1220) else Color(0x1F000000)
    val pillGradient = if (effectiveDarkBg) {
        Brush.verticalGradient(listOf(Color(0x1FFFFFFF), Color(0x08FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x0FFFFFFF)))
    }
    val chipShape = RoundedCornerShape(12.dp)
    val chipGradient = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x0AFFFFFF)))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(bgBrush)
            .then(
                if (showWeatherEffect) {
                    Modifier.drawBehind {
                        drawIntoCanvas { canvas ->
                            WeatherEffectPainter.draw(
                                canvas.nativeCanvas,
                                size.width,
                                size.height,
                                density,
                                weather.weatherCode,
                                effectIsDay,
                                !effectiveDarkBg,
                                ambientWash = widgetBgMode != 2
                            )
                        }
                    }
                } else Modifier
            )
            .border(1.dp, borderColor, RoundedCornerShape(28.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Hàng đầu: Âm lịch (trái) + viên nhiệt độ (phải)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (showLunarDate) {
                        Text(
                            lunarText,
                            fontSize = lunarSp,
                            fontFamily = sans,
                            fontWeight = FontWeight.Light,
                            color = accentColor,
                            maxLines = 2
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(pillBase)
                        .background(pillGradient)
                        .border(1.dp, Color(0x40FFFFFF), pillShape)
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                ) {
                    Text(tempEmoji, fontSize = dpText(22f), maxLines = 1)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        weather.currentTemp,
                        fontSize = dpText(26f),
                        fontFamily = sans,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }

            // Hàng dương lịch (trái) + địa danh (phải)
            if (showSolarDate || showLocationName) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 1.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (showSolarDate) {
                            Text(
                                solarToday,
                                fontSize = solarSp,
                                fontFamily = sans,
                                fontWeight = FontWeight.Light,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (showLocationName) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            shortLocation,
                            fontSize = solarSp,
                            fontFamily = sans,
                            fontWeight = FontWeight.Light,
                            color = primaryText,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Vùng giữa: đồng hồ (trái) + trạng thái / độ ẩm / cao-thấp (phải)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    WidgetClockText(
                        showSeconds = showSeconds,
                        isActive = isClockActive,
                        fontSize = clockSp,
                        color = primaryText
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        weather.description,
                        fontSize = dpText(12f),
                        fontFamily = sans,
                        fontWeight = FontWeight.Medium,
                        color = secondaryText,
                        textAlign = TextAlign.End,
                        maxLines = 1
                    )
                    Text(
                        "💧 ${weather.humidity} • 💨 ${weather.windSpeed}",
                        fontSize = dpText(10.5f),
                        color = secondaryText,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        "▲ ${weather.maxTemp}  ▼${weather.minTemp}",
                        fontSize = dpText(11.5f),
                        fontFamily = sans,
                        fontWeight = FontWeight.Medium,
                        color = accentColor,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Hàng dưới cùng: 7 ô dự báo + chữ ký
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                if (showSevenDayForecast) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        sevenDayChips.take(7).forEach { chip ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .clip(chipShape)
                                    .then(
                                        if (effectiveDarkBg) {
                                            Modifier
                                                .background(Color(0x18000000))
                                                .background(chipGradient)
                                                .border(1.dp, Color(0x26FFFFFF), chipShape)
                                        } else {
                                            Modifier
                                                .background(chipBg)
                                                .border(1.dp, Color.Black.copy(alpha = 0.12f), chipShape)
                                        }
                                    )
                            ) {
                                Text(
                                    chip.dayLabel,
                                    fontSize = dpText(7.5f),
                                    lineHeight = dpText(9f),
                                    fontFamily = sans,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = (0.15f).sp,
                                    color = secondaryText,
                                    maxLines = 1
                                )
                                Text(
                                    chip.icon,
                                    fontSize = dpText(12f),
                                    lineHeight = dpText(14f),
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 1.dp)
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.width(10.dp))

                if (showSignature) {
                    Text(
                        signature.ifBlank { "Gió Độc" },
                        fontSize = sigSp,
                        fontFamily = sans,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Số pop-up đang mở. Khi > 0, nền app phía sau được làm mờ (Android 12+) để pop-up kính nổi lên rõ hơn.
 * [AnimatedPopupOverlay] tự cộng / trừ; phần nội dung gốc của app đọc giá trị này ở ThoiTietAmLichApp.
 */
internal object PopupBlurState {
    var count by mutableIntStateOf(0)
}

/**
 * Khung pop-up "Liquid Glass": bo góc lớn, lớp kính bán trong suốt, vệt sáng phản chiếu ở góc trên,
 * viền sáng và bóng đổ mềm.
 *
 * Độ đục của lớp nền được giữ đủ cao (>= ~0.8) để chữ luôn đọc rõ dù nền phía sau là gì.
 */
@Composable
internal fun LiquidGlassPopupSurface(
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 32.dp,
    fillWidth: Boolean = true,
    shadowElevation: Dp = 30.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val dark = palette.isDark
    val tintTop = if (dark) Color(0xFF282C39).copy(alpha = 0.82f) else Color(0xFFFFFFFF).copy(alpha = 0.86f)
    val tintBottom = if (dark) Color(0xFF0E1017).copy(alpha = 0.92f) else Color(0xFFECF0F7).copy(alpha = 0.92f)
    val glowCorner = Color.White.copy(alpha = if (dark) 0.16f else 0.70f)
    val glowTop = Color.White.copy(alpha = if (dark) 0.10f else 0.60f)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.80f else 0.38f)
    Surface(
        shape = shape,
        color = Color.Transparent,
        contentColor = palette.popupTextPrimary,
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .shadow(shadowElevation, shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tintTop, tintBottom)))
            .background(palette.popupBrush, alpha = 0.40f)
            .drawBehind {
                // Ánh sáng loang ở góc trên bên trái
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowCorner, Color.Transparent),
                        center = Offset(size.width * 0.10f, 0f),
                        radius = size.width * 0.95f
                    )
                )
                // Vệt sáng mảnh dọc mép trên
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(glowTop, Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.20f
                    )
                )
            }
            .border(1.3.dp, palette.popupBorder, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        content()
    }
}

/**
 * Hộp thoại kiểu kính dùng thay cho AlertDialog của hệ thống (có cửa sổ riêng nên dùng được cả
 * ở nơi chưa có lớp overlay của app, ví dụ màn chặn mất mạng). Nền phía sau được làm mờ trên Android 12+.
 */
@Composable
internal fun LiquidGlassDialog(
    palette: AdaptivePalette,
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            try {
                val window = (view.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    window.setDimAmount(if (canBlur) 0.38f else 0.64f)
                    if (canBlur) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        val lp = window.attributes
                        lp.blurBehindRadius = 28
                        window.attributes = lp
                    }
                }
            } catch (_: Throwable) {
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            LiquidGlassPopupSurface(palette = palette) { content() }
        }
    }
}

/**
 * Nút CHÍNH của pop-up kính (nền màu nhấn đặc + vệt sáng kính + hiệu ứng "nhún" khi chạm).
 * Cách gọi giống Button của Material: onClick, modifier, enabled, nội dung bên trong...
 * Khác: truyền thêm [palette], [containerColor] (màu nền nút), [cornerRadius] (bo góc).
 */
@Composable
internal fun GlassPopupFilledButton(
    onClick: () -> Unit,
    palette: AdaptivePalette,
    containerColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    contentColor: Color = palette.onAccentText,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = containerColor,
        palette = palette,
        modifier = modifier.heightIn(min = 40.dp),
        style = GlassPillStyle.SOLID,
        enabled = enabled,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) { content() }
        }
    }
}

/**
 * Nút PHỤ của pop-up kính (Hủy / Đóng / Để sau...): nền kính trong mờ + viền kính giống nút
 * "Đóng" ở pop-up cảm xúc. [accentColor] chỉ dùng để pha chút màu nhấn vào lớp kính;
 * [borderColor] != null thì dùng viền màu riêng (vd. viền vàng của pop-up xăm).
 */
@Composable
internal fun GlassPopupOutlinedButton(
    onClick: () -> Unit,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    accentColor: Color = Color.Unspecified,
    contentColor: Color = palette.popupTextPrimary,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    GlassPillButton(
        onClick = onClick,
        accentColor = if (accentColor == Color.Unspecified) contentColor else accentColor,
        palette = palette,
        modifier = modifier.heightIn(min = 40.dp),
        style = GlassPillStyle.GLASS,
        enabled = enabled,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        borderColor = borderColor
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) { content() }
        }
    }
}

/** Nút bấm của pop-up kính: viên thuốc, chữ đậm. [filled] = nút chính (màu nhấn), ngược lại là nút kính phụ. */
@Composable
internal fun GlassPopupButton(
    text: String,
    onClick: () -> Unit,
    palette: AdaptivePalette,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true
) {
    if (filled) {
        GlassPopupFilledButton(
            onClick = onClick,
            palette = palette,
            containerColor = accent,
            enabled = enabled,
            cornerRadius = 24.dp,
            modifier = modifier.height(48.dp)
        ) { Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
    } else {
        GlassPopupOutlinedButton(
            onClick = onClick,
            palette = palette,
            accentColor = accent,
            enabled = enabled,
            cornerRadius = 24.dp,
            modifier = modifier.height(48.dp)
        ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
    }
}

/** Nút tăng / giảm của bộ chọn giờ (kính); giữ ngón tay thì tự lặp. */
@Composable
private fun GlassTimeStepButton(label: String, palette: AdaptivePalette, accent: Color, onStep: () -> Unit) {
    GlassPillButton(
        onClick = onStep,
        accentColor = accent,
        palette = palette,
        style = GlassPillStyle.GLASS,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(0.dp),
        labelTextStyle = false,
        repeatWhilePressed = true,
        modifier = Modifier
            .width(72.dp)
            .height(40.dp)
    ) {
        Text(label, color = palette.popupTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GlassTimeColumn(value: Int, unit: String, palette: AdaptivePalette, accent: Color, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassTimeStepButton("▲", palette, accent) { onChange(value + 1) }
        GlassPillButton(
            onClick = {},
            accentColor = accent,
            palette = palette,
            style = GlassPillStyle.SOFT,
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(0.dp),
            labelTextStyle = false,
            interactive = false,
            modifier = Modifier
                .width(86.dp)
                .height(72.dp)
        ) {
            Text(
                String.format(Locale.US, "%02d", value),
                color = palette.popupTextPrimary,
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        GlassTimeStepButton("▼", palette, accent) { onChange(value - 1) }
        Text(unit, color = palette.popupTextSecondary, fontSize = 12.sp)
    }
}

/** Nội dung pop-up chọn giờ (24 giờ), thay cho TimePickerDialog của hệ thống. */
@Composable
internal fun GlassTimePickerContent(
    palette: AdaptivePalette,
    accent: Color,
    hour: Int,
    minute: Int,
    title: String,
    onCancel: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var h by remember(hour, minute) { mutableIntStateOf(hour.coerceIn(0, 23)) }
    var m by remember(hour, minute) { mutableIntStateOf(minute.coerceIn(0, 59)) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text(
            title,
            color = palette.popupTextPrimary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTimeColumn(h, "giờ", palette, accent) { h = (it + 24) % 24 }
            Text(":", color = palette.popupTextPrimary, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
            GlassTimeColumn(m, "phút", palette, accent) { m = (it + 60) % 60 }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassPillButton(
                onClick = onCancel,
                accentColor = accent,
                palette = palette,
                style = GlassPillStyle.GLASS,
                cornerRadius = 50.dp,
                labelTextStyle = false,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            GlassPillButton(
                onClick = { onConfirm(h, m) },
                accentColor = accent,
                palette = palette,
                style = GlassPillStyle.SOLID,
                cornerRadius = 50.dp,
                labelTextStyle = false,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Ok", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
internal fun AnimatedPopupOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    dismissOnBackdropClick: Boolean = false,
    /** Việc làm khi bấm / vuốt Back của hệ thống. Mặc định = [onDismiss]; pop-up đang hiện luôn "nuốt" Back để không thoát app. */
    onBack: (() -> Unit)? = null,
    /** Đặt false nếu nơi gọi đã tự có BackHandler riêng (ví dụ trình soạn nhật kí). */
    handleBack: Boolean = true,
    content: @Composable () -> Unit
) {
    // Chỉ đăng ký khi pop-up đang hiện -> pop-up mở sau cùng sẽ nhận Back trước (xếp chồng đúng thứ tự)
    if (visible && handleBack) {
        BackHandler { (onBack ?: onDismiss).invoke() }
    }
    // Báo cho màn hình gốc biết đang có pop-up để làm mờ nền
    DisposableEffect(visible) {
        if (visible) {
            PopupBlurState.count++
            onDispose { PopupBlurState.count-- }
        } else {
            onDispose { }
        }
    }
    // Không làm mờ được (Android < 12) thì tối nền hơn một chút để pop-up vẫn nổi bật
    val scrimTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.40f else 0.62f
    val scrimBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.58f else 0.74f
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = scrimTop), Color.Black.copy(alpha = scrimBottom))
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (dismissOnBackdropClick) {
                        onDismiss()
                    }
                }
                .padding(horizontal = 24.dp)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.80f,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { fullHeight -> fullHeight / 5 } + fadeIn(
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                ),
                exit = scaleOut(
                    targetScale = 0.80f,
                    animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
                ) + slideOutVertically(
                    animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
                ) { fullHeight -> fullHeight / 5 } + fadeOut(
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ThoiTietAmLichApp() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseDensity = LocalDensity.current
    val lockedFontScaleDensity = remember(baseDensity) {
        Density(density = baseDensity.density, fontScale = 1f)
    }

    val nowCal = remember { trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")) }
    val currentSolarYear = remember { nowCal.get(Calendar.YEAR) }
    val allDefaultHolidayIds = remember {
        BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS.map { it.id }.toSet()
    }

    var isOptimizingBattery by remember { mutableStateOf(false) }
    var optimizationStepText by remember { mutableStateOf("Đang chuẩn bị tối ưu hóa...") }
    var optimizationProgress by remember { mutableFloatStateOf(0f) }

    var isSearchingFood by remember { mutableStateOf(false) }
    var pendingFoodResult by remember { mutableStateOf<FoodChoiceResult?>(null) }
    var foodResultPopup by remember { mutableStateOf<FoodChoiceResult?>(null) }

    var isRollingLucky by remember { mutableStateOf(false) }
    var rollingPreviewNumber by remember { mutableStateOf("01") }
    var luckyResultPopup by remember { mutableStateOf<DailyLuckyData?>(null) }
    var showLuckyDisclaimerPopup by remember { mutableStateOf(false) }

    var goodBadAdvicePopup by remember { mutableStateOf<GoodBadDayAdvice?>(null) }
    var showGoodBadDisclaimerPopup by remember { mutableStateOf(false) }

    var lunarCustomEvents by remember { mutableStateOf(AppPrefs.getLunarCustomEvents(context)) }
    var customLunarEventTitleInput by remember { mutableStateOf("") }
    var customLunarEventDayInput by remember { mutableStateOf("") }
    var customLunarEventMonthInput by remember { mutableStateOf("") }
    var customLunarEventLeap by remember { mutableStateOf(false) }
    var customLunarEventError by remember { mutableStateOf<String?>(null) }
    var showContactPopup by remember { mutableStateOf(false) }
    var showDonateQrPopup by remember { mutableStateOf(false) }
    var showDownloadPopup by remember { mutableStateOf(false) }
    var showGreetingPopup by remember { mutableStateOf(false) }
    var greetingPopupText by remember { mutableStateOf("") }

    var isTossingCoin by remember { mutableStateOf(false) }
    var coinOutcomePopup by remember { mutableStateOf<CoinTossOutcome?>(null) }

    // Lắc lì xì: chỉ có mặt mùng 1..5 Tết. Stage: 0 = đóng, 1 = chờ lắc, 2 = đang mở bao, 3 = kết quả
    var liXiSeason by remember { mutableStateOf(isLiXiSeasonNow()) }
    var liXiStage by remember { mutableIntStateOf(0) }
    var liXiResult by remember { mutableStateOf<LiXiResult?>(null) }
    fun startLiXiShake() {
        if (liXiStage == 1) liXiStage = 2
    }

    // Rút xăm đầu năm (cùng mùa với lì xì). Stage: 0 = đóng, 1 = chờ lắc, 2 = đang xóc ống xăm, 3 = kết quả
    var xamStage by remember { mutableIntStateOf(0) }
    var xamResult by remember { mutableStateOf<XamResult?>(null) }
    var isSavingXam by remember { mutableStateOf(false) }
    fun startXamShake() {
        if (xamStage == 1) xamStage = 2
    }

    var dailyMoodState by remember { mutableStateOf(DailyMoodHelper.loadOrResetToday(context)) }
    var showMoodPickerPopup by remember { mutableStateOf(false) }
    var moodConfirmedPopup by remember { mutableStateOf<DailyMoodType?>(null) }
    var moodConfirmedPreviousLabel by remember { mutableStateOf<String?>(null) }
    // 0 = đóng, 1 = nhật ký theo giờ, 2 = biểu đồ tâm trạng, 3 = đánh giá cảm xúc theo tháng
    var moodJournalScreen by remember { mutableIntStateOf(0) }

    // ----- Điểm danh & sưu tập huy hiệu -----
    var showCheckInPopup by remember { mutableStateOf(false) }
    var showResetStreakConfirm by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var checkInReloadSignal by remember { mutableIntStateOf(0) }
    // Nhắc điểm danh mỗi ngày (mặc định 20:00)
    var reminderEnabled by remember { mutableStateOf(CheckInReminder.isEnabled(context)) }
    var reminderHour by remember { mutableIntStateOf(CheckInReminder.hour(context)) }
    var reminderMinute by remember { mutableIntStateOf(CheckInReminder.minute(context)) }
    var badgeUnlockQueue by remember { mutableStateOf<List<BadgeDef>>(emptyList()) }
    fun recordBadgeProgress(track: BadgeTrack, announceCheckIn: Boolean = false) {
        val result = BadgeHelper.record(appContext, track)
        if (result.unlocked.isNotEmpty()) {
            badgeUnlockQueue = badgeUnlockQueue + result.unlocked
        }
        if (announceCheckIn && result.firstToday) {
            Toast.makeText(
                appContext,
                "📅 Đã tự động điểm danh hôm nay • chuỗi ${result.streak} ngày",
                Toast.LENGTH_SHORT
            ).show()
        }
        // Mở app đúng Mùng 1 Tết Âm lịch -> ghi nhận huy hiệu Mùng 1 Tết (mỗi năm chỉ tính 1 lần)
        if (track == BadgeTrack.CHECKIN && BadgeHelper.isTetDay()) {
            recordBadgeProgress(BadgeTrack.TET)
        }
    }

    var appThemeMode by remember { mutableIntStateOf(AppPrefs.getAppThemeMode(context)) }
    var cardBounceEnabled by remember { mutableStateOf(AppPrefs.isCardBounceEnabled(context)) }
    var topWeatherBgEnabled by remember {
        mutableStateOf(context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE).getBoolean("top_weather_bg", false))
    }
    // Mức hiệu ứng thời tiết nền: false = Thường (như cũ), true = HD (lấp lánh, rực rỡ hơn)
    var topWeatherFxHd by remember {
        mutableStateOf(context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE).getBoolean("top_weather_fx_hd", false))
    }

    var bgMusicEnabled by remember { mutableStateOf(AppPrefs.isBgMusicEnabled(context)) }
    var bgMusicVolume by remember {
        mutableFloatStateOf(
            try {
                AppPrefs.getBgMusicVolume(context)
            } catch (_: Exception) {
                DEFAULT_BG_MUSIC_VOLUME
            }
        )
    }
    var isAppResumed by remember { mutableStateOf(false) }
    // Đang ở màn hình viết nhật kí: nhạc nền tạm dừng, thoát ra trang chọn thẻ thì phát tiếp
    var isDiaryEditing by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun releaseBgMusicPlayer() {
        val current = mediaPlayer
        mediaPlayer = null
        if (current != null) {
            try {
                if (current.isPlaying) {
                    current.stop()
                }
                current.release()
            } catch (_: Exception) {
            }
        }
    }

    fun getOrCreateBgMusicPlayer(): MediaPlayer? {
        mediaPlayer?.let { return it }
        return try {
            MediaPlayer.create(appContext, R.raw.app_bg_music)?.apply {
                isLooping = true
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                mediaPlayer = this
            }
        } catch (_: Exception) {
            null
        }
    }

    fun applyBgMusicState() {
        val clampedVol = bgMusicVolume.coerceIn(0f, 1f)
        if (!bgMusicEnabled) {
            mediaPlayer?.let { mp ->
                try {
                    if (mp.isPlaying) {
                        mp.pause()
                    }
                } catch (_: IllegalStateException) {
                }
            }
            return
        }

        val mp = getOrCreateBgMusicPlayer() ?: return
        try {
            mp.setVolume(clampedVol, clampedVol)
            if (isAppResumed && !isDiaryEditing) {
                if (!mp.isPlaying) {
                    mp.start()
                }
            } else {
                if (mp.isPlaying) {
                    mp.pause()
                }
            }
        } catch (_: IllegalStateException) {
        }
    }

    var widgetBgMode by remember { mutableIntStateOf(AppPrefs.getWidgetBgMode(context)) }
    var accentColorInt by remember { mutableIntStateOf(AppPrefs.getAccentColor(context)) }
    var showSeconds by remember { mutableStateOf(AppPrefs.isShowSeconds(context)) }
    var showSecondsWarningPopup by remember { mutableStateOf(false) }
    var pendingBatteryWarningTarget by remember { mutableStateOf<BatteryWarningTarget?>(null) }
    var showWeatherEffect by remember { mutableStateOf(AppPrefs.isShowWeatherEffect(context)) }
    var showLunarDate by remember { mutableStateOf(AppPrefs.isShowLunarDate(context)) }
    var showSolarDate by remember { mutableStateOf(AppPrefs.isShowSolarDate(context)) }
    var showLocationName by remember { mutableStateOf(AppPrefs.isShowLocationName(context)) }
    var showSevenDayForecast by remember { mutableStateOf(AppPrefs.isShowSevenDayForecast(context)) }
    var showSignature by remember { mutableStateOf(AppPrefs.isShowSignature(context)) }
    var selectedWidgetStyleName by rememberSaveable { mutableStateOf(WidgetStyle.GLASS.name) }
    // Lựa chọn Nền / Trong suốt của từng kiểu widget cố định (Tối giản, Âm lịch...)
    val fixedBgTransparent = remember {
        mutableStateMapOf<WidgetStyle, Boolean>().apply {
            WidgetStyle.values().forEach { put(it, WidgetBgPrefs.isTransparent(context, it)) }
        }
    }
    // Công tắc "Chữ tối" của từng kiểu widget cố định (chỉ có tác dụng khi Trong suốt)
    val fixedDarkText = remember {
        mutableStateMapOf<WidgetStyle, Boolean>().apply {
            WidgetStyle.values().forEach { put(it, WidgetBgPrefs.isDarkText(context, it)) }
        }
    }
    val widgetStyle = WidgetStyles.fromName(selectedWidgetStyleName)
    var signature by remember { mutableStateOf(AppPrefs.getSignature(context)) }

    var clockScale by remember { mutableIntStateOf(AppPrefs.getClockScale(context)) }
    var lunarScale by remember { mutableIntStateOf(AppPrefs.getLunarScale(context)) }
    var solarScale by remember {
        val saved = AppPrefs.getSolarScale(context)
        val capped = saved.coerceIn(1, SOLAR_SIG_SCALE_MAX)
        if (capped != saved) AppPrefs.setSolarScale(context, capped)
        mutableIntStateOf(capped)
    }
    var sigScale by remember {
        val saved = AppPrefs.getSigScale(context)
        val capped = saved.coerceIn(1, SOLAR_SIG_SCALE_MAX)
        if (capped != saved) AppPrefs.setSigScale(context, capped)
        mutableIntStateOf(capped)
    }

    var autoLocation by remember { mutableStateOf(AppPrefs.isAutoLocation(context)) }
    var autoGpsOnOpen by remember { mutableStateOf(AppPrefs.isAutoGpsOnOpen(context)) }
    var weather by remember { mutableStateOf(AppPrefs.getWeather(context)) }
    var isSyncing by remember { mutableStateOf(false) }

    var locationQuery by remember { mutableStateOf("") }
    var isSearchingLocation by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<WeatherService.SearchLocationResult>>(emptyList()) }
    var locationSearchMsg by remember { mutableStateOf<String?>(null) }

    var lookupDayInput by remember { mutableStateOf("") }
    var lookupMonthInput by remember { mutableStateOf("") }
    var lookupYearInput by remember { mutableStateOf("") }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var lunarHistory by remember { mutableStateOf(AppPrefs.getLunarHistory(context)) }
    var lunarResultPopup by remember { mutableStateOf<LunarResultPopupData?>(null) }
    var showHistoryClearedPopup by remember { mutableStateOf(false) }

    val lunarInsight = remember(context) { BirthdayHelper.getLunarUsefulInsightForToday(context) }
    var dailyNotifyEnabled by remember { mutableStateOf(AppPrefs.isLunarUsefulNotifyEnabled(context)) }

    var ageDayInput by remember { mutableStateOf("") }
    var ageMonthInput by remember { mutableStateOf("") }
    var ageYearInput by remember { mutableStateOf("") }
    var ageError by remember { mutableStateOf<String?>(null) }
    var ageHistory by remember { mutableStateOf(AppPrefs.getAgeHistory(context)) }
    var ageResultPopup by remember { mutableStateOf<AgeResultPopupData?>(null) }
    var showAgeHistoryClearedPopup by remember { mutableStateOf(false) }

    var todoTasks by remember { mutableStateOf(TodoHelper.ensureCurrentDayOrReset(context)) }
    var todoHourInput by remember { mutableStateOf("") }
    var todoMinuteInput by remember { mutableStateOf("") }
    var todoTitleInput by remember { mutableStateOf("") }
    var todoError by remember { mutableStateOf<String?>(null) }
    var activeTodoPopup by remember { mutableStateOf<TodoTaskItem?>(null) }

    var birthdays by remember { mutableStateOf(AppPrefs.getBirthdays(context)) }
    // Huy hiệu "Quan tâm người khác": đủ mốc -> trao, xóa bớt sinh nhật làm hụt mốc -> thu hồi
    LaunchedEffect(birthdays.size) {
        val newly = BadgeHelper.syncCareBadges(appContext, birthdays.size)
        if (newly.isNotEmpty()) badgeUnlockQueue = badgeUnlockQueue + newly
        checkInReloadSignal++
    }
    var bdayNameInput by remember { mutableStateOf("") }
    var bdayDayInput by remember { mutableStateOf("") }
    var bdayMonthInput by remember { mutableStateOf("") }
    var bdayError by remember { mutableStateOf<String?>(null) }

    var holidayReminderEnabled by remember { mutableStateOf(AppPrefs.isHolidayReminderEnabled(context)) }
    var enabledHolidayIds by remember {
        mutableStateOf(AppPrefs.getEnabledHolidayIds(context) ?: allDefaultHolidayIds)
    }
    var activeHolidayAlerts by remember {
        mutableStateOf(BirthdayHelper.getActiveHolidaysForToday(context))
    }
    var showHolidayPopup by remember { mutableStateOf(false) }

    var ramMung1ReminderEnabled by remember { mutableStateOf(AppPrefs.isRamMung1ReminderEnabled(context)) }
    var activeRamMung1Alerts by remember {
        mutableStateOf(BirthdayHelper.getActiveRamMung1AlertsForToday(context))
    }
    var showRamMung1Popup by remember { mutableStateOf(false) }

    var weatherAlertEnabled by remember { mutableStateOf(AppPrefs.isWeatherAlertEnabled(context)) }
    var activeWeatherAlerts by remember {
        mutableStateOf(WeatherAlertHelper.getAlertsForToday(context))
    }
    var showWeatherAlertPopup by remember { mutableStateOf(false) }

    var showShareCardPopup by remember { mutableStateOf(false) }
    var shareCardSpec by remember { mutableStateOf<ShareCardSpec?>(null) }
    var shareCardBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var isSavingShareCard by remember { mutableStateOf(false) }
    var isSharingCard by remember { mutableStateOf(false) }
    var shareCardPhoto by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var shareCardPhotoOriginal by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var cropSourceBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var shareCardCustomGreeting by remember { mutableStateOf<String?>(null) }
    var showGreetingInput by remember { mutableStateOf(false) }

    // ----- Sao lưu & chuyển máy -----
    var backupBusy by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<BackupHelper.ParsedBackup?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    var feedbackCategory by remember { mutableStateOf(FeedbackCategory.BUG) }
    var feedbackMessageInput by remember { mutableStateOf("") }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    var expandedSection by remember { mutableStateOf<ExpandableSection?>(null) }
    fun toggleSection(section: ExpandableSection) {
        expandedSection = if (expandedSection == section) null else section
    }

    var selectedMainTab by rememberSaveable { mutableStateOf(MainTab.WEATHER) }
    val mainListState = rememberLazyListState()

    // ----- Hiệu ứng chuyển tab -----
    // selectedMainTab: tab đang được chọn trên thanh tab (đổi ngay khi bấm).
    // contentTab: tab đang hiển thị nội dung. Khi đổi tab: nội dung cũ trượt ra + mờ dần,
    // sau đó đổi sang nội dung mới rồi trượt vào theo đúng hướng của tab (trái <-> phải).
    var contentTab by remember { mutableStateOf(selectedMainTab) }
    val tabTransition = remember { Animatable(1f) } // 1 = nội dung hiện đầy đủ, 0 = ẩn hoàn toàn
    var tabSlideDir by remember { mutableIntStateOf(1) } // 1: sang tab bên phải, -1: sang tab bên trái
    var tabExiting by remember { mutableStateOf(false) }
    LaunchedEffect(selectedMainTab) {
        if (contentTab == selectedMainTab) {
            // Người dùng quay lại đúng tab đang hiển thị (ví dụ kéo thanh tab qua lại): trả nội dung về chỗ cũ
            if (tabTransition.value < 1f) tabTransition.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        tabSlideDir = if (selectedMainTab.ordinal > contentTab.ordinal) 1 else -1
        tabExiting = true
        tabTransition.animateTo(0f, tween(100, easing = FastOutLinearInEasing))
        contentTab = selectedMainTab
        tabExiting = false
        tabTransition.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }

    // ----- Nhật kí -----
    val diaryState = rememberDiaryUiState()
    // Viết nhật kí đạt mốc -> xếp hàng pop-up nhận huy hiệu
    LaunchedEffect(diaryState) {
        diaryState.onBadgesUnlocked = { list -> badgeUnlockQueue = badgeUnlockQueue + list }
    }
    // Mở mục Số may mắn (đã quay hoặc xem lại số hôm nay) -> ghi nhận chuỗi Thần số may mắn
    LaunchedEffect(luckyResultPopup) {
        if (luckyResultPopup != null) recordBadgeProgress(BadgeTrack.LUCKY)
    }

    // ----- Tự động cập nhật từ GitHub Releases -----
    // updateInfo != null -> pop-up hiện. stage: 0 = hỏi, 1 = đang tải, 2 = đã tải xong, 3 = lỗi
    var updateInfo by remember { mutableStateOf<UpdateHelper.UpdateInfo?>(null) }
    var updateStage by remember { mutableIntStateOf(0) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateFile by remember { mutableStateOf<java.io.File?>(null) }
    var updateNeedPermission by remember { mutableStateOf(false) }
    var updateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val updateScope = rememberCoroutineScope()
    // Kiểm tra cập nhật thủ công (nút Tải xuống): 0 = đang kiểm tra, 1 = đã mới nhất, 2 = lỗi
    var manualCheckStage by remember { mutableIntStateOf(0) }
    var manualCheckTick by remember { mutableIntStateOf(0) }
    var manualCheckNotes by remember { mutableStateOf("") }
    var showChangelogPopup by remember { mutableStateOf(false) }

    fun attemptInstallUpdate() {
        val f = updateFile ?: return
        if (!UpdateHelper.canInstall(appContext)) {
            updateNeedPermission = true
            UpdateHelper.openInstallPermissionSettings(appContext)
            return
        }
        updateNeedPermission = false
        if (!UpdateHelper.installApk(appContext, f)) {
            Toast.makeText(appContext, "Không mở được trình cài đặt", Toast.LENGTH_SHORT).show()
        }
    }

    fun startUpdateDownload() {
        val info = updateInfo ?: return
        updateStage = 1
        updateProgress = 0f
        updateJob = updateScope.launch {
            val f = UpdateHelper.download(appContext, info) { updateProgress = it }
            if (f == null) {
                updateStage = 3
            } else {
                updateFile = f
                updateStage = 2
                attemptInstallUpdate()
            }
        }
    }

    // Mỗi ngày lần đầu mở app: kiểm tra bản mới (chỉ tính là đã kiểm tra khi hỏi GitHub thành công)
    LaunchedEffect(Unit) {
        if (!UpdateHelper.shouldCheckToday(appContext)) return@LaunchedEffect
        delay(3000L)
        val info = (UpdateHelper.checkLatest(appContext) as? UpdateHelper.UpdateCheck.Available)?.info
        if (info != null) {
            updateStage = 0
            updateInfo = info
        }
    }
    LaunchedEffect(contentTab) {
        // Rời tab Nhật kí thì khóa lại (nếu đã đặt mã PIN) và đóng ô tìm kiếm
        if (contentTab != MainTab.JOURNAL) diaryState.onLeaveTab()
    }
    LaunchedEffect(isAppResumed) { diaryState.onAppResumedChanged(isAppResumed) }
    // Mở / đóng màn hình viết nhật kí -> tạm dừng / phát lại nhạc nền (nếu đang bật)
    LaunchedEffect(diaryState.editor != null) { isDiaryEditing = diaryState.editor != null }
    val focusManager = LocalFocusManager.current
    var showFeatureSearch by remember { mutableStateOf(false) }
    var featureSearchQuery by remember { mutableStateOf("") }

    // Back của hệ thống ở màn hình chính (đăng ký sớm nên có độ ưu tiên thấp nhất: pop-up / trình soạn mở sau sẽ nhận Back trước).
    // Thứ tự: đóng ô tìm kiếm -> thu gọn thẻ đang mở -> về tab Trang chủ. Chỉ khi ở Trang chủ và không mở gì nữa thì Back mới thoát app.
    BackHandler(
        enabled = showFeatureSearch || diaryState.searchOpen || expandedSection != null ||
            selectedMainTab != MainTab.WEATHER
    ) {
        when {
            showFeatureSearch -> {
                focusManager.clearFocus()
                showFeatureSearch = false
                featureSearchQuery = ""
            }
            diaryState.searchOpen -> {
                focusManager.clearFocus()
                diaryState.searchOpen = false
            }
            expandedSection != null -> expandedSection = null
            else -> selectedMainTab = MainTab.WEATHER
        }
    }
    var searchCardBounds by remember { mutableStateOf(Rect.Zero) }
    var searchButtonBounds by remember { mutableStateOf(Rect.Zero) }
    var pendingSearchTarget by remember { mutableStateOf<FeatureSearchTarget?>(null) }
    var pendingQuickToolAction by remember { mutableStateOf<QuickToolAction?>(null) }

    val featureSearchResults = remember(featureSearchQuery, liXiSeason) {
        if (featureSearchQuery.isBlank()) emptyList() else searchFeatures(featureSearchQuery, liXiSeason)
    }

    fun navigateToFeature(target: FeatureSearchTarget) {
        focusManager.clearFocus()
        showFeatureSearch = false
        featureSearchQuery = ""
        val toolAction = target.action
        if (toolAction != null) {
            // Tính năng dạng nút trong menu ba gạch: chạy luôn như khi bấm nút
            pendingQuickToolAction = toolAction
        } else {
            pendingSearchTarget = target
        }
    }

    fun performFeatureSearch() {
        val results = searchFeatures(featureSearchQuery, liXiSeason)
        when {
            results.isEmpty() ->
                Toast.makeText(context, "Không có tính năng cần tìm", Toast.LENGTH_SHORT).show()
            results.size == 1 -> navigateToFeature(results.first())
            else -> focusManager.clearFocus()
        }
    }

    LaunchedEffect(contentTab) {
        if (pendingSearchTarget == null) {
            expandedSection = null
            mainListState.scrollToItem(0)
        }
    }
    LaunchedEffect(pendingSearchTarget) {
        val t = pendingSearchTarget ?: return@LaunchedEffect
        selectedMainTab = t.tab
        delay(140)
        expandedSection = t.section
        if (t.section == ExpandableSection.TUVI_CANCHI) recordBadgeProgress(BadgeTrack.TUVI)
        delay(160)
        val idx = (MAIN_TAB_ITEM_KEYS[t.tab]?.indexOf(t.itemKey) ?: 0).coerceAtLeast(0)
        mainListState.animateScrollToItem(idx)
        pendingSearchTarget = null
    }

    // Khi mở một thẻ: nếu phần nội dung sổ xuống bị thanh tab dưới che khuất thì tự cuộn lên vừa đủ.
    // Thẻ có nội dung quá dài (không vừa màn hình) thì bỏ qua, để người dùng tự kéo.
    LaunchedEffect(expandedSection) {
        val section = expandedSection ?: return@LaunchedEffect
        if (pendingSearchTarget != null) return@LaunchedEffect
        val itemKey = FEATURE_SEARCH_TARGETS.firstOrNull { it.section == section }?.itemKey
            ?: return@LaunchedEffect

        // Chờ hiệu ứng sổ xuống kết thúc (kích thước thẻ ổn định) rồi mới đo
        var lastSize = -1
        var stableCount = 0
        var tries = 0
        while (tries < 20 && stableCount < 2) {
            delay(40)
            val size = mainListState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == itemKey }?.size ?: -1
            if (size > 0 && size == lastSize) stableCount++ else stableCount = 0
            lastSize = size
            tries++
        }

        val layout = mainListState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return@LaunchedEffect
        val visibleTop = layout.viewportStartOffset + layout.beforeContentPadding
        val visibleBottom = layout.viewportEndOffset - layout.afterContentPadding
        if (item.size > visibleBottom - visibleTop) return@LaunchedEffect // quá dài: thôi

        val overflow = item.offset + item.size - visibleBottom
        if (overflow > 0) {
            mainListState.animateScrollBy(overflow.toFloat())
        }
    }

    val lookupSectionBringIntoView = remember { BringIntoViewRequester() }
    val ageSectionBringIntoView = remember { BringIntoViewRequester() }
    val todoSectionBringIntoView = remember { BringIntoViewRequester() }
    val bdaySectionBringIntoView = remember { BringIntoViewRequester() }
    val feedbackSectionBringIntoView = remember { BringIntoViewRequester() }

    val todayBirthdays = remember(birthdays) { BirthdayHelper.getTodayBirthdays(context) }
    var showBirthdayPopup by remember { mutableStateOf(false) }
    // Pop-up sinh nhật admin Mr.Wind: RIÊNG, tách khỏi pop-up sinh nhật người thân
    var showAdminPopup by remember { mutableStateOf(false) }
    // Thẻ chúc mừng sinh nhật (tạo để lưu rồi gửi)
    var bdayCardName by remember { mutableStateOf<String?>(null) }
    var bdayCardDate by remember { mutableStateOf("") }
    var bdayCardWish by remember { mutableStateOf("") }
    var bdayCardSeed by remember { mutableIntStateOf(0) }
    var bdayCardBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var showBdayWishInput by remember { mutableStateOf(false) }
    var isSavingBdayCard by remember { mutableStateOf(false) }
    var showMonthDetail by remember { mutableStateOf(false) }
    var monthDetailDate by remember { mutableStateOf(McDate.today()) }
    var showAddManualEvent by remember { mutableStateOf(false) }
    var manualEventRefresh by remember { mutableStateOf(0) }
    var showCalendarSync by remember { mutableStateOf(false) }
    var calendarSyncRefresh by remember { mutableStateOf(0) }
    var manualEventInitialMillis by remember { mutableStateOf(TrueTime.now()) }

    fun refreshTodosAndCheckDueTasks() {
        val currentList = TodoHelper.ensureCurrentDayOrReset(context)
        val c = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val curH = c.get(Calendar.HOUR_OF_DAY)
        val curM = c.get(Calendar.MINUTE)

        val pendingId = TodoHelper.getPendingPopupTaskId(context)
        val fromReceiver = pendingId?.let { id -> currentList.find { it.id == id } }
        val dueNow = currentList.firstOrNull { task ->
            !task.triggeredToday && !task.isDone &&
                (task.hour < curH || (task.hour == curH && task.minute <= curM))
        }

        val popupTarget = fromReceiver ?: dueNow
        if (popupTarget != null && activeTodoPopup?.id != popupTarget.id) {
            val marked = currentList.map {
                if (it.id == popupTarget.id) it.copy(triggeredToday = true) else it
            }
            TodoHelper.saveTasks(context, marked, commitNow = true)
            TodoHelper.setPendingPopupTaskId(context, null, commitNow = true)
            todoTasks = marked
            activeTodoPopup = popupTarget.copy(triggeredToday = true)
        } else if (currentList != todoTasks) {
            todoTasks = currentList
        }
    }

    fun startFoodRandomizer() {
        if (isSearchingFood) return
        val pickedFood = FOOD_AND_DRINK_OPTIONS[Random.nextInt(FOOD_AND_DRINK_OPTIONS.size)]
        val pickedWish = FOOD_ENJOYMENT_WISHES[Random.nextInt(FOOD_ENJOYMENT_WISHES.size)]
        pendingFoodResult = FoodChoiceResult(itemName = pickedFood, wishText = pickedWish)
        foodResultPopup = null
        isSearchingFood = true
    }

    LaunchedEffect(isSearchingFood) {
        if (!isSearchingFood) return@LaunchedEffect
        val durationMs = (2000L..4000L).random()
        delay(durationMs)
        val result = pendingFoodResult
        isSearchingFood = false
        if (result != null) {
            foodResultPopup = result
            recordBadgeProgress(BadgeTrack.FOOD)
        }
    }

    // Nút Tải xuống = kiểm tra cập nhật thủ công: có bản mới thì mở pop-up cập nhật, không thì báo đã mới nhất
    LaunchedEffect(showDownloadPopup, manualCheckTick) {
        if (!showDownloadPopup) return@LaunchedEffect
        manualCheckStage = 0
        val startMs = System.currentTimeMillis()
        val result = UpdateHelper.checkLatest(appContext)
        val wait = 1500L - (System.currentTimeMillis() - startMs)
        if (wait > 0L) delay(wait) // để hiệu ứng "đang kiểm tra" kịp hiện
        when (result) {
            is UpdateHelper.UpdateCheck.Available -> {
                showDownloadPopup = false
                updateStage = 0
                updateProgress = 0f
                updateInfo = result.info
            }
            is UpdateHelper.UpdateCheck.UpToDate -> {
                manualCheckNotes = result.notes
                manualCheckStage = 1
            }
            UpdateHelper.UpdateCheck.Failed -> manualCheckStage = 2
        }
    }

    LaunchedEffect(isTossingCoin) {
        if (!isTossingCoin) return@LaunchedEffect
        delay((2000L..3000L).random())
        val isYes = Random.nextBoolean()
        isTossingCoin = false
        coinOutcomePopup = if (isYes) {
            CoinTossOutcome(
                isYes = true,
                faceLabel = "Có",
                message = "Ý trời rồi, bạn nên làm việc này thôi"
            )
        } else {
            CoinTossOutcome(
                isYes = false,
                faceLabel = "Không",
                message = "Thôi dẹp đi, hôm khác rồi hẵn làm"
            )
        }
    }

    // Lắc lì xì: sau 1.5 - 2.5 giây mở bao, bốc ngẫu nhiên số tiền và lời chúc
    LaunchedEffect(liXiStage) {
        if (liXiStage != 2) return@LaunchedEffect
        delay((1500L..2500L).random())
        liXiResult = LiXiResult(
            amount = pickLiXiAmount(),
            wish = LIXI_WISHES[Random.nextInt(LIXI_WISHES.size)]
        )
        liXiStage = 3
    }

    // Rút xăm: sau 1.5 - 2.5 giây xóc ống xăm, rút ngẫu nhiên một quẻ
    LaunchedEffect(xamStage) {
        if (xamStage != 2) return@LaunchedEffect
        delay((1500L..2500L).random())
        xamResult = drawXam()
        xamStage = 3
    }

    // Cảm biến gia tốc: chỉ bật khi pop-up lì xì hoặc rút xăm đang chờ lắc và app đang mở
    val liXiListening = (liXiStage == 1 || xamStage == 1) && isAppResumed
    DisposableEffect(liXiListening) {
        if (!liXiListening) return@DisposableEffect onDispose { }
        val sm = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) return@DisposableEffect onDispose { }
        var lastShakeMs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                val gz = event.values[2] / SensorManager.GRAVITY_EARTH
                val gForce = sqrt(gx * gx + gy * gy + gz * gz)
                if (gForce > LIXI_SHAKE_THRESHOLD_G) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs > 1200L) {
                        lastShakeMs = now
                        startLiXiShake()
                        startXamShake()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    LaunchedEffect(moodConfirmedPopup) {
        if (moodConfirmedPopup == null) return@LaunchedEffect
        delay(2000L)
        moodConfirmedPopup = null
    }

    LaunchedEffect(isRollingLucky) {
        if (!isRollingLucky) return@LaunchedEffect
        val durationMs = (2000L..4000L).random()
        val stepMs = 90L
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < durationMs) {
            rollingPreviewNumber = Random.nextInt(1, 100).toString().padStart(2, '0')
            delay(stepMs)
        }
        val todayLucky = DailyLuckyHelper.getOrCreateTodayLucky(appContext)
        isRollingLucky = false
        luckyResultPopup = todayLucky
    }

    LaunchedEffect(isOptimizingBattery) {
        if (!isOptimizingBattery) return@LaunchedEffect

        optimizationProgress = 0.20f
        optimizationStepText = "Đang rà soát & đồng bộ báo thức việc cần làm..."
        val syncedTasks = TodoHelper.ensureCurrentDayOrReset(appContext)
        TodoHelper.scheduleAllTodayAlarms(appContext, syncedTasks)
        todoTasks = syncedTasks
        delay(500L)

        optimizationProgress = 0.62f
        optimizationStepText = "Đang kiểm tra nhắc nhở ngày mới & lịch âm..."
        BirthdayHelper.runDailyBackgroundReminders(appContext)
        delay(500L)

        optimizationProgress = 0.92f
        optimizationStepText = "Đang đồng bộ trạng thái Widget..."
        WeatherLunarWidget.updateAllWidgets(appContext)
        delay(450L)

        optimizationProgress = 1.0f
        isOptimizingBattery = false
        if (isAppResumed) {
            Toast.makeText(
                appContext,
                "Đã tối ưu hóa pin và ứng dụng",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    applyBgMusicState()
                    TodoHelper.ensureChannel(context)
                    recordBadgeProgress(BadgeTrack.CHECKIN, announceCheckIn = true)
                    if (BadgeHelper.isEarlyNow()) recordBadgeProgress(BadgeTrack.EARLY)
                    dailyMoodState = DailyMoodHelper.loadOrResetToday(context)
                    liXiSeason = isLiXiSeasonNow()
                    refreshTodosAndCheckDueTasks()
                    BirthdayHelper.runDailyBackgroundReminders(context)
                    if (BirthdayHelper.shouldShowBirthdayPopupToday(context) &&
                        !isPopupAckedToday(context, "birthday")
                    ) {
                        showBirthdayPopup = true
                    }
                    if (BirthdayHelper.shouldShowAdminPopupToday(context) &&
                        !isPopupAckedToday(context, "admin")
                    ) {
                        showAdminPopup = true
                    }
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    isAppResumed = false
                    applyBgMusicState()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(bgMusicEnabled, bgMusicVolume, isAppResumed, isDiaryEditing) {
        applyBgMusicState()
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseBgMusicPlayer()
        }
    }

    val hasBlockingPopup = remember(
        isOptimizingBattery,
        isSearchingFood,
        foodResultPopup,
        isRollingLucky,
        luckyResultPopup,
        showLuckyDisclaimerPopup,
        goodBadAdvicePopup,
        showGoodBadDisclaimerPopup,
        showContactPopup,
        showDownloadPopup,
        updateInfo,
        showGreetingPopup,
        isTossingCoin,
        coinOutcomePopup,
        liXiStage,
        xamStage,
        showMoodPickerPopup,
        moodConfirmedPopup,
        moodJournalScreen,
        showHolidayPopup,
        activeHolidayAlerts,
        showRamMung1Popup,
        activeRamMung1Alerts,
        showWeatherAlertPopup,
        activeWeatherAlerts,
        showShareCardPopup,
        cropSourceBitmap,
        showGreetingInput,
        showRestoreConfirm,
        activeTodoPopup,
        ageResultPopup,
        showAgeHistoryClearedPopup,
        lunarResultPopup,
        showHistoryClearedPopup,
        showSecondsWarningPopup,
        pendingBatteryWarningTarget,
        showBirthdayPopup,
        todayBirthdays,
        showAdminPopup,
        showMonthDetail,
        showCalendarSync,
        showCheckInPopup,
        badgeUnlockQueue,
        bdayCardName,
        showBdayWishInput
    ) {
        isOptimizingBattery ||
            isSearchingFood ||
            foodResultPopup != null ||
            isRollingLucky ||
            luckyResultPopup != null ||
            showLuckyDisclaimerPopup ||
            goodBadAdvicePopup != null ||
            showGoodBadDisclaimerPopup ||
            showContactPopup ||
            showDonateQrPopup ||
            showDownloadPopup ||
            updateInfo != null ||
            showGreetingPopup ||
            isTossingCoin ||
            coinOutcomePopup != null ||
            liXiStage != 0 ||
            xamStage != 0 ||
            showMoodPickerPopup ||
            moodConfirmedPopup != null ||
            moodJournalScreen != 0 ||
            (showHolidayPopup && activeHolidayAlerts.isNotEmpty()) ||
            (showRamMung1Popup && activeRamMung1Alerts.isNotEmpty()) ||
            (showWeatherAlertPopup && activeWeatherAlerts.isNotEmpty()) ||
            showShareCardPopup ||
            cropSourceBitmap != null ||
            showGreetingInput ||
            showRestoreConfirm ||
            activeTodoPopup != null ||
            ageResultPopup != null ||
            showAgeHistoryClearedPopup ||
            lunarResultPopup != null ||
            showHistoryClearedPopup ||
            showSecondsWarningPopup ||
            pendingBatteryWarningTarget != null ||
            (showBirthdayPopup && todayBirthdays.isNotEmpty()) ||
            showAdminPopup ||
            showMonthDetail ||
            showCalendarSync ||
            showCheckInPopup ||
            badgeUnlockQueue.isNotEmpty() ||
            bdayCardName != null ||
            showBdayWishInput
    }

    val canAnimateVisuals = isAppResumed && !hasBlockingPopup

    val previewSevenDays = remember(weather) {
        resolvePreviewSevenDays(context, weather.weatherCode)
    }

    suspend fun syncWeatherData(refreshLocation: Boolean = false) {
        if (isSyncing) return
        isSyncing = true
        try {
            weather = WeatherService.syncWeather(
                context = context,
                refreshLocation = refreshLocation
            )
            activeWeatherAlerts = WeatherAlertHelper.getAlertsForToday(context)
        } finally {
            isSyncing = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val askedLocation = results.containsKey(Manifest.permission.ACCESS_FINE_LOCATION) ||
            results.containsKey(Manifest.permission.ACCESS_COARSE_LOCATION)
        val locationDenied = askedLocation &&
            results[Manifest.permission.ACCESS_FINE_LOCATION] != true &&
            results[Manifest.permission.ACCESS_COARSE_LOCATION] != true
        if (autoLocation && locationDenied) {
            Toast.makeText(
                context,
                "Chưa có quyền vị trí. Hãy cấp quyền trong Cài đặt hệ thống để app tự cập nhật vị trí.",
                Toast.LENGTH_LONG
            ).show()
        }
        scope.launch {
            syncWeatherData(refreshLocation = true)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    fun triggerManualWeatherSync() {
        if (isSyncing) return
        val needsLocationPerm = autoLocation &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED

        if (needsLocationPerm) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            scope.launch {
                syncWeatherData(refreshLocation = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        TodoHelper.ensureChannel(context)
        refreshTodosAndCheckDueTasks()

        BirthdayHelper.runDailyBackgroundReminders(context)

        val currentAlerts = BirthdayHelper.getActiveHolidaysForToday(context)
        activeHolidayAlerts = currentAlerts
        if (currentAlerts.isNotEmpty() &&
            AppPrefs.getLastHolidayAlertKey(context) != BirthdayHelper.todayDateKey() &&
            !isPopupAckedToday(context, "holiday")
        ) {
            showHolidayPopup = true
        }

        val currentRamMung1Alerts = BirthdayHelper.getActiveRamMung1AlertsForToday(context)
        activeRamMung1Alerts = currentRamMung1Alerts
        if (currentRamMung1Alerts.isNotEmpty() &&
            AppPrefs.getLastRamMung1AlertKey(context) != BirthdayHelper.todayDateKey() &&
            !isPopupAckedToday(context, "rammung1")
        ) {
            showRamMung1Popup = true
        }

        // Chỉ đánh dấu "đã xem hôm nay" khi người dùng bấm "Tuyệt vời, đã nhớ!";
        // bấm X / chạm nền thì lần vào app sau vẫn hiện lại.
        if (BirthdayHelper.shouldShowAppPopupToday(context) &&
            !isPopupAckedToday(context, "birthday")
        ) {
            showBirthdayPopup = true
        }
        if (BirthdayHelper.shouldShowAdminPopupToday(context) &&
            !isPopupAckedToday(context, "admin")
        ) {
            showAdminPopup = true
        }

        // Xin quyền khi vào app: thông báo (Android 13+) và vị trí (nếu đang bật tự động theo GPS).
        // Gộp vào 1 lần xin để 2 hộp thoại không đè nhau; xin xong sẽ tự cập nhật vị trí.
        val permsToRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permsToRequest += Manifest.permission.POST_NOTIFICATIONS
        }
        val missingLocationPerm = autoLocation &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        if (missingLocationPerm) {
            permsToRequest += Manifest.permission.ACCESS_FINE_LOCATION
            permsToRequest += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (permsToRequest.isNotEmpty()) {
            locationPermissionLauncher.launch(permsToRequest.toTypedArray())
        }

        // Bật "Tự động cập nhật GPS khi mở app" -> lấy vị trí mới ngay khi vào app; tắt thì giữ quy tắc cũ.
        syncWeatherData(refreshLocation = autoLocation && autoGpsOnOpen)

        // Cảnh báo thời tiết thông minh: thông báo hệ thống (khung giờ sáng) + pop-up 1 lần/ngày
        activeWeatherAlerts = WeatherAlertHelper.getAlertsForToday(context)
        WeatherAlertHelper.notifyAlertsOncePerDay(context)
        if (WeatherAlertHelper.shouldShowPopup(context, activeWeatherAlerts)) {
            showWeatherAlertPopup = true
            WeatherAlertHelper.markPopupShown(context, activeWeatherAlerts)
        }

        while (true) {
            delay(60_000L)
            // Qua nửa đêm khi app đang mở: điểm danh cho ngày mới
            if (isAppResumed) recordBadgeProgress(BadgeTrack.CHECKIN, announceCheckIn = true)
            dailyMoodState = DailyMoodHelper.loadOrResetToday(context)
            liXiSeason = isLiXiSeasonNow()
            refreshTodosAndCheckDueTasks()
        }
    }

    val isDark = when (appThemeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    val accentCompose = remember(accentColorInt) { Color(accentColorInt) }
    val palette = remember(isDark, accentCompose) {
        buildAdaptivePalette(isDark = isDark, accentColor = accentCompose)
    }
    // Công tắc "Chữ tối" tự theo giao diện app (sáng -> chữ tối, tối -> chữ sáng) cho tới khi người dùng tự gạt tay
    LaunchedEffect(palette.isDark) {
        WidgetStyle.values().forEach { st ->
            if (!WidgetBgPrefs.isToneManual(context, st)) {
                WidgetBgPrefs.setDarkTextAuto(context, st, !palette.isDark)
                fixedDarkText[st] = !palette.isDark
            }
        }
        WidgetStyles.updateAllFixedStyles(context)
    }
    val selectedAccentName = remember(accentColorInt) {
        ACCENT_OPTIONS.firstOrNull { it.colorInt == accentColorInt }?.name ?: "Tùy chỉnh"
    }

    val colorScheme = remember(palette, accentCompose) {
        if (palette.isDark) {
            darkColorScheme(
                primary = accentCompose,
                secondary = accentCompose,
                background = palette.screenBg,
                surface = palette.cardBg,
                surfaceVariant = palette.subtleBg,
                onBackground = palette.textPrimary,
                onSurface = palette.textPrimary,
                onSurfaceVariant = palette.textSecondary
            )
        } else {
            lightColorScheme(
                primary = accentCompose,
                secondary = accentCompose,
                background = palette.screenBg,
                surface = palette.cardBg,
                surfaceVariant = palette.subtleBg,
                onBackground = palette.textPrimary,
                onSurface = palette.textPrimary,
                onSurfaceVariant = palette.textSecondary
            )
        }
    }

    val lunarToday = remember { LunarCalendar.todayLunar() }
    val lunarTodaySummary = remember(lunarToday) { lunarToday.shortSummary() }
    val solarToday = remember { LunarCalendar.formatVietnameseSolarDate() }

    // ----- Thẻ ảnh chia sẻ nhanh -----
    fun regenerateShareCard(keepBackground: Boolean = false, keepGreeting: Boolean = false) {
        scope.launch {
            val previousSpec = shareCardSpec
            // keepBackground = true: chỉ đổi câu chúc, giữ nguyên nền (màu + hiệu ứng)
            // keepGreeting = true: chỉ đổi nền, giữ nguyên câu chúc hiện tại (random hoặc tự nhập)
            var spec = if (keepBackground) {
                ShareCardHelper.refreshGreeting(weather, previousSpec)
            } else {
                ShareCardHelper.randomSpec(weather, previousSpec)
            }
            if (keepGreeting && !keepBackground && previousSpec != null) {
                spec = spec.copy(greeting = previousSpec.greeting)
            }
            shareCardCustomGreeting?.let { spec = spec.copy(greeting = it) }
            val bmp = ShareCardHelper.renderAsync(context, weather, solarToday, lunarTodaySummary, spec, shareCardPhoto)
            shareCardSpec = spec
            shareCardBitmap = bmp
        }
    }

    fun openShareCard() {
        if (weather.lastUpdated == 0L) {
            Toast.makeText(
                context,
                "Chưa có dữ liệu thời tiết. Hãy chạm vào nhiệt độ để cập nhật trước nhé.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        shareCardBitmap = null
        shareCardPhoto = null
        shareCardPhotoOriginal = null
        shareCardCustomGreeting = null
        showShareCardPopup = true
        regenerateShareCard()
    }

    // Chạy tính năng nút (menu ba gạch) được chọn từ ô tìm kiếm
    LaunchedEffect(pendingQuickToolAction) {
        val toolAction = pendingQuickToolAction ?: return@LaunchedEffect
        delay(260L) // chờ thẻ tìm kiếm đóng xong
        when (toolAction) {
            QuickToolAction.FOOD -> startFoodRandomizer()
            QuickToolAction.LUCKY -> {
                val existingToday = DailyLuckyHelper.getTodayLuckyIfExists(appContext)
                if (existingToday != null) {
                    luckyResultPopup = existingToday
                } else if (!isRollingLucky) {
                    rollingPreviewNumber = Random.nextInt(1, 100).toString().padStart(2, '0')
                    isRollingLucky = true
                }
            }
            QuickToolAction.COIN -> {
                if (!isTossingCoin) {
                    coinOutcomePopup = null
                    isTossingCoin = true
                }
            }
            QuickToolAction.OPTIMIZE -> {
                if (!isOptimizingBattery) {
                    optimizationProgress = 0.05f
                    optimizationStepText = "Đang khởi động tối ưu hóa..."
                    isOptimizingBattery = true
                }
            }
            QuickToolAction.SHARE_CARD -> openShareCard()
            QuickToolAction.MOOD -> {
                dailyMoodState = DailyMoodHelper.loadOrResetToday(context)
                showMoodPickerPopup = true
            }
            QuickToolAction.GREETING -> {
                greetingPopupText = pickRandomGreetingForNow()
                showGreetingPopup = true
            }
            QuickToolAction.LIXI -> {
                if (liXiSeason && liXiStage == 0 && xamStage == 0) liXiStage = 1
            }
            QuickToolAction.XAM -> {
                if (liXiSeason && xamStage == 0 && liXiStage == 0) xamStage = 1
            }
            QuickToolAction.CHECKIN -> {
                showCheckInPopup = true
            }
        }
        pendingQuickToolAction = null
    }

    // ----- Thẻ "Hôm nay cần biết" (Trang chủ) -----
    val todayCardData = remember(weather, todoTasks, birthdays, solarToday, lunarInsight) {
        val vn = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

        val pending = todoTasks.filter { !it.isDone }
        val todoLine = when {
            todoTasks.isEmpty() -> "Hôm nay chưa có việc nào trong danh sách"
            pending.isEmpty() -> "Đã hoàn thành hết ${todoTasks.size} việc 🎉"
            else -> "Còn ${pending.size}/${todoTasks.size} việc: " +
                pending.take(2).joinToString("; ") { "${it.timeFormatted} ${it.title}" }
        }

        // Số ngày tới lần sinh nhật tiếp theo (0 = hôm nay)
        val todayStart = trueCalendar(vn).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        fun daysUntil(day: Int, month: Int): Int? {
            for (add in 0..4) {
                val c = trueCalendar(vn)
                c.isLenient = false
                c.clear()
                c.set(todayStart.get(Calendar.YEAR) + add, month - 1, day)
                val t = try { c.timeInMillis } catch (e: Exception) { continue }
                if (t >= todayStart.timeInMillis) return ((t - todayStart.timeInMillis) / 86_400_000L).toInt()
            }
            return null
        }
        val upcoming = birthdays.mapNotNull { b -> daysUntil(b.day, b.month)?.let { b.name to it } }
        val todayNames = upcoming.filter { it.second == 0 }.map { it.first }
        val nextOne = upcoming.filter { it.second in 1..30 }.minByOrNull { it.second }
        val birthdayLine = when {
            todayNames.isNotEmpty() -> "Hôm nay là sinh nhật ${todayNames.joinToString(", ")} 🎉"
            nextOne != null -> "Sắp tới: ${nextOne.first} (còn ${nextOne.second} ngày)"
            else -> null
        }

        val hasWeather = weather.lastUpdated != 0L
        val temp = Regex("-?\\d+").find(weather.currentTemp)?.value?.toIntOrNull()
        val code = weather.weatherCode
        val tipLine = if (!hasWeather) null else when {
            code in 95..99 -> "Có dông, hạn chế ra ngoài và tránh gốc cây ⚡"
            code in 51..67 || code in 80..82 -> "Có mưa, nhớ mang ô hoặc áo mưa ☔"
            temp != null && temp >= 35 -> "Trời nóng, uống đủ nước và che chắn khi ra đường"
            temp != null && temp <= 17 -> "Trời lạnh, nhớ mặc ấm khi ra ngoài"
            else -> null
        }

        TodayCardData(
            solarLabel = solarToday,
            location = weather.locationName,
            weatherLine = if (hasWeather) "${weather.currentTemp} • ${weather.description}" else "Chưa có dữ liệu thời tiết",
            lunarLine = "${lunarInsight.lunarDateLabel} • Ngày ${lunarInsight.dayCanChi}",
            dayLine = "${lunarInsight.auspiciousStatus}: ${lunarInsight.auspiciousDetail}",
            hoursLine = lunarInsight.auspiciousHours,
            todoLine = todoLine,
            birthdayLine = birthdayLine,
            tipLine = tipLine
        )
    }

    fun shareTodayCard() {
        if (isSharingCard) return
        scope.launch {
            isSharingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderTodayAsync(context, todayCardData)
                CardSharer.share(context, bmp, "HomNayCanBiet")
            } catch (e: Exception) {
                false
            }
            isSharingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    // Lưu thẻ "Hôm nay cần biết" về thư viện ảnh (nền do app tự chọn ngẫu nhiên mỗi lần lưu)
    fun renderAndSaveTodayCard() {
        if (isSharingCard) return
        scope.launch {
            isSharingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderTodayAsync(context, todayCardData)
                ShareCardHelper.saveToGalleryAsync(context, bmp, "HomNayCanBiet")
            } catch (e: Exception) {
                false
            }
            isSharingCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ vào thư viện ảnh" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val todayStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderAndSaveTodayCard()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    fun saveTodayCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            todayStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveTodayCard()
        }
    }

    fun shareCardImage(bmp: android.graphics.Bitmap?, prefix: String) {
        if (bmp == null || isSharingCard) return
        scope.launch {
            isSharingCard = true
            val ok = CardSharer.share(context, bmp, prefix)
            isSharingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    fun doSaveShareCard(bmp: android.graphics.Bitmap) {
        if (isSavingShareCard) return
        scope.launch {
            isSavingShareCard = true
            val ok = ShareCardHelper.saveToGalleryAsync(context, bmp)
            isSavingShareCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ ảnh vào thư viện ảnh" else "Không lưu được thẻ ảnh, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val bmp = shareCardBitmap
        if (granted && bmp != null) {
            doSaveShareCard(bmp)
        } else if (!granted) {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    fun saveShareCard() {
        val bmp = shareCardBitmap ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            doSaveShareCard(bmp)
        }
    }

    // ----- Tải ảnh kết quả rút xăm về thư viện ảnh -----
    fun renderAndSaveXam() {
        val r = xamResult ?: return
        if (isSavingXam) return
        scope.launch {
            isSavingXam = true
            val ok = try {
                val bmp = ShareCardHelper.renderXamAsync(
                    context = context,
                    number = r.number,
                    gradeName = XAM_GRADE_NAMES[r.grade],
                    gradeColor = XAM_GRADE_COLORS[r.grade].toArgb(),
                    line1 = r.line1,
                    line2 = r.line2,
                    overview = r.overview,
                    readings = r.readings,
                    advice = r.advice,
                    direction = r.direction,
                    luckyColor = r.color
                )
                ShareCardHelper.saveToGalleryAsync(context, bmp, "XamDauNam")
            } catch (e: Exception) {
                false
            }
            isSavingXam = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu ảnh xăm vào thư viện ảnh" else "Không lưu được ảnh xăm, vui lòng thử lại",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val xamStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderAndSaveXam()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải ảnh xăm về máy", Toast.LENGTH_LONG).show()
        }
    }

    fun saveXamCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            xamStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveXam()
        }
    }

    fun renderAndShareXam() {
        val r = xamResult ?: return
        if (isSharingCard) return
        scope.launch {
            isSharingCard = true
            val ok = try {
                val bmp = ShareCardHelper.renderXamAsync(
                    context = context,
                    number = r.number,
                    gradeName = XAM_GRADE_NAMES[r.grade],
                    gradeColor = XAM_GRADE_COLORS[r.grade].toArgb(),
                    line1 = r.line1,
                    line2 = r.line2,
                    overview = r.overview,
                    readings = r.readings,
                    advice = r.advice,
                    direction = r.direction,
                    luckyColor = r.color
                )
                CardSharer.share(context, bmp, "XamDauNam")
            } catch (e: Exception) {
                false
            }
            isSharingCard = false
            if (!ok) Toast.makeText(context, "Không mở được bảng chia sẻ, vui lòng thử lại", Toast.LENGTH_SHORT).show()
        }
    }

    // ----- Thẻ chúc mừng sinh nhật -----
    LaunchedEffect(bdayCardName, bdayCardWish, bdayCardSeed) {
        val name = bdayCardName
        if (name == null) {
            bdayCardBitmap = null
        } else {
            bdayCardBitmap = try {
                ShareCardHelper.renderBirthdayAsync(context, name, bdayCardWish, bdayCardDate, bdayCardSeed)
            } catch (e: Exception) {
                null
            }
        }
    }

    fun openBirthdayCard(name: String, dateLabel: String) {
        bdayCardDate = dateLabel
        bdayCardWish = ShareCardHelper.randomBirthdayWish()
        bdayCardSeed = ShareCardHelper.nextBirthdaySeed()
        showBdayWishInput = false
        bdayCardName = name
    }

    fun renderAndSaveBdayCard() {
        val bmp = bdayCardBitmap ?: return
        if (isSavingBdayCard) return
        scope.launch {
            isSavingBdayCard = true
            val ok = try {
                ShareCardHelper.saveToGalleryAsync(context, bmp, "SinhNhat")
            } catch (e: Exception) {
                false
            }
            isSavingBdayCard = false
            Toast.makeText(
                context,
                if (ok) "Đã lưu thẻ vào thư viện ảnh, mở Zalo/Messenger để gửi nhé!" else "Không lưu được thẻ, vui lòng thử lại",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val bdayStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderAndSaveBdayCard()
        } else {
            Toast.makeText(context, "Cần cấp quyền lưu ảnh để tải thẻ về máy", Toast.LENGTH_LONG).show()
        }
    }

    fun saveBdayCard() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            bdayStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            renderAndSaveBdayCard()
        }
    }

    // ----- Nhắc điểm danh -----
    LaunchedEffect(Unit) { CheckInReminder.ensureScheduled(appContext) }

    fun applyReminderEnabled(enabled: Boolean) {
        reminderEnabled = enabled
        CheckInReminder.setEnabled(appContext, enabled)
    }

    val reminderPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            applyReminderEnabled(true)
        } else {
            Toast.makeText(context, "Cần cấp quyền thông báo để nhận nhắc điểm danh", Toast.LENGTH_LONG).show()
        }
    }

    fun onReminderToggle(checked: Boolean) {
        if (!checked) {
            applyReminderEnabled(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            applyReminderEnabled(true)
        }
    }

    fun pickReminderTime() {
        showReminderTimePicker = true
    }

    val sharePhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val photo = ShareCardHelper.loadPhotoAsync(context, uri)
                if (photo == null) {
                    Toast.makeText(context, "Không mở được ảnh này, hãy chọn ảnh khác", Toast.LENGTH_SHORT).show()
                } else {
                    // Mở màn hình cắt ảnh trước khi áp dụng làm nền
                    shareCardPhotoOriginal = photo
                    cropSourceBitmap = photo
                }
            }
        }
    }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            scope.launch {
                backupBusy = true
                val ok = BackupHelper.exportToUri(context, uri)
                backupBusy = false
                backupMessage = if (ok) {
                    "✅ Đã lưu file sao lưu. Hãy chép file sang điện thoại mới (Zalo, Drive, USB...)."
                } else {
                    "❌ Không ghi được file sao lưu, hãy thử chọn nơi lưu khác."
                }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            scope.launch {
                backupBusy = true
                try {
                    val parsed = BackupHelper.readAndParse(context, uri)
                    pendingRestore = parsed
                    backupMessage = null
                    showRestoreConfirm = true
                } catch (e: Exception) {
                    backupMessage = "❌ " + (e.message ?: "Không đọc được file sao lưu")
                } finally {
                    backupBusy = false
                }
            }
        }
    }

    // Sao lưu / khôi phục riêng cho nhật kí (kèm ảnh nền)
    val diaryExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            scope.launch {
                backupBusy = true
                val ok = DiaryStore.exportAllToUri(context, uri)
                backupBusy = false
                backupMessage = if (ok) {
                    "✅ Đã lưu file sao lưu nhật kí. Hãy giữ file cẩn thận vì nhật kí không được mã hóa."
                } else {
                    "❌ Không ghi được file sao lưu nhật kí, hãy thử chọn nơi lưu khác."
                }
            }
        }
    }

    val diaryImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            scope.launch {
                backupBusy = true
                try {
                    val parsed = DiaryStore.readBackup(context, uri)
                    val n = DiaryStore.restore(context, parsed)
                    diaryState.load()
                    backupMessage = if (n > 0) {
                        "✅ Đã khôi phục $n bài nhật kí."
                    } else {
                        "ℹ️ Không có bài nhật kí mới để khôi phục (máy đã có đủ hoặc bản trong máy mới hơn)."
                    }
                } catch (e: Exception) {
                    backupMessage = "❌ " + (e.message ?: "Không đọc được file sao lưu nhật kí")
                } finally {
                    backupBusy = false
                }
            }
        }
    }

    val dailyWarmMessage = remember(nowCal) { dailyWarmMessageForToday(nowCal) }

    fun performLunarLookup(day: Int, month: Int, year: Int) {
        val summary = convertSolarToLunarSummary(day, month, year)
        val solarFormatted = "${day.toString().padStart(2, '0')}/${month.toString().padStart(2, '0')}/$year"
        val newItem = LunarLookupHistoryItem(
            id = UUID.randomUUID().toString(),
            solarDay = day,
            solarMonth = month,
            solarYear = year,
            lunarSummary = summary
        )
        val updatedHistory = (listOf(newItem) + lunarHistory.filterNot {
            it.solarDay == day && it.solarMonth == month && it.solarYear == year
        }).take(20)
        lunarHistory = updatedHistory
        AppPrefs.saveLunarHistory(context, updatedHistory)
        lunarResultPopup = LunarResultPopupData(
            solarLabel = "Dương lịch: $solarFormatted",
            lunarSummary = summary
        )
    }

    fun performAgeCalculation(day: Int, month: Int, year: Int) {
        val calc = calculateAgeFromNow(day, month, year)
        val birthFormatted = "${day.toString().padStart(2, '0')}/${month.toString().padStart(2, '0')}/$year"
        val newItem = AgeHistoryItem(
            id = UUID.randomUUID().toString(),
            birthDay = day,
            birthMonth = month,
            birthYear = year,
            ageSummary = calc.summary
        )
        val updatedHistory = (listOf(newItem) + ageHistory.filterNot {
            it.birthDay == day && it.birthMonth == month && it.birthYear == year
        }).take(20)
        ageHistory = updatedHistory
        AppPrefs.saveAgeHistory(context, updatedHistory)
        ageResultPopup = AgeResultPopupData(
            birthLabel = "Ngày sinh: $birthFormatted",
            currentLabel = "Tính đến ngày: ${calc.currentLabel}",
            ageSummary = calc.summary
        )
    }

    CompositionLocalProvider(LocalDensity provides lockedFontScaleDensity) {
        MaterialTheme(colorScheme = colorScheme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.screenBrush)
                    .pointerInput(showFeatureSearch) {
                        // Chạm ra ngoài ô tìm kiếm (hoặc nút kính lúp) -> tự đóng.
                        // Dùng pass Initial và không consume nên các nút/tính năng khác vẫn nhận cú chạm bình thường.
                        if (!showFeatureSearch) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            val p = down.position
                            if (!searchCardBounds.contains(p) && !searchButtonBounds.contains(p)) {
                                focusManager.clearFocus()
                                showFeatureSearch = false
                            }
                        }
                    }
                    .pointerInput(diaryState.searchOpen) {
                        // Chạm ra ngoài ô tìm trong nhật kí (hoặc nút kính lúp của nhật kí) -> tự đóng
                        if (!diaryState.searchOpen) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            val p = down.position
                            if (!diaryState.searchCardBounds.contains(p) && !diaryState.searchButtonBounds.contains(p)) {
                                focusManager.clearFocus()
                                diaryState.searchOpen = false
                            }
                        }
                    }
            ) {
                // Nội dung chính của app: được làm mờ dần (Android 12+) khi có pop-up kính mở phía trên.
                // Các lớp pop-up nằm NGOÀI hộp này nên vẫn nét.
                val popupBlurRadius by animateDpAsState(
                    targetValue = if (PopupBlurState.count > 0) 16.dp else 0.dp,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    label = "popup_backdrop_blur"
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (popupBlurRadius > 0.dp) Modifier.blur(popupBlurRadius) else Modifier)
                ) {
                // Hiệu ứng thời tiết nền: phủ toàn màn hình, dùng chung cho mọi tab
                if (topWeatherBgEnabled) {
                    TopWeatherCanvasEffect(
                        weatherCode = weather.weatherCode,
                        accentColor = accentCompose,
                        isDark = palette.isDark,
                        isActive = canAnimateVisuals,
                        fullScreen = true,
                        hd = topWeatherFxHd,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = 92.dp)
                        ) { data ->
                            // Thông báo nhanh cũng dùng khung kính cho đồng bộ với pop-up
                            LiquidGlassPopupSurface(
                                palette = palette,
                                cornerRadius = 22.dp,
                                shadowElevation = 12.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = data.visuals.message,
                                    color = palette.popupTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                )
                            }
                        }
                    },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = palette.textPrimary,
                                actionIconContentColor = palette.textPrimary
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(accentCompose)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Thời tiết, âm lịch và tiện ích",
                                        color = palette.textPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.3).sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        // Tên dài hơn chỗ trống thì tự chạy ngang (marquee), ngắn thì đứng yên
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier
                                            .weight(1f)
                                            // Chừa khoảng trống với cụm nút bên phải; chữ mờ dần ở mép phải
                                            .padding(end = 10.dp)
                                            .clipToBounds()
                                            .fadeEndEdge(16.dp)
                                            .basicMarquee(
                                                iterations = Int.MAX_VALUE,
                                                repeatDelayMillis = 1500,
                                                velocity = 30.dp
                                            )
                                    )
                                }
                            },
                            actions = {
                                var showQuickToolsMenu by remember { mutableStateOf(false) }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    TopBarSearchButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        isExpanded = showFeatureSearch,
                                        onClick = { showFeatureSearch = !showFeatureSearch },
                                        modifier = Modifier.onGloballyPositioned {
                                            searchButtonBounds = it.boundsInRoot()
                                        }
                                    )

                                    Box {
                                        TopBarQuickMenuButton(
                                            palette = palette,
                                            accentColor = accentCompose,
                                            isExpanded = showQuickToolsMenu,
                                            onClick = { showQuickToolsMenu = !showQuickToolsMenu }
                                        )

                                        val quickMenuVisibleState = remember { MutableTransitionState(false) }
                                        quickMenuVisibleState.targetState = showQuickToolsMenu
                                        // Nút cao 35dp + khoảng cách 12dp giữa nút và thẻ
                                        val quickMenuOffsetY = with(LocalDensity.current) { (35.dp + 12.dp).roundToPx() }

                                        if (quickMenuVisibleState.currentState || quickMenuVisibleState.targetState) {
                                            Popup(
                                                alignment = Alignment.TopCenter,
                                                offset = IntOffset(x = 0, y = quickMenuOffsetY),
                                                onDismissRequest = { showQuickToolsMenu = false },
                                                properties = PopupProperties(
                                                    focusable = true,
                                                    dismissOnBackPress = true,
                                                    dismissOnClickOutside = true,
                                                    clippingEnabled = false
                                                )
                                            ) {
                                                androidx.compose.animation.AnimatedVisibility(
                                                    visibleState = quickMenuVisibleState,
                                                    enter = fadeIn(animationSpec = tween(durationMillis = 160)) +
                                                        scaleIn(
                                                            initialScale = 0.55f,
                                                            transformOrigin = TransformOrigin(0.5f, 0f),
                                                            animationSpec = spring(
                                                                dampingRatio = 0.62f,
                                                                stiffness = Spring.StiffnessMediumLow
                                                            )
                                                        ) +
                                                        slideInVertically(
                                                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                                                        ) { fullHeight -> -fullHeight / 5 },
                                                    exit = fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                                                        scaleOut(
                                                            targetScale = 0.5f,
                                                            transformOrigin = TransformOrigin(0.5f, 0f),
                                                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                                        ) +
                                                        slideOutVertically(
                                                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                                        ) { fullHeight -> -fullHeight / 6 }
                                                ) {
                                                LiquidGlassPopupSurface(
                                                    palette = palette,
                                                    cornerRadius = 26.dp,
                                                    fillWidth = false,
                                                    shadowElevation = 18.dp
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        modifier = Modifier.padding(14.dp)
                                                    ) {
                                                        // Hàng 1: Gợi ý món ăn, Số may mắn, Tung đồng xu
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            TopBarFoodChoiceButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                tooltipText = "Gợi ý món ăn",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    startFoodRandomizer()
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                            TopBarLuckyButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                isRolling = isRollingLucky,
                                                                tooltipText = "Số may mắn",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    val existingToday = DailyLuckyHelper.getTodayLuckyIfExists(appContext)
                                                                    if (existingToday != null) {
                                                                        luckyResultPopup = existingToday
                                                                    } else if (!isRollingLucky) {
                                                                        rollingPreviewNumber = Random.nextInt(1, 100).toString().padStart(2, '0')
                                                                        isRollingLucky = true
                                                                    }
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                            Row2CoinTossButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                tooltipText = "Tung đồng xu",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    if (!isTossingCoin) {
                                                                        coinOutcomePopup = null
                                                                        isTossingCoin = true
                                                                    }
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                        }

                                                        // Hàng 2: Tối ưu hóa ứng dụng, Chia sẻ thẻ thời tiết, Điểm danh & huy hiệu
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            TopBarBatteryOptimizeButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                isOptimizing = isOptimizingBattery,
                                                                tooltipText = "Tối ưu hóa ứng dụng",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    if (!isOptimizingBattery) {
                                                                        optimizationProgress = 0.05f
                                                                        optimizationStepText = "Đang khởi động tối ưu hóa..."
                                                                        isOptimizingBattery = true
                                                                    }
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                            TopBarShareCardButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                tooltipText = "Chia sẻ thẻ thời tiết",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    openShareCard()
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                            TopBarCheckInButton(
                                                                palette = palette,
                                                                accentColor = accentCompose,
                                                                isActive = canAnimateVisuals,
                                                                tooltipText = "Điểm danh & huy hiệu",
                                                                onClick = {
                                                                    showQuickToolsMenu = false
                                                                    showCheckInPopup = true
                                                                },
                                                                modifier = Modifier.size(38.dp)
                                                            )
                                                        }

                                                        // Hàng 3 (chỉ xuất hiện mùng 1..5 Tết): Lắc lì xì, Rút xăm đầu năm
                                                        if (liXiSeason) {
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                TopBarLiXiButton(
                                                                    palette = palette,
                                                                    accentColor = accentCompose,
                                                                    isActive = canAnimateVisuals,
                                                                    tooltipText = "Lắc lì xì",
                                                                    onClick = {
                                                                        showQuickToolsMenu = false
                                                                        if (liXiStage == 0) liXiStage = 1
                                                                    },
                                                                    modifier = Modifier.size(38.dp)
                                                                )
                                                                TopBarXamButton(
                                                                    palette = palette,
                                                                    accentColor = accentCompose,
                                                                    isActive = canAnimateVisuals,
                                                                    tooltipText = "Rút xăm đầu năm",
                                                                    onClick = {
                                                                        showQuickToolsMenu = false
                                                                        if (xamStage == 0 && liXiStage == 0) xamStage = 1
                                                                    },
                                                                    modifier = Modifier.size(38.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                }
                                            }
                                        }
                                    }

                                    val currentSelectedMood = remember(dailyMoodState) {
                                        if (dailyMoodState.dateKey == DailyMoodHelper.todayKey()) {
                                            DailyMoodType.fromId(dailyMoodState.selectedMoodId)
                                        } else {
                                            null
                                        }
                                    }
                                    Row2MoodButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        isActive = canAnimateVisuals,
                                        selectedMood = currentSelectedMood,
                                        tooltipText = "Cảm xúc hiện tại",
                                        onClick = {
                                            showQuickToolsMenu = false
                                            dailyMoodState = DailyMoodHelper.loadOrResetToday(context)
                                            showMoodPickerPopup = true
                                        },
                                        modifier = Modifier.size(35.dp)
                                    )
                                    TopBarDayNightIndicator(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        isActive = canAnimateVisuals,
                                        tooltipText = "Chào ngày mới",
                                        onClick = {
                                            showQuickToolsMenu = false
                                            greetingPopupText = pickRandomGreetingForNow()
                                            showGreetingPopup = true
                                        }
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = mainListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = tabTransition.value
                                val hidden = 1f - p
                                // Thoát: trượt ngược hướng tab mới; vào: trượt từ phía tab mới về vị trí cũ
                                val sign = if (tabExiting) -tabSlideDir else tabSlideDir
                                translationX = hidden * sign * size.width * 0.16f
                                alpha = p.coerceIn(0f, 1f)
                                val sc = 0.96f + 0.04f * p.coerceIn(0f, 1f)
                                scaleX = sc
                                scaleY = sc
                            }
                            .padding(innerPadding)
                            .imePadding(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (contentTab == MainTab.WEATHER) {
                        item(key = "top_bento_editorial") {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp, vertical = 4.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Text(
                                            solarToday.uppercase(Locale.getDefault()),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            color = accentCompose,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            dailyWarmMessage,
                                            fontSize = 19.sp,
                                            lineHeight = 25.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.textPrimary
                                        )
                                    }

                                    val previewFrameShape = RoundedCornerShape(34.dp)
                                    val previewWidgetShape = RoundedCornerShape(28.dp)

                                    Surface(
                                        shape = previewFrameShape,
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassHeaderSurface(palette, accentCompose, false, previewFrameShape)
                                    ) {
                                        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 14.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                                            ) {
                                                Text(
                                                    "XEM TRƯỚC WIDGET",
                                                    fontSize = 11.sp,
                                                    letterSpacing = 0.8.sp,
                                                    color = palette.textSecondary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    weather.locationName,
                                                    fontSize = 11.sp,
                                                    color = accentCompose,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }

                                            WidgetStyleChips(
                                                selected = widgetStyle,
                                                accent = accentCompose,
                                                palette = palette,
                                                onSelect = { selectedWidgetStyleName = it.name },
                                                modifier = Modifier.padding(bottom = 10.dp)
                                            )

                                            WidgetStyleSwipePreview(
                                                selected = widgetStyle,
                                                onSelect = { selectedWidgetStyleName = it.name },
                                                contentPadding = PaddingValues(8.dp)
                                            ) { pStyle ->
                                                if (pStyle.customizable) {
                                                    WidgetPreviewBox(
                                                        weather = weather,
                                                        solarToday = solarToday,
                                                        lunarSummary = lunarTodaySummary,
                                                        widgetBgMode = widgetBgMode,
                                                        accentColor = accentCompose,
                                                        showSeconds = showSeconds,
                                                        isClockActive = canAnimateVisuals,
                                                        showWeatherEffect = showWeatherEffect,
                                                        showLunarDate = showLunarDate,
                                                        showSolarDate = showSolarDate,
                                                        showLocationName = showLocationName,
                                                        showSevenDayForecast = showSevenDayForecast,
                                                        sevenDayChips = previewSevenDays,
                                                        showSignature = showSignature,
                                                        signature = signature,
                                                        clockScale = clockScale,
                                                        lunarScale = lunarScale,
                                                        solarScale = solarScale,
                                                        sigScale = sigScale,
                                                        isDarkApp = palette.isDark,
                                                        // Đổ bóng nhẹ để widget "nổi" lên khỏi giếng. WidgetPreviewBox tự clip 28dp bên trong.
                                                        modifier = Modifier.shadow(
                                                            elevation = 10.dp,
                                                            shape = previewWidgetShape,
                                                            clip = false,
                                                            ambientColor = Color.Black,
                                                            spotColor = Color.Black
                                                        )
                                                    )
                                                } else {
                                                    WidgetStyleRemotePreview(
                                                        style = pStyle,
                                                        transparent = fixedBgTransparent[pStyle] == true,
                                                        // Nền giả chỉ để "cứu" trường hợp người dùng tự chọn màu chữ trùng với màu khung
                                                        // (chữ tối trên khung tối / chữ sáng trên khung sáng). Mặc định theo app thì không vẽ.
                                                        backdrop = fixedBgTransparent[pStyle] == true &&
                                                            ((fixedDarkText[pStyle] == true) == palette.isDark),
                                                        darkText = fixedBgTransparent[pStyle] == true && fixedDarkText[pStyle] == true,
                                                        // Widget trong suốt không đổ bóng (bóng xuyên qua nền trong suốt thành ô chữ nhật)
                                                        modifier = if (fixedBgTransparent[pStyle] == true) Modifier else Modifier.shadow(
                                                            elevation = 10.dp,
                                                            shape = previewWidgetShape,
                                                            clip = false,
                                                            ambientColor = Color.Black,
                                                            spotColor = Color.Black
                                                        )
                                                    )
                                                }
                                            }

                                            // Kiểu Tối giản / Âm lịch: chọn widget có nền hay trong suốt
                                            val solidBgLabel = widgetStyle.backgroundOptionLabel()
                                            if (solidBgLabel != null) {
                                                WidgetBackgroundChips(
                                                    transparent = fixedBgTransparent[widgetStyle] == true,
                                                    solidLabel = solidBgLabel,
                                                    accent = accentCompose,
                                                    palette = palette,
                                                    onChange = { value ->
                                                        WidgetBgPrefs.setTransparent(context, widgetStyle, value)
                                                        fixedBgTransparent[widgetStyle] = value
                                                        WidgetStyles.updateAllFixedStyles(context)
                                                    },
                                                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                                                )
                                                WidgetTextToneRow(
                                                    visible = fixedBgTransparent[widgetStyle] == true,
                                                    dark = fixedDarkText[widgetStyle] == true,
                                                    accent = accentCompose,
                                                    palette = palette,
                                                    onChange = { value ->
                                                        WidgetBgPrefs.setDarkText(context, widgetStyle, value)
                                                        fixedDarkText[widgetStyle] = value
                                                        WidgetStyles.updateAllFixedStyles(context)
                                                    },
                                                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        GlassActionCard(
                                            icon = Icons.Default.Refresh,
                                            title = if (isSyncing) "Đang tải..." else "Cập nhật",
                                            subtitle = "Đồng bộ thời tiết",
                                            accentColor = accentCompose,
                                            palette = palette,
                                            bounceEnabled = cardBounceEnabled,
                                            enabled = !isSyncing,
                                            onClick = { triggerManualWeatherSync() },
                                            modifier = Modifier.weight(1f)
                                        )

                                        GlassActionCard(
                                            icon = Icons.Default.AddToHomeScreen,
                                            title = "Ghim Widget",
                                            subtitle = "Kiểu ${widgetStyle.title}",
                                            accentColor = accentCompose,
                                            palette = palette,
                                            bounceEnabled = cardBounceEnabled,
                                            onClick = {
                                                val pinned = WidgetStyles.requestPin(context, widgetStyle)
                                                if (!pinned) {
                                                    Toast.makeText(
                                                        context,
                                                        "Launcher hiện tại không hỗ trợ ghim tự động. Bạn nhấn giữ màn hình chính -> Tiện ích để thêm nhé.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    CollapsibleSectionCard(
                                        title = "Hôm nay cần biết",
                                        badgeText = lunarInsight.auspiciousStatus,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.TODAY_INFO,
                                        onToggle = { toggleSection(ExpandableSection.TODAY_INFO) }
                                    ) {
                                        TodayInfoRow("🌙", "Âm lịch", todayCardData.lunarLine, palette, accentCompose) {
                                            selectedMainTab = MainTab.CALENDAR
                                        }
                                        SectionHairline(palette)
                                        TodayInfoRow("☯️", "Ngày tốt xấu", todayCardData.dayLine, palette, accentCompose) {
                                            selectedMainTab = MainTab.CALENDAR
                                        }
                                        SectionHairline(palette)
                                        TodayInfoRow("🕐", "Giờ hoàng đạo", todayCardData.hoursLine, palette, accentCompose) {
                                            selectedMainTab = MainTab.MONTH_GRID
                                        }
                                        SectionHairline(palette)
                                        TodayInfoRow("✅", "Việc cần làm", todayCardData.todoLine, palette, accentCompose) {
                                            selectedMainTab = MainTab.REMINDERS
                                        }
                                        todayCardData.birthdayLine?.let { line ->
                                            SectionHairline(palette)
                                            TodayInfoRow("🎂", "Sinh nhật", line, palette, accentCompose) {
                                                selectedMainTab = MainTab.REMINDERS
                                            }
                                        }
                                        todayCardData.tipLine?.let { line ->
                                            SectionHairline(palette)
                                            TodayInfoRow("💡", "Gợi ý hôm nay", line, palette, accentCompose, null)
                                        }
                                        SectionHairline(palette)
                                        FlatSwitchRow(
                                            title = "Thông báo mỗi ngày",
                                            subtitle = "Gửi 1 lần/ngày: ngày Âm lịch & ngày Hoàng Đạo",
                                            checked = dailyNotifyEnabled,
                                            accentColor = accentCompose,
                                            palette = palette,
                                            onCheckedChange = { checked ->
                                                dailyNotifyEnabled = checked
                                                AppPrefs.setLunarUsefulNotifyEnabled(context, checked)
                                                if (checked) {
                                                    BirthdayHelper.notifyLunarUsefulInfoOncePerDay(context)
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            GlassPillButton(
                                                onClick = { shareTodayCard() },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                enabled = !isSharingCard,
                                                style = GlassPillStyle.GLASS,
                                                cornerRadius = 16.dp,
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(46.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.Share,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Chia sẻ thẻ", fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                            // Nút chính: nền màu chủ đề của app (SOLID), chữ/icon tự đổi sang onAccentText
                                            GlassPillButton(
                                                onClick = { saveTodayCard() },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                enabled = !isSharingCard,
                                                style = GlassPillStyle.SOLID,
                                                cornerRadius = 16.dp,
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(46.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.Download,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Lưu thẻ", fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.MONTH_GRID) {
                        item(key = "month_calendar_section") {
                            MonthCalendarSection(
                                palette = palette,
                                accent = accentCompose,
                                onDayClick = { date ->
                                    monthDetailDate = date
                                    showMonthDetail = true
                                },
                                manualRefresh = manualEventRefresh,
                                onAddManualEvent = { date ->
                                    manualEventInitialMillis = trueCalendar(
                                        TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
                                    ).apply {
                                        clear()
                                        set(date.year, date.month - 1, date.day, 12, 0, 0)
                                    }.timeInMillis
                                    showAddManualEvent = true
                                },
                                onManualEventsChanged = { manualEventRefresh++ },
                                syncRefresh = calendarSyncRefresh,
                                onOpenSync = { showCalendarSync = true }
                            )
                        }
                        }

                        if (contentTab == MainTab.JOURNAL) {
                            item(key = "diary_tab") {
                                DiaryTabContent(
                                    state = diaryState,
                                    palette = palette,
                                    accent = accentCompose
                                )
                            }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "accent_color_section") {
                            CollapsibleSectionCard(
                                title = "Màu chủ đề (Áp dụng App & Widget)",
                                badgeText = selectedAccentName,
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled,
                                expanded = expandedSection == ExpandableSection.ACCENT_COLOR,
                                onToggle = { toggleSection(ExpandableSection.ACCENT_COLOR) }
                            ) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(ACCENT_OPTIONS, key = { it.colorInt }) { opt ->
                                        val selected = opt.colorInt == accentColorInt
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    accentColorInt = opt.colorInt
                                                    AppPrefs.setAccentColor(context, opt.colorInt)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(opt.colorInt))
                                                    .border(
                                                        width = if (selected) 3.dp else 1.5.dp,
                                                        color = if (selected) palette.textPrimary else Color.White.copy(alpha = 0.45f),
                                                        shape = CircleShape
                                                    )
                                            )
                                            Text(
                                                opt.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color(opt.colorInt) else palette.textPrimary,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "app_and_widget_appearance_row_section") {
                            val themeLabels = listOf("Hệ thống", "Sáng", "Tối")
                            val currentThemeLabel = themeLabels.getOrElse(appThemeMode) { "Hệ thống" }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CompactDualCard(
                                        title = "Giao diện, Hiệu ứng & Nhạc nền ứng dụng",
                                        badgeText = currentThemeLabel,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.APP_APPEARANCE_AUDIO,
                                        onToggle = { toggleSection(ExpandableSection.APP_APPEARANCE_AUDIO) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.APP_APPEARANCE_AUDIO,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                            ) {
                                                Text(
                                                    "Nền ứng dụng",
                                                    fontSize = 13.5.sp,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    themeLabels.forEachIndexed { idx, label ->
                                                        val selected = appThemeMode == idx
                                                        GlassPillButton(
                                                            onClick = {
                                                                appThemeMode = idx
                                                                AppPrefs.setAppThemeMode(context, idx)
                                                            },
                                                            accentColor = accentCompose,
                                                            palette = palette,
                                                            style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                                            cornerRadius = 12.dp,
                                                            contentPadding = PaddingValues(horizontal = 17.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Text(
                                                                label,
                                                                fontSize = 12.sp,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            SectionHairline(palette)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                            ) {
                                                Text(
                                                    "Hiệu ứng nảy khi bấm vào các thẻ",
                                                    fontSize = 13.5.sp,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clipToBounds()
                                                        .basicMarquee(
                                                            iterations = Int.MAX_VALUE,
                                                            repeatDelayMillis = 1200,
                                                            velocity = 24.dp
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                GlassSwitch(
                                                    checked = cardBounceEnabled,
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    onCheckedChange = { checked ->
                                                        if (checked) {
                                                            pendingBatteryWarningTarget = BatteryWarningTarget.CARD_BOUNCE
                                                        } else {
                                                            cardBounceEnabled = false
                                                            AppPrefs.setCardBounceEnabled(context, false)
                                                        }
                                                    }
                                                )
                                            }

                                            SectionHairline(palette)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                            ) {
                                                Text(
                                                    "Hiệu ứng thời tiết trong nền ứng dụng",
                                                    fontSize = 13.5.sp,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clipToBounds()
                                                        .basicMarquee(
                                                            iterations = Int.MAX_VALUE,
                                                            repeatDelayMillis = 1200,
                                                            velocity = 24.dp
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                GlassSwitch(
                                                    checked = topWeatherBgEnabled,
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    onCheckedChange = { checked ->
                                                        if (checked) {
                                                            pendingBatteryWarningTarget = BatteryWarningTarget.TOP_WEATHER_BG
                                                        } else {
                                                            topWeatherBgEnabled = false
                                                            context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
                                                                .edit().putBoolean("top_weather_bg", false).apply()
                                                        }
                                                    }
                                                )
                                            }

                                            // Chọn mức hiệu ứng: chỉ hiện khi công tắc hiệu ứng thời tiết đang bật
                                            AnimatedVisibility(
                                                visible = topWeatherBgEnabled,
                                                enter = androidx.compose.animation.expandVertically() + fadeIn(),
                                                exit = androidx.compose.animation.shrinkVertically() + fadeOut()
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        listOf("Thường" to false, "✨ HD" to true).forEach { (label, isHd) ->
                                                            val selected = topWeatherFxHd == isHd
                                                            GlassPillButton(
                                                                onClick = {
                                                                    topWeatherFxHd = isHd
                                                                    context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
                                                                        .edit().putBoolean("top_weather_fx_hd", isHd).apply()
                                                                },
                                                                accentColor = accentCompose,
                                                                palette = palette,
                                                                style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                                                cornerRadius = 12.dp,
                                                                contentPadding = PaddingValues(horizontal = 12.dp),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .height(38.dp)
                                                            ) {
                                                                Text(
                                                                    label,
                                                                    fontSize = 13.sp,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        if (topWeatherFxHd) "HD: sao lấp lánh, cực quang, quầng sáng và các đốm sáng bay rực rỡ hơn (tốn pin hơn một chút)."
                                                        else "Thường: hiệu ứng nhẹ nhàng như hiện tại.",
                                                        fontSize = 11.5.sp,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                            }

                                            SectionHairline(palette)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                            ) {
                                                Text(
                                                    "Nhạc nền trong ứng dụng",
                                                    fontSize = 13.5.sp,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                GlassSwitch(
                                                    checked = bgMusicEnabled,
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    onCheckedChange = { checked ->
                                                        if (checked) {
                                                            pendingBatteryWarningTarget = BatteryWarningTarget.BG_MUSIC
                                                        } else {
                                                            bgMusicEnabled = false
                                                            AppPrefs.setBgMusicEnabled(context, false)
                                                        }
                                                    }
                                                )
                                            }

                                            if (bgMusicEnabled) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                LiquidGlassVolumeSlider(
                                                    volume = bgMusicVolume,
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    onVolumeChange = { v ->
                                                        val clamped = v.coerceIn(0f, 1f)
                                                        bgMusicVolume = clamped
                                                        try {
                                                            AppPrefs.setBgMusicVolume(context, clamped)
                                                        } catch (_: Exception) {
                                                        }
                                                    }
                                                )
                                            }

                                            SectionHairline(palette)

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                            ) {
                                                Text(
                                                    "Nhắc điểm danh mỗi ngày",
                                                    fontSize = 13.5.sp,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                GlassSwitch(
                                                    checked = reminderEnabled,
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    onCheckedChange = { checked -> onReminderToggle(checked) }
                                                )
                                            }

                                            if (reminderEnabled) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(44.dp)
                                                ) {
                                                    Text(
                                                        "Giờ nhắc",
                                                        fontSize = 13.sp,
                                                        color = palette.textPrimary,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    GlassPillButton(
                                                        onClick = { pickReminderTime() },
                                                        accentColor = accentCompose,
                                                        palette = palette,
                                                        style = GlassPillStyle.GLASS,
                                                        cornerRadius = 50.dp,
                                                        labelTextStyle = false,
                                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(
                                                            "⏰ " + CheckInReminder.timeLabel(reminderHour, reminderMinute),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accentCompose
                                                        )
                                                    }
                                                }
                                                Text(
                                                    "Chỉ nhắc khi hôm đó bạn chưa mở app. Giờ nhắc có thể trễ vài phút khi máy ở chế độ tiết kiệm pin.",
                                                    fontSize = 12.sp,
                                                    color = palette.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                CompactDualCard(
                                        title = "Giao diện, đồng hồ và nền Widget",
                                        badgeText = if (showSeconds) "HH:mm:ss" else "HH:mm",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.CLOCK_THEME_BG,
                                        onToggle = { toggleSection(ExpandableSection.CLOCK_THEME_BG) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.CLOCK_THEME_BG,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Chỉ áp dụng cho kiểu Mr.Wind",
                                                fontSize = 12.sp,
                                                color = palette.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            FlatSwitchRow(
                                                title = "Hiển thị giây (chạy liên tục)",
                                                subtitle = "Định dạng HH:mm:ss trên đồng hồ",
                                                checked = showSeconds,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    if (checked) {
                                                        showSecondsWarningPopup = true
                                                    } else {
                                                        showSeconds = false
                                                        AppPrefs.setShowSeconds(context, false)
                                                        WeatherLunarWidget.updateAllWidgets(context)
                                                    }
                                                }
                                            )
                                            SectionHairline(palette)

                                            FlatSwitchRow(
                                                title = "Hiển thị lịch âm",
                                                subtitle = "Bật/tắt dòng thông tin Âm lịch",
                                                checked = showLunarDate,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    showLunarDate = checked
                                                    AppPrefs.setShowLunarDate(context, checked)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                            )
                                            SectionHairline(palette)

                                            FlatSwitchRow(
                                                title = "Hiển thị dương lịch",
                                                subtitle = "Bật/tắt dòng thứ và ngày tháng Dương lịch",
                                                checked = showSolarDate,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    showSolarDate = checked
                                                    AppPrefs.setShowSolarDate(context, checked)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                            )
                                            SectionHairline(palette)

                                            FlatSwitchRow(
                                                title = "Hiển thị địa điểm",
                                                subtitle = "Bật/tắt tên địa danh cập nhật thời tiết",
                                                checked = showLocationName,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    showLocationName = checked
                                                    AppPrefs.setShowLocationName(context, checked)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                            )
                                            SectionHairline(palette)

                                            FlatSwitchRow(
                                                title = "Hiển thị dự báo thời tiết",
                                                subtitle = "Bật/tắt dự báo thời tiết 7 ngày sắp tới",
                                                checked = showSevenDayForecast,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    showSevenDayForecast = checked
                                                    AppPrefs.setShowSevenDayForecast(context, checked)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                            )
                                            SectionHairline(palette)

                                            FlatSwitchRow(
                                                title = "Hiển thị hiệu ứng thời tiết",
                                                subtitle = "Nền tĩnh mô phỏng thời tiết hiện tại",
                                                checked = showWeatherEffect,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    showWeatherEffect = checked
                                                    AppPrefs.setShowWeatherEffect(context, checked)
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                }
                                            )

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Text(
                                                "Kiểu nền Widget trên màn hình chính",
                                                color = accentCompose,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            val bgLabels = listOf(
                                                "Mờ tối",
                                                "Mờ sáng",
                                                "Trong suốt",
                                                "Màu chủ đề",
                                                "Liquid Glass"
                                            )
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(top = 8.dp)
                                            ) {
                                                items(bgLabels.size) { idx ->
                                                    val selected = widgetBgMode == idx
                                                    GlassPillButton(
                                                        onClick = {
                                                            widgetBgMode = idx
                                                            AppPrefs.setWidgetBgMode(context, idx)
                                                            WeatherLunarWidget.updateAllWidgets(context)
                                                        },
                                                        accentColor = accentCompose,
                                                        palette = palette,
                                                        style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                                        cornerRadius = 12.dp,
                                                        contentPadding = PaddingValues(horizontal = 17.dp),
                                                        modifier = Modifier.height(34.dp)
                                                    ) {
                                                        Text(
                                                            bgLabels[idx],
                                                            fontSize = 14.sp,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                "Do HyperOS 4 (hoặc các launcher trên Android 17) vẽ sai nền nên hiện tại trước khi đổi sang nền mới, hãy chuyển sang Trong suốt rồi mới chuyển nhé!",
                                                color = palette.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier
                                                    .padding(top = 8.dp)
                                                    .fillMaxWidth()
                                                    .clipToBounds()
                                                    .basicMarquee(
                                                        iterations = Int.MAX_VALUE,
                                                        repeatDelayMillis = 900,
                                                        velocity = 24.dp
                                                    )
                                            )
                                        }
                                    }
                                }

                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "location_and_signature_section") {
                            CollapsibleSectionCard(
                                title = "Vị trí cập nhật thời tiết & Chữ ký trên Widget",
                                badgeText = if (autoLocation) "GPS" else "Tùy chọn",
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled,
                                expanded = expandedSection == ExpandableSection.LOCATION_SIGNATURE,
                                onToggle = { toggleSection(ExpandableSection.LOCATION_SIGNATURE) }
                            ) {
                                Text(
                                    "Chỉ áp dụng cho kiểu Mr.Wind",
                                    fontSize = 12.sp,
                                    color = palette.textSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                FlatSwitchRow(
                                    title = "Tự động theo vị trí hiện tại (GPS)",
                                    subtitle = "Tắt để nhập tên tìm địa điểm bất kỳ",
                                    checked = autoLocation,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onCheckedChange = { checked ->
                                        autoLocation = checked
                                        AppPrefs.setAutoLocation(context, checked)
                                        val missingLocationPerm = checked &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
                                            PackageManager.PERMISSION_GRANTED &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) !=
                                            PackageManager.PERMISSION_GRANTED
                                        if (missingLocationPerm) {
                                            // Xin quyền xong, launcher sẽ tự cập nhật vị trí
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        } else {
                                            scope.launch {
                                                syncWeatherData(refreshLocation = true)
                                            }
                                        }
                                    }
                                )

                                if (autoLocation) {
                                    SectionHairline(palette)
                                    FlatSwitchRow(
                                        title = "Tự động cập nhật GPS khi mở app",
                                        subtitle = "Tắt thì chỉ cập nhật khi bấm làm mới",
                                        checked = autoGpsOnOpen,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                // Bật: hỏi cảnh báo hao pin trước, bấm Ok mới lưu
                                                pendingBatteryWarningTarget = BatteryWarningTarget.GPS_ON_OPEN
                                            } else {
                                                autoGpsOnOpen = false
                                                AppPrefs.setAutoGpsOnOpen(context, false)
                                            }
                                        }
                                    )
                                }

                                if (!autoLocation) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    // Align.Bottom: ô nhập chừa 8dp phía trên cho nhãn nổi, nên canh theo đáy
                                    // để nút Tìm (cao 56dp) nằm đúng ngang phần khung của ô nhập.
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        ModernTextField(
                                            value = locationQuery,
                                            onValueChange = {
                                                locationQuery = it
                                                locationSearchMsg = null
                                            },
                                            label = "Nhập địa điểm (Ví dụ: Nghi Đức, Đà Lạt...)",
                                            accentColor = accentCompose,
                                            palette = palette,
                                            marqueeLabel = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassPopupFilledButton(
                                            palette = palette,
                                            onClick = {
                                                scope.launch {
                                                    isSearchingLocation = true
                                                    locationSearchMsg = null
                                                    val found = WeatherService.searchLocationsByName(locationQuery)
                                                    searchResults = found
                                                    if (found.isEmpty()) {
                                                        locationSearchMsg = "Không tìm thấy địa điểm phù hợp."
                                                    }
                                                    isSearchingLocation = false
                                                }
                                            },
                                            enabled = !isSearchingLocation,
                                            cornerRadius = 14.dp,
                                            containerColor = accentCompose,
                                            contentColor = palette.onAccentText,
                                            modifier = Modifier.height(56.dp)
                                        ) {
                                            Icon(Icons.Default.Search, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isSearchingLocation) "..." else "Tìm", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (locationSearchMsg != null) {
                                        Text(
                                            locationSearchMsg!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }

                                    searchResults.forEach { item ->
                                        val isCurrent = weather.locationName == item.displayName
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    val updatedCache = weather.copy(
                                                        locationName = item.displayName,
                                                        latitude = item.lat,
                                                        longitude = item.lon
                                                    )
                                                    AppPrefs.saveWeather(context, updatedCache)
                                                    weather = updatedCache
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                    scope.launch {
                                                        syncWeatherData(refreshLocation = false)
                                                    }
                                                }
                                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = if (isCurrent) accentCompose else palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    item.displayName,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) accentCompose else palette.textPrimary
                                                )
                                            }
                                            SectionHairline(palette, topPadding = 8.dp)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                SectionHairline(palette)
                                Spacer(modifier = Modifier.height(6.dp))

                                FlatSwitchRow(
                                    title = "Hiển thị chữ ký",
                                    subtitle = "Tắt nếu không muốn hiện chữ ký dưới Widget",
                                    checked = showSignature,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onCheckedChange = { checked ->
                                        showSignature = checked
                                        AppPrefs.setShowSignature(context, checked)
                                        WeatherLunarWidget.updateAllWidgets(context)
                                    }
                                )

                                if (showSignature) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ModernTextField(
                                        value = signature,
                                        onValueChange = { newText ->
                                            signature = newText
                                            AppPrefs.setSignature(context, newText)
                                            WeatherLunarWidget.updateAllWidgets(context)
                                        },
                                        label = "Nhập chữ ký (có dấu tiếng Việt)",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "font_scale_section") {
                            CollapsibleSectionCard(
                                title = "Kích cỡ chữ trên Widget",
                                badgeText = "1 – 20",
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled,
                                expanded = expandedSection == ExpandableSection.FONT_SCALE,
                                onToggle = { toggleSection(ExpandableSection.FONT_SCALE) }
                            ) {
                                Text(
                                    "Chỉ áp dụng cho kiểu Mr.Wind",
                                    fontSize = 12.sp,
                                    color = palette.textSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Điều chỉnh mức cỡ chữ cho từng thành phần trên Widget (Đồng hồ, Lịch âm: 1–20; Dương lịch + Địa điểm, Chữ ký: 1–10).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                ScaleSliderRow(
                                    label = "Đồng hồ",
                                    value = clockScale,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onValueChange = { v ->
                                        clockScale = v
                                        AppPrefs.setClockScale(context, v)
                                        WeatherLunarWidget.updateAllWidgets(context)
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ScaleSliderRow(
                                    label = "Lịch âm",
                                    value = lunarScale,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onValueChange = { v ->
                                        lunarScale = v
                                        AppPrefs.setLunarScale(context, v)
                                        WeatherLunarWidget.updateAllWidgets(context)
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ScaleSliderRow(
                                    label = "Dương lịch + Địa điểm",
                                    value = solarScale,
                                    maxValue = SOLAR_SIG_SCALE_MAX,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onValueChange = { v ->
                                        solarScale = v
                                        AppPrefs.setSolarScale(context, v)
                                        WeatherLunarWidget.updateAllWidgets(context)
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ScaleSliderRow(
                                    label = "Chữ ký",
                                    value = sigScale,
                                    maxValue = SOLAR_SIG_SCALE_MAX,
                                    accentColor = accentCompose,
                                    palette = palette,
                                    onValueChange = { v ->
                                        sigScale = v
                                        AppPrefs.setSigScale(context, v)
                                        WeatherLunarWidget.updateAllWidgets(context)
                                    }
                                )
                            }
                        }
                        }

                        if (contentTab == MainTab.REMINDERS) {
                        item(key = "todo_section") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(todoSectionBringIntoView)
                            ) {
                                CollapsibleSectionCard(
                                    title = "Việc cần làm hôm nay",
                                    badgeText = "${todoTasks.size}/${TodoHelper.MAX_TASKS_PER_DAY}",
                                    accentColor = accentCompose,
                                    palette = palette,
                                    bounceEnabled = cardBounceEnabled,
                                    expanded = expandedSection == ExpandableSection.TODO,
                                    onToggle = { toggleSection(ExpandableSection.TODO) }
                                ) {
                                    Text(
                                        "Tối đa 10 việc/ngày. Đúng giờ đặt sẽ hiện pop-up; tự động xóa hết lúc 00:00 ngày hôm sau.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        ModernTextField(
                                            value = todoHourInput,
                                            onValueChange = {
                                                todoHourInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                todoError = null
                                            },
                                            label = "Giờ (0-23)",
                                            accentColor = accentCompose,
                                            palette = palette,
                                            modifier = Modifier
                                                .weight(1f)
                                                .onFocusChanged { focusState ->
                                                    if (focusState.isFocused) {
                                                        scope.launch {
                                                            delay(180)
                                                            todoSectionBringIntoView.bringIntoView()
                                                        }
                                                    }
                                                }
                                        )
                                        ModernTextField(
                                            value = todoMinuteInput,
                                            onValueChange = {
                                                todoMinuteInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                todoError = null
                                            },
                                            label = "Phút (0-59)",
                                            accentColor = accentCompose,
                                            palette = palette,
                                            modifier = Modifier
                                                .weight(1f)
                                                .onFocusChanged { focusState ->
                                                    if (focusState.isFocused) {
                                                        scope.launch {
                                                            delay(180)
                                                            todoSectionBringIntoView.bringIntoView()
                                                        }
                                                    }
                                                }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    ModernTextField(
                                        value = todoTitleInput,
                                        onValueChange = {
                                            todoTitleInput = it
                                            todoError = null
                                        },
                                        label = "Nội dung việc cần làm",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { focusState ->
                                                if (focusState.isFocused) {
                                                    scope.launch {
                                                        delay(180)
                                                        todoSectionBringIntoView.bringIntoView()
                                                    }
                                                }
                                            }
                                    )

                                    if (todoError != null) {
                                        Text(
                                            todoError!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    GlassPillButton(
                                        onClick = {
                                            val currentList = TodoHelper.ensureCurrentDayOrReset(context)
                                            if (currentList.size >= TodoHelper.MAX_TASKS_PER_DAY) {
                                                todoError = "Mỗi ngày chỉ được thêm tối đa ${TodoHelper.MAX_TASKS_PER_DAY} việc cần làm."
                                                return@GlassPillButton
                                            }
                                            val h = todoHourInput.toIntOrNull() ?: -1
                                            val m = todoMinuteInput.toIntOrNull() ?: -1
                                            val titleTrim = todoTitleInput.trim()
                                            if (h !in 0..23 || m !in 0..59) {
                                                todoError = "Vui lòng nhập giờ từ 0–23 và phút từ 0–59."
                                                return@GlassPillButton
                                            }
                                            if (titleTrim.isEmpty()) {
                                                todoError = "Vui lòng nhập nội dung việc cần làm."
                                                return@GlassPillButton
                                            }
                                            val newTask = TodoTaskItem(
                                                id = UUID.randomUUID().toString(),
                                                hour = h,
                                                minute = m,
                                                title = titleTrim
                                            )
                                            val updated = (currentList + newTask).sortedWith(
                                                compareBy({ it.hour }, { it.minute })
                                            )
                                            TodoHelper.saveTasks(context, updated, commitNow = true)
                                            TodoHelper.scheduleAllTodayAlarms(context, updated)
                                            todoTasks = updated
                                            todoTitleInput = ""
                                            todoError = null
                                        },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.SOLID,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.AddTask, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Thêm việc cần làm", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    if (todoTasks.isEmpty()) {
                                        Text(
                                            "Hôm nay chưa có việc cần làm nào.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    } else {
                                        Column {
                                            todoTasks.forEachIndexed { idx, task ->
                                                if (idx > 0) SectionHairline(palette)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text(
                                                            task.timeFormatted,
                                                            color = accentCompose,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            style = MaterialTheme.typography.labelLarge
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            task.title,
                                                            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                            color = if (task.isDone) palette.textSecondary else palette.textPrimary,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val updated = todoTasks.filterNot { it.id == task.id }
                                                            TodoHelper.saveTasks(context, updated, commitNow = true)
                                                            TodoHelper.scheduleAllTodayAlarms(context, updated)
                                                            todoTasks = updated
                                                        }
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Xóa việc cần làm",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.CALENDAR) {
                        item(key = "lunar_and_age_row_section") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CompactDualCard(
                                        title = "Tra cứu lịch âm",
                                        badgeText = "${lunarHistory.size} lưu",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.LUNAR_LOOKUP,
                                        onToggle = { toggleSection(ExpandableSection.LUNAR_LOOKUP) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.LUNAR_LOOKUP,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(lookupSectionBringIntoView)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Nhập ngày, tháng, năm dương lịch và bấm Tìm kiếm để xem thông báo lịch âm.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                ModernTextField(
                                                    value = lookupDayInput,
                                                    onValueChange = {
                                                        lookupDayInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        lookupError = null
                                                    },
                                                    label = "Ngày",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    lookupSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                                ModernTextField(
                                                    value = lookupMonthInput,
                                                    onValueChange = {
                                                        lookupMonthInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        lookupError = null
                                                    },
                                                    label = "Tháng",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    lookupSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                                ModernTextField(
                                                    value = lookupYearInput,
                                                    onValueChange = {
                                                        lookupYearInput = it.filter { ch -> ch.isDigit() }.take(4)
                                                        lookupError = null
                                                    },
                                                    label = "Năm",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1.35f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    lookupSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                            }

                                            if (lookupError != null) {
                                                Text(
                                                    lookupError!!,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            GlassPillButton(
                                                onClick = {
                                                    val d = lookupDayInput.toIntOrNull() ?: 0
                                                    val m = lookupMonthInput.toIntOrNull() ?: 0
                                                    val y = lookupYearInput.toIntOrNull() ?: 0
                                                    if (y !in 1900..2100 || m !in 1..12 || d !in 1..31) {
                                                        lookupError = "Vui lòng nhập ngày (1–31), tháng (1–12), năm (1900–2100) hợp lệ."
                                                        return@GlassPillButton
                                                    }
                                                    try {
                                                        performLunarLookup(d, m, y)
                                                        lookupError = null
                                                    } catch (_: Exception) {
                                                        lookupError = "Ngày dương lịch không tồn tại (ví dụ 30/02 hoặc 31/04)."
                                                    }
                                                },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                style = GlassPillStyle.SOLID,
                                                cornerRadius = 16.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(46.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.Search, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tìm kiếm", fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.History,
                                                        contentDescription = null,
                                                        tint = accentCompose,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        "Lịch sử tìm kiếm (${lunarHistory.size})",
                                                        color = palette.textPrimary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }

                                                if (lunarHistory.isNotEmpty()) {
                                                    GlassPillButton(
                                                        onClick = {
                                                            AppPrefs.clearLunarHistory(context)
                                                            lunarHistory = emptyList()
                                                            showHistoryClearedPopup = true
                                                        },
                                                        accentColor = accentCompose,
                                                        palette = palette,
                                                        style = GlassPillStyle.GLASS,
                                                        cornerRadius = 12.dp,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(
                                                                Icons.Default.DeleteSweep,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Xóa lịch sử", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            if (lunarHistory.isEmpty()) {
                                                Text(
                                                    "Chưa có lịch sử tra cứu nào.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textSecondary,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Column {
                                                    lunarHistory.forEachIndexed { idx, item ->
                                                        if (idx > 0) SectionHairline(palette)
                                                        val solarStr = remember(item.id) {
                                                            "${item.solarDay.toString().padStart(2, '0')}/${item.solarMonth.toString().padStart(2, '0')}/${item.solarYear}"
                                                        }
                                                        val freshSummary = remember(item.id) {
                                                            try {
                                                                convertSolarToLunarSummary(
                                                                    item.solarDay,
                                                                    item.solarMonth,
                                                                    item.solarYear
                                                                )
                                                            } catch (_: Exception) {
                                                                item.lunarSummary
                                                            }
                                                        }
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    lookupDayInput = item.solarDay.toString()
                                                                    lookupMonthInput = item.solarMonth.toString()
                                                                    lookupYearInput = item.solarYear.toString()
                                                                    lunarResultPopup = LunarResultPopupData(
                                                                        solarLabel = "Dương lịch: $solarStr",
                                                                        lunarSummary = freshSummary
                                                                    )
                                                                }
                                                                .padding(vertical = 10.dp)
                                                        ) {
                                                            Text(
                                                                "📅 Dương: $solarStr",
                                                                color = accentCompose,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                            Text(
                                                                freshSummary,
                                                                color = palette.textPrimary,
                                                                fontWeight = FontWeight.Medium,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                modifier = Modifier.padding(top = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                CompactDualCard(
                                        title = "Tính tuổi",
                                        badgeText = "${ageHistory.size} lưu",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.AGE_CALC,
                                        onToggle = { toggleSection(ExpandableSection.AGE_CALC) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.AGE_CALC,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(ageSectionBringIntoView)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Nhập ngày, tháng, năm sinh để tính số tuổi kèm số tháng tính đến hiện tại.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                ModernTextField(
                                                    value = ageDayInput,
                                                    onValueChange = {
                                                        ageDayInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        ageError = null
                                                    },
                                                    label = "Ngày",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    ageSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                                ModernTextField(
                                                    value = ageMonthInput,
                                                    onValueChange = {
                                                        ageMonthInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        ageError = null
                                                    },
                                                    label = "Tháng",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    ageSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                                ModernTextField(
                                                    value = ageYearInput,
                                                    onValueChange = {
                                                        ageYearInput = it.filter { ch -> ch.isDigit() }.take(4)
                                                        ageError = null
                                                    },
                                                    label = "Năm",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1.35f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    ageSectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                            }

                                            if (ageError != null) {
                                                Text(
                                                    ageError!!,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            GlassPillButton(
                                                onClick = {
                                                    val d = ageDayInput.toIntOrNull() ?: 0
                                                    val m = ageMonthInput.toIntOrNull() ?: 0
                                                    val y = ageYearInput.toIntOrNull() ?: 0
                                                    val currentYear = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                                                        .get(Calendar.YEAR)
                                                    if (y !in 1900..currentYear || m !in 1..12 || d !in 1..31) {
                                                        ageError = "Vui lòng nhập ngày (1–31), tháng (1–12), năm sinh (1900–$currentYear) hợp lệ."
                                                        return@GlassPillButton
                                                    }
                                                    try {
                                                        performAgeCalculation(d, m, y)
                                                        ageError = null
                                                    } catch (_: IllegalArgumentException) {
                                                        ageError = "Ngày sinh không được lớn hơn ngày hiện tại."
                                                    } catch (_: Exception) {
                                                        ageError = "Ngày sinh không tồn tại trên lịch dương."
                                                    }
                                                },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                style = GlassPillStyle.SOLID,
                                                cornerRadius = 16.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(46.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.PersonSearch, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tính tuổi", fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.History,
                                                        contentDescription = null,
                                                        tint = accentCompose,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        "Lịch sử tính tuổi (${ageHistory.size})",
                                                        color = palette.textPrimary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }

                                                if (ageHistory.isNotEmpty()) {
                                                    GlassPillButton(
                                                        onClick = {
                                                            AppPrefs.clearAgeHistory(context)
                                                            ageHistory = emptyList()
                                                            showAgeHistoryClearedPopup = true
                                                        },
                                                        accentColor = accentCompose,
                                                        palette = palette,
                                                        style = GlassPillStyle.GLASS,
                                                        cornerRadius = 12.dp,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(
                                                                Icons.Default.DeleteSweep,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Xóa lịch sử", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            if (ageHistory.isEmpty()) {
                                                Text(
                                                    "Chưa có lịch sử tính tuổi nào.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textSecondary,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Column {
                                                    ageHistory.forEachIndexed { idx, item ->
                                                        if (idx > 0) SectionHairline(palette)
                                                        val birthStr = remember(item.id) {
                                                            "${item.birthDay.toString().padStart(2, '0')}/${item.birthMonth.toString().padStart(2, '0')}/${item.birthYear}"
                                                        }
                                                        val liveCalc = remember(item.id) {
                                                            try {
                                                                calculateAgeFromNow(item.birthDay, item.birthMonth, item.birthYear)
                                                            } catch (_: Exception) {
                                                                null
                                                            }
                                                        }
                                                        val displayAge = liveCalc?.summary ?: item.ageSummary
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    ageDayInput = item.birthDay.toString()
                                                                    ageMonthInput = item.birthMonth.toString()
                                                                    ageYearInput = item.birthYear.toString()
                                                                    val curStr = liveCalc?.currentLabel ?: run {
                                                                        val c = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                                                                        "${c.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')}/${(c.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}/${c.get(Calendar.YEAR)}"
                                                                    }
                                                                    ageResultPopup = AgeResultPopupData(
                                                                        birthLabel = "Ngày sinh: $birthStr",
                                                                        currentLabel = "Tính đến ngày: $curStr",
                                                                        ageSummary = displayAge
                                                                    )
                                                                }
                                                                .padding(vertical = 10.dp)
                                                        ) {
                                                            Text(
                                                                "🎂 Sinh: $birthStr",
                                                                color = palette.textPrimary,
                                                                fontWeight = FontWeight.SemiBold,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                            Text(
                                                                displayAge,
                                                                color = accentCompose,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                modifier = Modifier.padding(top = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                            }
                        }
                        }

                        if (contentTab == MainTab.CALENDAR) {
                        item(key = "good_bad_day_section") {
                            GoodBadDayExpandableSection(
                                expanded = expandedSection == ExpandableSection.GOOD_BAD_DAY,
                                onToggle = { toggleSection(ExpandableSection.GOOD_BAD_DAY) },
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled,
                                onShowAdvicePopup = { advice -> goodBadAdvicePopup = advice }
                            )
                        }
                        }

                        if (contentTab == MainTab.CALENDAR) {
                        item(key = "tuvi_canchi_section") {
                            TuViCanChiSection(
                                expanded = expandedSection == ExpandableSection.TUVI_CANCHI,
                                onToggle = {
                                    val willOpen = expandedSection != ExpandableSection.TUVI_CANCHI
                                    toggleSection(ExpandableSection.TUVI_CANCHI)
                                    // Huy hiệu Chuyên gia tướng số: mỗi ngày mở thẻ Tử vi / Can chi tính 1 lần (không cần liên tiếp)
                                    if (willOpen) recordBadgeProgress(BadgeTrack.TUVI)
                                },
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled
                            )
                        }
                        item(key = "tarot_section") {
                            TarotSection(
                                expanded = expandedSection == ExpandableSection.TAROT,
                                onToggle = { toggleSection(ExpandableSection.TAROT) },
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled
                            )
                        }
                        item(key = "natal_chart_section") {
                            NatalChartSection(
                                expanded = expandedSection == ExpandableSection.NATAL_CHART,
                                onToggle = { toggleSection(ExpandableSection.NATAL_CHART) },
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled
                            )
                        }
                        }

                        if (contentTab == MainTab.REMINDERS) {
                        item(key = "birthday_and_holiday_row_section") {
                            val activeHolidayCount = if (holidayReminderEnabled) enabledHolidayIds.size else 0

                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CompactDualCard(
                                        title = "Nhắc ngày sinh nhật",
                                        badgeText = "${birthdays.size}/10",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.BIRTHDAY,
                                        onToggle = { toggleSection(ExpandableSection.BIRTHDAY) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.BIRTHDAY,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(bdaySectionBringIntoView)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Tự động hiện Pop-up khi mở app và gửi thông báo 1 lần/ngày vào đúng ngày sinh nhật.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))

                                            ModernTextField(
                                                value = bdayNameInput,
                                                onValueChange = {
                                                    bdayNameInput = it
                                                    bdayError = null
                                                },
                                                label = "Tên người sinh nhật",
                                                accentColor = accentCompose,
                                                palette = palette,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { focusState ->
                                                        if (focusState.isFocused) {
                                                            scope.launch {
                                                                delay(180)
                                                                bdaySectionBringIntoView.bringIntoView()
                                                            }
                                                        }
                                                    }
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))

                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ModernTextField(
                                                    value = bdayDayInput,
                                                    onValueChange = {
                                                        bdayDayInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        bdayError = null
                                                    },
                                                    label = "Ngày (1-31)",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    bdaySectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                                ModernTextField(
                                                    value = bdayMonthInput,
                                                    onValueChange = {
                                                        bdayMonthInput = it.filter { ch -> ch.isDigit() }.take(2)
                                                        bdayError = null
                                                    },
                                                    label = "Tháng (1-12)",
                                                    accentColor = accentCompose,
                                                    palette = palette,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onFocusChanged { focusState ->
                                                            if (focusState.isFocused) {
                                                                scope.launch {
                                                                    delay(180)
                                                                    bdaySectionBringIntoView.bringIntoView()
                                                                }
                                                            }
                                                        }
                                                )
                                            }

                                            if (bdayError != null) {
                                                Text(
                                                    bdayError!!,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            GlassPillButton(
                                                onClick = {
                                                    if (birthdays.size >= 10) {
                                                        bdayError = "Đã đạt giới hạn tối đa 10 ngày sinh nhật."
                                                        return@GlassPillButton
                                                    }
                                                    val nameTrim = bdayNameInput.trim()
                                                    val d = bdayDayInput.toIntOrNull() ?: 0
                                                    val m = bdayMonthInput.toIntOrNull() ?: 0
                                                    if (nameTrim.isEmpty()) {
                                                        bdayError = "Vui lòng nhập tên."
                                                        return@GlassPillButton
                                                    }
                                                    if (d !in 1..31 || m !in 1..12) {
                                                        bdayError = "Ngày phải từ 1–31 và tháng từ 1–12."
                                                        return@GlassPillButton
                                                    }
                                                    val updated = birthdays + BirthdayItem(
                                                        id = UUID.randomUUID().toString(),
                                                        name = nameTrim,
                                                        day = d,
                                                        month = m
                                                    )
                                                    birthdays = updated
                                                    AppPrefs.saveBirthdays(context, updated)
                                                    bdayNameInput = ""
                                                    bdayError = null
                                                    BirthdayHelper.notifyTodayBirthdaysOncePerDay(context)
                                                    // Vừa thêm sinh nhật rơi vào hôm nay: hiện pop-up ngay
                                                    if (BirthdayHelper.getTodayBirthdays(context).any {
                                                            it.name == nameTrim && it.day == d && it.month == m
                                                        }
                                                    ) {
                                                        showBirthdayPopup = true
                                                    }
                                                },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                style = GlassPillStyle.SOLID,
                                                cornerRadius = 16.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(46.dp)
                                            ) {
                                                Text("Thêm ngày sinh nhật", fontWeight = FontWeight.Bold)
                                            }

                                            if (birthdays.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Column {
                                                    birthdays.forEachIndexed { idx, item ->
                                                        if (idx > 0) SectionHairline(palette)
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                "🎂 ${item.name} — ${item.day.toString().padStart(2, '0')}/${item.month.toString().padStart(2, '0')}",
                                                                color = palette.textPrimary,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                            IconButton(
                                                                onClick = {
                                                                    val updated = birthdays.filterNot { it.id == item.id }
                                                                    birthdays = updated
                                                                    AppPrefs.saveBirthdays(context, updated)
                                                                }
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.Delete,
                                                                    contentDescription = "Xóa sinh nhật",
                                                                    tint = MaterialTheme.colorScheme.error
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                CompactDualCard(
                                        title = "Nhắc ngày lễ & kỷ niệm",
                                        badgeText = if (holidayReminderEnabled) "$activeHolidayCount bật" else "Tắt",
                                        accentColor = accentCompose,
                                        palette = palette,
                                        bounceEnabled = cardBounceEnabled,
                                        expanded = expandedSection == ExpandableSection.HOLIDAY,
                                        onToggle = { toggleSection(ExpandableSection.HOLIDAY) }
                                    )

                                AnimatedVisibility(
                                    visible = expandedSection == ExpandableSection.HOLIDAY,
                                    enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
                                    exit = fadeOut(tween(100))
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color.Transparent,
                                        contentColor = palette.textPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(palette.liquidGlassBrush)
                                            .border(1.3.dp, accentCompose.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            FlatSwitchRow(
                                                title = "Nhắc ngày Rằm & Mùng 1",
                                                subtitle = if (ramMung1ReminderEnabled)
                                                    "Đang bật nhắc ngày Rằm (15) & Mùng 1 Âm lịch (trước 1 ngày & đúng ngày)"
                                                else
                                                    "Gạt bật để nhận thông báo & Pop-up trước 1 ngày và đúng ngày Rằm, Mùng 1",
                                                checked = ramMung1ReminderEnabled,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    ramMung1ReminderEnabled = checked
                                                    AppPrefs.setRamMung1ReminderEnabled(context, checked)
                                                    if (checked) {
                                                        BirthdayHelper.notifyTodayRamMung1OncePerDay(context)
                                                    }
                                                    activeRamMung1Alerts = BirthdayHelper.getActiveRamMung1AlertsForToday(context)
                                                    if (checked && activeRamMung1Alerts.isNotEmpty()) {
                                                        showRamMung1Popup = true
                                                    }
                                                }
                                            )

                                            SectionHairline(palette)
                                            Spacer(modifier = Modifier.height(10.dp))

                                            LunarCustomEventsManagerCard(
                                                events = lunarCustomEvents,
                                                onEventsChange = { lunarCustomEvents = it },
                                                titleInput = customLunarEventTitleInput,
                                                onTitleInputChange = { customLunarEventTitleInput = it },
                                                dayInput = customLunarEventDayInput,
                                                onDayInputChange = { customLunarEventDayInput = it },
                                                monthInput = customLunarEventMonthInput,
                                                onMonthInputChange = { customLunarEventMonthInput = it },
                                                isLeapMonth = customLunarEventLeap,
                                                onLeapMonthChange = { customLunarEventLeap = it },
                                                errorText = customLunarEventError,
                                                onErrorChange = { customLunarEventError = it },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                scope = scope,
                                                snackbarHostState = snackbarHostState,
                                                onPersist = { updated ->
                                                    AppPrefs.saveLunarCustomEvents(context, updated)
                                                    activeHolidayAlerts = BirthdayHelper.getActiveHolidaysForToday(context)
                                                }
                                            )

                                            SectionHairline(palette)
                                            Spacer(modifier = Modifier.height(10.dp))

                                            FlatSwitchRow(
                                                title = "Bật nhắc tất cả ngày lễ / kỷ niệm",
                                                subtitle = if (holidayReminderEnabled)
                                                    "Đang bật nhắc toàn bộ ${enabledHolidayIds.size} ngày lễ đã lưu (trước 1 ngày & đúng ngày)"
                                                else
                                                    "Gạt bật để bật nhắc hết tất cả các ngày lễ đã lưu",
                                                checked = holidayReminderEnabled,
                                                accentColor = accentCompose,
                                                palette = palette,
                                                onCheckedChange = { checked ->
                                                    holidayReminderEnabled = checked
                                                    AppPrefs.setHolidayReminderEnabled(context, checked)
                                                    if (checked) {
                                                        val allIds = BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS
                                                            .map { it.id }
                                                            .toSet()
                                                        enabledHolidayIds = allIds
                                                        AppPrefs.setEnabledHolidayIds(context, allIds)
                                                        BirthdayHelper.notifyTodayHolidaysOncePerDay(context)
                                                    }
                                                    activeHolidayAlerts = BirthdayHelper.getActiveHolidaysForToday(context)
                                                }
                                            )

                                            SectionHairline(palette)
                                            Spacer(modifier = Modifier.height(10.dp))

                                            Text(
                                                "Danh sách ngày lễ sẽ được nhắc (tính theo năm $currentSolarYear):",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Column {
                                                BirthdayHelper.DEFAULT_VIETNAM_AND_INTERNATIONAL_HOLIDAYS.forEachIndexed { idx, holiday ->
                                                    if (idx > 0) SectionHairline(palette)
                                                    val isReminded = holidayReminderEnabled && (holiday.id in enabledHolidayIds)
                                                    val resolvedSolar = remember(holiday.id, currentSolarYear) {
                                                        BirthdayHelper.resolveSolarDateForHoliday(holiday, currentSolarYear)
                                                    }
                                                    val typeTag = if (holiday.calendarType == HolidayCalendarType.LUNAR) {
                                                        "Âm ${holiday.day}/${holiday.month}"
                                                    } else {
                                                        "Dương ${holiday.day.toString().padStart(2, '0')}/${holiday.month.toString().padStart(2, '0')}"
                                                    }
                                                    val solarNote = resolvedSolar?.let { (sd, sm, sy) ->
                                                        "Dương: ${sd.toString().padStart(2, '0')}/${sm.toString().padStart(2, '0')}/$sy"
                                                    } ?: ""

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 8.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                holiday.title,
                                                                color = if (isReminded) palette.textPrimary else palette.textSecondary,
                                                                fontWeight = FontWeight.SemiBold,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                            Text(
                                                                if (solarNote.isNotEmpty()) "$typeTag • $solarNote" else typeTag,
                                                                color = if (isReminded) accentCompose else palette.textSecondary,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                modifier = Modifier.padding(top = 2.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            if (isReminded) "Đang nhắc" else "Tắt",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (isReminded) accentCompose else palette.textSecondary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                            }
                        }
                        }

                        if (contentTab == MainTab.REMINDERS) {
                        item(key = "weather_alert_section") {
                            val onWeatherAlertToggle: (Boolean) -> Unit = { checked ->
                                weatherAlertEnabled = checked
                                AppPrefs.setWeatherAlertEnabled(context, checked)
                                if (checked) {
                                    scope.launch {
                                        // Làm mới dữ liệu theo giờ để cảnh báo chính xác
                                        syncWeatherData(refreshLocation = false)
                                        activeWeatherAlerts = WeatherAlertHelper.getAlertsForToday(context)
                                        if (activeWeatherAlerts.isNotEmpty()) {
                                            WeatherAlertHelper.notifyAlertsOncePerDay(
                                                context,
                                                ignoreMorningWindow = true
                                            )
                                            showWeatherAlertPopup = true
                                            WeatherAlertHelper.markPopupShown(context, activeWeatherAlerts)
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Hôm nay chưa có cảnh báo thời tiết đáng chú ý",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                } else {
                                    showWeatherAlertPopup = false
                                    WeatherAlertHelper.cancelNotification(context)
                                }
                            }
                            val weatherAlertSubtitle = when {
                                !weatherAlertEnabled -> "Bật để nhận thông báo & pop-up khi có mưa, nắng nóng hoặc UV cao"
                                activeWeatherAlerts.isEmpty() -> "Hôm nay chưa có cảnh báo đáng chú ý"
                                else -> activeWeatherAlerts.joinToString("  •  ") { "${it.emoji} ${it.message}" }
                            }

                            // Thẻ cao 60dp, cùng kiểu với các thẻ mục khác
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Transparent,
                                contentColor = palette.textPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp)
                                    .glassHeaderSurface(palette, accentCompose, weatherAlertEnabled, RoundedCornerShape(20.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (weatherAlertEnabled) accentCompose
                                                    else accentCompose.copy(alpha = 0.65f)
                                                )
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Cảnh báo thời tiết thông minh",
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clipToBounds()
                                                    .basicMarquee(
                                                        iterations = Int.MAX_VALUE,
                                                        repeatDelayMillis = 1200,
                                                        velocity = 24.dp
                                                    )
                                            )
                                            Text(
                                                text = weatherAlertSubtitle,
                                                fontSize = 11.sp,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 2.dp)
                                                    .clipToBounds()
                                                    .basicMarquee(
                                                        iterations = Int.MAX_VALUE,
                                                        repeatDelayMillis = 1200,
                                                        velocity = 24.dp
                                                    )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    GlassSwitch(
                                        checked = weatherAlertEnabled,
                                        onCheckedChange = onWeatherAlertToggle,
                                        accentColor = accentCompose,
                                        palette = palette
                                    )
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "backup_restore_section") {
                            CollapsibleSectionCard(
                                title = "Sao lưu và khôi phục",
                                badgeText = "File",
                                accentColor = accentCompose,
                                palette = palette,
                                bounceEnabled = cardBounceEnabled,
                                expanded = expandedSection == ExpandableSection.BACKUP_RESTORE,
                                onToggle = { toggleSection(ExpandableSection.BACKUP_RESTORE) }
                            ) {
                                Text(
                                    "Xuất cài đặt, lịch sử, ghi chú ngày Âm lịch, sinh nhật, ngày kỷ niệm Âm lịch, điểm danh và huy hiệu ra 1 file để không mất dữ liệu khi đổi điện thoại.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPillButton(
                                        onClick = {
                                            backupMessage = null
                                            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_TITLE, BackupHelper.suggestedFileName())
                                            }
                                            try {
                                                backupExportLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Máy không mở được hộp thoại lưu file", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        enabled = !backupBusy,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.SOLID,
                                        cornerRadius = 16.dp,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("📤 Xuất file", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            backupMessage = null
                                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "*/*"
                                                putExtra(
                                                    Intent.EXTRA_MIME_TYPES,
                                                    arrayOf("application/json", "text/plain", "application/octet-stream")
                                                )
                                            }
                                            try {
                                                backupImportLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Máy không mở được hộp thoại chọn file", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        enabled = !backupBusy,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.GLASS,
                                        cornerRadius = 16.dp,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("📥 Nhập file", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }

                                backupMessage?.let { msg ->
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    "📖 Nhật kí (file riêng, kèm cả ảnh nền)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPillButton(
                                        onClick = {
                                            if (diaryState.pinEnabled && !diaryState.unlocked) {
                                                Toast.makeText(
                                                    context,
                                                    "Hãy mở khóa tab Nhật kí (nhập mã PIN) trước khi sao lưu",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } else {
                                                backupMessage = null
                                                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                                    addCategory(Intent.CATEGORY_OPENABLE)
                                                    type = "application/json"
                                                    putExtra(Intent.EXTRA_TITLE, DiaryStore.suggestedBackupFileName())
                                                }
                                                try {
                                                    diaryExportLauncher.launch(intent)
                                                } catch (_: Exception) {
                                                    Toast.makeText(context, "Máy không mở được hộp thoại lưu file", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        },
                                        enabled = !backupBusy,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.SOLID,
                                        cornerRadius = 16.dp,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("📤 Xuất nhật kí", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            backupMessage = null
                                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "*/*"
                                                putExtra(
                                                    Intent.EXTRA_MIME_TYPES,
                                                    arrayOf("application/json", "text/plain", "application/octet-stream")
                                                )
                                            }
                                            try {
                                                diaryImportLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Máy không mở được hộp thoại chọn file", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        enabled = !backupBusy,
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.GLASS,
                                        cornerRadius = 16.dp,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("📥 Nhập nhật kí", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    "Chuyển máy: cài ứng dụng trên điện thoại mới, mở thẻ này và bấm \"Nhập file\". " +
                                        "File có thông tin cá nhân (sinh nhật, ghi chú) nên hãy giữ cẩn thận. " +
                                        "Không gồm việc cần làm trong ngày và dữ liệu thời tiết tạm (sẽ tự cập nhật lại).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "bug_report_section") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(feedbackSectionBringIntoView)
                            ) {
                                CollapsibleSectionCard(
                                    title = "Báo cáo lỗi và đề xuất",
                                    badgeText = "Email",
                                    accentColor = accentCompose,
                                    palette = palette,
                                    bounceEnabled = cardBounceEnabled,
                                    expanded = expandedSection == ExpandableSection.BUG_REPORT,
                                    onToggle = { toggleSection(ExpandableSection.BUG_REPORT) }
                                ) {
                                    Text(
                                        "Chọn loại phản hồi và nhập nội dung để mở trình gửi mail tới $FEEDBACK_EMAIL (kèm thông tin phiên bản & thiết bị).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FeedbackCategory.entries.forEach { category ->
                                            val selected = feedbackCategory == category
                                            GlassPillButton(
                                                onClick = {
                                                    feedbackCategory = category
                                                    feedbackError = null
                                                },
                                                accentColor = accentCompose,
                                                palette = palette,
                                                style = if (selected) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                                cornerRadius = 12.dp,
                                                contentPadding = PaddingValues(horizontal = 17.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text(
                                                    category.label,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    GlassInputField(
                                        accentColor = accentCompose,
                                        palette = palette,
                                        value = feedbackMessageInput,
                                        onValueChange = {
                                            feedbackMessageInput = it
                                            feedbackError = null
                                        },
                                        label = {
                                            Text(
                                                if (feedbackCategory == FeedbackCategory.BUG)
                                                    "Mô tả lỗi bạn gặp phải..."
                                                else
                                                    "Chia sẻ ý tưởng hoặc tính năng bạn mong muốn...",
                                                color = palette.textSecondary
                                            )
                                        },
                                        minLines = 3,
                                        maxLines = 6,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { focusState ->
                                                if (focusState.isFocused) {
                                                    scope.launch {
                                                        delay(180)
                                                        feedbackSectionBringIntoView.bringIntoView()
                                                    }
                                                }
                                            }
                                    )

                                    if (feedbackError != null) {
                                        Text(
                                            feedbackError!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    GlassPopupFilledButton(
                                        palette = palette,
                                        onClick = {
                                            val trimmed = feedbackMessageInput.trim()
                                            if (trimmed.isEmpty()) {
                                                feedbackError = "Vui lòng nhập nội dung trước khi gửi."
                                                return@GlassPopupFilledButton
                                            }
                                            feedbackError = null
                                            sendFeedbackViaMail(
                                                context = context,
                                                category = feedbackCategory,
                                                message = trimmed,
                                                locationName = weather.locationName,
                                                isDark = palette.isDark
                                            )
                                        },
                                        cornerRadius = 16.dp,
                                        containerColor = accentCompose,
                                        contentColor = palette.onAccentText,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                    ) {
                                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gửi qua Email", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        }

                        if (contentTab == MainTab.SETTINGS) {
                        item(key = "bottom_contact_button_row") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 8.dp)
                            ) {
                                BottomDownloadCircleButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    isActive = canAnimateVisuals,
                                    tooltipText = "Kiểm tra cập nhật",
                                    onClick = { showDownloadPopup = true }
                                )
                                BottomContactCircleButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    isActive = canAnimateVisuals,
                                    tooltipText = "Thông tin",
                                    onClick = { showContactPopup = true }
                                )
                            }
                        }
                        }
                    }
                
                        // Điểm gốc của hiệu ứng = vị trí nút kính lúp (tính theo bề rộng thẻ)
                        val searchOriginFraction = if (searchButtonBounds.width > 0f) {
                            val sidePad = with(LocalDensity.current) { 16.dp.toPx() }
                            val cardW = (context.resources.displayMetrics.widthPixels - 2 * sidePad).coerceAtLeast(1f)
                            ((searchButtonBounds.center.x - sidePad) / cardW).coerceIn(0.05f, 0.95f)
                        } else 0.62f
                        FeatureSearchCard(
                            visible = showFeatureSearch,
                            query = featureSearchQuery,
                            onQueryChange = { featureSearchQuery = it },
                            onSearch = { performFeatureSearch() },
                            results = featureSearchResults,
                            onPick = { navigateToFeature(it) },
                            accentColor = accentCompose,
                            palette = palette,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(innerPadding)
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .onGloballyPositioned { searchCardBounds = it.boundsInRoot() },
                            originFraction = searchOriginFraction
                        )

                        // Ô tìm trong nhật kí (chỉ tìm trong nhật kí, bấm kết quả để nhảy tới nhật kí ngày đó)
                        val diaryOriginFraction = if (diaryState.searchButtonBounds.width > 0f) {
                            val sidePad = with(LocalDensity.current) { 16.dp.toPx() }
                            val cardW = (context.resources.displayMetrics.widthPixels - 2 * sidePad).coerceAtLeast(1f)
                            ((diaryState.searchButtonBounds.center.x - sidePad) / cardW).coerceIn(0.05f, 0.95f)
                        } else 0.62f
                        DiarySearchCard(
                            state = diaryState,
                            palette = palette,
                            accent = accentCompose,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(innerPadding)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            originFraction = diaryOriginFraction
                        )
                    }
}

                // Thanh tab nổi kiểu Liquid Glass (bấm hoặc kéo để chọn)
                var mainTabBarHeightPx by remember { mutableIntStateOf(0) }
                MainBottomTabBar(
                    selected = selectedMainTab,
                    onSelect = { selectedMainTab = it },
                    accentColor = accentCompose,
                    palette = palette,
                    animateIcons = canAnimateVisuals,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                        .onGloballyPositioned { mainTabBarHeightPx = it.size.height }
                )

                // Nút + viết nhật kí: cố định ở cuối tab Nhật kí, ngay trên thanh tab, không bị cuộn đi
                DiaryAddButton(
                    state = diaryState,
                    palette = palette,
                    accent = accentCompose,
                    visible = contentTab == MainTab.JOURNAL && selectedMainTab == MainTab.JOURNAL,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp + with(LocalDensity.current) { mainTabBarHeightPx.toDp() } + 12.dp)
                )

                }

                // Các pop-up của nhật kí (viết/sửa, mã PIN, xóa...) nằm trên cùng, che cả thanh tab
                DiaryOverlays(
                    state = diaryState,
                    palette = palette,
                    accent = accentCompose
                )

                if (showAddManualEvent) {
                    ManualEventDialog(
                        palette = palette,
                        accent = accentCompose,
                        initialDateMillis = manualEventInitialMillis,
                        onDismiss = { showAddManualEvent = false },
                        onSaved = {
                            showAddManualEvent = false
                            manualEventRefresh++
                        }
                    )
                }

                // Pop-up chi tiết ngày: tờ lịch xé kiểu Liquid Glass
                AnimatedPopupOverlay(
                    visible = showMonthDetail,
                    onDismiss = { showMonthDetail = false },
                    dismissOnBackdropClick = true
                ) {
                    McTearOffSheet(
                        startDate = monthDetailDate,
                        palette = palette,
                        accent = accentCompose,
                        onClose = { showMonthDetail = false }
                    )
                }

                // Pop-up đồng bộ lịch: Google / Mi / file .ics
                AnimatedPopupOverlay(
                    visible = showCalendarSync,
                    onDismiss = { showCalendarSync = false },
                    dismissOnBackdropClick = true
                ) {
                    McSyncSheet(
                        palette = palette,
                        accent = accentCompose,
                        onChanged = { calendarSyncRefresh++ },
                        onClose = { showCalendarSync = false }
                    )
                }

                // Pop-up cập nhật tự động: có bản mới -> hỏi -> tải về -> mở trình cài đặt
                val lastUpdateInfoHolder = remember { arrayOfNulls<UpdateHelper.UpdateInfo>(1) }
                if (updateInfo != null) lastUpdateInfoHolder[0] = updateInfo
                AnimatedPopupOverlay(
                    visible = updateInfo != null,
                    onDismiss = {},
                    onBack = {
            // Đang tải thì Back = hủy tải (giống nút Hủy tải); còn lại = Để sau
            if (updateStage == 1) {
                updateJob?.cancel()
                updateJob = null
            }
            updateInfo = null
        },
                    dismissOnBackdropClick = false
                ) {
                    val shownUpdate = updateInfo ?: lastUpdateInfoHolder[0]
                    LiquidGlassPopupSurface(palette = palette) {
                        if (shownUpdate != null) {
                            UpdatePopupContent(
                                palette = palette,
                                accent = accentCompose,
                                info = shownUpdate,
                                localVersion = UpdateHelper.installedVersionName(appContext),
                                stage = updateStage,
                                progress = updateProgress,
                                needPermission = updateNeedPermission,
                                onConfirm = { startUpdateDownload() },
                                onLater = { updateInfo = null },
                                onCancelDownload = {
                                    updateJob?.cancel()
                                    updateJob = null
                                    updateInfo = null
                                },
                                onInstall = { attemptInstallUpdate() }
                            )
                        }
                    }
                }

                // Pop-up kiểm tra cập nhật thủ công (nút Tải xuống): đang kiểm tra / đã mới nhất / lỗi
                AnimatedPopupOverlay(
                    visible = showDownloadPopup,
                    onDismiss = {},
                    onBack = { if (manualCheckStage != 0) showDownloadPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    val dlTransition = rememberInfiniteTransition(label = "download_popup_anim")
                    val arrowBob by dlTransition.animateFloat(
                        initialValue = -6f,
                        targetValue = 8f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "download_arrow_bob"
                    )
                    val ringScale by dlTransition.animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.18f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "download_ring_scale"
                    )
                    val ringAlpha by dlTransition.animateFloat(
                        initialValue = 0.55f,
                        targetValue = 0.12f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "download_ring_alpha"
                    )

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Kiểm tra cập nhật",
                                style = MaterialTheme.typography.headlineSmall,
                                color = accentCompose,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(124.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(104.dp)
                                        .graphicsLayer {
                                            scaleX = ringScale
                                            scaleY = ringScale
                                            alpha = if (manualCheckStage == 0) ringAlpha else 0.12f
                                        }
                                        .clip(CircleShape)
                                        .background(accentCompose.copy(alpha = 0.30f))
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .background(accentCompose.copy(alpha = 0.16f))
                                        .border(2.dp, accentCompose.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    if (manualCheckStage == 0) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = accentCompose,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .graphicsLayer {
                                                    translationY = arrowBob.dp.toPx()
                                                }
                                        )
                                    } else {
                                        Text(
                                            text = if (manualCheckStage == 1) "✅" else "⚠️",
                                            fontSize = 44.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = when (manualCheckStage) {
                                    0 -> "Đang kiểm tra cập nhật..."
                                    1 -> "Bạn đang dùng phiên bản mới nhất (${UpdateHelper.installedVersionName(appContext)}). " +
                                        "Hiện chưa có bản cập nhật mới."
                                    else -> "Không kiểm tra được cập nhật. Hãy kiểm tra kết nối mạng rồi thử lại."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.popupTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            if (manualCheckStage == 1 && manualCheckNotes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Xem changelogs",
                                    fontSize = 12.sp,
                                    color = accentCompose,
                                    textDecoration = TextDecoration.Underline,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showChangelogPopup = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (manualCheckStage != 0) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (manualCheckStage == 2) {
                                        GlassPopupOutlinedButton(
                                            palette = palette,
                                            accentColor = accentCompose,
                                            onClick = { manualCheckTick++ },
                                            cornerRadius = 16.dp,
                                            contentColor = palette.popupTextPrimary,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Text("Thử lại", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    GlassPopupFilledButton(
                                        palette = palette,
                                        onClick = { showDownloadPopup = false },
                                        cornerRadius = 16.dp,
                                        containerColor = accentCompose,
                                        contentColor = palette.onAccentText,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            text = if (manualCheckStage == 2) "Đóng" else "Ok",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pop-up xem changelogs của phiên bản hiện tại (mở từ pop-up kiểm tra cập nhật)
                AnimatedPopupOverlay(
                    visible = showChangelogPopup,
                    onDismiss = { showChangelogPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Changelogs",
                                style = MaterialTheme.typography.headlineSmall,
                                color = accentCompose,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Phiên bản ${UpdateHelper.installedVersionName(appContext)}",
                                fontSize = 14.sp,
                                color = palette.popupTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = manualCheckNotes,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = palette.popupTextSecondary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showChangelogPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Ok", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Pop-up câu chúc ngẫu nhiên theo khung giờ + nút Ok
                AnimatedPopupOverlay(
                    visible = showGreetingPopup,
                    onDismiss = {},
                    onBack = { showGreetingPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = greetingPopupText,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showGreetingPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Ok",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up lắc lì xì: chờ lắc / đang mở bao
                AnimatedPopupOverlay(
                    visible = liXiStage == 1 || liXiStage == 2,
                    onDismiss = {},
                    onBack = { if (liXiStage == 1) liXiStage = 0 },
                    dismissOnBackdropClick = false
                ) {
                    val shaking = liXiStage == 2
                    val envTransition = rememberInfiniteTransition(label = "lixi_popup_anim")
                    val swingSlow by envTransition.animateFloat(
                        initialValue = -6f,
                        targetValue = 6f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "lixi_swing_slow"
                    )
                    val swingFast by envTransition.animateFloat(
                        initialValue = -18f,
                        targetValue = 18f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 110, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "lixi_swing_fast"
                    )
                    val liXiRed = Color(0xFFD32F2F)

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = if (shaking) "Đang mở bao lì xì..." else "Lắc lì xì đầu năm",
                                style = MaterialTheme.typography.headlineSmall,
                                color = liXiRed,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(120.dp)
                                    .graphicsLayer {
                                        rotationZ = if (shaking) swingFast else swingSlow
                                        translationX = if (shaking) swingFast * 0.6f.dp.toPx() else 0f
                                    }
                                    .clip(CircleShape)
                                    .background(liXiRed.copy(alpha = 0.14f))
                                    .border(2.5.dp, liXiRed, CircleShape)
                            ) {
                                Text(
                                    text = "🧧",
                                    fontSize = 70.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = if (shaking) {
                                    "Chờ một chút, lộc sắp tới rồi!"
                                } else {
                                    "Lắc điện thoại hoặc bấm nút bên dưới để nhận lì xì mùng Tết"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.popupTextPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Tiền tươi, thóc thật!",
                                fontSize = 11.sp,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { startLiXiShake() },
                                enabled = !shaking,
                                cornerRadius = 16.dp,
                                containerColor = liXiRed,
                                contentColor = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(text = "Lắc lì xì", fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            GlassPopupOutlinedButton(
                                palette = palette,
                                accentColor = accentCompose,
                                onClick = { liXiStage = 0 },
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Text(
                                    text = "Đóng",
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up kết quả lì xì: số tiền + lời chúc
                AnimatedPopupOverlay(
                    visible = liXiStage == 3,
                    onDismiss = {},
                    onBack = { liXiStage = 0 },
                    dismissOnBackdropClick = false
                ) {
                    val result = liXiResult
                    val liXiRed = Color(0xFFD32F2F)
                    LiquidGlassPopupSurface(palette = palette) {
                        if (result != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(text = "🧧", fontSize = 54.sp, maxLines = 1, softWrap = false)

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = "Lộc đầu năm của bạn",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.popupTextSecondary,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = formatLiXiAmount(result.amount),
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (palette.isDark) Color(0xFFFF6659) else liXiRed,
                                    maxLines = 1,
                                    softWrap = false
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = liXiLuckyNote(result.amount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accentCompose,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = result.wish,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.popupTextPrimary,
                                    fontStyle = FontStyle.Italic,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPopupOutlinedButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        onClick = { liXiStage = 0 },
                                        cornerRadius = 16.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            text = "Đóng",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    GlassPopupFilledButton(
                                        palette = palette,
                                        onClick = {
                                            liXiStage = 1
                                            startLiXiShake()
                                        },
                                        cornerRadius = 16.dp,
                                        containerColor = liXiRed,
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(text = "Lắc tiếp", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pop-up rút xăm: chờ lắc / đang xóc ống xăm
                AnimatedPopupOverlay(
                    visible = xamStage == 1 || xamStage == 2,
                    onDismiss = {},
                    onBack = { if (xamStage == 1) xamStage = 0 },
                    dismissOnBackdropClick = false
                ) {
                    val shaking = xamStage == 2
                    val xamTransition = rememberInfiniteTransition(label = "xam_popup_anim")
                    val swingSlow by xamTransition.animateFloat(
                        initialValue = -6f,
                        targetValue = 6f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "xam_swing_slow"
                    )
                    val swingFast by xamTransition.animateFloat(
                        initialValue = -18f,
                        targetValue = 18f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 110, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "xam_swing_fast"
                    )
                    val xamGold = Color(0xFFC77700)

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = if (shaking) "Đang xóc ống xăm..." else "Rút xăm đầu năm",
                                style = MaterialTheme.typography.headlineSmall,
                                color = xamGold,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(120.dp)
                                    .graphicsLayer {
                                        rotationZ = if (shaking) swingFast else swingSlow
                                        translationX = if (shaking) swingFast * 0.6f.dp.toPx() else 0f
                                    }
                                    .clip(CircleShape)
                                    .background(xamGold.copy(alpha = 0.14f))
                                    .border(2.5.dp, xamGold, CircleShape)
                            ) {
                                Text(
                                    text = "🎋",
                                    fontSize = 70.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = if (shaking) {
                                    "Chờ một chút, quẻ xăm sắp rơi ra rồi!"
                                } else {
                                    "Lắc điện thoại hoặc bấm nút bên dưới để rút một quẻ xăm đầu năm"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.popupTextPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Xăm vui đầu năm, chỉ mang tính giải trí",
                                fontSize = 11.sp,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { startXamShake() },
                                enabled = !shaking,
                                cornerRadius = 16.dp,
                                containerColor = xamGold,
                                contentColor = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(text = "Rút xăm", fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            GlassPopupOutlinedButton(
                                palette = palette,
                                accentColor = accentCompose,
                                onClick = { xamStage = 0 },
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Text(
                                    text = "Đóng",
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up kết quả rút xăm: số xăm + thơ + luận giải
                AnimatedPopupOverlay(
                    visible = xamStage == 3,
                    onDismiss = {},
                    onBack = { xamStage = 0 },
                    dismissOnBackdropClick = false
                ) {
                    val result = xamResult
                    val xamGold = Color(0xFFC77700)
                    LiquidGlassPopupSurface(palette = palette) {
                        if (result != null) {
                            val gradeColor = XAM_GRADE_COLORS[result.grade]
                            val maxH = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .heightIn(max = maxH)
                                    .padding(20.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(
                                        onClick = { renderAndShareXam() },
                                        enabled = !isSavingXam && !isSharingCard,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = "Chia sẻ",
                                            tint = palette.popupTextSecondary
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(text = "🎋", fontSize = 40.sp, maxLines = 1, softWrap = false)

                                    Text(
                                        text = "Xăm số ${result.number}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = if (palette.isDark) Color(0xFFFFB74D) else xamGold,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(gradeColor.copy(alpha = 0.18f))
                                            .border(1.dp, gradeColor, RoundedCornerShape(50))
                                            .padding(horizontal = 14.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = XAM_GRADE_NAMES[result.grade],
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.popupTextPrimary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Text(
                                        text = result.line1,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.popupTextPrimary,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = result.line2,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.popupTextPrimary,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = result.overview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.popupTextPrimary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.Start,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        result.readings.forEach { (label, text) ->
                                            Column {
                                                Text(
                                                    text = label,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (palette.isDark) Color(0xFFFFB74D) else xamGold
                                                )
                                                Text(
                                                    text = text,
                                                    fontSize = 13.sp,
                                                    color = palette.popupTextPrimary
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = "Lời khuyên: ${result.advice}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = accentCompose,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "Hướng tốt: ${result.direction}  •  Màu hợp: ${result.color}",
                                        fontSize = 12.sp,
                                        color = palette.popupTextSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "Xăm vui đầu năm, chỉ mang tính giải trí",
                                        fontSize = 11.sp,
                                        color = palette.popupTextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = { saveXamCard() },
                                    enabled = !isSavingXam,
                                    cornerRadius = 16.dp,
                                    borderColor = xamGold,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = if (isSavingXam) "Đang lưu ảnh..." else "📥 Tải ảnh xăm",
                                        color = if (palette.isDark) Color(0xFFFFB74D) else xamGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPopupOutlinedButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        onClick = { xamStage = 0 },
                                        cornerRadius = 16.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            text = "Đóng",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    GlassPopupFilledButton(
                                        palette = palette,
                                        onClick = {
                                            xamStage = 1
                                            startXamShake()
                                        },
                                        cornerRadius = 16.dp,
                                        containerColor = xamGold,
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(text = "Rút lại", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pop-up đang tung đồng xu (2 - 3 giây)
                AnimatedPopupOverlay(
                    visible = isTossingCoin,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val tossTransition = rememberInfiniteTransition(label = "coin_toss_popup_anim")
                    val tossY by tossTransition.animateFloat(
                        initialValue = 10f,
                        targetValue = -22f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "coin_toss_y"
                    )
                    val tossScaleX by tossTransition.animateFloat(
                        initialValue = 0.25f,
                        targetValue = 1.08f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "coin_toss_flip_x"
                    )
                    val tossTilt by tossTransition.animateFloat(
                        initialValue = -16f,
                        targetValue = 16f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "coin_toss_tilt"
                    )

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Đang tung đồng xu",
                                style = MaterialTheme.typography.headlineSmall,
                                color = accentCompose,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(26.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(96.dp)
                                    .graphicsLayer {
                                        translationY = tossY.dp.toPx()
                                        scaleX = tossScaleX
                                        rotationZ = tossTilt
                                    }
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.18f))
                                    .border(2.5.dp, accentCompose, CircleShape)
                            ) {
                                Text(
                                    text = "🪙",
                                    fontSize = 42.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Spacer(modifier = Modifier.height(22.dp))
                        }
                    }
                }

                // Pop-up kết quả tung đồng xu (Có / Không)
                AnimatedPopupOverlay(
                    visible = coinOutcomePopup != null,
                    onDismiss = {},
                    onBack = { coinOutcomePopup = null },
                    dismissOnBackdropClick = false
                ) {
                    val outcome = coinOutcomePopup
                    LiquidGlassPopupSurface(palette = palette) {
                        if (outcome != null) {
                            val badgeColor = if (outcome.isYes) accentCompose else Color(0xFFFF8A65)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.18f))
                                        .border(3.dp, badgeColor, CircleShape)
                                ) {
                                    Text(
                                        text = outcome.faceLabel,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.popupTextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                Text(
                                    text = outcome.message,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = { coinOutcomePopup = null },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "Ok",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Pop-up chọn cảm xúc trong ngày (8 ô nhỏ cảm xúc động + Đóng)
                AnimatedPopupOverlay(
                    visible = showMoodPickerPopup,
                    onDismiss = { showMoodPickerPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    val pickerTitle = "Cảm xúc của bạn hiện tại là"

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = pickerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            val moodRows = remember { DailyMoodType.entries.chunked(6) }
                            val sharedMoodScrollState = rememberScrollState()
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(sharedMoodScrollState)
                                    .padding(horizontal = 2.dp)
                            ) {
                                val colCount = moodRows.maxOfOrNull { it.size } ?: 0
                                for (colIdx in 0 until colCount) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        moodRows.forEachIndexed { rowIdx, rowItems ->
                                            val moodItem = rowItems.getOrNull(colIdx)
                                            if (moodItem != null) {
                                                // Ô kính dùng chung: nền kính + vệt sáng góc + nhún khi chạm, bật lên lần lượt
                                                GlassInputCard(
                                                    palette = palette,
                                                    accentColor = accentCompose,
                                                    cornerRadius = 16.dp,
                                                    modifier = Modifier
                                                        .width(86.dp)
                                                        .popInEffect(((colIdx * moodRows.size + rowIdx) * 35).coerceAtMost(350)),
                                                    onClick = {
                                                            val freshBeforePick = DailyMoodHelper.loadOrResetToday(context)
                                                            val prevBeforePick = DailyMoodType.fromId(freshBeforePick.selectedMoodId)?.label
                                                            val updatedState = DailyMoodHelper.selectMoodForToday(
                                                                context = context,
                                                                newMood = moodItem
                                                            )
                                                            dailyMoodState = updatedState
                                                            MoodLogHelper.addEntry(
                                                                context = context,
                                                                mood = moodItem,
                                                                weatherCode = weather.weatherCode
                                                            )
                                                            recordBadgeProgress(BadgeTrack.MOOD)
                                                            showMoodPickerPopup = false
                                                            moodConfirmedPreviousLabel = prevBeforePick
                                                            moodConfirmedPopup = moodItem
                                                    }
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 12.dp, horizontal = 6.dp)
                                                    ) {
                                                        AnimatedMoodIcon(
                                                            mood = moodItem,
                                                            isActive = true,
                                                            fontSize = 26.sp
                                                        )
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = moodItem.label,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = palette.popupTextPrimary,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Clip,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clipToBounds()
                                                                .basicMarquee(
                                                                    iterations = Int.MAX_VALUE,
                                                                    repeatDelayMillis = 900,
                                                                    velocity = 24.dp
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MoodMarqueeButton(
                                    text = "Nhật ký tâm trạng",
                                    onClick = {
                                        showMoodPickerPopup = false
                                        moodJournalScreen = 1
                                    },
                                    palette = palette,
                                    modifier = Modifier.weight(1.5f)
                                )
                                MoodMarqueeButton(
                                    text = "Đóng",
                                    onClick = { showMoodPickerPopup = false },
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Pop-up thông báo cảm xúc hiện tại (tự tắt sau ~2 giây)
                AnimatedPopupOverlay(
                    visible = moodConfirmedPopup != null,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val chosenMood = moodConfirmedPopup
                    val prevLabel = moodConfirmedPreviousLabel
                    LiquidGlassPopupSurface(palette = palette) {
                        if (chosenMood != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                if (prevLabel != null) {
                                    val annotatedTitle = buildAnnotatedString {
                                        append("Cảm xúc của bạn trước đó là ")
                                        withStyle(
                                            style = SpanStyle(
                                                color = accentCompose,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        ) {
                                            append(prevLabel)
                                        }
                                        append(". Hiện tại bạn cảm thấy:")
                                    }
                                    Text(
                                        text = annotatedTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Text(
                                        text = "Cảm xúc hiện tại của bạn là",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .background(accentCompose.copy(alpha = 0.16f))
                                        .border(2.dp, accentCompose.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    AnimatedMoodIcon(
                                        mood = chosenMood,
                                        isActive = true,
                                        fontSize = 42.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = chosenMood.label,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = accentCompose,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Pop-up Nhật ký tâm trạng (bảng theo giờ, biểu đồ, đánh giá theo tháng)
                AnimatedPopupOverlay(
                    visible = moodJournalScreen != 0,
                    onDismiss = { moodJournalScreen = 0 },
                    onBack = { moodJournalScreen = if (moodJournalScreen == 2 || moodJournalScreen == 3) 1 else 0 },
                    dismissOnBackdropClick = false
                ) {
                    MoodJournalPopupContent(
                        screen = moodJournalScreen,
                        onScreenChange = { moodJournalScreen = it },
                        onBackToPicker = {
                            moodJournalScreen = 0
                            dailyMoodState = DailyMoodHelper.loadOrResetToday(context)
                            showMoodPickerPopup = true
                        },
                        palette = palette,
                        accent = accentCompose
                    )
                }

                // Pop-up tìm món ăn / thức uống (2 - 4 giây)
                AnimatedPopupOverlay(
                    visible = isSearchingFood,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val searchTransition = rememberInfiniteTransition(label = "food_search_question_anim")
                    val qScale by searchTransition.animateFloat(
                        initialValue = 0.90f,
                        targetValue = 1.12f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "food_q_scale"
                    )
                    val qTilt by searchTransition.animateFloat(
                        initialValue = -14f,
                        targetValue = 14f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "food_q_tilt"
                    )

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Bây giờ nên ăn gì nhỉ?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = accentCompose,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(2.dp, accentCompose.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Text(
                                    text = "?",
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentCompose,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = qScale
                                        scaleY = qScale
                                        rotationZ = qTilt
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = "Đang tìm món ăn/thức uống cho bạn ...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.popupTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Pop-up kết quả món ăn / thức uống + lời chúc + nút Ok
                AnimatedPopupOverlay(
                    visible = foodResultPopup != null,
                    onDismiss = {},
                    onBack = { foodResultPopup = null },
                    dismissOnBackdropClick = false
                ) {
                    val foodData = foodResultPopup
                    LiquidGlassPopupSurface(palette = palette) {
                        if (foodData != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Text(
                                    text = "Bây giờ mình ăn/uống:",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // Khung tên món: liquid glass dùng chung (cùng kiểu các ô nhập / thẻ kính khác)
                                GlassInputCard(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    cornerRadius = 18.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 16.dp)
                                    ) {
                                        Text(
                                            text = foodData.itemName,
                                            fontSize = 26.sp,
                                            lineHeight = 32.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.popupTextPrimary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clipToBounds()
                                                .basicMarquee(
                                                    iterations = Int.MAX_VALUE,
                                                    repeatDelayMillis = 900,
                                                    velocity = 30.dp
                                                )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = foodData.wishText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.popupTextSecondary,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = { foodResultPopup = null },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "Ok",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Pop-up Thông tin liên hệ
                AnimatedPopupOverlay(
                    visible = showContactPopup,
                    onDismiss = { showContactPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "Thông tin liên hệ",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Mr.Wind",
                                fontSize = 30.sp,
                                lineHeight = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentCompose,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.liquidGlassBrush)
                                        .border(1.1.dp, palette.liquidGlassBorder, RoundedCornerShape(16.dp))
                                        .clickable {
                                            openExternalUrlSafely(context, CONTACT_FACEBOOK_URL)
                                        }
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = "Facebook",
                                        fontSize = 12.sp,
                                        letterSpacing = (-0.2).sp,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.liquidGlassBrush)
                                        .border(1.1.dp, palette.liquidGlassBorder, RoundedCornerShape(16.dp))
                                        .clickable {
                                            openExternalUrlSafely(context, CONTACT_XIAOMI_COMMUNITY_URL)
                                        }
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = "Xiaomi Community",
                                        fontSize = 12.sp,
                                        letterSpacing = (-0.2).sp,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.liquidGlassBrush)
                                    .border(1.1.dp, palette.liquidGlassBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        showContactPopup = false
                                        showDonateQrPopup = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = CONTACT_DONATE_MBBANK_TEXT,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showContactPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Ok",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up mã QR & thông tin chuyển khoản khi bấm vào mục ủng hộ
                AnimatedPopupOverlay(
                    visible = showDonateQrPopup,
                    onDismiss = { showDonateQrPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Text(
                                text = "Ủng hộ qua mã QR",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(210.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                    .padding(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.donate_qr),
                                    contentDescription = "Mã QR chuyển khoản MBBank",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.liquidGlassBrush)
                                    .border(1.1.dp, palette.liquidGlassBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "NGUYEN PHUOC DUY",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "3231121997",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = accentCompose,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                    GlassPopupOutlinedButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            clipboard?.setPrimaryClip(ClipData.newPlainText("Số tài khoản MBBank", "3231121997"))
                                            Toast.makeText(
                                                context,
                                                "Đã sao chép số tài khoản 3231121997",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        cornerRadius = 12.dp) {
                                        Text(
                                            text = "Sao chép STK",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    // Nút nhỏ: tải ảnh mã QR về máy
                                    GlassPopupOutlinedButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        onClick = {
                                            scope.launch {
                                                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    saveDonateQrToGallery(context)
                                                }
                                                Toast.makeText(
                                                    context,
                                                    if (ok) "Đã lưu mã QR vào thư viện ảnh" else "Không lưu được mã QR, vui lòng thử lại",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        cornerRadius = 12.dp,
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(width = 46.dp, height = 40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = "Tải mã QR về máy",
                                            tint = accentCompose,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showDonateQrPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Đóng",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up 1: Đang tìm số may mắn cho bạn... (2 - 4 giây, lần đầu trong ngày)
                AnimatedPopupOverlay(
                    visible = isRollingLucky,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val rollTransition = rememberInfiniteTransition(label = "lucky_roll_halo")
                    val rollAngle by rollTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1100, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "lucky_roll_angle"
                    )

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(92.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = accentCompose.copy(alpha = 0.14f),
                                        radius = size.minDimension * 0.46f
                                    )
                                    rotate(degrees = rollAngle) {
                                        drawArc(
                                            color = accentCompose,
                                            startAngle = 0f,
                                            sweepAngle = 145f,
                                            useCenter = false,
                                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                                            size = Size(
                                                size.width - 6.dp.toPx(),
                                                size.height - 6.dp.toPx()
                                            ),
                                            style = Stroke(
                                                width = 3.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        )
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(accentCompose.copy(alpha = 0.16f))
                                        .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                                ) {
                                    Text(
                                        text = rollingPreviewNumber,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentCompose,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Đang tìm số may mắn cho bạn...",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Pop-up 2: Kết quả theo bản phác thảo (Số may mắn + Màu sắc chạy chữ + Việc nên làm + Đồng ý)
                AnimatedPopupOverlay(
                    visible = luckyResultPopup != null,
                    onDismiss = {},
                    onBack = {
                        luckyResultPopup = null
                        showLuckyDisclaimerPopup = true
                    },
                    dismissOnBackdropClick = false
                ) {
                    val luckyData = luckyResultPopup
                    LiquidGlassPopupSurface(palette = palette) {
                        if (luckyData != null) {
                            val luckyColor = Color(luckyData.colorHex)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Text(
                                    text = "Số may mắn hôm nay là",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(94.dp)
                                        .clip(CircleShape)
                                        .background(luckyColor.copy(alpha = 0.18f))
                                        .border(2.5.dp, luckyColor, CircleShape)
                                ) {
                                    Text(
                                        text = luckyData.numberText,
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.popupTextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                GlassInputCard(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Màu sắc may mắn:",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.popupTextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(luckyColor)
                                                    .border(
                                                        1.dp,
                                                        palette.popupTextPrimary.copy(alpha = 0.35f),
                                                        CircleShape
                                                    )
                                            )
                                            Text(
                                                text = luckyData.colorName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.popupTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clipToBounds()
                                                    .basicMarquee(
                                                        iterations = Int.MAX_VALUE,
                                                        repeatDelayMillis = 900,
                                                        velocity = 28.dp
                                                    )
                                            )
                                        }

                                        Text(
                                            text = "Việc nên làm:",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )

                                        luckyData.tasks.forEach { taskText ->
                                            Text(
                                                text = "• $taskText",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.popupTextSecondary
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = {
                                        luckyResultPopup = null
                                        showLuckyDisclaimerPopup = true
                                    },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "Đồng ý",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Pop-up 3: Lưu ý ngẫu nhiên + nút Ok
                AnimatedPopupOverlay(
                    visible = showLuckyDisclaimerPopup,
                    onDismiss = {},
                    onBack = { showLuckyDisclaimerPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Text(
                                text = "Đây chỉ là thông tin ngẫu nhiên, đừng quá tin vào nó nhé!",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showLuckyDisclaimerPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Ok",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = isOptimizingBattery,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val animTransition = rememberInfiniteTransition(label = "liquid_battery_opt_popup")
                    val haloAngle by animTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1500, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "halo_angle"
                    )
                    val animatedProgress by animateFloatAsState(
                        targetValue = optimizationProgress.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "opt_progress_bar"
                    )

                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(80.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = accentCompose.copy(alpha = 0.14f),
                                        radius = size.minDimension * 0.46f
                                    )
                                    rotate(degrees = haloAngle) {
                                        drawArc(
                                            color = accentCompose,
                                            startAngle = 0f,
                                            sweepAngle = 140f,
                                            useCenter = false,
                                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                                            size = Size(
                                                size.width - 6.dp.toPx(),
                                                size.height - 6.dp.toPx()
                                            ),
                                            style = Stroke(
                                                width = 3.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        )
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(accentCompose.copy(alpha = 0.16f))
                                        .border(1.2.dp, accentCompose.copy(alpha = 0.45f), CircleShape)
                                ) {
                                    BatteryOptimizationIconGlyph(
                                        tint = accentCompose,
                                        isAnimated = true,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                "Đang tối ưu hóa pin và ứng dụng...",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                optimizationStepText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = accentCompose,
                                trackColor = palette.popupBoxBg,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showHolidayPopup && activeHolidayAlerts.isNotEmpty(),
                    onDismiss = {
                        showHolidayPopup = false
                    },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = {
                                        showHolidayPopup = false
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Celebration,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Nhắc ngày lễ & kỷ niệm",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentCompose.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    solarToday,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                activeHolidayAlerts.forEach { alert ->
                                    GlassInputCard(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            alert.message,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.popupTextPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = {
                                    BirthdayHelper.markHolidayAlertHandledToday(context)
                                    ackPopupToday(context, "holiday")
                                    BirthdayHelper.cancelReminderNotification(context, "holiday")
                                    showHolidayPopup = false
                                },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Đã rõ!",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showWeatherAlertPopup && activeWeatherAlerts.isNotEmpty(),
                    onDismiss = { showWeatherAlertPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { showWeatherAlertPopup = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Text(
                                    text = activeWeatherAlerts.firstOrNull()?.emoji ?: "⛅",
                                    fontSize = 30.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Cảnh báo thời tiết hôm nay",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentCompose.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    solarToday,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                activeWeatherAlerts.forEach { alert ->
                                    GlassInputCard(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Text(
                                                "${alert.emoji} ${alert.title}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.popupTextPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                alert.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.popupTextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showWeatherAlertPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Đã rõ!", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Pop-up thẻ ảnh chia sẻ nhanh: nền + câu chúc ngẫu nhiên, nút đổi & tải về
                AnimatedPopupOverlay(
                    visible = showShareCardPopup,
                    onDismiss = {},
                    onBack = { if (!isSavingShareCard) showShareCardPopup = false },
                    dismissOnBackdropClick = false
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Chia sẻ nhanh",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Hai ô vuông bo góc phủ hiệu ứng liquid glass
                                    GlassPillButton(
                                        onClick = { shareCardImage(shareCardBitmap, "TheThoiTiet") },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        enabled = shareCardBitmap != null && !isSavingShareCard && !isSharingCard,
                                        cornerRadius = 12.dp,
                                        contentPadding = PaddingValues(0.dp),
                                        labelTextStyle = false,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = "Chia sẻ",
                                            tint = palette.popupTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    GlassPillButton(
                                        onClick = { showShareCardPopup = false },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        cornerRadius = 12.dp,
                                        contentPadding = PaddingValues(0.dp),
                                        labelTextStyle = false,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Đóng",
                                            tint = palette.popupTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val cardBmp = shareCardBitmap
                            if (cardBmp != null) {
                                val cardImage = remember(cardBmp) { cardBmp.asImageBitmap() }
                                Image(
                                    bitmap = cardImage,
                                    contentDescription = "Thẻ ảnh thời tiết",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.8f)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.8f)
                                        .glassSurface(palette = palette, accentColor = accentCompose, cornerRadius = 18.dp)
                                ) {
                                    LinearProgressIndicator(
                                        color = accentCompose,
                                        trackColor = palette.popupBoxBg,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPillButton(
                                    onClick = {
                                        sharePhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    enabled = !isSavingShareCard,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        if (shareCardPhoto == null) "📷 Ảnh của bạn" else "📷 Chọn ảnh khác",
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                GlassPillButton(
                                    onClick = { showGreetingInput = true },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    enabled = !isSavingShareCard,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        if (shareCardCustomGreeting == null) "✍️ Nhập câu chúc" else "✍️ Sửa câu chúc",
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (shareCardPhoto != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPillButton(
                                        onClick = { cropSourceBitmap = shareCardPhotoOriginal },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        enabled = !isSavingShareCard && shareCardPhotoOriginal != null,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Text("✂️ Cắt / căn lại", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            shareCardPhoto = null
                                            shareCardPhotoOriginal = null
                                            regenerateShareCard(keepGreeting = true)
                                        },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        enabled = !isSavingShareCard,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Text(
                                            "🎨 Dùng nền ngẫu nhiên",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier
                                                .clipToBounds()
                                                .basicMarquee(
                                                    iterations = Int.MAX_VALUE,
                                                    repeatDelayMillis = 1200,
                                                    velocity = 24.dp
                                                )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPillButton(
                                    onClick = { regenerateShareCard(keepBackground = shareCardPhoto != null, keepGreeting = shareCardPhoto == null) },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    enabled = cardBmp != null && !isSavingShareCard &&
                                        !(shareCardPhoto != null && shareCardCustomGreeting != null),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = palette.popupTextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (shareCardPhoto == null) "Đổi nền" else "Đổi câu chúc",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                // Nút chính: kính màu nhấn đặc (SOLID) giữ nổi bật như trước
                                GlassPillButton(
                                    onClick = { saveShareCard() },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    style = GlassPillStyle.SOLID,
                                    enabled = cardBmp != null && !isSavingShareCard,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isSavingShareCard) "Đang lưu..." else "Tải về",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pop-up cắt ảnh: kéo để di chuyển, chụm hai ngón để phóng to / thu nhỏ
                AnimatedPopupOverlay(
                    visible = cropSourceBitmap != null,
                    onDismiss = {},
                    onBack = { cropSourceBitmap = null },
                    dismissOnBackdropClick = false
                ) {
                    val cropSrc = cropSourceBitmap
                    if (cropSrc != null) {
                        var zoom by remember(cropSrc) { mutableStateOf(1f) }
                        var offX by remember(cropSrc) { mutableStateOf(0f) }
                        var offY by remember(cropSrc) { mutableStateOf(0f) }
                        var frame by remember(cropSrc) { mutableStateOf(IntSize.Zero) }
                        val cropImage = remember(cropSrc) { cropSrc.asImageBitmap() }

                        // Hệ số phủ kín khung (cover) và giới hạn kéo theo mức phóng hiện tại
                        fun baseScale(): Float =
                            if (frame.width == 0) 1f
                            else maxOf(
                                frame.width.toFloat() / cropSrc.width,
                                frame.height.toFloat() / cropSrc.height
                            )
                        fun maxOffX(z: Float): Float =
                            ((cropSrc.width * baseScale() * z - frame.width) / 2f).coerceAtLeast(0f)
                        fun maxOffY(z: Float): Float =
                            ((cropSrc.height * baseScale() * z - frame.height) / 2f).coerceAtLeast(0f)

                        LiquidGlassPopupSurface(palette = palette) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Text(
                                    "Cắt ảnh",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Kéo để di chuyển • Chụm hai ngón để phóng to",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.popupTextSecondary,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.8f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.Black)
                                        .onSizeChanged { frame = it }
                                        .pointerInput(cropSrc) {
                                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                                val newZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                                zoom = newZoom
                                                offX = (offX + pan.x).coerceIn(-maxOffX(newZoom), maxOffX(newZoom))
                                                offY = (offY + pan.y).coerceIn(-maxOffY(newZoom), maxOffY(newZoom))
                                            }
                                        }
                                ) {
                                    Image(
                                        bitmap = cropImage,
                                        contentDescription = "Ảnh cần cắt",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = zoom
                                                scaleY = zoom
                                                translationX = offX
                                                translationY = offY
                                            }
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPillButton(
                                        onClick = { cropSourceBitmap = null },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            zoom = 1f
                                            offX = 0f
                                            offY = 0f
                                        },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Đặt lại", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    GlassPillButton(
                                        onClick = {
                                            // Quy khung hiển thị về vùng cắt trên ảnh gốc (đơn vị điểm ảnh)
                                            val sc = baseScale() * zoom
                                            if (sc > 0f && frame.width > 0) {
                                                val visW = frame.width / sc
                                                val visH = frame.height / sc
                                                val cx = cropSrc.width / 2f - offX / sc
                                                val cy = cropSrc.height / 2f - offY / sc
                                                val w = visW.toInt().coerceIn(1, cropSrc.width)
                                                val h = visH.toInt().coerceIn(1, cropSrc.height)
                                                val l = (cx - visW / 2f).toInt().coerceIn(0, cropSrc.width - w)
                                                val t = (cy - visH / 2f).toInt().coerceIn(0, cropSrc.height - h)
                                                shareCardPhoto = android.graphics.Bitmap.createBitmap(cropSrc, l, t, w, h)
                                                cropSourceBitmap = null
                                                regenerateShareCard(keepGreeting = true)
                                            }
                                        },
                                        accentColor = accentCompose,
                                        palette = palette,
                                        style = GlassPillStyle.SOLID,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Xong", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pop-up nhập câu chúc thủ công
                AnimatedPopupOverlay(
                    visible = showGreetingInput,
                    onDismiss = {},
                    onBack = { showGreetingInput = false },
                    dismissOnBackdropClick = false
                ) {
                    var draft by remember(showGreetingInput) { mutableStateOf(shareCardCustomGreeting ?: "") }
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "Nhập câu chúc của bạn",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            GlassInputField(
                                value = draft,
                                onValueChange = { draft = it.take(120) },
                                accentColor = accentCompose,
                                palette = palette,
                                inPopup = true,
                                placeholder = { Text("Ví dụ: Chúc bạn một ngày thật vui!", color = palette.popupTextSecondary) },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "${draft.length}/120",
                                color = palette.popupTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(top = 4.dp, end = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            GlassPillButton(
                                onClick = {
                                    shareCardCustomGreeting = null
                                    showGreetingInput = false
                                    // Chỉ random câu chúc, KHÔNG đổi nền
                                    if (shareCardBitmap != null) regenerateShareCard(keepBackground = true)
                                },
                                accentColor = accentCompose,
                                palette = palette,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text("🎲 Dùng câu chúc ngẫu nhiên", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPillButton(
                                    onClick = { showGreetingInput = false },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Hủy", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                GlassPillButton(
                                    onClick = {
                                        val text = draft.trim()
                                        shareCardCustomGreeting = text.ifEmpty { null }
                                        showGreetingInput = false
                                        if (shareCardBitmap != null) regenerateShareCard(keepBackground = true)
                                    },
                                    accentColor = accentCompose,
                                    palette = palette,
                                    style = GlassPillStyle.SOLID,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Áp dụng", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Pop-up Điểm danh & Sưu tập huy hiệu
                AnimatedPopupOverlay(
                    visible = showCheckInPopup,
                    onDismiss = { showCheckInPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        CheckInPopupContent(
                            palette = palette,
                            accent = accentCompose,
                            animate = isAppResumed,
                            reloadSignal = checkInReloadSignal,
                            onRequestReset = { showResetStreakConfirm = true },
                            onBadgesUnlocked = { badgeUnlockQueue = badgeUnlockQueue + it },
                            onClose = { showCheckInPopup = false }
                        )
                    }
                }

                // Pop-up chọn giờ nhắc điểm danh (kiểu kính, thay cho bộ chọn giờ của hệ thống)
                AnimatedPopupOverlay(
                    visible = showReminderTimePicker,
                    onDismiss = { showReminderTimePicker = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        GlassTimePickerContent(
                            palette = palette,
                            accent = accentCompose,
                            hour = reminderHour,
                            minute = reminderMinute,
                            title = "⏰ Giờ nhắc điểm danh",
                            onCancel = { showReminderTimePicker = false },
                            onConfirm = { h, m ->
                                reminderHour = h
                                reminderMinute = m
                                CheckInReminder.setTime(appContext, h, m)
                                showReminderTimePicker = false
                            }
                        )
                    }
                }

                // Pop-up xác nhận reset chuỗi (nằm trên pop-up Điểm danh)
                AnimatedPopupOverlay(
                    visible = showResetStreakConfirm,
                    onDismiss = { showResetStreakConfirm = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        val resetRed = Color(0xFFD32F2F)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "↺ Reset chuỗi",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Tính năng này sẽ reset toàn bộ chuỗi điểm danh, chuỗi cảm xúc, chuỗi món ăn, chuỗi dậy sớm và số ngày xem tử vi của bạn. Bạn chắc chắn chứ?",
                                fontSize = 14.sp,
                                color = palette.popupTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Khi đồng ý, toàn bộ chuỗi sẽ về 0, huy hiệu đã đạt (kể cả Chuyên gia tướng số, Chuyên gia Nhật kí và Thần số may mắn) sẽ biến mất và bạn phải điểm danh lại từ đầu " +
                                    "(huy hiệu Quan tâm người khác và Mùng 1 Tết không bị ảnh hưởng).",
                                fontSize = 12.5.sp,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = { showResetStreakConfirm = false },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text("Hủy", fontWeight = FontWeight.Bold)
                                }
                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = {
                                        BadgeHelper.resetStreaks(appContext)
                                        badgeUnlockQueue = emptyList()
                                        checkInReloadSignal++
                                        showResetStreakConfirm = false
                                        Toast.makeText(appContext, "Đã reset toàn bộ chuỗi", Toast.LENGTH_SHORT).show()
                                    },
                                    cornerRadius = 16.dp,
                                    containerColor = resetRed,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text("Đồng ý", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Pop-up chúc mừng nhận huy hiệu mới (xếp hàng nếu đạt nhiều huy hiệu cùng lúc)
                val newBadgeNow = badgeUnlockQueue.firstOrNull()
                val lastNewBadgeHolder = remember { arrayOfNulls<BadgeDef>(1) }
                if (newBadgeNow != null) lastNewBadgeHolder[0] = newBadgeNow
                AnimatedPopupOverlay(
                    visible = newBadgeNow != null,
                    onDismiss = {},
                    onBack = { badgeUnlockQueue = badgeUnlockQueue.drop(1) },
                    dismissOnBackdropClick = false
                ) {
                    val shownBadge = lastNewBadgeHolder[0]
                    if (shownBadge != null) {
                        LiquidGlassPopupSurface(palette = palette) {
                            BadgeUnlockedContent(
                                palette = palette,
                                accent = accentCompose,
                                badge = shownBadge,
                                animate = isAppResumed,
                                onOk = { badgeUnlockQueue = badgeUnlockQueue.drop(1) }
                            )
                        }
                    }
                }

                // Pop-up xác nhận khôi phục dữ liệu từ file sao lưu
                AnimatedPopupOverlay(
                    visible = showRestoreConfirm,
                    onDismiss = {},
                    onBack = { showRestoreConfirm = false },
                    dismissOnBackdropClick = false
                ) {
                    val restoreData = pendingRestore
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "Khôi phục dữ liệu?",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (restoreData != null) {
                                val sm = restoreData.summary
                                val whenText = if (restoreData.exportedAt > 0L) {
                                    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN"))
                                        .format(Date(restoreData.exportedAt))
                                } else {
                                    "không rõ"
                                }
                                Text(
                                    "File sao lưu tạo lúc $whenText gồm:\n" +
                                        "• Cài đặt: ${sm.settings} mục\n" +
                                        "• Sinh nhật: ${sm.birthdays}\n" +
                                        "• Ngày kỷ niệm Âm lịch: ${sm.lunarEvents}\n" +
                                        "• Sự kiện thủ công: ${sm.manualEvents}\n" +
                                        "• Lịch sử: ${sm.historyTotal}\n" +
                                        "• Ghi chú ngày Âm lịch: ${sm.notes}" +
                                        (if (sm.hasBadges) "\n• Điểm danh & huy hiệu: ${sm.badges} huy hiệu" else "") +
                                        (if (sm.hasTuVi) "\n• Ngày sinh xem Tử vi / Can chi" else ""),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.popupTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Dữ liệu hiện tại ở các mục này sẽ bị thay thế. Ứng dụng sẽ tải lại sau khi khôi phục.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.popupTextSecondary
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = { showRestoreConfirm = false },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Hủy", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = {
                                        val data = pendingRestore
                                        showRestoreConfirm = false
                                        if (data != null) {
                                            scope.launch {
                                                backupBusy = true
                                                try {
                                                    BackupHelper.restore(context, data)
                                                    pendingRestore = null
                                                    WeatherLunarWidget.updateAllWidgets(context)
                                                    Toast.makeText(context, "Đã khôi phục dữ liệu từ file sao lưu", Toast.LENGTH_LONG).show()
                                                    // Tải lại giao diện để mọi cài đặt được áp dụng
                                                    var host: android.content.Context? = context
                                                    while (host is android.content.ContextWrapper && host !is android.app.Activity) {
                                                        host = host.baseContext
                                                    }
                                                    (host as? android.app.Activity)?.recreate()
                                                } catch (e: Exception) {
                                                    backupMessage = "❌ Khôi phục thất bại, hãy thử lại."
                                                } finally {
                                                    backupBusy = false
                                                }
                                            }
                                        }
                                    },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Khôi phục", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                GoodBadDayDualPopups(
                    advicePopup = goodBadAdvicePopup,
                    showDisclaimerPopup = showGoodBadDisclaimerPopup,
                    onCloseAdviceAndOpenDisclaimer = {
                        goodBadAdvicePopup = null
                        showGoodBadDisclaimerPopup = true
                    },
                    onCloseDisclaimer = { showGoodBadDisclaimerPopup = false },
                    accentColor = accentCompose,
                    palette = palette
                )

                AnimatedPopupOverlay(
                    visible = showRamMung1Popup && activeRamMung1Alerts.isNotEmpty(),
                    onDismiss = {
                        showRamMung1Popup = false
                    },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = {
                                        showRamMung1Popup = false
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Celebration,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Nhắc ngày Rằm & Mùng 1",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentCompose.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    solarToday,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                activeRamMung1Alerts.forEach { alert ->
                                    GlassInputCard(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            alert.message,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.popupTextPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = {
                                    BirthdayHelper.markRamMung1AlertHandledToday(context)
                                    ackPopupToday(context, "rammung1")
                                    BirthdayHelper.cancelReminderNotification(context, "rammung1")
                                    showRamMung1Popup = false
                                },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Đã rõ!",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = activeTodoPopup != null,
                    onDismiss = {},
                    dismissOnBackdropClick = false
                ) {
                    val todoData = activeTodoPopup
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Alarm,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Đến giờ làm việc!",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            if (todoData != null) {
                                Spacer(modifier = Modifier.height(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = accentCompose.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        "Giờ đặt: ${todoData.timeFormatted}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accentCompose,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                GlassInputCard(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        todoData.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GlassPopupOutlinedButton(
                                        palette = palette,
                                        accentColor = accentCompose,
                                        onClick = {
                                            todoTasks = TodoHelper.markTaskSkipped(context, todoData.id)
                                            activeTodoPopup = null
                                        },
                                        cornerRadius = 16.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            "Tạm bỏ qua",
                                            color = palette.popupTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }

                                    GlassPopupFilledButton(
                                        palette = palette,
                                        onClick = {
                                            todoTasks = TodoHelper.markTaskDone(context, todoData.id)
                                            activeTodoPopup = null
                                        },
                                        cornerRadius = 16.dp,
                                        containerColor = accentCompose,
                                        contentColor = palette.onAccentText,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Ok, làm ngay đây",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = ageResultPopup != null,
                    onDismiss = { ageResultPopup = null },
                    dismissOnBackdropClick = true
                ) {
                    val ageData = ageResultPopup
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { ageResultPopup = null },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.PersonSearch,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Kết quả tính tuổi",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            if (ageData != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = accentCompose.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        ageData.birthLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accentCompose,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    ageData.currentLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.popupTextSecondary
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                GlassInputCard(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        ageData.ageSummary,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = accentCompose,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { ageResultPopup = null },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Đóng",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showAgeHistoryClearedPopup,
                    onDismiss = { showAgeHistoryClearedPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Đã xóa lịch sử tính tuổi",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                "Toàn bộ lịch sử tính tuổi đã được xóa thành công.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showAgeHistoryClearedPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Ok",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = lunarResultPopup != null,
                    onDismiss = { lunarResultPopup = null },
                    dismissOnBackdropClick = true
                ) {
                    val data = lunarResultPopup
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { lunarResultPopup = null },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Thông báo lịch âm",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            if (data != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = accentCompose.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        data.solarLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accentCompose,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                GlassInputCard(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        data.lunarSummary,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { lunarResultPopup = null },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Đóng",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showHistoryClearedPopup,
                    onDismiss = { showHistoryClearedPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Đã xóa lịch sử",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                "Toàn bộ lịch sử tra cứu lịch âm đã được xóa thành công.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = { showHistoryClearedPopup = false },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Ok",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showSecondsWarningPopup || pendingBatteryWarningTarget != null,
                    onDismiss = {
                        showSecondsWarningPopup = false
                        pendingBatteryWarningTarget = null
                    },
                    dismissOnBackdropClick = true
                ) {
                    val closeBatteryWarningPopup = {
                        showSecondsWarningPopup = false
                        pendingBatteryWarningTarget = null
                    }
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = closeBatteryWarningPopup,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.BatteryAlert,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Lưu ý mức tiêu thụ pin",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                "Bật tính năng này sẽ làm cho thiết bị của bạn hao pin hơn.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = closeBatteryWarningPopup,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        "Hủy",
                                        color = palette.popupTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = {
                                        when {
                                            showSecondsWarningPopup -> {
                                                showSeconds = true
                                                AppPrefs.setShowSeconds(context, true)
                                                WeatherLunarWidget.updateAllWidgets(context)
                                            }
                                            pendingBatteryWarningTarget == BatteryWarningTarget.TOP_WEATHER_BG -> {
                                                topWeatherBgEnabled = true
                                                context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)
                                                    .edit().putBoolean("top_weather_bg", true).apply()
                                            }
                                            pendingBatteryWarningTarget == BatteryWarningTarget.BG_MUSIC -> {
                                                bgMusicEnabled = true
                                                AppPrefs.setBgMusicEnabled(context, true)
                                            }
                                            pendingBatteryWarningTarget == BatteryWarningTarget.CARD_BOUNCE -> {
                                                cardBounceEnabled = true
                                                AppPrefs.setCardBounceEnabled(context, true)
                                            }
                                            pendingBatteryWarningTarget == BatteryWarningTarget.GPS_ON_OPEN -> {
                                                autoGpsOnOpen = true
                                                AppPrefs.setAutoGpsOnOpen(context, true)
                                            }
                                        }
                                        closeBatteryWarningPopup()
                                    },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        "Ok",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedPopupOverlay(
                    visible = showBirthdayPopup && todayBirthdays.isNotEmpty(),
                    onDismiss = { showBirthdayPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { showBirthdayPopup = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Cake,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Sinh nhật hôm nay",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentCompose.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    solarToday,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            if (todayBirthdays.isNotEmpty()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    todayBirthdays.forEach { person ->
                                        GlassInputCard(
                                            palette = palette,
                                            accentColor = accentCompose,
                                            cornerRadius = 16.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    "🎉 ${person.name}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = palette.popupTextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "${person.day.toString().padStart(2, '0')}/${person.month.toString().padStart(2, '0')}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = accentCompose,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(accentCompose.copy(alpha = 0.18f))
                                                        .border(1.dp, accentCompose.copy(alpha = 0.5f), RoundedCornerShape(50))
                                                        .clickable {
                                                            openBirthdayCard(
                                                                person.name,
                                                                "${person.day.toString().padStart(2, '0')}/${person.month.toString().padStart(2, '0')}"
                                                            )
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        "🎁 Thẻ chúc",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = accentCompose
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                "Đừng quên gửi lời chúc mừng sinh nhật thật ấm áp nhé!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = {
                                    BirthdayHelper.markBirthdayPopupShownToday(context)
                                    ackPopupToday(context, "birthday")
                                    BirthdayHelper.cancelReminderNotification(context, "birthday")
                                    showBirthdayPopup = false
                                },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Tuyệt vời, đã nhớ!",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up RIÊNG sinh nhật admin Mr.Wind (31/12). Nếu cùng lúc có pop-up sinh nhật người thân
                // thì hiện sau khi người dùng đóng pop-up đó, để hai pop-up không đè lên nhau.
                AnimatedPopupOverlay(
                    visible = showAdminPopup && !(showBirthdayPopup && todayBirthdays.isNotEmpty()),
                    onDismiss = { showAdminPopup = false },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { showAdminPopup = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Đóng",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose.copy(alpha = 0.16f))
                                    .border(1.5.dp, accentCompose.copy(alpha = 0.55f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Cake,
                                    contentDescription = null,
                                    tint = accentCompose,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                "Chúc mừng sinh nhật!",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentCompose.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    solarToday,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentCompose,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            GlassInputCard(
                                palette = palette,
                                accentColor = accentCompose,
                                cornerRadius = 16.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    BirthdayHelper.ADMIN_BIRTHDAY_MESSAGE,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.popupTextPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            GlassPopupFilledButton(
                                palette = palette,
                                onClick = {
                                    BirthdayHelper.markAdminPopupShownToday(context)
                                    ackPopupToday(context, "admin")
                                    BirthdayHelper.cancelReminderNotification(context, "admin")
                                    showAdminPopup = false
                                },
                                cornerRadius = 16.dp,
                                containerColor = accentCompose,
                                contentColor = palette.onAccentText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    "Tuyệt vời!",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Pop-up thẻ chúc mừng sinh nhật: xem trước, đổi lời chúc / nền, lưu ảnh
                AnimatedPopupOverlay(
                    visible = bdayCardName != null,
                    onDismiss = { bdayCardName = null },
                    dismissOnBackdropClick = true
                ) {
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "🎁 Thẻ chúc mừng sinh nhật",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.popupTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { shareCardImage(bdayCardBitmap, "SinhNhat") },
                                    enabled = bdayCardBitmap != null && !isSavingBdayCard && !isSharingCard,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Share,
                                        contentDescription = "Chia sẻ",
                                        tint = palette.popupTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            val cardBmp = bdayCardBitmap
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 5f)
                                    .glassSurface(palette = palette, accentColor = accentCompose, cornerRadius = 20.dp)
                            ) {
                                if (cardBmp != null) {
                                    val cardImage = remember(cardBmp) { cardBmp.asImageBitmap() }
                                    Image(
                                        bitmap = cardImage,
                                        contentDescription = "Thẻ chúc mừng sinh nhật",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("Đang tạo thẻ...", color = palette.popupTextSecondary)
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = {
                                        // Chỉ đổi lời chúc, GIỮ NGUYÊN nền thẻ
                                        bdayCardWish = ShareCardHelper.randomBirthdayWish(bdayCardWish)
                                    },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text("🎲 Đổi lời chúc", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = {
                                        // Chỉ đổi nền (màu + hiệu ứng), GIỮ NGUYÊN lời chúc
                                        bdayCardSeed = ShareCardHelper.nextBirthdaySeed(bdayCardSeed)
                                    },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text("🎨 Đổi nền", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = { showBdayWishInput = true },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text("✍️ Tự nhập lời chúc", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = { saveBdayCard() },
                                    enabled = cardBmp != null && !isSavingBdayCard,
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text(
                                        if (isSavingBdayCard) "Đang lưu..." else "📥 Lưu ảnh",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Hoặc bấm biểu tượng chia sẻ ở trên để gửi thẳng qua Zalo/Messenger, không cần lưu ảnh.",
                                fontSize = 12.sp,
                                color = palette.popupTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            GlassPopupOutlinedButton(
                                onClick = { bdayCardName = null },
                                palette = palette,
                                accentColor = accentCompose,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                            ) {
                                Text("Đóng", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Pop-up tự nhập lời chúc sinh nhật
                AnimatedPopupOverlay(
                    visible = showBdayWishInput && bdayCardName != null,
                    onDismiss = {},
                    onBack = { showBdayWishInput = false },
                    dismissOnBackdropClick = false
                ) {
                    var draft by remember(showBdayWishInput) { mutableStateOf(bdayCardWish) }
                    LiquidGlassPopupSurface(palette = palette) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "Nhập lời chúc sinh nhật",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.popupTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            GlassInputField(
                                value = draft,
                                onValueChange = { draft = it.take(150) },
                                accentColor = accentCompose,
                                palette = palette,
                                inPopup = true,
                                placeholder = {
                                    Text("Ví dụ: Chúc mừng sinh nhật, chúc bạn luôn vui khỏe!", color = palette.popupTextSecondary)
                                },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "${draft.length}/150",
                                color = palette.popupTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(top = 4.dp, end = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassPopupOutlinedButton(
                                    palette = palette,
                                    accentColor = accentCompose,
                                    onClick = { showBdayWishInput = false },
                                    cornerRadius = 16.dp,
                                    contentColor = palette.popupTextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Hủy", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                GlassPopupFilledButton(
                                    palette = palette,
                                    onClick = {
                                        val text = draft.trim()
                                        // Để trống -> quay về lời chúc ngẫu nhiên
                                        bdayCardWish = text.ifEmpty { ShareCardHelper.randomBirthdayWish(bdayCardWish) }
                                        showBdayWishInput = false
                                    },
                                    cornerRadius = 16.dp,
                                    containerColor = accentCompose,
                                    contentColor = palette.onAccentText,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Áp dụng", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCardBounceScale(
    bounceEnabled: Boolean,
    pulseKey: Any?,
    label: String
): Float {
    var pulseToken by remember { mutableIntStateOf(0) }
    var firstRender by remember { mutableStateOf(true) }

    LaunchedEffect(pulseKey, bounceEnabled) {
        if (firstRender) {
            firstRender = false
            return@LaunchedEffect
        }
        if (bounceEnabled) {
            pulseToken += 1
        }
    }

    var targetScale by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(pulseToken) {
        if (pulseToken > 0 && bounceEnabled) {
            targetScale = 1.035f
            delay(95L)
            targetScale = 1f
        } else {
            targetScale = 1f
        }
    }

    val animated by animateFloatAsState(
        targetValue = if (bounceEnabled) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = label
    )
    return if (bounceEnabled) animated else 1f
}

/**
 * Nền "liquid glass" cho thẻ tên tính năng (cùng phong cách với thanh tab dưới cùng):
 * lớp kính mờ + gradient liquidGlass + vệt sáng phía trên + viền gradient.
 * Khi mở rộng (expanded) viền chuyển sang màu nhấn.
 */
private fun Modifier.glassHeaderSurface(
    palette: AdaptivePalette,
    accentColor: Color,
    expanded: Boolean,
    shape: androidx.compose.ui.graphics.Shape
): Modifier {
    val sheenTop = if (palette.isDark) 0.16f else 0.50f
    val borderBrush: Brush =
        if (expanded) androidx.compose.ui.graphics.SolidColor(accentColor.copy(alpha = 0.70f))
        else palette.liquidGlassBorder
    return this
        .clip(shape)
        .background(palette.cardBg.copy(alpha = if (palette.isDark) 0.55f else 0.35f))
        .background(palette.liquidGlassBrush)
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = sheenTop), Color.Transparent)
            )
        )
        .border(if (expanded) 1.5.dp else 1.2.dp, borderBrush, shape)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactDualCard(
    title: String,
    badgeText: String,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardScale = rememberCardBounceScale(
        bounceEnabled = bounceEnabled,
        pulseKey = expanded,
        label = "compact_card_bounce"
    )
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "compact_chevron_rotation"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        contentColor = palette.textPrimary,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .glassHeaderSurface(palette, accentColor, expanded, RoundedCornerShape(20.dp))
            .clickable(onClick = onToggle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (expanded) accentColor else palette.textSecondary.copy(alpha = 0.55f))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 1200,
                            velocity = 24.dp
                        )
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (expanded) accentColor.copy(alpha = 0.22f) else palette.subtleBg
                ) {
                    Text(
                        badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded) accentColor else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = if (expanded) accentColor else palette.textSecondary,
                    modifier = Modifier.rotate(chevronAngle)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CollapsibleSectionCard(
    title: String,
    badgeText: String? = null,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val cardScale = rememberCardBounceScale(
        bounceEnabled = bounceEnabled,
        pulseKey = expanded,
        label = "section_card_bounce"
    )
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "chevron_rotation"
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            contentColor = palette.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .glassHeaderSurface(palette, accentColor, expanded, RoundedCornerShape(20.dp))
                .clickable(onClick = onToggle)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (expanded) accentColor else palette.textSecondary.copy(alpha = 0.55f))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .weight(1f)
                            .clipToBounds()
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                repeatDelayMillis = 1200,
                                velocity = 24.dp
                            )
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (expanded) accentColor.copy(alpha = 0.22f) else palette.subtleBg
                        ) {
                            Text(
                                badgeText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (expanded) accentColor else palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = if (expanded) accentColor else palette.textSecondary,
                        modifier = Modifier.rotate(chevronAngle)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 14 },
            exit = fadeOut(tween(100))
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                contentColor = palette.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.liquidGlassBrush)
                    .border(1.3.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    content()
                }
            }
        }
    }
}

/**
 * Nút dạng thẻ (Cập nhật, Ghim Widget) dùng chung phong cách với thẻ "Hôm nay cần biết":
 * nền kính + vệt sáng phía trên + viền gradient, và hiệu ứng nảy nhẹ khi bấm
 * (chỉ chạy khi người dùng bật "Hiệu ứng nảy khi bấm vào thẻ" trong Cài đặt).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var tapCount by remember { mutableIntStateOf(0) }
    val cardScale = rememberCardBounceScale(
        bounceEnabled = bounceEnabled,
        pulseKey = tapCount,
        label = "glass_action_card_bounce"
    )
    val shape = RoundedCornerShape(20.dp)

    Surface(
        shape = shape,
        color = Color.Transparent,
        contentColor = palette.textPrimary,
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .glassHeaderSurface(palette, accentColor, false, shape)
            .clickable(enabled = enabled) {
                tapCount += 1
                onClick()
            }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 1200,
                        velocity = 24.dp
                    )
            )
            Text(
                subtitle,
                color = palette.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 1200,
                        velocity = 24.dp
                    )
            )
        }
    }
}

@Composable
private fun SectionHairline(
    palette: AdaptivePalette,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp
) {
    HorizontalDivider(
        thickness = 1.dp,
        color = palette.border,
        modifier = Modifier.padding(top = topPadding)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FlatSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    palette: AdaptivePalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 1200,
                        velocity = 24.dp
                    )
            )
            Text(
                subtitle,
                color = palette.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .clipToBounds()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 1200,
                        velocity = 24.dp
                    )
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentColor = accentColor,
            palette = palette
        )
    }
}

// ============================================================================================
// Ô NHẬP / CỤM CHỌN KIỂU "KÍNH" DÙNG CHUNG (MainActivity, ManualEventUi, NatalChartUi)
// ============================================================================================

/**
 * Hiệu ứng "bật lên" (pop-in) khi một khối vừa xuất hiện: phóng nhẹ từ 92% lên 100% + hiện dần,
 * có chút nảy. [delayMs] dùng để các khối lần lượt bật lên (so le nhau).
 */
@Composable
internal fun Modifier.popInEffect(delayMs: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 380f))
    }
    return this.graphicsLayer {
        val p = progress.value
        val sc = 0.92f + 0.08f * p
        scaleX = sc
        scaleY = sc
        alpha = p.coerceIn(0f, 1f)
    }
}

/** Bấm được + hiệu ứng "nhún" (co lại rồi bật về) khi chạm. Không dùng ripple. */
@Composable
internal fun Modifier.popPressClickable(pressedScale: Float = 0.94f, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 650f),
        label = "popPressClickable"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

/**
 * Ô nhập chữ kiểu kính dùng chung cho toàn app:
 * - nền kính trong mờ (sáng ở trên, ánh màu nhấn ở dưới) + viền sáng;
 * - khi chạm vào để nhập: viền chuyển sang màu nhấn, có vầng sáng và ô "nảy" lên nhẹ;
 * - [inPopup] = true khi ô nằm trong pop-up (dùng màu chữ của pop-up).
 */
@Composable
internal fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    inPopup: Boolean = false,
    cornerRadius: Dp = 14.dp,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus by animateFloatAsState(
        targetValue = if (focused && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 450f),
        label = "glassInputFocus"
    )
    val dark = palette.isDark
    val textPrimary = if (inPopup) palette.popupTextPrimary else palette.textPrimary
    val textSecondary = if (inPopup) palette.popupTextSecondary else palette.textSecondary
    val restBorder = if (dark) {
        Color.White.copy(alpha = if (inPopup) 0.34f else 0.20f)
    } else {
        Color.Black.copy(alpha = if (inPopup) 0.24f else 0.14f)
    }
    val fillTop = if (dark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.03f)
    val fillBottom = accentColor.copy(alpha = if (dark) 0.07f else 0.08f)
    val fillScale = if (enabled) 1f else 0.5f
    // Khi có nhãn, OutlinedTextField chừa 8dp phía trên cho nhãn nổi -> nền kính phải bắt đầu từ viền
    val topInsetDp = if (label != null) 8.dp else 0.dp

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .graphicsLayer {
                val sc = 1f + 0.012f * focus
                scaleX = sc
                scaleY = sc
            }
            .drawBehind {
                val top = topInsetDp.toPx()
                val w = size.width
                val h = size.height - top
                if (w > 0f && h > 0f) {
                    val r = cornerRadius.toPx()
                    val f = focus.coerceIn(0f, 1f)
                    if (f > 0.01f) {
                        // Vầng sáng màu nhấn quanh ô khi đang nhập
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.22f * f),
                            topLeft = Offset(-2.dp.toPx(), top - 2.dp.toPx()),
                            size = Size(w + 4.dp.toPx(), h + 4.dp.toPx()),
                            cornerRadius = CornerRadius(r + 2.dp.toPx()),
                            style = Stroke(width = 5.dp.toPx())
                        )
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                fillTop.copy(alpha = fillTop.alpha * fillScale),
                                fillBottom.copy(alpha = fillBottom.alpha * fillScale)
                            ),
                            startY = top,
                            endY = top + h
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(r)
                    )
                }
            },
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(cornerRadius),
        interactionSource = interaction,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = textPrimary,
            unfocusedTextColor = textPrimary,
            disabledTextColor = textSecondary,
            focusedBorderColor = accentColor,
            unfocusedBorderColor = restBorder,
            disabledBorderColor = restBorder.copy(alpha = restBorder.alpha * 0.5f),
            focusedLabelColor = accentColor,
            unfocusedLabelColor = textSecondary,
            cursorColor = accentColor,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        )
    )
}

/**
 * Cụm / hàng chọn kiểu kính (chọn thời gian, nhắc nhở, lặp lại...): nền kính + vệt sáng góc trên +
 * viền kính của app. Nếu có [onClick] thì bấm vào sẽ "nhún" xuống rồi bật về.
 */
@Composable
internal fun GlassInputCard(
    palette: AdaptivePalette,
    accentColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "glassInputCardPress"
    )
    val dark = palette.isDark
    val fillTop = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.03f)
    val fillBottom = accentColor.copy(alpha = if (dark) 0.06f else 0.08f)
    val glow = Color.White.copy(alpha = if (dark) 0.10f else 0.45f)
    val pressTint = if (dark) Color.White else Color.Black

    Box(
        modifier = modifier
            .graphicsLayer {
                val sc = 1f - 0.03f * press
                scaleX = sc
                scaleY = sc
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width * 0.10f, 0f),
                        radius = size.width * 0.8f
                    )
                )
                if (press > 0.01f) {
                    drawRect(color = pressTint.copy(alpha = 0.07f * press))
                }
            }
            .border(1.dp, palette.liquidGlassBorder, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        content()
    }
}

/**
 * Nền kính dùng chung cho các nút nhỏ (icon): gradient kính + vệt sáng góc trên + viền.
 * [borderColor] = null thì dùng viền kính mặc định của app. Không đổi kích thước/bố cục.
 */
@Composable
internal fun Modifier.glassSurface(
    palette: AdaptivePalette,
    accentColor: Color,
    cornerRadius: Dp,
    borderColor: Color? = null,
    /** true: lót 1 lớp nền đặc dưới lớp kính để hiệu ứng nền (mặt trăng, sao...) không lộ xuyên qua nút. */
    opaqueBase: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val dark = palette.isDark
    val fill = Brush.verticalGradient(
        listOf(
            if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.03f),
            accentColor.copy(alpha = if (dark) 0.06f else 0.08f)
        )
    )
    val glow = Color.White.copy(alpha = if (dark) 0.10f else 0.45f)
    return this
        .clip(shape)
        .then(if (opaqueBase) Modifier.background(palette.cardBg) else Modifier)
        .background(fill)
        .drawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glow, Color.Transparent),
                    center = Offset(size.width * 0.10f, 0f),
                    radius = size.width * 0.8f
                )
            )
        }
        .then(
            if (borderColor != null) Modifier.border(1.dp, borderColor, shape)
            else Modifier.border(1.dp, palette.liquidGlassBorder, shape)
        )
}

/**
 * Làm mờ dần mép phải của nội dung. Dùng cho chữ chạy (marquee) để chữ không "chui ra" đột ngột
 * từ sát nút bên cạnh. Đặt Modifier này TRƯỚC basicMarquee để mặt nạ phủ lên phần chữ đang chạy.
 */
internal fun Modifier.fadeEndEdge(fade: Dp = 16.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = fade.toPx().coerceIn(1f, size.width.coerceAtLeast(1f))
        val start = ((size.width - f) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(0f to Color.Black, start to Color.Black, 1f to Color.Transparent)
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
        )
    }

/** Kiểu nền của [GlassPillButton]. */
internal enum class GlassPillStyle {
    /** Nền kính trong mờ + viền kính (nút phụ / mục chưa chọn). */
    GLASS,
    /** Nền màu nhấn đặc (nút chính / mục đang chọn). */
    SOLID,
    /** Nền màu nhấn nhạt + viền màu nhấn (mục đang chọn kiểu nhẹ). */
    SOFT
}

/**
 * Nút / chip kiểu kính dùng chung cho các nút chọn và nút hành động:
 * - nền kính (hoặc màu nhấn) + vệt sáng góc trên giống [GlassInputCard];
 * - khi chạm: "nhún" xuống rồi bật về (không dùng ripple);
 * - [enabled] = false: mờ đi và không bấm được.
 * Màu chữ mặc định (LocalContentColor) tự đổi theo [style], nơi gọi chỉ cần Text không đặt màu.
 */
@Composable
internal fun GlassPillButton(
    onClick: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    style: GlassPillStyle = GlassPillStyle.GLASS,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    labelTextStyle: Boolean = true,
    /** false = chỉ là ô kính hiển thị (không bấm, không nhún). */
    interactive: Boolean = true,
    /** true = giữ ngón tay thì tự gọi [onClick] lặp lại (dùng cho nút tăng/giảm). */
    repeatWhilePressed: Boolean = false,
    /** Màu viền riêng cho kiểu GLASS (null = viền kính mặc định của app). */
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interaction = remember { MutableInteractionSource() }
    val currentOnClick by rememberUpdatedState(onClick)
    val holdScope = rememberCoroutineScope()
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "glassPillPress"
    )
    val dark = palette.isDark
    val fill = when (style) {
        GlassPillStyle.GLASS -> Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.03f),
                accentColor.copy(alpha = if (dark) 0.06f else 0.08f)
            )
        )
        GlassPillStyle.SOLID -> Brush.verticalGradient(listOf(accentColor, accentColor))
        GlassPillStyle.SOFT -> Brush.verticalGradient(
            listOf(accentColor.copy(alpha = 0.26f), accentColor.copy(alpha = 0.18f))
        )
    }
    val glow = when (style) {
        GlassPillStyle.SOLID -> Color.White.copy(alpha = if (dark) 0.22f else 0.38f)
        GlassPillStyle.SOFT -> Color.White.copy(alpha = if (dark) 0.12f else 0.30f)
        GlassPillStyle.GLASS -> Color.White.copy(alpha = if (dark) 0.10f else 0.45f)
    }
    val pressTint = if (dark && style != GlassPillStyle.SOLID) Color.White else Color.Black
    val pressAlpha = if (style == GlassPillStyle.SOLID) 0.10f else 0.07f
    val contentColor = if (style == GlassPillStyle.SOLID) palette.onAccentText else palette.textPrimary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                val sc = 1f - 0.04f * press
                scaleX = sc
                scaleY = sc
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(fill)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(size.width * 0.10f, 0f),
                        radius = size.width * 0.8f
                    )
                )
                if (press > 0.01f) {
                    drawRect(color = pressTint.copy(alpha = pressAlpha * press))
                }
            }
            .then(
                if (style == GlassPillStyle.GLASS) {
                    if (borderColor != null) Modifier.border(1.5.dp, borderColor, shape)
                    else Modifier.border(1.dp, palette.liquidGlassBorder, shape)
                } else {
                    Modifier.border(
                        1.dp,
                        accentColor.copy(alpha = if (style == GlassPillStyle.SOLID) 0.9f else 0.7f),
                        shape
                    )
                }
            )
            .then(
                if (!interactive) {
                    Modifier
                } else if (repeatWhilePressed) {
                    Modifier.pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        detectTapGestures(onPress = { offset ->
                            val press = androidx.compose.foundation.interaction.PressInteraction.Press(offset)
                            interaction.emit(press)
                            currentOnClick()
                            val job = holdScope.launch {
                                delay(420)
                                while (true) {
                                    currentOnClick()
                                    delay(90)
                                }
                            }
                            val released = tryAwaitRelease()
                            job.cancel()
                            interaction.emit(
                                if (released) androidx.compose.foundation.interaction.PressInteraction.Release(press)
                                else androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                            )
                        })
                    }
                } else {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = enabled,
                        role = androidx.compose.ui.semantics.Role.Button,
                        onClick = onClick
                    )
                }
            )
            .padding(contentPadding)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            // Giữ cỡ chữ như nút Material cũ (labelLarge) để các nhãn không bị to lên
            if (labelTextStyle) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    content()
                }
            } else {
                content()
            }
        }
    }
}

/**
 * Công tắc gạt kiểu kính dùng chung (thay cho Switch của Material): cùng cỡ 52x32dp.
 * - Rãnh: kính trong mờ + viền kính khi tắt; chuyển dần sang màu nhấn có vệt sáng góc trên khi bật.
 * - Núm: tròn có vệt sáng phản chiếu, bật thì to ra, khi chạm giữ thì "phồng" ngang rồi bật về (lò xo).
 * - [onCheckedChange] = null: chỉ hiển thị, không bấm được. [enabled] = false: mờ đi và không bấm được.
 */
@Composable
internal fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedThumbColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dark = palette.isDark
    val trackShape = RoundedCornerShape(50)
    val offThumbColor = MaterialTheme.colorScheme.outline

    val thumbW by animateFloatAsState(
        targetValue = (if (checked) 24f else 18f) + if (pressed && enabled) 5f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "glassSwitchThumbW"
    )
    val thumbH by animateFloatAsState(
        targetValue = if (checked) 24f else 18f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "glassSwitchThumbH"
    )
    val center by animateFloatAsState(
        targetValue = if (checked) 36f else 16f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "glassSwitchCenter"
    )
    val on by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "glassSwitchOn"
    )

    val offBase = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
    val trackBase = androidx.compose.ui.graphics.lerp(offBase, accentColor, on)
    val topShine = Color.White.copy(alpha = 0.08f + 0.16f * on)
    val trackBorder: Brush = if (on < 0.5f) palette.liquidGlassBorder else SolidColor(accentColor.copy(alpha = 0.9f))
    val thumbColor = androidx.compose.ui.graphics.lerp(offThumbColor, checkedThumbColor, on)

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .width(52.dp)
            .height(32.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(trackShape)
            .background(trackBase)
            .background(Brush.verticalGradient(listOf(topShine, Color.Transparent)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.30f), Color.Transparent),
                        center = Offset(size.width * 0.10f, 0f),
                        radius = size.width * 0.8f
                    )
                )
            }
            .border(1.dp, trackBorder, trackShape)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = androidx.compose.ui.semantics.Role.Switch,
                        interactionSource = interaction,
                        indication = null,
                        onValueChange = onCheckedChange
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((center - thumbW / 2f).dp.roundToPx(), 0) }
                .size(width = thumbW.dp, height = thumbH.dp)
                .clip(CircleShape)
                .background(thumbColor)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.38f), Color.Transparent),
                            center = Offset(size.width * 0.30f, size.height * 0.12f),
                            radius = size.width * 0.9f
                        )
                    )
                }
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    accentColor: Color,
    palette: AdaptivePalette,
    modifier: Modifier = Modifier,
    /** true: nhãn luôn 1 dòng, nếu dài hơn ô thì tự chạy chữ (giúp các ô cạnh nhau luôn cao bằng nhau). */
    marqueeLabel: Boolean = false,
    /** Cỡ chữ của nhãn/mô tả trong ô. Mặc định (Unspecified) = giữ nguyên như cũ. */
    labelFontSize: TextUnit = TextUnit.Unspecified
) {
    GlassInputField(
        value = value,
        onValueChange = onValueChange,
        accentColor = accentColor,
        palette = palette,
        modifier = modifier,
        singleLine = true,
        label = {
            if (marqueeLabel) {
                Text(
                    label,
                    color = palette.textSecondary,
                    fontSize = labelFontSize,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .clipToBounds()
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 1200,
                            velocity = 24.dp
                        )
                )
            } else {
                Text(label, color = palette.textSecondary, fontSize = labelFontSize)
            }
        }
    )
}

// Giới hạn cỡ chữ tối đa của Dương lịch và Chữ ký trên Widget (Đồng hồ, Lịch âm vẫn tối đa 20)
private const val SOLAR_SIG_SCALE_MAX = 10

@Composable
private fun ScaleSliderRow(
    label: String,
    value: Int,
    accentColor: Color,
    palette: AdaptivePalette,
    maxValue: Int = 20,
    minValue: Int = 1,
    onValueChange: (Int) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    val safeMax = maxValue.coerceAtLeast(minValue + 1)
    val stepCount = safeMax - minValue
    val clamped = value.coerceIn(minValue, safeMax)
    val targetRatio = (clamped - minValue).toFloat() / stepCount.toFloat()
    val ratio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = tween(durationMillis = 90),
        label = "scaleSliderRatio"
    )

    val glassFill = remember(palette.isDark, accentColor) {
        if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color(0xFF283244).copy(alpha = 0.72f),
                    Color(0xFF171C26).copy(alpha = 0.62f),
                    accentColor.copy(alpha = 0.18f),
                    Color(0xFF11151D).copy(alpha = 0.75f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.14f),
                    Color(0xFFEFF4FA).copy(alpha = 0.82f)
                )
            )
        }
    }

    val glassBorder = remember(palette.isDark, accentColor) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.95f),
                accentColor.copy(alpha = 0.48f),
                Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.65f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(glassFill)
            .border(1.2.dp, glassBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.border(
                        width = 0.8.dp,
                        color = accentColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(999.dp)
                    )
                ) {
                    Text(
                        text = "$clamped/$safeMax",
                        fontSize = 11.5.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val thumbSize = 20.dp
            val trackHeight = 6.dp
            val tickColorOff = if (palette.isDark) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.30f)
            val tickColorOn = Color.White.copy(alpha = 0.70f)

            BoxWithConstraints(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(minValue, safeMax) {
                        // Chạm: nhảy tới nấc gần nhất
                        detectTapGestures { offset ->
                            val thumbPx = with(density) { thumbSize.toPx() }
                            val usable = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val r = ((offset.x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
                            val step = minValue + (r * stepCount).roundToInt()
                            if (step != currentValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnValueChange(step)
                            }
                        }
                    }
                    .pointerInput(minValue, safeMax) {
                        // Kéo: luôn "bắt" vào từng nấc, không trượt tự do
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val thumbPx = with(density) { thumbSize.toPx() }
                            val usable = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val r = ((change.position.x - thumbPx / 2f) / usable).coerceIn(0f, 1f)
                            val step = minValue + (r * stepCount).roundToInt()
                            if (step != currentValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnValueChange(step)
                            }
                        }
                    }
            ) {
                val maxWidthPx = with(density) { maxWidth.toPx() }
                val thumbPx = with(density) { thumbSize.toPx() }
                val usableWidthPx = (maxWidthPx - thumbPx).coerceAtLeast(1f)
                val thumbOffsetPx = (ratio * usableWidthPx).roundToInt()

                // Track nền
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(
                            if (palette.isDark) Color.White.copy(alpha = 0.14f)
                            else Color.Black.copy(alpha = 0.12f)
                        )
                )

                // Phần đã kéo
                Box(
                    modifier = Modifier
                        .width(with(density) { (thumbOffsetPx + thumbPx / 2f).toDp() })
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accentColor.copy(alpha = 0.72f),
                                    accentColor
                                )
                            )
                        )
                )

                // Các vạch khấc chia nấc
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                ) {
                    val usable = (size.width - thumbPx).coerceAtLeast(1f)
                    val dotRadius = 1.3.dp.toPx()
                    for (i in 0..stepCount) {
                        val cx = thumbPx / 2f + usable * (i.toFloat() / stepCount.toFloat())
                        val passed = i <= (clamped - minValue)
                        drawCircle(
                            color = if (passed) tickColorOn else tickColorOff,
                            radius = dotRadius,
                            center = Offset(cx, size.height / 2f)
                        )
                    }
                }

                // Núm kéo
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(thumbOffsetPx, 0) }
                        .size(thumbSize)
                        .shadow(elevation = 4.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.2.dp, Color.White, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
            }
        }
    }
}

@Composable
private fun GenderSymbolIcon(
    gender: AuspiciousGender,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.12f
        if (gender == AuspiciousGender.MALE) {
            val circleCenter = Offset(w * 0.42f, h * 0.58f)
            val radius = w * 0.25f
            drawCircle(
                color = tint,
                radius = radius,
                center = circleCenter,
                style = Stroke(width = stroke)
            )
            val start = Offset(circleCenter.x + radius * 0.70f, circleCenter.y - radius * 0.70f)
            val end = Offset(w * 0.84f, h * 0.16f)
            drawLine(tint, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(tint, end, Offset(end.x - w * 0.18f, end.y), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(tint, end, Offset(end.x, end.y + h * 0.18f), strokeWidth = stroke, cap = StrokeCap.Round)
        } else {
            val circleCenter = Offset(w * 0.50f, h * 0.38f)
            val radius = w * 0.25f
            drawCircle(
                color = tint,
                radius = radius,
                center = circleCenter,
                style = Stroke(width = stroke)
            )
            val stemBottom = Offset(w * 0.50f, h * 0.88f)
            drawLine(tint, Offset(w * 0.50f, circleCenter.y + radius), stemBottom, strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(
                tint,
                Offset(w * 0.32f, h * 0.72f),
                Offset(w * 0.68f, h * 0.72f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

private data class GoodBadDayHistoryItem(
    val day: Int,
    val month: Int,
    val year: Int,
    val isMale: Boolean,
    val activityName: String,
    val viewedAt: Long
) {
    fun sameQuery(other: GoodBadDayHistoryItem): Boolean =
        day == other.day && month == other.month && year == other.year &&
            isMale == other.isMale && activityName == other.activityName
}

private object GoodBadDayHistoryStore {
    private const val PREFS_NAME = "good_bad_day_history_prefs"
    private const val KEY_ENTRIES = "entries"
    const val MAX_ITEMS = 20

    fun load(context: Context): List<GoodBadDayHistoryItem> {
        return try {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES, null) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                GoodBadDayHistoryItem(
                    day = o.optInt("d"),
                    month = o.optInt("m"),
                    year = o.optInt("y"),
                    isMale = o.optBoolean("male", true),
                    activityName = o.optString("a"),
                    viewedAt = o.optLong("t")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, items: List<GoodBadDayHistoryItem>) {
        try {
            val arr = JSONArray()
            items.forEach {
                arr.put(
                    JSONObject()
                        .put("d", it.day)
                        .put("m", it.month)
                        .put("y", it.year)
                        .put("male", it.isMale)
                        .put("a", it.activityName)
                        .put("t", it.viewedAt)
                )
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES, arr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GoodBadDayExpandableSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    bounceEnabled: Boolean,
    onShowAdvicePopup: (GoodBadDayAdvice) -> Unit,
    modifier: Modifier = Modifier
) {
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val historyContext = LocalContext.current
    var history by remember { mutableStateOf(GoodBadDayHistoryStore.load(historyContext)) }

    var birthDayText by remember { mutableStateOf("") }
    var birthMonthText by remember { mutableStateOf("") }
    var birthYearText by remember { mutableStateOf("") }
    var selectedGender by remember { mutableStateOf(AuspiciousGender.MALE) }
    var selectedActivity by remember { mutableStateOf(AuspiciousActivity.BUSINESS) }
    var activityDropdownOpen by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
    ) {
        CollapsibleSectionCard(
            title = "Xem ngày lành để",
            badgeText = selectedActivity.label.substringBefore(" /"),
            accentColor = accentColor,
            palette = palette,
            bounceEnabled = bounceEnabled,
            expanded = expanded,
            onToggle = {
                activityDropdownOpen = false
                onToggle()
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Nhập ngày tháng năm sinh",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ModernTextField(
                            value = birthDayText,
                            onValueChange = {
                                birthDayText = it.filter { ch -> ch.isDigit() }.take(2)
                                formError = null
                            },
                            label = "Ngày",
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        ModernTextField(
                            value = birthMonthText,
                            onValueChange = {
                                birthMonthText = it.filter { ch -> ch.isDigit() }.take(2)
                                formError = null
                            },
                            label = "Tháng",
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        ModernTextField(
                            value = birthYearText,
                            onValueChange = {
                                birthYearText = it.filter { ch -> ch.isDigit() }.take(4)
                                formError = null
                            },
                            label = "Năm",
                            accentColor = accentColor,
                            palette = palette,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Chọn giới tính",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(AuspiciousGender.MALE, AuspiciousGender.FEMALE).forEach { g ->
                            val isSel = selectedGender == g
                            val iconTint = if (isSel) palette.onAccentText else accentColor
                            GlassPillButton(
                                onClick = {
                                    selectedGender = g
                                    formError = null
                                },
                                accentColor = accentColor,
                                palette = palette,
                                style = if (isSel) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(0.dp),
                                labelTextStyle = false,
                                modifier = Modifier.size(46.dp)
                            ) {
                                GenderSymbolIcon(
                                    gender = g,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Chọn việc cần xem",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    GlassInputCard(
                        palette = palette,
                        accentColor = accentColor,
                        cornerRadius = 16.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            activityDropdownOpen = !activityDropdownOpen
                            if (activityDropdownOpen) {
                                scope.launch { delay(120); bringIntoView.bringIntoView() }
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                selectedActivity.label,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val arrowAngle by animateFloatAsState(
                                targetValue = if (activityDropdownOpen) 180f else 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.62f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "activity_arrow"
                            )
                            Icon(
                                Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.rotate(arrowAngle)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = expanded && activityDropdownOpen,
                        enter = fadeIn(tween(150)) +
                            scaleIn(
                                initialScale = 0.86f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = spring(
                                    dampingRatio = 0.62f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) +
                            slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { -it / 4 },
                        exit = fadeOut(tween(130)) +
                            scaleOut(
                                targetScale = 0.88f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(140)
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(205.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.liquidGlassBrush)
                                .border(1.2.dp, palette.liquidGlassBorder, RoundedCornerShape(18.dp))
                        ) {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(AuspiciousActivity.entries, key = { it.name }) { item ->
                                    val chosen = item == selectedActivity
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedActivity = item
                                                activityDropdownOpen = false
                                                formError = null
                                            }
                                            .background(
                                                if (chosen) accentColor.copy(alpha = 0.16f) else Color.Transparent
                                            )
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Text(
                                            item.label,
                                            color = if (chosen) accentColor else palette.textPrimary,
                                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp
                                        )
                                        if (chosen) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (formError != null) {
                    Text(
                        formError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                GlassPillButton(
                    onClick = {
                        val d = birthDayText.toIntOrNull() ?: 0
                        val m = birthMonthText.toIntOrNull() ?: 0
                        val y = birthYearText.toIntOrNull() ?: 0
                        val curYear = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                            .get(Calendar.YEAR)
                        if (y !in 1900..curYear || m !in 1..12 || d !in 1..31) {
                            formError = "Vui lòng nhập ngày sinh hợp lệ (1900–$curYear)."
                            return@GlassPillButton
                        }
                        try {
                            val cal = trueCalendar(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
                                isLenient = false
                                set(Calendar.YEAR, y)
                                set(Calendar.MONTH, m - 1)
                                set(Calendar.DAY_OF_MONTH, d)
                            }
                            cal.timeInMillis
                            activityDropdownOpen = false
                            formError = null
                            val newItem = GoodBadDayHistoryItem(
                                day = d,
                                month = m,
                                year = y,
                                isMale = selectedGender == AuspiciousGender.MALE,
                                activityName = selectedActivity.name,
                                viewedAt = TrueTime.now()
                            )
                            val updatedHistory = (listOf(newItem) + history.filterNot { it.sameQuery(newItem) })
                                .take(GoodBadDayHistoryStore.MAX_ITEMS)
                            history = updatedHistory
                            GoodBadDayHistoryStore.save(historyContext, updatedHistory)
                            onShowAdvicePopup(
                                BirthdayHelper.evaluateGoodBadDayForActivity(
                                    birthDay = d,
                                    birthMonth = m,
                                    birthYear = y,
                                    gender = selectedGender,
                                    activity = selectedActivity
                                )
                            )
                        } catch (_: Exception) {
                            formError = "Ngày tháng năm sinh không tồn tại."
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Xem", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }

                if (history.isNotEmpty()) {
                    HorizontalDivider(color = palette.border)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "Lịch sử đã xem (${history.size})",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                        GlassPillButton(
                            onClick = {
                                history = emptyList()
                                GoodBadDayHistoryStore.save(historyContext, emptyList())
                            },
                            // Pha chút màu đỏ nhạt vào lớp kính cho hợp với chữ "Xóa tất cả"
                            accentColor = MaterialTheme.colorScheme.error,
                            palette = palette,
                            style = GlassPillStyle.GLASS,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "Xóa toàn bộ lịch sử",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Xóa tất cả",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    val historyTimeFormat = remember {
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).apply {
                            timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
                        }
                    }
                    history.forEach { item ->
                        val activity = AuspiciousActivity.entries.firstOrNull { it.name == item.activityName }
                        GlassInputCard(
                            palette = palette,
                            accentColor = accentColor,
                            cornerRadius = 14.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                    if (activity != null) {
                                        val gender = if (item.isMale) AuspiciousGender.MALE else AuspiciousGender.FEMALE
                                        birthDayText = item.day.toString()
                                        birthMonthText = item.month.toString()
                                        birthYearText = item.year.toString()
                                        selectedGender = gender
                                        selectedActivity = activity
                                        formError = null
                                        activityDropdownOpen = false
                                        onShowAdvicePopup(
                                            BirthdayHelper.evaluateGoodBadDayForActivity(
                                                birthDay = item.day,
                                                birthMonth = item.month,
                                                birthYear = item.year,
                                                gender = gender,
                                                activity = activity
                                            )
                                        )
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        activity?.label ?: item.activityName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "%02d/%02d/%d • %s".format(
                                            item.day,
                                            item.month,
                                            item.year,
                                            if (item.isMale) "Nam" else "Nữ"
                                        ),
                                        fontSize = 12.sp,
                                        color = accentColor
                                    )
                                    Text(
                                        "Xem lúc ${historyTimeFormat.format(Date(item.viewedAt))}",
                                        fontSize = 11.sp,
                                        color = palette.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val updatedHistory = history.filterNot { it === item }
                                        history = updatedHistory
                                        GoodBadDayHistoryStore.save(historyContext, updatedHistory)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Xóa mục lịch sử",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoodBadDayDualPopups(
    advicePopup: GoodBadDayAdvice?,
    showDisclaimerPopup: Boolean,
    onCloseAdviceAndOpenDisclaimer: () -> Unit,
    onCloseDisclaimer: () -> Unit,
    accentColor: Color,
    palette: AdaptivePalette
) {
    AnimatedPopupOverlay(
        visible = advicePopup != null,
        onDismiss = {},
        onBack = onCloseAdviceAndOpenDisclaimer,
        dismissOnBackdropClick = false
    ) {
        LiquidGlassPopupSurface(palette = palette) {
            if (advicePopup != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(22.dp)
                ) {
                    Text(
                        text = advicePopup.verdictTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (advicePopup.isGoodDay) accentColor else Color(0xFFFF8A65),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = advicePopup.todayLunarInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    GlassInputCard(
                        palette = palette,
                        accentColor = accentColor,
                        cornerRadius = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = advicePopup.adviceText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.popupTextPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    if (advicePopup.betterDays.isNotEmpty()) {
                        GlassInputCard(
                            palette = palette,
                            accentColor = accentColor,
                            cornerRadius = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "Ngày phù hợp hơn để ${advicePopup.activityLabel.lowercase()}:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                advicePopup.betterDays.forEach { dayItem ->
                                    Text(
                                        text = "• ${dayItem.solarDateStr} (${dayItem.lunarDateStr} • ${dayItem.dayCanChi} • ${dayItem.score}đ)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.popupTextPrimary
                                    )
                                }
                            }
                        }
                    }
                    GlassPopupFilledButton(
                        palette = palette,
                        onClick = onCloseAdviceAndOpenDisclaimer,
                        cornerRadius = 16.dp,
                        containerColor = accentColor,
                        contentColor = palette.onAccentText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Ok", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    AnimatedPopupOverlay(
        visible = showDisclaimerPopup,
        onDismiss = {},
        onBack = onCloseDisclaimer,
        dismissOnBackdropClick = false
    ) {
        LiquidGlassPopupSurface(palette = palette) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(22.dp)
            ) {
                Text(
                    text = "Thông tin ứng dụng đưa ra chỉ để bạn tham khảo! Đừng quá tin vào nó nhé.",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.popupTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                GlassPopupFilledButton(
                    palette = palette,
                    onClick = onCloseDisclaimer,
                    cornerRadius = 16.dp,
                    containerColor = accentColor,
                    contentColor = palette.onAccentText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Ok", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LunarCustomEventsManagerCard(
    events: List<LunarCustomEventItem>,
    onEventsChange: (List<LunarCustomEventItem>) -> Unit,
    titleInput: String,
    onTitleInputChange: (String) -> Unit,
    dayInput: String,
    onDayInputChange: (String) -> Unit,
    monthInput: String,
    onMonthInputChange: (String) -> Unit,
    isLeapMonth: Boolean,
    onLeapMonthChange: (Boolean) -> Unit,
    errorText: String?,
    onErrorChange: (String?) -> Unit,
    accentColor: Color,
    palette: AdaptivePalette,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onPersist: (List<LunarCustomEventItem>) -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Text(
                "Ngày giỗ / sự kiện Âm lịch riêng",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                "Tự động nhắc trước 1 ngày và đúng ngày Âm lịch hằng năm",
                fontSize = 12.sp,
                color = palette.textSecondary
            )
            ModernTextField(
                value = titleInput,
                onValueChange = {
                    onTitleInputChange(it)
                    onErrorChange(null)
                },
                label = "Tên sự kiện (VD: Giỗ Ông Nội, Kỷ niệm...)",
                accentColor = accentColor,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                marqueeLabel = true,
                labelFontSize = 12.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                ModernTextField(
                    value = dayInput,
                    onValueChange = {
                        onDayInputChange(it.filter { ch -> ch.isDigit() }.take(2))
                        onErrorChange(null)
                    },
                    label = "Ngày (Âm)",
                    accentColor = accentColor,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    marqueeLabel = true,
                    labelFontSize = 12.sp
                )
                ModernTextField(
                    value = monthInput,
                    onValueChange = {
                        onMonthInputChange(it.filter { ch -> ch.isDigit() }.take(2))
                        onErrorChange(null)
                    },
                    label = "Tháng (Âm)",
                    accentColor = accentColor,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    marqueeLabel = true,
                    labelFontSize = 12.sp
                )
                GlassPillButton(
                    onClick = {
                        val title = titleInput.trim()
                        val d = dayInput.toIntOrNull() ?: 0
                        val m = monthInput.toIntOrNull() ?: 0
                        if (title.isEmpty()) {
                            onErrorChange("Vui lòng nhập tên ngày giỗ hoặc sự kiện.")
                            return@GlassPillButton
                        }
                        if (d !in 1..30 || m !in 1..12) {
                            onErrorChange("Ngày âm (1–30) và tháng âm (1–12) chưa hợp lệ.")
                            return@GlassPillButton
                        }
                        val newItem = LunarCustomEventItem(
                            id = TrueTime.now().toString(),
                            title = title,
                            lunarDay = d,
                            lunarMonth = m,
                            isLeapMonth = isLeapMonth
                        )
                        val updated = events + newItem
                        onEventsChange(updated)
                        onPersist(updated)
                        onTitleInputChange("")
                        onDayInputChange("")
                        onMonthInputChange("")
                        onLeapMonthChange(false)
                        onErrorChange(null)
                        scope.launch {
                            snackbarHostState.showSnackbar("Đã thêm sự kiện Âm lịch: $title ($d/$m ÂL)")
                        }
                    },
                    accentColor = accentColor,
                    palette = palette,
                    style = GlassPillStyle.SOLID,
                    cornerRadius = 14.dp,
                    // Ô nhập có 8dp chừa cho nhãn nổi phía trên -> nút lùi xuống 8dp rồi kéo dãn bằng đúng chiều cao ô
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxHeight()
                ) {
                    Text("Thêm", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Tháng Âm lịch nhuận",
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
                GlassSwitch(
                    checked = isLeapMonth,
                    onCheckedChange = onLeapMonthChange,
                    accentColor = accentColor,
                    palette = palette,
                    checkedThumbColor = palette.onAccentText
                )
            }

            if (errorText != null) {
                Text(
                    errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (events.isEmpty()) {
                Text(
                    "Chưa có ngày giỗ hoặc sự kiện Âm lịch riêng nào.",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.forEach { ev ->
                        val leapStr = if (ev.isLeapMonth) " nhuận" else ""
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.cardBg.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.8.dp, palette.border, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ev.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        "Mùng ${ev.lunarDay} tháng ${ev.lunarMonth}$leapStr Âm lịch",
                                        fontSize = 12.sp,
                                        color = accentColor
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val updated = events.filterNot { it.id == ev.id }
                                        onEventsChange(updated)
                                        onPersist(updated)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Đã xóa: ${ev.title}")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Xóa sự kiện âm lịch",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

