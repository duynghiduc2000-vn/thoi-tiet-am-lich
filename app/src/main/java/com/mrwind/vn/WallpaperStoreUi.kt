package com.mrwind.vn

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pop-up "Kho ảnh theo chủ đề". */
@Composable
internal fun WallpaperStoreCard(
    state: AppBackgroundState,
    weatherFxEnabled: Boolean,
    accentColor: Color,
    palette: AdaptivePalette
) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var themes by remember { mutableStateOf<List<WallpaperTheme>?>(null) }
    var selected by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        loading = true
        themes = WallpaperStore.loadThemes(context)
        loading = false
    }

    LiquidGlassPopupSurface(palette = palette, moreOpaque = true) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                "Kho ảnh theo chủ đề",
                style = MaterialTheme.typography.titleMedium,
                color = palette.popupTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            val list = themes
            val bodyHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
            when {
                loading -> CircularProgressIndicator(color = accentColor, modifier = Modifier.padding(24.dp))
                list.isNullOrEmpty() -> {
                    Text(
                        "Không tải được danh sách ảnh. Hãy kiểm tra mạng rồi thử lại.",
                        color = palette.popupTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassPillButton(
                        onClick = { attempt++ },
                        accentColor = accentColor,
                        palette = palette,
                        modifier = Modifier.height(40.dp)
                    ) { Text("Thử lại", color = palette.popupTextPrimary) }
                }
                else -> {
                    val index = selected.coerceIn(0, list.lastIndex)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        list.forEachIndexed { i, theme ->
                            GlassPillButton(
                                onClick = { selected = i },
                                accentColor = accentColor,
                                palette = palette,
                                style = if (i == index) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
                                modifier = Modifier.height(36.dp)
                            ) { Text(theme.name, fontSize = 13.sp, maxLines = 1) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.heightIn(max = bodyHeight)
                    ) {
                        items(list[index].items, key = { it.id }) { item ->
                            WallpaperCell(state, item, weatherFxEnabled, accentColor, palette)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassPillButton(
                onClick = { state.showStore = false },
                accentColor = accentColor,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) { Text("Đóng", color = palette.popupTextPrimary, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun WallpaperCell(
    state: AppBackgroundState,
    item: WallpaperItem,
    weatherFxEnabled: Boolean,
    accentColor: Color,
    palette: AdaptivePalette
) {
    val context = LocalContext.current
    // Đọc downloadingId ở dưới nên khi tải xong ô được vẽ lại và đổi sang ảnh rõ
    val onDisk = WallpaperStore.isDownloaded(context, item)
    val preview by produceState<ImageBitmap?>(null, item, onDisk) {
        value = WallpaperStore.loadPreview(context, item)
    }
    val downloading = state.downloadingId == item.id
    // Đọc downloadingId ở trên nên khi tải xong ô này được vẽ lại và kiểm tra file lần nữa
    val downloaded = !downloading && WallpaperStore.isDownloaded(context, item)
    val inUse = state.enabled && state.storeId == item.id

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(14.dp))
                .background(accentColor.copy(alpha = 0.12f))
        ) {
            preview?.let {
                Image(
                    bitmap = it,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (downloading) CircularProgressIndicator(color = accentColor, modifier = Modifier.size(36.dp))
        }
        Text(
            item.name,
            fontSize = 12.sp,
            color = palette.popupTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        GlassPillButton(
            onClick = { state.request(weatherFxEnabled) { state.useStoreImage(item) } },
            accentColor = accentColor,
            palette = palette,
            style = if (inUse) GlassPillStyle.SOLID else GlassPillStyle.GLASS,
            // "Đang dùng" vẫn ấn được để mở lại khung căn ảnh
            enabled = state.downloadingId == null,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            Text(
                when {
                    downloading -> "Đang tải…"
                    inUse -> "Đang dùng"
                    downloaded -> "Dùng ảnh này"
                    else -> "⬇ Tải xuống"
                },
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
