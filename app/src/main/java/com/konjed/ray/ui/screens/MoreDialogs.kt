package com.konjed.ray.ui.screens

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import com.konjed.ray.ui.t
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.konjed.ray.data.Profile
import com.konjed.ray.data.Repository
import com.konjed.ray.data.Settings
import com.konjed.ray.parser.ConfigBuilder
import com.konjed.ray.ui.AppViewModel
import com.konjed.ray.ui.Haptics
import com.konjed.ray.ui.components.Flag
import com.konjed.ray.ui.components.Flags
import com.konjed.ray.ui.components.splitFlag
import com.konjed.ray.ui.rememberHaptics
import com.konjed.ray.ui.theme.Grotesk
import com.konjed.ray.ui.theme.LocalPalette
import com.konjed.ray.ui.theme.Mono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ frame

/** A tall popup card with a title, a close button, scrolling content and a bottom bar. */
@Composable
internal fun SheetDialog(title: String, onDismiss: () -> Unit, error: String? = null,
                         bottom: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().imePadding().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(max = 760.dp).clip(RoundedCornerShape(26.dp)).background(p.card)
                .border(1.dp, p.line, RoundedCornerShape(26.dp))) {
                Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconSquare(Icons.Rounded.Close, t("Close")) { h.tap(); onDismiss() }
                }
                AnimatedVisibility(error != null) {
                    Text(error.orEmpty(), color = p.badText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(p.bad.copy(alpha = 0.12f)).padding(10.dp))
                }
                Column(Modifier.weight(1f, fill = false), content = content)
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Box(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp)) { bottom() }
            }
        }
    }
}

// ------------------------------------------------------------------ edit menu

/** What tapping a server's edit button shows: edit with the form, or edit the raw JSON. */
@Composable
fun EditMenu(profile: Profile, h: Haptics, onDismiss: () -> Unit, onFields: () -> Unit, onJson: () -> Unit) {
    val p = LocalPalette.current
    val pasted = profile.protocol == "custom"
    PopupCard(onDismiss) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(t("Edit %s", splitFlag(profile.name).second.ifBlank { profile.name }), fontFamily = Grotesk, fontWeight = FontWeight.Bold,
                    fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t("How would you like to edit it?"), fontSize = 13.sp, color = p.muted)
            }
            if (profile.isChain) {
                OptionRow(Icons.Rounded.AccountTree, p.ink, p.onInk, "Edit chain",
                    if (profile.isCustom) t("Pick servers and order (replaces your JSON edits)") else t("Pick the servers and their order")) { h.tap(); onFields() }
            } else {
                OptionRow(Icons.Rounded.EditNote, p.ink, p.onInk, t("Edit fields"),
                    when { pasted -> t("Not available for pasted JSON"); profile.isCustom -> t("Replaces your JSON edits"); else -> t("Change settings with a form") },
                    enabled = !pasted) { h.tap(); onFields() }
            }
            OptionRow(Icons.Rounded.Code, p.accent, Color(0xFF17140F), t("Edit JSON"), t("The exact config the app runs")) { h.tap(); onJson() }
        }
    }
}

// ------------------------------------------------------------------ JSON editor

@Composable
fun JsonDialog(vm: AppViewModel, profile: Profile, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val scope = rememberCoroutineScope()
    val generated = remember(profile) { runCatching { Repository.configText(profile.copy(customConfig = null)) }.getOrNull() }
    var text by remember { mutableStateOf(runCatching { Repository.configText(profile) }.getOrElse { "" }) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val canReset = profile.isCustom && profile.protocol != "custom" && generated != null
    SheetDialog(t("Edit JSON"), onDismiss, error, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canReset) SoftButton(t("Reset"), Modifier.weight(1f)) {
                h.tick(); vm.resetJson(profile); onSaved(t("Back to the generated config"))
            } else SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
            SoftButton(if (saving) t("Checking…") else t("Save"), Modifier.weight(1f), filled = true) {
                if (saving) return@SoftButton
                saving = true
                scope.launch {
                    val err = vm.saveJson(profile, text)
                    saving = false
                    if (err == null) { h.success(); onSaved(t("JSON saved")) } else { h.error(); error = err }
                }
            }
        }
    }) {
        Text(if (profile.isCustom) t("Hand-edited JSON runs as-is: the DNS settings don't change it.")
            else t("This is what the app runs. Once you save changes here, they replace the generated config."),
            fontSize = 12.sp, color = p.muted, modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp))
        Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp).fillMaxWidth().weight(1f, fill = false).heightIn(min = 300.dp)
            .clip(RoundedCornerShape(14.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(14.dp))) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            val colors = remember(p.dark, p.muted) { if (p.dark) com.konjed.ray.ui.components.JsonPalette.dark(p.muted) else com.konjed.ray.ui.components.JsonPalette.light(p.muted) }
            BasicTextField(
                value = text, onValueChange = { text = it; error = null },
                visualTransformation = remember(colors) { com.konjed.ray.ui.components.JsonHighlight(colors) },
                textStyle = TextStyle(color = p.ink, fontSize = 12.sp, fontFamily = Mono, lineHeight = 17.sp),
                cursorBrush = SolidColor(p.ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp),
            )
            }
        }
    }
}

