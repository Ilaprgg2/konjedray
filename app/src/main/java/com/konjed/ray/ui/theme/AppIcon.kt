package com.konjed.ray.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.konjed.ray.MainActivity
import com.konjed.ray.R

/**
 * The app's icon on the home screen and in the app drawer. Each color has its own launcher entry
 * (an activity-alias), and exactly one is turned on.
 *
 * It's switched exactly the way Telegram does it (see [AppIcon.apply]): at the moment you pick it, while
 * the app is on screen, every entry one at a time. Android then tells the launcher about the whole switch in one message, and the
 * launcher points your home screen icon at the new entry. (Before 2.5 it was switched while the app was
 * closing and the launcher was already on screen, and on some phones the icon got lost.)
 * The entries open [com.konjed.ray.LauncherActivity], never MainActivity itself: Android closes every window
 * opened through an entry that gets switched off, which closed the app (and lost the icon) in 1.0's first build.
 */
object AppIcon {
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "app-icon") }

    /**
     * Gives the launcher icon the chosen color, exactly like Telegram's LauncherIconController.setIcon:
     * right away, on the calling (main) thread, every entry set explicitly, in a fixed order.
     * Then the pinned icon, if there is one, is recolored in the background.
     */
    fun sync(ctx: Context) {
        val c = ctx.applicationContext
        val id = ThemePrefs.iconId
        if (!isOn(c.packageManager, c, Palettes.byId(id).id) || Palettes.all.count { isOn(c.packageManager, c, it.id) } != 1) apply(c, id)
        worker.execute { HomeIcon.update(c, id) }
    }

    internal fun component(ctx: Context, id: String) =
        ComponentName(ctx.packageName, "com.konjed.ray.Icon" + id.replaceFirstChar { it.uppercase() })

    private fun isOn(pm: PackageManager, ctx: Context, id: String) = when (pm.getComponentEnabledSetting(component(ctx, id))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> id == "paper" // as written in the manifest
        else -> false
    }

    /** The launcher entry that's turned on right now. */
    internal fun current(ctx: Context): ComponentName =
        component(ctx, (Palettes.all.firstOrNull { isOn(ctx.packageManager, ctx, it.id) } ?: Palettes.all.first()).id)

    /** Telegram's setIcon: for every entry, in order, ENABLED for the chosen one and DISABLED for the rest. */
    internal fun apply(ctx: Context, paletteId: String) {
        val pm = ctx.packageManager
        val wanted = Palettes.byId(paletteId).id
        for (p in Palettes.all) {
            runCatching {
                pm.setComponentEnabledSetting(component(ctx, p.id),
                    if (p.id == wanted) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP)
            }
        }
    }
}

/** A home screen icon that stays where you put it and changes color with the theme. */
object HomeIcon {
    private const val ID = "home"

    private fun iconRes(id: String) = when (id) {
        "charcoal" -> R.mipmap.ic_launcher_charcoal
        "sage" -> R.mipmap.ic_launcher_sage
        "ocean" -> R.mipmap.ic_launcher_ocean
        "rose" -> R.mipmap.ic_launcher_rose
        "plum" -> R.mipmap.ic_launcher_plum
        "sky" -> R.mipmap.ic_launcher_sky
        "lavender" -> R.mipmap.ic_launcher_lavender
        "apricot" -> R.mipmap.ic_launcher_apricot
        "forest" -> R.mipmap.ic_launcher_forest
        "mocha" -> R.mipmap.ic_launcher_mocha
        "midnight" -> R.mipmap.ic_launcher_midnight
        "burgundy" -> R.mipmap.ic_launcher_burgundy
        "bordeaux" -> R.mipmap.ic_launcher_bordeaux
        else -> R.mipmap.ic_launcher_paper
    }

    /** The bird of an icon, without its background. */
    internal fun birdRes(id: String) = when (id) {
        "charcoal" -> R.drawable.ic_launcher_fg_charcoal
        "sage" -> R.drawable.ic_launcher_fg_sage
        "ocean" -> R.drawable.ic_launcher_fg_ocean
        "rose" -> R.drawable.ic_launcher_fg_rose
        "plum" -> R.drawable.ic_launcher_fg_plum
        "sky" -> R.drawable.ic_launcher_fg_sky
        "lavender" -> R.drawable.ic_launcher_fg_lavender
        "apricot" -> R.drawable.ic_launcher_fg_apricot
        "forest" -> R.drawable.ic_launcher_fg_forest
        "mocha" -> R.drawable.ic_launcher_fg_mocha
        "midnight" -> R.drawable.ic_launcher_fg_midnight
        "burgundy" -> R.drawable.ic_launcher_fg_burgundy
        "bordeaux" -> R.drawable.ic_launcher_fg_bordeaux
        else -> R.drawable.ic_launcher_fg_paper
    }

    private fun manager(ctx: Context) = ctx.getSystemService(ShortcutManager::class.java)

    private fun info(ctx: Context, paletteId: String) = ShortcutInfo.Builder(ctx, ID)
        .setShortLabel(ctx.getString(R.string.app_name))
        .setIcon(Icon.createWithResource(ctx, iconRes(Palettes.byId(paletteId).id)))
        .setActivity(AppIcon.current(ctx))
        .setIntent(Intent(Intent.ACTION_MAIN).setClass(ctx, MainActivity::class.java))
        .build()

    fun supported(ctx: Context) = runCatching { manager(ctx).isRequestPinShortcutSupported }.getOrDefault(false)

    fun pinned(ctx: Context) = runCatching { manager(ctx).pinnedShortcuts.any { it.id == ID } }.getOrDefault(false)

    /** Asks the launcher to put the icon on the home screen (most phones show a confirmation). */
    fun pin(ctx: Context, paletteId: String): Boolean =
        runCatching { manager(ctx).requestPinShortcut(info(ctx, paletteId), null) }.getOrDefault(false)

    /** Gives the pinned icon the colors of [paletteId]. */
    fun update(ctx: Context, paletteId: String) {
        if (pinned(ctx)) runCatching { manager(ctx).updateShortcuts(listOf(info(ctx, paletteId))) }
    }

    /** Xiaomi phones block pinned icons until "Home screen shortcuts" is allowed; this opens that page. */
    fun openPermission(ctx: Context) {
        val xiaomi = Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", ctx.packageName)
        val details = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
        for (i in listOf(xiaomi, details)) {
            if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}
