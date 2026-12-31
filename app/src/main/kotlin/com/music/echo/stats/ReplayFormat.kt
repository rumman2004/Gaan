package iad1tya.echo.music.stats

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import iad1tya.echo.music.db.entities.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class ReplayPeriod(val label: String) {
    WEEK("This week"),
    MONTH("This month"),
    LAST_MONTH("Last month"),
    YEAR("This year"),
    ALL("All time"),
}

data class ReplayUiSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumb: String?,
    val albumName: String?,
    val durationSec: Int,
    val ms: Long,
    val plays: Long,
    val localSong: Song? = null,
)

data class ReplayUiArtist(
    val name: String,
    val artistId: String? = null,
    val thumb: String? = null,
    val isFallbackThumb: Boolean = false,
    val ms: Long,
    val plays: Long,
)

data class ReplayUiAlbum(
    val name: String,
    val artist: String,
    val albumId: String? = null,
    val thumb: String? = null,
    val ms: Long,
    val plays: Long,
)

data class ReplayDayStat(
    val date: LocalDate,
    val ms: Long,
    val inRange: Boolean,
    val ahead: Boolean,
)

data class ReplaySummaryUi(
    val period: ReplayPeriod = ReplayPeriod.MONTH,
    val periodSubtitle: String = "",
    val totalMs: Long = 0L,
    val plays: Long = 0L,
    val songs: List<ReplayUiSong> = emptyList(),
    val artists: List<ReplayUiArtist> = emptyList(),
    val albums: List<ReplayUiAlbum> = emptyList(),
    val hours: List<Long> = List(24) { 0L },
    val days: Map<String, Long> = emptyMap(),
    val months: List<String> = emptyList(),
    val uniqueSongs: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueAlbums: Int = 0,
    val activeDays: Int = 0,
    val longestStreak: Int = 0,
    val currentStreak: Int = 0,
    val streakActiveToday: Boolean = false,
    val peakHour: Int? = null,
    val biggestDay: Pair<LocalDate, Long>? = null,
) {
    val hasData: Boolean get() = totalMs > 0L || songs.isNotEmpty()
    val minutes: Long get() = (totalMs / 60_000.0).roundToLong()
}

object ReplayFormat {
    private val titleBracketCleanup = Regex("\\s*[(\\[](?:Official|Lyrics|Audio|Video|HD|4K|MV).*?[)\\]]$", RegexOption.IGNORE_CASE)
    private val creditSplit = Regex("\\s*(?:,|&|\\bfeat\\.?(?=\\s)|\\bft\\.?(?=\\s)|\\bfeaturing\\b)\\s*", RegexOption.IGNORE_CASE)
    private val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

    fun shortTitle(raw: String): String {
        val cleaned = raw.replace(titleBracketCleanup, "").trim()
        return cleaned.ifBlank { raw }
    }

    fun fmtHours(ms: Long): String {
        val h = ms / 3_600_000.0
        if (h < 1.0) {
            val mins = (ms / 60_000.0).roundToInt().coerceAtLeast(if (ms > 0L) 1 else 0)
            return "$mins min"
        }
        return if (h < 10.0) {
            val v = (h * 10.0).roundToInt() / 10.0
            val label = if (v == 1.0) "hr" else "hrs"
            val str = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
            "$str $label"
        } else {
            val v = h.roundToInt()
            "$v hrs"
        }
    }

    fun hourLabel(h: Int): String {
        val hour12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val amPm = if (h < 12) "AM" else "PM"
        return "$hour12 $amPm"
    }

    fun periodSubtitle(
        period: ReplayPeriod,
        months: List<String>,
        today: LocalDate = LocalDate.now(),
        archiveMonthOffset: Int = 1,
    ): String {
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
        return when (period) {
            ReplayPeriod.WEEK -> "The last seven days"
            ReplayPeriod.MONTH -> today.format(monthFormatter)
            ReplayPeriod.LAST_MONTH -> today.minusMonths(archiveMonthOffset.coerceAtLeast(1).toLong()).format(monthFormatter)
            ReplayPeriod.YEAR -> today.year.toString()
            ReplayPeriod.ALL -> {
                val first = months.sorted().firstOrNull()
                if (first != null && Regex("^\\d{4}-\\d{2}$").matches(first)) {
                    runCatching {
                        val ym = YearMonth.parse(first)
                        "Since ${ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${ym.year}"
                    }.getOrElse { "All time" }
                } else {
                    "All time"
                }
            }
        }
    }

    private val invisibleCharsRegex = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")

    fun cleanArtistName(name: String): String =
        name.replace(invisibleCharsRegex, "").trim()

    fun creditNames(line: String): List<String> {
        val cleaned = cleanArtistName(line)
        val names = cleaned.split(creditSplit).map { cleanArtistName(it) }.filter { it.isNotEmpty() }
        return names.ifEmpty { listOf(cleaned).filter { it.isNotEmpty() } }
    }

