package iad1tya.echo.music.stats

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import iad1tya.echo.music.R
import iad1tya.echo.music.utils.ComposeToImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ReplayStoryCardExporter {

    suspend fun renderStoryBitmap(
        context: Context,
        summary: ReplaySummaryUi,
        washColor: Color,
        accentColor: Color,
    ): Bitmap = coroutineScope {
        val w = 1080
        val h = 1920
        val topSong = summary.songs.firstOrNull()
        val topAlbum = summary.albums.firstOrNull()
        val labelThumb = topSong?.thumb
        val sleeveThumb = topAlbum?.thumb ?: topSong?.thumb

        val topSongs = summary.songs.take(5)
        val topArtists = summary.artists.take(5)

        val labelDeferred = async { ReplayFormat.loadBitmap(context, labelThumb, 480) }
        val sleeveDeferred = async { ReplayFormat.loadBitmap(context, sleeveThumb, 520) }
        val songBmpsDeferred = topSongs.map { s -> async { ReplayFormat.loadBitmap(context, s.thumb, 180) } }
        val artistBmpsDeferred = topArtists.map { a ->
            val fallbackThumb = a.thumb?.takeIf { it.isNotBlank() } ?: summary.songs.firstOrNull { s ->
                ReplayFormat.creditNames(s.artist).any { it.equals(a.name, ignoreCase = true) }
            }?.thumb
            async { ReplayFormat.loadBitmap(context, fallbackThumb, 180) }
        }

        val labelBmp = labelDeferred.await()
        val sleeveBmp = sleeveDeferred.await()
        val songBmps = songBmpsDeferred.awaitAll()
        val artistBmps = artistBmpsDeferred.awaitAll()
        val brandLogoBmp = runCatching {
            ContextCompat.getDrawable(context, R.drawable.gaan_transparent_logo)?.toBitmap()
        }.getOrNull()
        val brandWordmarkBmp = runCatching {
            ContextCompat.getDrawable(context, R.drawable.gaan_wordmark)?.toBitmap()
        }.getOrNull()

        withContext(Dispatchers.Default) {
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Base dark gradient wash matching Gaan iOS / Desktop Story Card
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            bgPaint.shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                intArrayOf(
                    blendColor(washColor.toArgb(), 0xFF0A0A0D.toInt(), 0.20f),
                    blendColor(accentColor.toArgb(), 0xFF101016.toInt(), 0.65f),
                    0xFF08080A.toInt(),
                ),
                floatArrayOf(0f, 0.45f, 0.92f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            // Subtle ambient top glow
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            glowPaint.shader = RadialGradient(
                w * 0.5f,
                h * 0.26f,
                620f,
                intArrayOf(withAlpha(accentColor.toArgb(), 92), android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(w * 0.5f, h * 0.26f, 620f, glowPaint)

            // Header row: Brand logo + wordmark left, REPLAY + Period right
            val headerCenterY = 118f
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            var brandTextStartX = 72f
            if (brandLogoBmp != null && brandLogoBmp.width > 0 && brandLogoBmp.height > 0) {
                val logoBox = 72f
                val aspect = brandLogoBmp.width.toFloat() / brandLogoBmp.height.toFloat()
                val drawW = if (aspect >= 1f) logoBox else logoBox * aspect
                val drawH = if (aspect >= 1f) logoBox / aspect else logoBox
                val logoRect = RectF(
                    72f,
                    headerCenterY - drawH / 2f,
                    72f + drawW,
                    headerCenterY + drawH / 2f,
                )
                canvas.drawBitmap(brandLogoBmp, null, logoRect, logoPaint)
                brandTextStartX = 72f + drawW + 18f
            }

            if (brandWordmarkBmp != null && brandWordmarkBmp.width > 0 && brandWordmarkBmp.height > 0) {
                val markH = 54f
                val markW = markH * (brandWordmarkBmp.width.toFloat() / brandWordmarkBmp.height.toFloat())
                val markRect = RectF(
                    brandTextStartX,
                    headerCenterY - markH / 2f,
                    brandTextStartX + markW,
                    headerCenterY + markH / 2f,
                )
                canvas.drawBitmap(brandWordmarkBmp, null, markRect, logoPaint)
            } else {
                val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = 42f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    letterSpacing = 0.08f
                }
                canvas.drawText("GAAN", brandTextStartX, 132f, brandPaint)
            }

            val replayTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.22f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("REPLAY", w - 72f, 114f, replayTagPaint)

            val periodTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 195)
                textSize = 30f
                typeface = Typeface.DEFAULT
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(summary.periodSubtitle, w - 72f, 152f, periodTagPaint)

            // Vinyl Disc + Album Sleeve pressing centerpiece
            val centerY = 470f
            val discCenterX = 635f
            val discRadius = 185f
            val sleeveSize = 370f
            val sleeveLeft = 235f
            val sleeveTop = centerY - sleeveSize / 2f

            // Vinyl disc shadow & body
            val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF141418.toInt()
            }
            canvas.drawCircle(discCenterX, centerY, discRadius, discPaint)

            // Subtle vinyl grooves
            val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = withAlpha(android.graphics.Color.WHITE, 28)
                strokeWidth = 2f
            }
            for (r in listOf(165f, 145f, 125f, 105f)) {
                canvas.drawCircle(discCenterX, centerY, r, groovePaint)
            }

            // Center label artwork inside vinyl
            if (labelBmp != null) {
                drawCircularBitmap(canvas, labelBmp, discCenterX, centerY, 76f)
            } else {
                val lblFallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor.toArgb() }
                canvas.drawCircle(discCenterX, centerY, 76f, lblFallback)
            }
            val spindlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A0A0D.toInt() }
            canvas.drawCircle(discCenterX, centerY, 16f, spindlePaint)

            // Sleeve square covering left edge of disc
            val sleeveRect = RectF(sleeveLeft, sleeveTop, sleeveLeft + sleeveSize, sleeveTop + sleeveSize)
            if (sleeveBmp != null) {
                drawRoundedBitmap(canvas, sleeveBmp, sleeveRect, 28f)
            } else {
                val sleeveBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = washColor.toArgb() }
                canvas.drawRoundRect(sleeveRect, 28f, 28f, sleeveBg)
            }
            val sleeveBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = withAlpha(android.graphics.Color.WHITE, 50)
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(sleeveRect, 28f, 28f, sleeveBorder)

            // Minutes Hero Block
            val bigNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 158f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(String.format("%,d", summary.minutes), w / 2f, 845f, bigNumPaint)

            val minLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blendColor(accentColor.toArgb(), android.graphics.Color.WHITE, 0.30f)
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.2f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("MINUTES LISTENED", w / 2f, 902f, minLabelPaint)

            val facts = buildList {
                add("${String.format("%,d", summary.plays)} ${if (summary.plays == 1L) "play" else "plays"}")
                add("${summary.activeDays} ${if (summary.activeDays == 1) "day" else "days"}")
                when {
                    summary.currentStreak > 0 -> add("${summary.currentStreak}-day streak")
                    summary.longestStreak > 1 -> add("${summary.longestStreak}-day streak")
                }
            }.joinToString("  ·  ")
            val factsPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 195)
                textSize = 34f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(facts, w / 2f, 956f, factsPaint)

            // Subtle divider
            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 36)
                strokeWidth = 2f
            }
            canvas.drawLine(72f, 1020f, w - 72f, 1020f, divPaint)

            // Two Columns: TOP SONGS (left) & TOP ARTISTS (right)
            val colTop = 1095f
            val colHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 165)
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.16f
            }
            canvas.drawText("TOP SONGS", 72f, colTop, colHeaderPaint)
            canvas.drawText("TOP ARTISTS", 564f, colTop, colHeaderPaint)

            val rowStartY = colTop + 42f
            val rowStep = 132f
            val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mainPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 170)
                textSize = 26f
            }

            topSongs.forEachIndexed { idx, s ->
                val y = rowStartY + idx * rowStep
                rankPaint.color = if (idx == 0) android.graphics.Color.WHITE else withAlpha(android.graphics.Color.WHITE, 120)
                canvas.drawText("${idx + 1}", 72f, y + 58f, rankPaint)

                val thumbRect = RectF(116f, y + 6f, 200f, y + 90f)
                val bmp = songBmps.getOrNull(idx)
                if (bmp != null) {
                    drawRoundedBitmap(canvas, bmp, thumbRect, 16f)
                } else {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(android.graphics.Color.WHITE, 30) }
                    canvas.drawRoundRect(thumbRect, 16f, 16f, p)
                }

                val maxTextW = 295f
                val titleText = TextUtils.ellipsize(ReplayFormat.shortTitle(s.title), mainPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                val artistText = TextUtils.ellipsize(s.artist, subPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(titleText, 218f, y + 42f, mainPaint)
                canvas.drawText(artistText, 218f, y + 78f, subPaint)
            }

            topArtists.forEachIndexed { idx, ar ->
                val y = rowStartY + idx * rowStep
                rankPaint.color = if (idx == 0) android.graphics.Color.WHITE else withAlpha(android.graphics.Color.WHITE, 120)
                canvas.drawText("${idx + 1}", 564f, y + 58f, rankPaint)

                val bmp = artistBmps.getOrNull(idx)
                if (bmp != null) {
                    drawCircularBitmap(canvas, bmp, 650f, y + 48f, 42f)
                } else {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(android.graphics.Color.WHITE, 30) }
                    canvas.drawCircle(650f, y + 48f, 42f, p)
                }

                val maxTextW = 295f
                val nameText = TextUtils.ellipsize(ar.name, mainPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                val detailText = TextUtils.ellipsize(ReplayFormat.fmtHours(ar.ms), subPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(nameText, 710f, y + 42f, mainPaint)
                canvas.drawText(detailText, 710f, y + 78f, subPaint)
            }

            // Footer
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 155)
                textSize = 28f
            }
            canvas.drawText("Your listening, counted by GAAN", 72f, h - 78f, footerPaint)

            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(android.graphics.Color.WHITE, 210)
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
                letterSpacing = 0.1f
            }
            canvas.drawText("GAAN", w - 72f, h - 78f, badgePaint)
            if (brandLogoBmp != null && brandLogoBmp.width > 0 && brandLogoBmp.height > 0) {
                val textW = badgePaint.measureText("GAAN")
                val smallBox = 38f
                val aspect = brandLogoBmp.width.toFloat() / brandLogoBmp.height.toFloat()
                val drawW = if (aspect >= 1f) smallBox else smallBox * aspect
                val drawH = if (aspect >= 1f) smallBox / aspect else smallBox
                val rightX = w - 72f - textW - 12f
                val footerLogoRect = RectF(
                    rightX - drawW,
                    (h - 88f) - drawH / 2f,
                    rightX,
                    (h - 88f) + drawH / 2f,
                )
                canvas.drawBitmap(brandLogoBmp, null, footerLogoRect, logoPaint)
            }

            bitmap
        }
    }

    suspend fun saveStoryToGallery(context: Context, bitmap: Bitmap, periodSubtitle: String): Uri =
        withContext(Dispatchers.IO) {
            val safeName = "GAAN_Replay_${periodSubtitle.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_${System.currentTimeMillis()}"
            ComposeToImage.saveBitmapAsFile(context, bitmap, safeName)
        }

    suspend fun shareStoryBitmap(context: Context, bitmap: Bitmap, periodSubtitle: String) {
        val uri = withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "replay_cards").apply { mkdirs() }
            val outFile = File(cacheDir, "gaan_replay_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", outFile)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My GAAN Replay — $periodSubtitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share GAAN Replay"))
    }

    private fun drawRoundedBitmap(canvas: Canvas, bmp: Bitmap, rect: RectF, radius: Float) {
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(bmp, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    private fun drawCircularBitmap(canvas: Canvas, bmp: Bitmap, cx: Float, cy: Float, radius: Float) {
        val scaled = Bitmap.createScaledBitmap(bmp, (radius * 2).toInt().coerceAtLeast(1), (radius * 2).toInt().coerceAtLeast(1), true)
        val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val matrix = android.graphics.Matrix().apply {
            postTranslate(cx - radius, cy - radius)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        android.graphics.Color.argb(
            alpha.coerceIn(0, 255),
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color),
        )

    private fun blendColor(a: Int, b: Int, ratioB: Float): Int =
        androidx.core.graphics.ColorUtils.blendARGB(a, b, ratioB.coerceIn(0f, 1f))
}
