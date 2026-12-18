package com.konjed.ray.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.caverock.androidsvg.SVG
import com.konjed.ray.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Round country flags (circle-flags, MIT) bundled in assets/flags, plus country detection from server names. */
object Flags {
    private var available: Set<String>? = null
    private val cache = LruCache<String, ImageBitmap>(80)

    fun codes(ctx: Context): Set<String> = available ?: (ctx.assets.list("flags")?.filter { it.length == 6 && it.endsWith(".svg") }
        ?.map { it.substring(0, 2) }?.toSet() ?: emptySet()).also { available = it }

    private val names: Map<String, String> = buildMap {
        fun add(cc: String, vararg words: String) = words.forEach { put(it.lowercase(), cc) }
        add("de", "germany", "deutschland", "german", "frankfurt", "berlin", "munich", "nuremberg", "falkenstein", "dusseldorf", "düsseldorf", "hamburg")
        add("nl", "netherlands", "holland", "dutch", "amsterdam", "rotterdam")
        add("fi", "finland", "helsinki")
        add("tr", "turkey", "türkiye", "turkiye", "istanbul", "ankara")
        add("gb", "uk", "united kingdom", "britain", "england", "london", "manchester")
        add("us", "usa", "united states", "america", "new york", "los angeles", "chicago", "dallas", "miami", "seattle", "san jose", "ashburn", "virginia")
        add("jp", "japan", "tokyo", "osaka")
        add("ca", "canada", "toronto", "montreal", "vancouver")
        add("sg", "singapore")
        add("fr", "france", "paris", "marseille")
        add("ir", "iran", "tehran")
        add("se", "sweden", "stockholm")
        add("no", "norway", "oslo")
        add("dk", "denmark", "copenhagen")
        add("pl", "poland", "warsaw")
        add("ru", "russia", "moscow")
        add("ua", "ukraine", "kyiv", "kiev")
        add("hk", "hong kong", "hongkong")
        add("tw", "taiwan", "taipei")
        add("kr", "korea", "south korea", "seoul")
        add("cn", "china", "shanghai", "beijing")
        add("in", "india", "mumbai", "bangalore")
        add("au", "australia", "sydney", "melbourne")
        add("br", "brazil", "sao paulo", "são paulo")
        add("at", "austria", "vienna")
        add("ch", "switzerland", "zurich", "zürich", "geneva")
        add("it", "italy", "milan", "rome")
        add("es", "spain", "madrid", "barcelona")
        add("pt", "portugal", "lisbon")
        add("ie", "ireland", "dublin")
        add("be", "belgium", "brussels")
        add("lu", "luxembourg")
        add("cz", "czech", "czechia", "prague")
        add("hu", "hungary", "budapest")
        add("ro", "romania", "bucharest")
        add("bg", "bulgaria", "sofia")
        add("gr", "greece", "athens")
        add("am", "armenia", "yerevan")
        add("ge", "tbilisi")
        add("az", "azerbaijan", "baku")
        add("kz", "kazakhstan", "almaty")
        add("ae", "uae", "emirates", "dubai", "abu dhabi")
        add("il", "israel", "tel aviv")
        add("ee", "estonia", "tallinn")
        add("lv", "latvia", "riga")
        add("lt", "lithuania", "vilnius")
        add("is", "iceland", "reykjavik")
        add("md", "moldova", "chisinau")
        add("rs", "serbia", "belgrade")
        add("cy", "cyprus")
        add("mx", "mexico")
        add("ar", "argentina")
        add("cl", "chile")
        add("za", "south africa", "johannesburg")
        add("eg", "egypt", "cairo")
        add("id", "indonesia", "jakarta")
        add("my", "malaysia", "kuala lumpur")
        add("th", "thailand", "bangkok")
        add("vn", "vietnam", "hanoi")
        add("ph", "philippines", "manila")
        add("nz", "new zealand", "auckland")
        add("sa", "saudi", "riyadh")
        add("qa", "qatar", "doha")
        add("om", "oman", "muscat")
        add("iq", "iraq", "baghdad")
    }

    /** Country code for a server name: flag emoji first, then a country/city name, then a standalone 2-letter code. */
    fun countryFor(ctx: Context, name: String): String? {
        val all = codes(ctx)
        val cps = name.codePoints().toArray()
        for (i in 0 until cps.size - 1) {
            if (cps[i] in 0x1F1E6..0x1F1FF && cps[i + 1] in 0x1F1E6..0x1F1FF) {
                val cc = "${'a' + (cps[i] - 0x1F1E6)}${'a' + (cps[i + 1] - 0x1F1E6)}"
                if (cc in all) return cc
            }
        }
        val lower = name.lowercase()
        names.entries.sortedByDescending { it.key.length }.firstOrNull { (k, _) ->
            Regex("(^|[^\\p{L}])" + Regex.escape(k) + "($|[^\\p{L}])").containsMatchIn(lower)
        }?.let { return it.value }
        Regex("(^|[^A-Za-z])([A-Z]{2})($|[^A-Za-z])").findAll(name).forEach { m ->
            val cc = m.groupValues[2].lowercase().let { if (it == "uk") "gb" else it }
            if (cc in all) return cc
        }
        return null
    }

    fun load(ctx: Context, code: String, px: Int): ImageBitmap? {
        val key = "$code@$px"
        cache.get(key)?.let { return it }
        return runCatching {
            val svg = ctx.assets.open("flags/$code.svg").use { SVG.getFromInputStream(it) }
            svg.documentWidth = px.toFloat(); svg.documentHeight = px.toFloat()
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(AndroidCanvas(bmp))
            bmp.asImageBitmap().also { cache.put(key, it) }
        }.getOrNull()
    }
}

/** A round flag for [code]; a soft globe when unknown. */
@Composable
fun Flag(code: String?, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bmp by produceState<ImageBitmap?>(null, code, px) {
        value = if (code == null) null else withContext(Dispatchers.IO) { Flags.load(ctx, code, px) }
    }
    val p = LocalPalette.current
    Box(modifier.size(size).clip(CircleShape).background(p.soft), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.size(size))
        else if (code == null) Icon(Icons.Rounded.Public, null, tint = p.muted, modifier = Modifier.size(size * 0.62f))
    }
}