    fun creditArtists(lines: List<ReplayUiArtist>, knownWholeNames: Set<String> = emptySet()): List<ReplayUiArtist> {
        val map = linkedMapOf<String, ReplayUiArtist>()
        for (line in lines) {
            val rawName = line.name.trim()
            if (rawName.isBlank()) continue
            val names = if (rawName.lowercase() in knownWholeNames) {
                listOf(rawName)
            } else {
                creditNames(rawName)
            }
            for (name in names) {
                val key = name.lowercase()
                val prev = map[key]
                map[key] = if (prev == null) {
                    ReplayUiArtist(
                        name = name,
                        artistId = if (names.size == 1) line.artistId else null,
                        thumb = if (names.size == 1) line.thumb else null,
                        ms = line.ms,
                        plays = line.plays,
                    )
                } else {
                    prev.copy(
                        artistId = prev.artistId ?: if (names.size == 1) line.artistId else null,
                        thumb = prev.thumb ?: if (names.size == 1) line.thumb else null,
                        ms = prev.ms + line.ms,
                        plays = prev.plays + line.plays,
                    )
                }
            }
        }
        return map.values.sortedWith(compareByDescending<ReplayUiArtist> { it.ms }.thenByDescending { it.plays })
    }

    fun peakHour(hours: List<Long>): Int? {
        var best = 0L
        var bestHour: Int? = null
        hours.forEachIndexed { idx, ms ->
            if (ms > best) {
                best = ms
                bestHour = idx
            }
        }
        return bestHour
    }

    data class StreakStatus(
        val current: Int,
        val best: Int,
        val activeToday: Boolean,
    )

    fun streakNow(days: Map<String, Long>, today: LocalDate = LocalDate.now()): StreakStatus {
        val listened = days.entries
            .asSequence()
            .filter { it.value > 0L }
            .mapNotNull { runCatching { LocalDate.parse(it.key, isoFmt) }.getOrNull() }
            .toSet()
        if (listened.isEmpty()) return StreakStatus(current = 0, best = 0, activeToday = false)

        val (_, best) = streaks(days)
        val heardToday = today in listened
        var cursor = if (heardToday) today else today.minusDays(1)
        var current = 0
        while (cursor in listened) {
            current++
            cursor = cursor.minusDays(1)
        }
        return StreakStatus(current = current, best = maxOf(best, current), activeToday = heardToday)
    }

    fun streaks(days: Map<String, Long>): Pair<Int, Int> {
        val activeDates = days.entries
            .filter { it.value > 0L }
            .mapNotNull { runCatching { LocalDate.parse(it.key, isoFmt) }.getOrNull() }
            .distinct()
            .sorted()
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in activeDates) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            if (run > longest) longest = run
            prev = d
        }
        return activeDates.size to longest
    }

    fun biggestDay(days: List<ReplayDayStat>): Pair<LocalDate, Long>? {
        var best: Pair<LocalDate, Long>? = null
        for (d in days) {
            if (d.inRange && !d.ahead && d.ms > 0L && (best == null || d.ms > best.second)) {
                best = d.date to d.ms
            }
        }
        return best
    }

    fun calendarWeeks(
        from: LocalDate,
        to: LocalDate,
        days: Map<String, Long>,
        today: LocalDate = LocalDate.now(),
    ): List<List<ReplayDayStat>> {
        val start = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val end = to.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val weeks = ArrayList<List<ReplayDayStat>>()
        var cur = start
        while (!cur.isAfter(end)) {
            val week = ArrayList<ReplayDayStat>(7)
            for (i in 0 until 7) {
                val inRange = !cur.isBefore(from) && !cur.isAfter(to)
                val ms = if (inRange) days[cur.format(isoFmt)] ?: 0L else 0L
                week += ReplayDayStat(
                    date = cur,
                    ms = ms,
                    inRange = inRange,
                    ahead = cur.isAfter(today),
                )
                cur = cur.plusDays(1)
            }
            weeks += week
        }
        return weeks
    }

    fun skyColorAt(hour: Int): Color = when {
        hour < 5 -> Color(0xFF5450D6)
        hour < 11 -> Color(0xFF269EA8)
        hour < 17 -> Color(0xFF3A84E2)
        hour < 21 -> Color(0xFFDE547C)
        else -> Color(0xFF684ECE)
    }

    fun vividColor(argb: Int, minSat: Float, targetLightness: Float): Color {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(argb, hsl)
        if (hsl[1] < 0.04f) {
            return Color.hsl(0f, 0.08f, targetLightness)
        }
        hsl[1] = max(minSat, min(0.92f, hsl[1]))
        hsl[2] = targetLightness
        return Color(androidx.core.graphics.ColorUtils.HSLToColor(hsl))
    }

    suspend fun loadBitmap(context: Context, url: String?, sizePx: Int = 360): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isNullOrBlank()) return@withContext null
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(sizePx)
                .allowHardware(false)
                .build()
            context.imageLoader.execute(req).image?.toBitmap()
        }.getOrNull()
    }

    suspend fun extractReplayColors(context: Context, url: String?): Pair<Color, Color> {
        val fallback = Color(0xFF3E3554) to Color(0xFF8B6CE8)
        val bmp = loadBitmap(context, url, 240) ?: return fallback
        return withContext(Dispatchers.Default) {
            val palette = Palette.from(bmp).generate()
            val primarySwatch = palette.darkVibrantSwatch
                ?: palette.vibrantSwatch
                ?: palette.dominantSwatch
                ?: palette.mutedSwatch
            val accentSwatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.darkVibrantSwatch
                ?: primarySwatch
            if (primarySwatch == null) {
                fallback
            } else {
                val primary = vividColor(primarySwatch.rgb, minSat = 0.50f, targetLightness = 0.34f)
                val accent = vividColor((accentSwatch ?: primarySwatch).rgb, minSat = 0.60f, targetLightness = 0.54f)
                if (abs(primary.toArgb() - accent.toArgb()) < 16) {
                    primary to vividColor(accent.toArgb(), 0.65f, 0.58f)
                } else {
                    primary to accent
                }
            }
        }
    }
}
