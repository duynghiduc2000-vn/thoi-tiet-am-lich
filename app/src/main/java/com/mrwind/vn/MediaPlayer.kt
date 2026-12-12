package com.mrwind.vn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.View
import android.widget.RemoteViews

/** Lắng nghe mọi app đang phát media (YouTube, nhạc...) và làm mới widget khi bài/trạng thái đổi. */
class MediaListenerService : NotificationListenerService() {
    private val watched = HashSet<MediaSession.Token>()
    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = MediaNow.refresh(this@MediaListenerService)
        override fun onMetadataChanged(metadata: MediaMetadata?) = MediaNow.refresh(this@MediaListenerService)
    }

    override fun onListenerConnected() {
        val msm = getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(this, MediaListenerService::class.java)
        msm.addOnActiveSessionsChangedListener({ list -> watch(list) }, me)
        watch(msm.getActiveSessions(me))
    }

    private fun watch(list: List<MediaController>?) {
        list?.forEach { if (watched.add(it.sessionToken)) it.registerCallback(cb) }
        MediaNow.refresh(this)
    }
}

class MediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = MediaNow.act(context, intent.getStringExtra("a") ?: "")
}

object MediaNow {
    class Info(val title: String, val sub: String, val app: String, val playing: Boolean, val art: Bitmap?, val canPrev: Boolean, val canNext: Boolean)

    fun hasAccess(c: Context) =
        Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners")?.contains(c.packageName) == true

    private fun controller(c: Context): MediaController? = try {
        val l = c.getSystemService(MediaSessionManager::class.java).getActiveSessions(ComponentName(c, MediaListenerService::class.java))
        l.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: l.firstOrNull()
    } catch (e: Exception) { null }

    fun info(c: Context): Info? {
        val mc = controller(c) ?: return null
        val m = mc.metadata ?: return null
        val title = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: return null
        val sub = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val art = m.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val app = try { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(mc.packageName, 0)).toString() }
        catch (e: Exception) { mc.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() } }
        c.getSharedPreferences("media_now", 0).edit().putString("pkg", mc.packageName).apply()
        val a = mc.playbackState?.actions ?: 0L
        return Info(title, sub, app, mc.playbackState?.state == PlaybackState.STATE_PLAYING, art,
            a and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L, a and PlaybackState.ACTION_SKIP_TO_NEXT != 0L)
    }

    fun act(c: Context, a: String) {
        val mc = controller(c) ?: return
        val t = mc.transportControls
        when (a) {
            "prev" -> t.skipToPrevious()
            "next" -> t.skipToNext()
            else -> if (mc.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
        }
        refresh(c)
    }

    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        for (s in listOf(WidgetStyle.MEDIA, WidgetStyle.MEDIA_MINI)) {
            val ids = m.getAppWidgetIds(ComponentName(c, s.providerClass))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, s.renderer.build(c))
        }
    }

    /** Nền mờ: thu nhỏ ảnh bìa rồi phóng lại (nội suy mịn), phủ lớp tối, bo góc. */
    fun blurBg(src: Bitmap, w: Int, h: Int, r: Float): Bitmap? = try {
        val big = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(src, 24, 24, true), w, h, true)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        cv.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, Path.Direction.CW) })
        cv.drawBitmap(big, 0f, 0f, null)
        cv.drawColor(0x73100E1A)
        out
    } catch (e: Exception) { null }

    fun square(src: Bitmap, s: Int, r: Float): Bitmap? = try {
        val d = minOf(src.width, src.height)
        val sc = Bitmap.createScaledBitmap(Bitmap.createBitmap(src, (src.width - d) / 2, (src.height - d) / 2, d, d), s, s, true)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(sc, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(RectF(0f, 0f, s.toFloat(), s.toFloat()), r, r, p)
        out
    } catch (e: Exception) { null }

    fun pi(c: Context, a: String): PendingIntent = PendingIntent.getBroadcast(
        c, a.hashCode(), Intent(c, MediaActionReceiver::class.java).setAction("media.$a").putExtra("a", a),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Chạm widget: chưa cấp quyền -> mở trang cấp quyền; ngược lại mở app vừa phát gần nhất. */
    fun openPi(c: Context): PendingIntent {
        val last = c.getSharedPreferences("media_now", 0).getString("pkg", null)
        val i = if (!hasAccess(c)) Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        else (last?.let { c.packageManager.getLaunchIntentForPackage(it) } ?: c.packageManager.getLaunchIntentForPackage(c.packageName)
            ?: Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        return PendingIntent.getActivity(c, 7, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

internal fun bindMedia(c: Context, v: RemoteViews, style: WidgetStyle, big: Boolean) {
    applyWidgetBackground(c, v, style, R.drawable.bg_w_glass_soft)
    val access = MediaNow.hasAccess(c)
    val i = if (access) MediaNow.info(c) else null
    v.setViewVisibility(R.id.m_live, if (i != null) View.VISIBLE else View.GONE)
    v.setViewVisibility(R.id.m_idle, if (i != null) View.GONE else View.VISIBLE)
    v.setOnClickPendingIntent(R.id.w_root, MediaNow.openPi(c))
    if (i == null) {
        v.setViewVisibility(R.id.m_bg, View.GONE)
        v.setTextViewText(R.id.m_idle_text, if (access) (if (big) "Chưa phát nội dung" else "Chưa phát") else "Chạm để cấp quyền")
        if (big) v.setTextViewText(R.id.m_open, if (access) "Mở ứng dụng" else "Cấp quyền")
        return
    }
    val bg = i.art?.let { MediaNow.blurBg(it, if (big) 480 else 336, if (big) 240 else 134, if (big) 36f else 40f) }
    if (bg != null) v.setImageViewBitmap(R.id.m_bg, bg)
    v.setViewVisibility(R.id.m_bg, if (bg != null) View.VISIBLE else View.GONE)
    v.setTextViewText(R.id.m_title, i.title)
    v.setTextViewText(R.id.m_app, i.app)
    if (big) {
        v.setTextViewText(R.id.m_sub, i.sub)
        val cover = i.art?.let { MediaNow.square(it, 256, 40f) }
        if (cover != null) v.setImageViewBitmap(R.id.m_cover, cover)
        v.setViewVisibility(R.id.m_cover, if (cover != null) View.VISIBLE else View.GONE)
    }
    v.setImageViewResource(R.id.m_play, if (i.playing) R.drawable.ic_m_pause else R.drawable.ic_m_play)
    v.setInt(R.id.m_prev, "setImageAlpha", if (i.canPrev) 255 else 70)
    v.setInt(R.id.m_next, "setImageAlpha", if (i.canNext) 255 else 70)
    v.setOnClickPendingIntent(R.id.m_prev, MediaNow.pi(c, "prev"))
    v.setOnClickPendingIntent(R.id.m_play, MediaNow.pi(c, "play"))
    v.setOnClickPendingIntent(R.id.m_next, MediaNow.pi(c, "next"))
}

object MediaPlayerRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_media
    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) = bindMedia(context, views, WidgetStyle.MEDIA, true)
}

object MediaMiniRenderer : StyleRenderer {
    override val layoutRes = R.layout.widget_media_mini
    override fun bind(context: Context, views: RemoteViews, d: WidgetSnapshot) = bindMedia(context, views, WidgetStyle.MEDIA_MINI, false)
}

class MediaWidget : StyleWidgetProvider(WidgetStyle.MEDIA)
class MediaMiniWidget : StyleWidgetProvider(WidgetStyle.MEDIA_MINI)