// ------------------------------------------------------------------ chain

/** Build a chain of 2–5 servers: traffic goes through server 1, then 2, … and leaves from the last one. */
@Composable
fun ChainDialog(vm: AppViewModel, base: Profile?, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store by vm.store.collectAsState()
    val candidates = store.profiles.filter { !it.isChain }
    var name by remember { mutableStateOf(base?.name.orEmpty()) }
    var picked by remember { mutableStateOf(base?.chain.orEmpty().filter { id -> candidates.any { it.id == id } }) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    SheetDialog(if (base == null) t("Add chain proxy") else t("Edit chain"), onDismiss, error, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
            SoftButton(if (saving) t("Checking…") else t("Save"), Modifier.weight(1f), filled = true) {
                if (saving) return@SoftButton
                saving = true
                scope.launch {
                    val err = vm.saveChain(name.trim(), picked, base)
                    saving = false
                    if (err == null) { h.success(); onSaved(if (base == null) t("Chain added") else t("Chain saved")) } else { h.error(); error = err }
                }
            }
        }
    }) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "name") { Input(t("NAME"), name, { name = it; error = null }, placeholder = t("optional")) }
            item(key = "how") {
                Text(t("Your traffic goes through server 1, then 2, and so on. Websites see the last server's IP. Pick 2 to 5 servers."),
                    fontSize = 12.sp, color = p.muted)
            }
            item(key = "ordertitle") {
                Text(t("ORDER"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted, modifier = Modifier.padding(top = 4.dp))
            }
            if (picked.isEmpty()) item(key = "none") {
                Text(t("Tap servers below to add them."), fontSize = 13.sp, color = p.muted, modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(14.dp))
            }
            items(picked, key = { "p$it" }) { id ->
                val prof = candidates.firstOrNull { it.id == id } ?: return@items
                val i = picked.indexOf(id)
                Row(Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.ink).padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(p.accent), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = Color(0xFF17140F), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Flag(remember(prof.name) { Flags.countryFor(ctx, prof.name) }, 26.dp)
                    Text(splitFlag(prof.name).second.ifBlank { prof.name }, color = p.onInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    SmallIcon(Icons.Rounded.KeyboardArrowUp, t("Move up"), p.onInk, i > 0) { h.tick(); picked = picked.toMutableList().apply { add(i - 1, removeAt(i)) } }
                    SmallIcon(Icons.Rounded.KeyboardArrowDown, t("Move down"), p.onInk, i < picked.lastIndex) { h.tick(); picked = picked.toMutableList().apply { add(i + 1, removeAt(i)) } }
                    SmallIcon(Icons.Rounded.Close, t("Remove"), p.onInk, true) { h.tick(); picked = picked - id }
                }
            }
            item(key = "alltitle") {
                Text(t("SERVERS"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted, modifier = Modifier.padding(top = 8.dp))
            }
            items(candidates.filter { it.id !in picked }, key = { "c${it.id}" }) { prof ->
                val full = picked.size >= 5
                Row(Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(14.dp))
                    .clickable(enabled = !full) { h.tick(); picked = picked + prof.id; error = null }
                    .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Flag(remember(prof.name) { Flags.countryFor(ctx, prof.name) }, 26.dp)
                    Column(Modifier.weight(1f)) {
                        Text(splitFlag(prof.name).second.ifBlank { prof.name }, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, color = if (full) p.muted else p.ink)
                        Text(com.konjed.ray.ui.FieldOptions.protoLabel[prof.protocol] ?: prof.protocol, fontFamily = Mono, fontSize = 10.sp, color = p.muted)
                    }
                    Text(if (full) t("max 5") else t("Add"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.muted)
                }
            }
        }
    }
}

