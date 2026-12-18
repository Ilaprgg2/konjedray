package com.konjed.ray.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The app's languages. Text is written in English in the code and looked up with [t];
 * a missing translation simply shows the English text.
 */
object I18n {
    data class Lang(val code: String, val label: String, val flag: String, val rtl: Boolean = false)

    val langs = listOf(
        Lang("en", "English", "gb"),
        Lang("fa", "فارسی", "ir", rtl = true),
        Lang("ru", "Русский", "ru"),
        Lang("zh", "中文", "cn"),
    )

    /** Read inside composables, so switching language redraws the screen right away. */
    var lang by mutableStateOf("en")
        private set

    val rtl: Boolean get() = langs.firstOrNull { it.code == lang }?.rtl == true

    private var ctx: Context? = null

    fun init(context: Context) {
        ctx = context.applicationContext
        lang = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", "en") ?: "en"
    }

    fun set(code: String) {
        lang = code
        ctx?.getSharedPreferences("ui", Context.MODE_PRIVATE)?.edit()?.putString("lang", code)?.apply()
    }

    internal fun lookup(en: String): String {
        val l = lang
        if (l == "en") return en
        return Translations.table[en]?.get(l) ?: en
    }
}

/** Translates [en] into the chosen language; %s / %d are filled from [args] like String.format. */
fun t(en: String, vararg args: Any?): String {
    val s = I18n.lookup(en)
    val out = if (args.isEmpty()) s else runCatching { s.format(*args) }.getOrDefault(s)
    return if (I18n.rtl) rtlSafe(out) else out
}

/**
 * Android's text layout can drop the last word of a right-to-left line that ends in "!", "." etc.
 * ("سلام! من کنجدم!" showed as "سلام! من"). An invisible right-to-left mark at the end prevents it.
 */
internal fun rtlSafe(s: String): String {
    val last = s.lastOrNull() ?: return s
    return if (last in "!.?:;)" && s.any { it.code in 0x0590..0x08FF }) s + "\u200F" else s
}
