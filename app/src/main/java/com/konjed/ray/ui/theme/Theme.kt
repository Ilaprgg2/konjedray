package com.konjed.ray.ui.theme

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.konjed.ray.R
import kotlinx.coroutines.flow.MutableStateFlow

@Immutable
data class Palette(
    val id: String,
    val label: String,
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val soft: Color,
    val accent: Color,
    val onInk: Color,
    val inkMuted: Color,
    val inkSub: Color,
    val okText: Color,
    val badText: Color,
    val live: Color,
    /** Konjed's cheek; only changed where orange would disappear on his body color. */
    val cheek: Color = Color(0xFFE8663A),
) {
    val good = Color(0xFF1FAA59)
    val mid = Color(0xFFE8A400)
    val bad = Color(0xFFE03434)
    val upload = Color(0xFFD99A00)
}

object Palettes {
    val all = listOf(
        Palette("paper", "Paper", false, Color(0xFFF6F3EC), Color(0xFFFFFFFF), Color(0xFFE4DED2), Color(0xFF17140F), Color(0xFF6B655B),
            Color(0xFFEFEAE0), Color(0xFFF2C230), Color(0xFFF6F3EC), Color(0xFF5A554C), Color(0xFFCFC8BA), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("charcoal", "Charcoal", true, Color(0xFF191815), Color(0xFF23211D), Color(0xFF35322C), Color(0xFFF3EFE6), Color(0xFFA9A294),
            Color(0xFF2E2B26), Color(0xFFF2C230), Color(0xFF191815), Color(0xFFBDB6A8), Color(0xFF5A554C), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        Palette("sage", "Sage", false, Color(0xFFEDF1EA), Color(0xFFFFFFFF), Color(0xFFD8E0D2), Color(0xFF1D2A22), Color(0xFF56645A),
            Color(0xFFE2E9DE), Color(0xFF9AD6A6), Color(0xFFEDF1EA), Color(0xFF4F5E54), Color(0xFFB6C4BA), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("ocean", "Ocean", true, Color(0xFF0F1A24), Color(0xFF162533), Color(0xFF24394B), Color(0xFFE8F1F7), Color(0xFF93A8B8),
            Color(0xFF1E3142), Color(0xFF5EC8F2), Color(0xFF0F1A24), Color(0xFFB8CAD6), Color(0xFF3D566B), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        Palette("rose", "Rose", false, Color(0xFFF8EEEE), Color(0xFFFFFFFF), Color(0xFFEBD8D9), Color(0xFF2A1418), Color(0xFF76585D),
            Color(0xFFF2E1E2), Color(0xFFF59AAE), Color(0xFFF8EEEE), Color(0xFF5C4247), Color(0xFFD5BCC0), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("plum", "Plum", true, Color(0xFF1B1424), Color(0xFF251C31), Color(0xFF382A48), Color(0xFFF1EAF8), Color(0xFFB0A2C2),
            Color(0xFF2F2440), Color(0xFFC9A7FF), Color(0xFF1B1424), Color(0xFFCDBFE0), Color(0xFF4C3D60), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        Palette("sky", "Sky", false, Color(0xFFE9F1F8), Color(0xFFFFFFFF), Color(0xFFD2E0EC), Color(0xFF12212E), Color(0xFF54677A),
            Color(0xFFDCE8F2), Color(0xFF86BDFF), Color(0xFFE9F1F8), Color(0xFF45586A), Color(0xFFB5C6D5), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("lavender", "Lavender", false, Color(0xFFF2EFF9), Color(0xFFFFFFFF), Color(0xFFDFD8EE), Color(0xFF211A33), Color(0xFF665E7C),
            Color(0xFFE8E2F4), Color(0xFFBBA4F7), Color(0xFFF2EFF9), Color(0xFF534A6B), Color(0xFFC9C0DC), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("apricot", "Apricot", false, Color(0xFFFBF0E6), Color(0xFFFFFFFF), Color(0xFFF0DDCB), Color(0xFF2B1B10), Color(0xFF78624F),
            Color(0xFFF6E5D6), Color(0xFFFFB37A), Color(0xFFFBF0E6), Color(0xFF5E4A3A), Color(0xFFDCC5B1), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
        Palette("forest", "Forest", true, Color(0xFF101A14), Color(0xFF18251D), Color(0xFF28392E), Color(0xFFE8F3EA), Color(0xFF97AD9D),
            Color(0xFF203027), Color(0xFF6FD08C), Color(0xFF101A14), Color(0xFFB9CDBE), Color(0xFF40574A), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        Palette("mocha", "Mocha", true, Color(0xFF1C1512), Color(0xFF281F1B), Color(0xFF3D302A), Color(0xFFF6ECE4), Color(0xFFB8A497),
            Color(0xFF33281F), Color(0xFFE9BE94), Color(0xFF1C1512), Color(0xFFD2BFB2), Color(0xFF5C4A40), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        Palette("midnight", "Midnight", true, Color(0xFF000000), Color(0xFF101113), Color(0xFF26282C), Color(0xFFF2F4F7), Color(0xFF9BA1AB),
            Color(0xFF1B1D21), Color(0xFF4FE3C1), Color(0xFF000000), Color(0xFFBFC4CC), Color(0xFF4B5058), Color(0xFF4ED487), Color(0xFFFF7070), Color(0xFF1E7A45)),
        // the two burgundy ones: dark and light
        Palette("burgundy", "Burgundy", true, Color(0xFF260A13), Color(0xFF35111D), Color(0xFF542333), Color(0xFFF8E9ED), Color(0xFFC9A3AE),
            Color(0xFF44192A), Color(0xFFC43D5A), Color(0xFF260A13), Color(0xFFD8B8C1), Color(0xFF6B3546), Color(0xFF4ED487), Color(0xFFFF7C7C), Color(0xFF1E7A45), cheek = Color(0xFFFFC27A)),
        Palette("bordeaux", "Bordeaux", false, Color(0xFFFAF1F2), Color(0xFFFFFFFF), Color(0xFFEBD5D9), Color(0xFF4E1023), Color(0xFF805963),
            Color(0xFFF4E2E5), Color(0xFFF0C987), Color(0xFFFAF1F2), Color(0xFF7A3A4C), Color(0xFFDDB9C2), Color(0xFF1E7A45), Color(0xFFB42323), Color(0xFF3DDC84)),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

object ThemePrefs {
    val paletteId = MutableStateFlow("paper")
    /** Server list layout: false = one server per row, true = two side by side. */
    val twoRows = MutableStateFlow(false)
    /** List size: 0 = compact, 1 = medium (default), 2 = large. */
    val size = MutableStateFlow(1)
    /** true = the app icon has the theme's colors; false = it stays at [icon]. */
    val iconFollows = MutableStateFlow(true)
    val icon = MutableStateFlow("paper")
    /** Whose colors the app icon should have right now. */
    val iconId: String get() = if (iconFollows.value) paletteId.value else icon.value
    private var ctx: Context? = null
    fun init(context: Context) {
        val c = context.applicationContext; ctx = c
        twoRows.value = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("two_rows", false)
        size.value = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("size", 1).coerceIn(0, 2)
        paletteId.value = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("palette", "paper") ?: "paper"
        if (Palettes.all.none { it.id == paletteId.value }) paletteId.value = "paper"
        iconFollows.value = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("icon_follows", true)
        icon.value = Palettes.byId(c.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("icon", null) ?: paletteId.value).id
    }
    fun set(id: String) {
        paletteId.value = id
        ctx?.getSharedPreferences("ui", Context.MODE_PRIVATE)?.edit()?.putString("palette", id)?.apply()
        ctx?.let { AppIcon.sync(it) }
    }
    /** Picks an app icon; from then on it no longer changes with the theme. */
    fun setIcon(id: String) { icon.value = id; iconFollows.value = false; saveIcon() }
    /** Makes the app icon follow the theme, or stay the way it is now. */
    fun setIconFollows(on: Boolean) { if (!on) icon.value = iconId; iconFollows.value = on; saveIcon() }
    private fun saveIcon() {
        ctx?.getSharedPreferences("ui", Context.MODE_PRIVATE)?.edit()?.putBoolean("icon_follows", iconFollows.value)?.putString("icon", icon.value)?.apply()
        ctx?.let { AppIcon.sync(it) }
    }
    fun setSize(v: Int) {
        size.value = v
        ctx?.getSharedPreferences("ui", Context.MODE_PRIVATE)?.edit()?.putInt("size", v)?.apply()
    }
    fun setTwoRows(on: Boolean) {
        twoRows.value = on
        ctx?.getSharedPreferences("ui", Context.MODE_PRIVATE)?.edit()?.putBoolean("two_rows", on)?.apply()
    }
}

val LocalPalette = compositionLocalOf { Palettes.all.first() }

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int) = FontFamily(weights.map { w ->
    Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
})

val Inter = variable(R.font.inter, 400, 500, 600, 700, 800)
val Grotesk = variable(R.font.space_grotesk, 500, 600, 700)
val Mono = variable(R.font.jetbrains_mono, 500, 700)

/** Digits all the same width, so changing numbers don't jitter. */
const val TABULAR = "tnum"

private val AppTypography = Typography().let { t ->
    fun TextStyle.inter() = copy(fontFamily = Inter)
    t.copy(
        bodyLarge = t.bodyLarge.inter(), bodyMedium = t.bodyMedium.inter(), bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(), labelMedium = t.labelMedium.inter(), labelSmall = t.labelSmall.inter(),
        titleLarge = t.titleLarge.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.inter(), titleSmall = t.titleSmall.inter(),
    )
}

@Composable
private fun animated(c: Color) = animateColorAsState(c, tween(350), label = "pal").value

@Composable
fun KonjedTheme(paletteId: String, content: @Composable () -> Unit) {
    val t = Palettes.byId(paletteId)
    val p = t.copy(
        bg = animated(t.bg), card = animated(t.card), line = animated(t.line), ink = animated(t.ink),
        muted = animated(t.muted), soft = animated(t.soft), accent = animated(t.accent), onInk = animated(t.onInk),
        inkMuted = animated(t.inkMuted), inkSub = animated(t.inkSub), okText = animated(t.okText),
        badText = animated(t.badText), live = animated(t.live),
    )
    val scheme = if (p.dark) darkColorScheme(
        primary = p.ink, onPrimary = p.onInk, background = p.bg, onBackground = p.ink, surface = p.card, onSurface = p.ink,
        surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerLow = p.card, onSurfaceVariant = p.muted,
        outline = p.line, outlineVariant = p.line, error = p.bad, inverseSurface = p.ink, inverseOnSurface = p.onInk,
    ) else lightColorScheme(
        primary = p.ink, onPrimary = p.onInk, background = p.bg, onBackground = p.ink, surface = p.card, onSurface = p.ink,
        surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerLow = p.card, onSurfaceVariant = p.muted,
        outline = p.line, outlineVariant = p.line, error = p.bad, inverseSurface = p.ink, inverseOnSurface = p.onInk,
    )
    val dir = if (com.konjed.ray.ui.I18n.rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
    CompositionLocalProvider(LocalPalette provides p, androidx.compose.ui.platform.LocalLayoutDirection provides dir) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography) {
            CompositionLocalProvider(LocalContentColor provides p.ink, content = content)
        }
    }
}

val LabelStyle = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