@Composable
private fun SmallIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = tint.copy(alpha = if (enabled) 1f else 0.3f), modifier = Modifier.size(20.dp))
    }
}

// ------------------------------------------------------------------ per-app

private data class AppEntry(val pkg: String, val label: String, val system: Boolean, val icon: ImageBitmap?)

/** Which apps go through the VPN. */
@Composable
fun AppsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val start = Repository.settings
    var mode by remember { mutableStateOf(start.appMode) }
    var chosen by remember { mutableStateOf(start.apps.toSet()) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val icon = (36 * ctx.resources.displayMetrics.density).toInt()
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { it.packageName != ctx.packageName }
                .map { ai ->
                    AppEntry(ai.packageName, ai.loadLabel(pm).toString(),
                        (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                        runCatching { ai.loadIcon(pm).toBitmap(icon, icon).asImageBitmap() }.getOrNull())
                }.sortedBy { it.label.lowercase() }
        }
    }
    SheetDialog(t("Apps using the VPN"), onDismiss, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
            SoftButton(t("Save"), Modifier.weight(1f), filled = true) {
                h.success()
                vm.updateSettings(rebuild = true) { it.copy(appMode = mode, apps = chosen.toList().sorted()) }
                onDismiss()
            }
        }
    }) {
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ModeRow(t("All apps"), t("Every app goes through the VPN"), mode == "all") { h.tick(); mode = "all" }
            ModeRow(t("Only selected apps"), t("Just the apps you tick use the VPN"), mode == "only") { h.tick(); mode = "only" }
            ModeRow(t("All except selected"), t("The apps you tick go directly to the internet"), mode == "bypass") { h.tick(); mode = "bypass" }
        }
        AnimatedVisibility(mode != "all") {
            Column {
                Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = p.muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text(t("Search apps"), color = p.muted, fontSize = 14.sp)
                            BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = p.ink, fontSize = 14.sp),
                                cursorBrush = SolidColor(p.ink), modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Chip(if (showSystem) t("System: on") else t("System: off"), showSystem) { h.tick(); showSystem = !showSystem }
                }
                Text(when (mode) { "only" -> t("%d selected · these use the VPN", chosen.size); else -> t("%d selected · these skip the VPN", chosen.size) },
                    fontSize = 12.sp, color = p.muted, modifier = Modifier.padding(start = 18.dp, bottom = 4.dp))
                val list = apps
                if (list == null) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        com.konjed.ray.ui.components.Spinner(p.soft, p.ink)
                    }
                } else {
                    val q = query.trim().lowercase()
                    val visible = list.filter { (showSystem || !it.system || it.pkg in chosen) && (q.isEmpty() || q in it.label.lowercase() || q in it.pkg) }
                        .sortedByDescending { it.pkg in chosen }
                    LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                        items(visible, key = { it.pkg }) { app ->
                            val on = app.pkg in chosen
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                h.tick(); chosen = if (on) chosen - app.pkg else chosen + app.pkg
                            }.padding(horizontal = 6.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (app.icon != null) Image(app.icon, null, Modifier.size(36.dp)) else Box(Modifier.size(36.dp).clip(CircleShape).background(p.soft))
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.pkg, fontSize = 11.sp, color = p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                CheckBox(on)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
internal fun ModeRow(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val border by animateColorAsState(if (on) p.ink else p.line, tween(200), label = "mode")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.bg).border(if (on) 2.dp else 1.dp, border, RoundedCornerShape(14.dp))
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(sub, fontSize = 12.sp, color = p.muted)
        }
        Radio(on)
    }
}

@Composable
internal fun Radio(on: Boolean) {
    val p = LocalPalette.current
    Box(Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) p.ink else p.line, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(11.dp).clip(CircleShape).background(p.ink))
    }
}

@Composable
private fun CheckBox(on: Boolean) {
    val p = LocalPalette.current
    val bg by animateColorAsState(if (on) p.ink else Color.Transparent, tween(150), label = "cb")
    Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(bg).border(2.dp, if (on) p.ink else p.line, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center) {
        if (on) Icon(Icons.Rounded.Check, null, tint = p.onInk, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.height(42.dp).clip(RoundedCornerShape(12.dp)).background(if (on) p.ink else p.bg).border(1.dp, if (on) p.ink else p.line, RoundedCornerShape(12.dp))
        .clickable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (on) p.onInk else p.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** A short description of the per-app setting, for the Settings list. */
fun appsSummary(s: Settings): String = when {
    s.appMode == "only" && s.apps.isNotEmpty() -> if (s.apps.size > 1) t("Only %d apps", s.apps.size) else t("Only 1 app")
    s.appMode == "bypass" && s.apps.isNotEmpty() -> if (s.apps.size > 1) t("All except %d apps", s.apps.size) else t("All except 1 app")
    else -> t("All apps")
}

// ------------------------------------------------------------------ DNS

val DnsPresets get() = listOf(
    Triple("1.1.1.1", "Cloudflare", t("Fast and private")),
    Triple("8.8.8.8", "Google", t("Reliable everywhere")),
    Triple("9.9.9.9", "Quad9", t("Blocks harmful sites")),
    Triple("94.140.14.14", "AdGuard", t("Blocks ads and trackers")),
)

fun dnsSummary(s: Settings): String {
    val name = DnsPresets.firstOrNull { it.first == s.dns }?.second ?: s.dns
    return listOfNotNull(name, if (s.doh) "encrypted" else null, if (s.dnsLeak) t("leak protection") else null).joinToString(" · ")
}

@Composable
fun DnsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val start = Repository.settings
    val preset = DnsPresets.any { it.first == start.dns }
    var choice by remember { mutableStateOf(if (preset) start.dns else "custom") }
    var custom by remember { mutableStateOf(if (preset) "" else start.dns) }
    var doh by remember { mutableStateOf(start.doh) }
    var leak by remember { mutableStateOf(start.dnsLeak) }
    var error by remember { mutableStateOf<String?>(null) }
    SheetDialog("DNS", onDismiss, error, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
            SoftButton(t("Save"), Modifier.weight(1f), filled = true) {
                val ip = if (choice == "custom") custom.trim() else choice
                if (!ConfigBuilder.isIp(ip)) { h.error(); error = t("Enter an IP address, like 1.0.0.1"); return@SoftButton }
                h.success()
                vm.updateSettings(rebuild = ip != start.dns) { it.copy(dns = ip, doh = doh, dnsLeak = leak) }
                onDismiss()
            }
        }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("DNS SERVER"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
            DnsPresets.forEach { (ip, name, sub) -> ModeRow("$name  ·  $ip", sub, choice == ip) { h.tick(); choice = ip; error = null } }
            ModeRow(t("Custom"), t("Any DNS server's IP address"), choice == "custom") { h.tick(); choice = "custom" }
            AnimatedVisibility(choice == "custom") {
                Box(Modifier.padding(top = 4.dp)) { Input(t("IP ADDRESS"), custom, { custom = it; error = null }, mono = true, placeholder = "1.0.0.1", keyboard = KeyboardType.Uri) }
            }
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(p.line))
            Toggle(t("Encrypted DNS (DNS over HTTPS)"), doh, h) { doh = !doh }
            Text(t("Asks the DNS server over HTTPS, so lookups are encrypted end to end. A custom server must support it."),
                fontSize = 12.sp, color = p.muted)
            Toggle(t("DNS leak protection"), leak, h) { leak = !leak }
            Text(t("Catches every DNS lookup from every app, even apps that use their own DNS server, and answers it through the proxy. Nothing goes to your internet provider's DNS."),
                fontSize = 12.sp, color = p.muted)
        }
    }
}

@Suppress("unused") private val keepDns = Icons.Rounded.Dns
@Suppress("unused") private val keepApps = Icons.Rounded.Apps

// ------------------------------------------------------------------ subscription menu

/** Long-press on a subscription tab: Update, Rename, Share, Delete — plus usage if the provider sends it. */
@Composable
fun SubscriptionMenu(vm: AppViewModel, sub: com.konjed.ray.data.Subscription, onDismiss: () -> Unit, onShare: () -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val store by vm.store.collectAsState()
    val live = store.subs.firstOrNull { it.id == sub.id } ?: sub
    val count = store.profiles.count { it.subId == sub.id }
    var renaming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(live.name) }
    var confirmDelete by remember(sub.id) { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun closeRename() { focus.clearFocus(); renaming = false }
    // going back while renaming returns to the menu instead of closing everything
    PopupCard({ if (confirmDelete) confirmDelete = false else if (renaming) { closeRename(); name = live.name } else onDismiss() }) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(p.ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.RssFeed, null, tint = p.accent, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(live.name, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t("%d servers", count) + " · " + updatedText(live.updatedAt), fontSize = 12.sp, color = p.muted)
                }
            }
            if (confirmDelete) {
                Text(t("Removes the subscription and its servers"), color = p.badText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); confirmDelete = false }
                    SoftButton(t("Delete"), Modifier.weight(1f), filled = true) {
                        h.heavy()
                        vm.deleteSubscription(sub.id)
                        onDismiss()
                    }
                }
            } else {
                if (live.total > 0 || live.expire > 0) UsageBar(live)
                AnimatedContent(renaming, transitionSpec = {
                    fadeIn(tween(150, delayMillis = 50)) togetherWith fadeOut(tween(80)) using SizeTransform(clip = true) { _, _ -> tween(200) }
                }, label = "rename") { editing -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { if (editing) {
                    Input(t("NAME"), name, { name = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); closeRename(); name = live.name }
                        SoftButton(t("Save"), Modifier.weight(1f), filled = true) {
                            if (name.isBlank()) { h.error(); return@SoftButton }
                            h.success(); com.konjed.ray.data.Repository.renameSubscription(sub.id, name); closeRename()
                        }
                    }
                } else {
                    OptionRow(Icons.Rounded.Refresh, p.soft, p.ink, t("Update"), t("Download the server list again")) { h.tap(); vm.refresh(live); onDismiss() }
                    OptionRow(Icons.Rounded.EditNote, p.soft, p.ink, t("Rename"), t("Change the tab name")) { h.tap(); renaming = true }
                    OptionRow(Icons.Rounded.IosShare, p.soft, p.ink, t("Share"), t("QR code or copy the URL")) { h.tap(); onShare() }
                    OptionRow(Icons.Rounded.DeleteOutline, p.bad.copy(alpha = 0.14f), p.badText, t("Delete"),
                        t("Removes the subscription and its servers")) {
                        h.threshold()
                        confirmDelete = true
                    }
                } } }
            }
        }
    }
}

@Composable
private fun UsageBar(s: com.konjed.ray.data.Subscription) {
    val p = LocalPalette.current
    val used = s.upload + s.download
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row {
            Text(if (s.total > 0) t("%s of %s used", com.konjed.ray.core.formatBytes(used), com.konjed.ray.core.formatBytes(s.total))
                else t("%s used", com.konjed.ray.core.formatBytes(used)), fontSize = 12.sp, color = p.muted, modifier = Modifier.weight(1f))
            if (s.expire > 0) Text(t("expires %s", java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(s.expire * 1000))),
                fontSize = 12.sp, color = if (s.expire * 1000 < System.currentTimeMillis()) p.badText else p.muted)
        }
        if (s.total > 0) {
            val frac by androidx.compose.animation.core.animateFloatAsState((used.toFloat() / s.total).coerceIn(0f, 1f), tween(600), label = "usage")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(p.soft)) {
                Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(RoundedCornerShape(6.dp)).background(if (frac > 0.9f) p.bad else p.ink))
            }
        }
    }
}

private fun updatedText(at: Long): String {
    if (at <= 0) return t("not updated yet")
    val min = (System.currentTimeMillis() - at) / 60000
    return when {
        min < 1 -> t("updated just now")
        min < 60 -> t("updated %d min ago", min)
        min < 60 * 24 -> t("updated %d h ago", min / 60)
        else -> t("updated %d days ago", min / 60 / 24)
    }
}
