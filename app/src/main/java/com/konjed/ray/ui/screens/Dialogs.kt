package com.konjed.ray.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.graphics.drawscope.scale
import com.konjed.ray.ui.t
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AddHome
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import com.konjed.ray.parser.ConfigBuilder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.konjed.ray.data.Profile
import com.konjed.ray.data.Repository
import com.konjed.ray.data.Subscription
import com.konjed.ray.parser.ServerConfig
import com.konjed.ray.parser.importUsque
import com.konjed.ray.parser.expandWarp
import com.konjed.ray.ui.AppViewModel
import com.konjed.ray.ui.Field
import com.konjed.ray.ui.FieldOptions
import com.konjed.ray.ui.Haptics
import com.konjed.ray.ui.TEST_URL
import com.konjed.ray.ui.get
import com.konjed.ray.ui.rememberHaptics
import com.konjed.ray.ui.schema
import com.konjed.ray.ui.theme.Grotesk
import com.konjed.ray.ui.theme.LocalPalette
import com.konjed.ray.ui.theme.Mono
import com.konjed.ray.ui.theme.Palette
import com.konjed.ray.ui.theme.Palettes
import com.konjed.ray.ui.theme.ThemePrefs
import com.konjed.ray.ui.with
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ shared pieces

@Composable
fun PopupCard(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    PopupWindow(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.card)
            .border(1.dp, p.line, RoundedCornerShape(26.dp)), content = content)
    }
}

/**
 * A popup whose window always covers the screen, with the card centered inside it. When the card changes size
 * or the keyboard opens or closes, only the drawing changes. (A window as small as the card has to be resized by
 * Android on every animation frame, which is very slow on some phones.)
 */
@Composable
internal fun PopupWindow(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }.safeDrawingPadding().padding(vertical = 12.dp),
            contentAlignment = Alignment.Center) {
            Box(Modifier.pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) { content() }
        }
    }
}

/** Konjed says hello: opens when you tap the app's logo. */
@Composable
fun KonjedDialog(onDismiss: () -> Unit) {
    val h = rememberHaptics()
    val p = LocalPalette.current
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f)) }
    PopupWindow(onDismiss) {
        Column(Modifier.padding(horizontal = 36.dp).widthIn(max = 320.dp).verticalScroll(rememberScrollState()).graphicsLayer {
            val s = 0.8f + 0.2f * appear.value; scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f)
        }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            com.konjed.ray.ui.components.KonjedBird(Modifier.fillMaxWidth().border(1.dp, if (p.dark) p.line else Color.Transparent, RoundedCornerShape(26.dp)),
                greet = true, onTap = { h.tap() })
            AboutCard(h)
        }
    }
}

const val GITHUB_URL = "https://github.com/Ilaprgg2/konjedray"

/** The app's version name, as installed ("1.5-beta"). */
@Composable
internal fun appVersion(): String {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.5-beta" }
}

/** Under Konjed: made with love, the version, and where to get updates. */
@Composable
private fun AboutCard(h: Haptics) {
    val p = LocalPalette.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(22.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("About"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(t("Version %s", appVersion()), fontSize = 12.sp, color = p.muted, fontWeight = FontWeight.SemiBold)
        }
        Text(t("Made with ❤️ using Claude"), fontSize = 13.sp, color = p.ink.copy(alpha = 0.85f))
        LinkRow(com.konjed.ray.ui.components.BrandIcons.GitHub, p.ink, t("Download the latest version"), h) { uri.openUri(GITHUB_URL) }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, tint: Color, label: String, h: Haptics, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(14.dp))
        .clickable { h.tap(); runCatching { onClick() } }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun OptionRow(icon: ImageVector, iconBg: Color, iconFg: Color, title: String, sub: String,
                      trailing: @Composable () -> Unit = {}, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(16.dp))
        .clickable(enabled = enabled, onClick = onClick).graphicsLayer { alpha = if (enabled) 1f else 0.45f }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = iconFg, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(sub, fontSize = 12.sp, color = p.muted)
        }
        trailing()
    }
}

@Composable
internal fun SoftButton(text: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (filled) p.ink else Color.Transparent)
        .then(if (filled) Modifier else Modifier.border(1.5.dp, p.line, RoundedCornerShape(14.dp)))
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = if (filled) p.onInk else p.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
internal fun IconSquare(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(p.soft).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, modifier = Modifier.size(18.dp))
    }
}

// ------------------------------------------------------------------ add menu

@Composable
fun AddMenu(h: Haptics, onDismiss: () -> Unit, onManual: () -> Unit, onPaste: () -> Unit, onScan: () -> Unit, onSubscription: () -> Unit,
            onChain: () -> Unit = {}) {
    val p = LocalPalette.current
    PopupCard(onDismiss) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t("Add server"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            OptionRow(Icons.Rounded.EditNote, p.soft, p.ink, t("Add manually"), t("Fill in every Xray setting yourself")) { h.tap(); onManual() }
            OptionRow(Icons.Rounded.ContentPaste, p.soft, p.ink, t("Paste from clipboard"), t("Links, subscriptions or JSON")) { h.tap(); onPaste() }
            OptionRow(Icons.Rounded.QrCodeScanner, p.soft, p.ink, t("Scan QR code"), t("Use the camera")) { h.tap(); onScan() }
            OptionRow(Icons.Rounded.RssFeed, p.soft, p.ink, t("Add subscription"), t("A URL that lists servers")) { h.tap(); onSubscription() }
            OptionRow(Icons.Rounded.AccountTree, p.soft, p.ink, t("Add chain proxy"), t("Send traffic through 2 to 5 servers in a row")) { h.tap(); onChain() }
        }
    }
}

@Composable
fun SubscriptionDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val h = rememberHaptics()
    PopupCard(onDismiss) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t("Add subscription"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Input(t("NAME"), name, { name = it }, placeholder = t("optional"))
            Input("URL", url, { url = it.trim() }, placeholder = "https://…", keyboard = KeyboardType.Uri)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
                SoftButton(t("Add"), Modifier.weight(1f), filled = true) {
                    if (url.startsWith("http")) { h.success(); onAdd(name, url) } else h.error()
                }
            }
        }
    }
}

// ------------------------------------------------------------------ inputs

@Composable
internal fun Input(label: String, value: String, onChange: (String) -> Unit, mono: Boolean = false, placeholder: String = "",
                  keyboard: KeyboardType = KeyboardType.Text, trailing: (@Composable () -> Unit)? = null) {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
        var focused by remember { mutableStateOf(false) }
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = p.ink, fontSize = if (mono) 13.sp else 14.sp, fontFamily = if (mono) Mono else null),
            cursorBrush = SolidColor(p.ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(p.bg)
                    .border(1.dp, if (focused) p.ink else p.line, RoundedCornerShape(12.dp))
                    .padding(start = 12.dp, end = if (trailing == null) 12.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, color = p.muted.copy(alpha = 0.7f), fontSize = 14.sp)
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
    }
}


@Composable
internal fun Dropdown(label: String, value: String, options: List<Pair<String, String>>, open: Boolean, h: Haptics,
                     onToggle: () -> Unit, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "dd")
    val view = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    // near the bottom of the screen the options would open out of sight, so scroll them in
    LaunchedEffect(open) { if (open) { delay(260); view.bringIntoView() } }
    Column(Modifier.bringIntoViewRequester(view), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
        Row(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(p.bg)
            .border(1.dp, if (open) p.ink else p.line, RoundedCornerShape(12.dp)).clickable { h.tick(); onToggle() }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(options.firstOrNull { it.first == value }?.second ?: value.ifBlank { t("Choose…") }, fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp).rotate(rot))
        }
        AnimatedVisibility(open, enter = expandVertically(tween(220)) + fadeIn(), exit = shrinkVertically(tween(180)) + fadeOut()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(4.dp)) {
                options.forEach { (k, l) ->
                    val on = k == value
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(if (on) p.soft else Color.Transparent)
                        .clickable { h.tick(); onPick(k) }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(l, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (on) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Toggle(label: String, on: Boolean, h: Haptics, hint: String = "", onFlip: () -> Unit) {
    val p = LocalPalette.current
    val track by animateColorAsState(if (on) p.ink else p.line, tween(200), label = "tg")
    val x by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "tgx")
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable { h.tick(); onFlip() }.padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (hint.isNotEmpty()) Text(hint, fontSize = 12.sp, lineHeight = 16.sp, color = p.muted)
        }
        Box(Modifier.width(46.dp).height(28.dp).clip(RoundedCornerShape(50)).background(track).padding(3.dp)) {
            Box(Modifier.padding(start = (18 * x).dp).size(22.dp).clip(CircleShape).background(p.card))
        }
    }
}

// Resolve locally and send only a public address, never a share link or credentials.
private fun lookupCountry(host: String): String? = runCatching {
    val name = host.trim().removeSurrounding("[", "]")
    require(name.isNotEmpty() && '%' !in name)
    val address = InetAddress.getAllByName(name).first {
        val bytes = it.address
        val first = bytes[0].toInt() and 255
        !it.isAnyLocalAddress && !it.isLoopbackAddress && !it.isLinkLocalAddress &&
            !it.isSiteLocalAddress && !it.isMulticastAddress &&
            (if (bytes.size == 16) first in 32..63 else first in 1..223 &&
                !(first == 100 && (bytes[1].toInt() and 255) in 64..127))
    }
    val ip = requireNotNull(address.hostAddress)
    val connection = URL("https://ipwho.is/$ip").openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.instanceFollowRedirects = false
        require(connection.responseCode == 200)
        val data = Json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() }) as JsonObject
        val code = (data["country_code"] as JsonPrimitive).content.uppercase()
        val country = (data["country"] as JsonPrimitive).content.trim()
        require(code.matches(Regex("[A-Z]{2}")) && country.isNotBlank() && country != "null")
        val flag = code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
        "$flag $country"
    } finally { connection.disconnect() }
}.getOrNull()

// ------------------------------------------------------------------ edit / add

/** Edit an existing server (protocol locked) or add one manually (protocol selectable). */
@Composable
fun EditDialog(vm: AppViewModel, base: Profile?, initial: ServerConfig, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val scope = rememberCoroutineScope()
    val adding = base == null
    var cfg by remember { mutableStateOf(initial.expandWarp()) }
    var openKey by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var lookup by remember(cfg.host) { mutableStateOf(false) }
    var country by remember(cfg.host) { mutableStateOf<String?>(null) }
    var failed by remember(cfg.host) { mutableStateOf(false) }
    LaunchedEffect(cfg.host, lookup) {
        if (lookup) {
            val host = cfg.host
            country = withContext(Dispatchers.IO) { lookupCountry(host) }
            failed = country == null
            lookup = false
        }
    }
    val fields = schema(cfg, adding)
    val pasteboard = LocalClipboardManager.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().imePadding().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(max = 760.dp).clip(RoundedCornerShape(26.dp)).background(p.card)
                .border(1.dp, p.line, RoundedCornerShape(26.dp))) {
                Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (adding) t("Add server") else t("Edit server"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
                    IconSquare(Icons.Rounded.Close, t("Close")) { h.tap(); onDismiss() }
                }
                AnimatedVisibility(error != null) {
                    Text(error.orEmpty(), color = p.badText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(p.bad.copy(alpha = 0.12f)).padding(10.dp))
                }
                LazyColumn(Modifier.weight(1f, fill = false), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.4.dp)) {
                    if (base?.isCustom == true) item(key = "jsonWarning") {
                        Text(t("Replaces your JSON edits"), color = p.badText, fontSize = 13.sp)
                    }
                    if (!adding) item(key = "lock") {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.soft).padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(t("PROTOCOL"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.muted, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.Lock, null, tint = p.muted, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(FieldOptions.protoLabel[cfg.proto] ?: cfg.proto, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.8.sp)
                        }
                    }
                    items(fields, key = { it.key }) { f ->
                        Box(Modifier.animateItem()) {
                            when (f) {
                                is Field.Section -> Column {
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                                    Text(f.label, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 8.4.dp))
                                }
                                is Field.Text -> if (f.key == "title") {
                                    Column {
                                        Input(f.label, cfg.title, { cfg = cfg.copy(title = it); error = null }, placeholder = f.placeholder,
                                            trailing = {
                                                Box(Modifier.size(44.dp).clickable(enabled = !lookup) {
                                                    h.tap()
                                                    country = null
                                                    failed = false
                                                    lookup = true
                                                }, contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Rounded.Public, t("Look up country"), tint = p.ink, modifier = Modifier.size(21.dp))
                                                }
                                            })
                                        when {
                                            lookup -> Text(t("Checking…"), color = p.muted, fontSize = 13.sp)
                                            failed -> Text(t("Could not locate this address"), color = p.badText, fontSize = 13.sp)
                                            country != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(country.orEmpty(), modifier = Modifier.weight(1f), fontSize = 14.sp)
                                                TextButton(onClick = {
                                                    cfg = cfg.copy(title = country.orEmpty())
                                                    country = null
                                                    error = null
                                                }) { Text(t("Use as name"), color = p.ink) }
                                            }
                                            else -> Unit
                                        }
                                    }
                                } else Input(f.label, cfg.get(f.key), { cfg = cfg.with(f.key, it); error = null }, f.mono, f.placeholder,
                                    if (f.number) KeyboardType.Number else KeyboardType.Text)
                                is Field.Select -> Dropdown(f.label, cfg.get(f.key), f.options, openKey == f.key, h,
                                    onToggle = { openKey = if (openKey == f.key) null else f.key },
                                    onPick = { cfg = cfg.with(f.key, it); openKey = null; error = null })
                                is Field.Toggle -> Column(verticalArrangement = Arrangement.spacedBy(5.6.dp)) {
                                    Toggle(f.label, cfg.get(f.key) == "true", h, f.hint) {
                                        cfg = cfg.with(f.key, (cfg.get(f.key) != "true").toString())
                                        error = null
                                    }
                                    if (f.key == "warpEnabled" && cfg.warpEnabled) {
                                        SoftButton("Import Usque JSON from clipboard", Modifier.fillMaxWidth()) {
                                            try {
                                                cfg = cfg.importUsque(pasteboard.getText()?.text.orEmpty())
                                                error = null
                                                h.success()
                                            } catch (e: IllegalArgumentException) {
                                                error = e.message
                                                h.error()
                                            } catch (_: Exception) {
                                                error = "Could not read Usque JSON"
                                                h.error()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(t("Cancel"), Modifier.weight(1f)) { h.tap(); onDismiss() }
                    SoftButton(if (saving) t("Checking…") else t("Save"), Modifier.weight(1f), filled = true) {
                        if (saving) return@SoftButton
                        cfg.problem()?.let { error = it; return@SoftButton }
                        saving = true
                        scope.launch {
                            val err = vm.save(cfg.copy(title = cfg.title.ifBlank { cfg.host }), base)
                            saving = false
                            if (err == null) { h.success(); onSaved(if (adding) t("Server added") else t("Saved")) } else { h.error(); error = err }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ share

@Composable
fun ShareDialog(profile: Profile, onDismiss: () -> Unit) {
    val link = profile.link.ifBlank { Repository.configText(profile) }
    ShareSheet(t("Share %s", profile.name), t("How would you like to share it?"), link,
        t("Scan with another phone to import this server"), t("Copy URI to clipboard"), t("Paste it into any Xray client"), onDismiss)
}

/**
 * Share as a QR code or by copying. The QR code is made in the background before it's shown,
 * and the card grows to its new size first, then the code fades in, so nothing stutters.
 */
@Composable
fun ShareSheet(title: String, subtitle: String, text: String, qrCaption: String, copyTitle: String, copySub: String, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val clipboard = LocalClipboardManager.current
    var qr by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var matrix by remember { mutableStateOf<com.google.zxing.common.BitMatrix?>(null) }
    LaunchedEffect(text) { matrix = withContext(Dispatchers.Default) { qrMatrix(text) } }
    LaunchedEffect(copied) { if (copied) { delay(1100); onDismiss() } }
    PopupCard(onDismiss) {
        AnimatedContent(qr, transitionSpec = {
            fadeIn(tween(200, delayMillis = 140)) togetherWith fadeOut(tween(110)) using
                SizeTransform(clip = true) { _, _ -> tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing) }
        }, label = "share") { showQr ->
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!showQr) {
                    Column {
                        Text(title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, fontSize = 13.sp, color = p.muted)
                    }
                    OptionRow(Icons.Rounded.QrCode2, p.ink, p.onInk, t("Show QR code"), t("Scan it with another phone")) { h.tap(); qr = true }
                    OptionRow(Icons.Rounded.ContentCopy, p.accent, Color(0xFF17140F), copyTitle, copySub,
                        trailing = {
                            AnimatedVisibility(copied, enter = scaleIn() + fadeIn()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Check, null, tint = p.okText, modifier = Modifier.size(16.dp))
                                    Text(t("Copied"), color = p.okText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }) { clipboard.setText(AnnotatedString(text)); h.success(); copied = true }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconSquare(Icons.AutoMirrored.Rounded.ArrowBack, t("Back")) { h.tap(); qr = false }
                        Text(title, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(matrix) { if (matrix != null) appear.animateTo(1f, tween(420, delayMillis = 260, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
                    Box(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(20.dp)).background(Color.White)
                        .border(1.dp, p.line, RoundedCornerShape(20.dp)).padding(14.dp)) {
                        QrCode(text, Modifier.size(230.dp).graphicsLayer {
                            alpha = appear.value; val sc = 0.92f + 0.08f * appear.value; scaleX = sc; scaleY = sc
                        }, matrix)
                    }
                    Text(qrCaption, fontSize = 12.sp, color = p.muted, modifier = Modifier.align(Alignment.CenterHorizontally))
                    SoftButton(t("Done"), Modifier.fillMaxWidth(), filled = true) { h.tap(); onDismiss() }
                }
            }
        }
    }
}

fun qrMatrix(text: String) = runCatching {
    QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"))
}.getOrNull()

@Composable
fun QrCode(text: String, modifier: Modifier, ready: com.google.zxing.common.BitMatrix? = null) {
    val matrix = ready ?: remember(text) { qrMatrix(text) }
    val path = remember(matrix) {
        androidx.compose.ui.graphics.Path().also { pth ->
            val m = matrix ?: return@also
            for (y in 0 until m.height) for (x in 0 until m.width) if (m[x, y])
                pth.addRect(androidx.compose.ui.geometry.Rect(x.toFloat(), y.toFloat(), x + 1.02f, y + 1.02f))
        }
    }
    Canvas(modifier) {
        val m = matrix ?: return@Canvas
        val cell = size.minDimension / m.width
        scale(cell, cell, pivot = Offset.Zero) { drawPath(path, Color(0xFF17140F)) }
    }
}

// ------------------------------------------------------------------ appearance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val current by ThemePrefs.paletteId.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(), containerColor = p.card) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 22.dp).navigationBarsPadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t("Appearance"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            val two by ThemePrefs.twoRows.collectAsState()
            Text(t("Server list"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LayoutChoice(Icons.Rounded.ViewAgenda, t("One row"), !two, Modifier.weight(1f)) { h.tick(); ThemePrefs.setTwoRows(false) }
                LayoutChoice(Icons.Rounded.GridView, t("Two rows"), two, Modifier.weight(1f)) { h.tick(); ThemePrefs.setTwoRows(true) }
            }
            val size by ThemePrefs.size.collectAsState()
            Text(t("Size"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(t("Compact") to 0, t("Medium") to 1, t("Large") to 2).forEach { (label, v) ->
                    SizeChoice(label, v, size == v, Modifier.weight(1f)) { h.tick(); ThemePrefs.setSize(v) }
                }
            }
            Text(t("Language"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.konjed.ray.ui.I18n.langs.forEach { l ->
                    val on = com.konjed.ray.ui.I18n.lang == l.code
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(p.bg)
                        .border(if (on) 2.dp else 1.dp, if (on) p.ink else p.line, RoundedCornerShape(16.dp))
                        .clickable { h.tick(); com.konjed.ray.ui.I18n.set(l.code) }.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.konjed.ray.ui.components.Flag(l.flag, 26.dp)
                        Text(l.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
            Text(t("Colors"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
            Palettes.all.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { pal -> Swatch(pal, pal.id == current, Modifier.weight(1f)) { h.tick(); ThemePrefs.set(pal.id) } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            IconPicker(h)
        }
    }
}

/** The app icon: either it follows the theme, or you pick one that stays. */
@Composable
private fun IconPicker(h: Haptics) {
    val p = LocalPalette.current
    val follows by ThemePrefs.iconFollows.collectAsState()
    val picked by ThemePrefs.icon.collectAsState()
    val palette by ThemePrefs.paletteId.collectAsState()
    val current = if (follows) palette else picked
    Text(t("App icon"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.muted)
    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Toggle(t("Match the theme"), follows, h, t("Turn off to keep one icon, or tap an icon below")) { ThemePrefs.setIconFollows(!follows) }
        Palettes.all.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { pal ->
                    val on = pal.id == current
                    Box(Modifier.weight(1f).aspectRatio(1f).border(2.dp, if (on) p.ink else Color.Transparent, RoundedCornerShape(16.dp)).padding(4.dp)
                        .clip(RoundedCornerShape(12.dp)).background(pal.ink).clickable(onClickLabel = pal.label) { h.tick(); ThemePrefs.setIcon(pal.id) }
                        .semantics { contentDescription = pal.label; selected = on }) {
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.konjed.ray.ui.theme.HomeIcon.birdRes(pal.id)), null,
                            Modifier.fillMaxSize().graphicsLayer { scaleX = 1.45f; scaleY = 1.45f })
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    HomeIconRow(h, current)
}

/** Puts an icon on the home screen that stays there and follows the theme (see HomeIcon). */
@Composable
private fun HomeIconRow(h: Haptics, paletteId: String) {
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    if (remember { !com.konjed.ray.ui.theme.HomeIcon.supported(ctx) }) return
    var pinned by remember { mutableStateOf(com.konjed.ray.ui.theme.HomeIcon.pinned(ctx)) }
    var blocked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(1000); pinned = com.konjed.ray.ui.theme.HomeIcon.pinned(ctx); if (pinned) blocked = false } }
    OptionRow(Icons.Rounded.AddHome, p.soft, p.ink, if (pinned) t("Home screen icon added") else if (blocked) t("Allow \"Home screen shortcuts\"") else t("Add to home screen"),
        when {
            pinned -> t("It stays there and changes color with the app icon")
            blocked -> t("Your phone blocked it. Tap to open the permission page, then come back and tap again.")
            else -> t("An icon that stays there when you change the color")
        },
        trailing = { if (pinned) Icon(Icons.Rounded.Check, null, tint = p.okText, modifier = Modifier.size(20.dp)) }, enabled = !pinned) {
        h.tap()
        if (blocked) { blocked = false; com.konjed.ray.ui.theme.HomeIcon.openPermission(ctx) }
        else {
            val asked = com.konjed.ray.ui.theme.HomeIcon.pin(ctx, paletteId)
            scope.launch {
                // a confirmation covers the app; if nothing showed up and nothing was added, the phone blocked it
                delay(1800)
                pinned = com.konjed.ray.ui.theme.HomeIcon.pinned(ctx)
                if (!pinned && (!asked || owner.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.RESUMED)) { h.error(); blocked = true }
            }
        }
    }
}

@Composable
private fun SizeChoice(label: String, v: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(p.bg)
        .border(if (selected) 2.dp else 1.dp, if (selected) p.ink else p.line, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val lineH = listOf(9, 13, 17)[v]
        repeat(3 - (v + 1) / 2) {
            Box(Modifier.fillMaxWidth().height(lineH.dp).clip(RoundedCornerShape(4.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(4.dp)))
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
            if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp))
        }
    }
}

@Composable
private fun LayoutChoice(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(modifier.height(52.dp).clip(RoundedCornerShape(16.dp)).background(p.bg)
        .border(if (selected) 2.dp else 1.dp, if (selected) p.ink else p.line, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, Modifier.size(20.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
    }
}

@Composable
private fun Swatch(pal: Palette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(p.bg).border(if (selected) 2.dp else 1.dp, if (selected) p.ink else p.line, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(pal.card))
            Box(Modifier.fillMaxWidth(0.7f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(pal.ink))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(pal.accent)); Box(Modifier.size(14.dp).clip(CircleShape).background(pal.ink))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pal.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
        }
    }
}

// ------------------------------------------------------------------ settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: AppViewModel, onDismiss: () -> Unit, onLogs: () -> Unit, onApps: () -> Unit = {}, onDns: () -> Unit = {}) {
    val p = LocalPalette.current
    val h = rememberHaptics()
    val store by vm.store.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.card) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 22.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t("Settings"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            OptionRow(Icons.Rounded.Terminal, p.soft, p.ink, t("Core logs"), "Xray · " + logLevelName(store.settings.logLevel),
                trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }) { h.tap(); onLogs() }
            Text(t("Connection"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            OptionRow(Icons.Rounded.Apps, p.soft, p.ink, t("Apps using the VPN"), appsSummary(store.settings),
                trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }) { h.tap(); onApps() }
            OptionRow(Icons.Rounded.Dns, p.soft, p.ink, "DNS", dnsSummary(store.settings),
                trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }) { h.tap(); onDns() }
            LanShareCard(vm, store.settings.shareLan, h)
            Text(t("Subscriptions"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var pickHours by remember { mutableStateOf(false) }
            Dropdown(t("Update automatically"), store.settings.autoUpdateHours.toString(),
                com.konjed.ray.service.AutoUpdate.choices.map { it.toString() to when (it) { 0 -> t("Off"); 1 -> t("Every hour"); else -> t("Every %d hours", it) } },
                pickHours, h, onToggle = { pickHours = !pickHours }) { pickHours = false; com.konjed.ray.service.AutoUpdate.set(ctx, it.toInt()) }
            Text(t("Xray core version"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            ModeRow(t("Newest") + " · " + com.konjed.ray.core.Core.latestVersion, t("Recommended"), !store.settings.legacyCore) {
                h.tick(); vm.updateSettings { it.copy(legacyCore = false) }
            }
            ModeRow("Xray ${com.konjed.ray.core.Core.LEGACY_VERSION}", t("An older version, for servers that only work with it"), store.settings.legacyCore) {
                h.tick(); vm.updateSettings { it.copy(legacyCore = true) }
            }
            Text(t("About"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(16.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Info("Xray core", vm.coreVersion); Info("Local SOCKS", "127.0.0.1:10808"); Info("Tunnel", "hev-socks5-tunnel")
                Info("DNS", ConfigBuilder.dnsIp(store.settings) + if (store.settings.doh) " (HTTPS)" else "")
                Info("Test URL", TEST_URL.removePrefix("https://")); Info(t("Check timeout"), "10 s")
            }
        }
    }
}

/** Share the VPN with other devices on your hotspot / Wi-Fi: a switch, then this phone's address and ports to type in as a proxy. */
@Composable
private fun LanShareCard(vm: AppViewModel, on: Boolean, h: Haptics) {
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val status by vm.status.collectAsState()
    var addrs by remember { mutableStateOf(emptyList<com.konjed.ray.service.LanShare.Addr>()) }
    LaunchedEffect(on) {
        while (on) {
            addrs = withContext(Dispatchers.IO) { com.konjed.ray.service.LanShare.addresses(ctx) }
            delay(2000)
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.bg).border(1.dp, p.line, RoundedCornerShape(16.dp))
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Toggle(t("Share over hotspot"), on, h, t("Other devices on your hotspot or Wi-Fi can use this VPN by setting a proxy")) {
            vm.updateSettings { it.copy(shareLan = !it.shareLan) }
        }
        AnimatedVisibility(on) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)) {
                val live = status == com.konjed.ray.core.Status.Connected
                if (!live) Text(t("Works while you're connected."), fontSize = 12.sp, color = p.accent, fontWeight = FontWeight.SemiBold)
                if (addrs.isEmpty()) {
                    Text(t("Turn on your hotspot (or join a Wi-Fi) and this phone's address shows here."), fontSize = 12.sp, lineHeight = 16.sp, color = p.muted)
                } else addrs.forEach { a -> LanAddress(a, h) }
                Text(t("On the other device: Wi-Fi settings → this network → Proxy → Manual. Enter the address above and port %d.", ConfigBuilder.HTTP_PORT),
                    fontSize = 12.sp, lineHeight = 16.sp, color = p.muted)
                Text(t("Anyone on the same network can use it, so turn this off on public Wi-Fi."), fontSize = 12.sp, lineHeight = 16.sp, color = p.muted)
            }
        }
    }
}

@Composable
private fun LanAddress(a: com.konjed.ray.service.LanShare.Addr, h: Haptics) {
    val p = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val kind = when (a.kind) {
        com.konjed.ray.service.LanShare.Kind.Hotspot -> t("Hotspot")
        com.konjed.ray.service.LanShare.Kind.WiFi -> "Wi-Fi"
        com.konjed.ray.service.LanShare.Kind.Usb -> "USB"
        com.konjed.ray.service.LanShare.Kind.Bluetooth -> "Bluetooth"
        com.konjed.ray.service.LanShare.Kind.Ethernet -> "Ethernet"
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.soft).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(kind.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.muted)
        listOf("HTTP" to ConfigBuilder.HTTP_PORT, "SOCKS5" to ConfigBuilder.SOCKS_PORT).forEach { (type, port) ->
            var copied by remember { mutableStateOf(false) }
            LaunchedEffect(copied) { if (copied) { delay(1400); copied = false } }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                clipboard.setText(AnnotatedString("${a.ip}:$port")); h.success(); copied = true
            }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(type, fontSize = 12.sp, color = p.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(62.dp))
                Text(a.ip, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("  :  $port", fontFamily = Mono, fontSize = 15.sp, color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, t("Copy"), tint = if (copied) p.accent else p.muted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun Info(k: String, v: String) {
    val p = LocalPalette.current
    Row { Text(k, fontSize = 14.sp, color = p.muted, modifier = Modifier.weight(1f)); Text(v, fontSize = 14.sp) }
}

private fun logLevelName(level: String) = when (level) {
    "none" -> t("Off")
    "error" -> t("Error")
    "info" -> t("Info")
    "debug" -> t("Debug")
    else -> t("Warning")
}

private val logTags = Regex("""\[(debug|info|warning|warn|error|fatal|panic|konjed ray|\d+)]""", RegexOption.IGNORE_CASE)
private val logTime = Regex("""^\d{4}[-/]\d\d[-/]\d\d \d\d:\d\d:\d\d(?:\.\d+)?""")

internal fun colorLog(log: String, dark: Boolean) = buildAnnotatedString {
    val colors = if (dark) listOf(0xFFC6A7FF, 0xFF80CEFF, 0xFFFFCA69, 0xFFFF8787, 0xFF79DEB6, 0xFFACB0BE)
        else listOf(0xFF6940A8, 0xFF005E99, 0xFF885000, 0xFFB2222F, 0xFF006850, 0xFF565C66)
    log.split('\n').forEachIndexed { index, line ->
        if (index > 0) append('\n')
        val start = length
        append(line)
        logTime.find(line)?.let { addStyle(SpanStyle(color = Color(colors[5])), start, start + it.value.length) }
        for (match in logTags.findAll(line)) {
            val tag = match.groupValues[1].lowercase()
            val color = when (tag) {
                "debug" -> 0
                "info" -> 1
                "warning", "warn" -> 2
                "error", "fatal", "panic" -> 3
                "konjed ray" -> 4
                else -> 5
            }
            val from = start + match.range.first
            val to = start + match.range.last + 1
            if (color != 5) addStyle(SpanStyle(color = Color(colors[color])), from, start + line.length)
            addStyle(SpanStyle(color = Color(colors[color]), fontWeight = FontWeight.Bold), from, to)
        }
    }
}

@Composable
fun LogDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val store by vm.store.collectAsState()
    val level = store.settings.logLevel
    var picking by remember { mutableStateOf(false) }
    var log by remember { mutableStateOf("") }
    var clearing by remember { mutableStateOf(false) }
    var clearFailed by remember { mutableStateOf(false) }
    LaunchedEffect(level, clearing) {
        log = ""
        if (clearing) return@LaunchedEffect
        if (level == "none") return@LaunchedEffect
        while (true) {
            log = withContext(Dispatchers.IO) { Repository.logTail() }
            delay(750)
        }
    }
    LaunchedEffect(clearing) {
        if (clearing) {
            clearFailed = !withContext(Dispatchers.IO) { Repository.clearLog() }
            clearing = false
        }
    }
    PopupCard(onDismiss) {
        Column(Modifier.padding(18.dp).fillMaxHeight(0.75f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Core logs"), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
                IconSquare(Icons.Rounded.DeleteOutline, t("Clear logs")) { clearing = true }
                Spacer(Modifier.width(6.dp))
                IconSquare(Icons.Rounded.Close, t("Close"), onDismiss)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Log level"), modifier = Modifier.weight(1f))
                Box {
                    TextButton(onClick = { picking = true }) {
                        Text(logLevelName(level), color = p.ink)
                        Icon(Icons.Rounded.ExpandMore, null, tint = p.ink)
                    }
                    DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                        ConfigBuilder.logLevels.forEach { choice ->
                            DropdownMenuItem(text = { Text(logLevelName(choice)) }, onClick = {
                                picking = false
                                vm.updateSettings { it.copy(logLevel = choice) }
                            })
                        }
                    }
                }
            }
            Text(t("Changing the level restarts Xray. Info and Debug may show destinations."), fontSize = 12.sp, color = p.muted)
            if (clearFailed) Text(t("Could not clear logs"), color = p.badText)
            val dark = p.soft.luminance() < 0.4f
            val styled = remember(log, dark) { colorLog(log, dark) }
            val scroll = rememberScrollState()
            LaunchedEffect(log) { scroll.animateScrollTo(scroll.maxValue) }
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.soft)) {
                SelectionContainer {
                    Text(if (level == "none") AnnotatedString(t("Logging is off"))
                        else if (log.isBlank()) AnnotatedString(t("Nothing logged yet. Logs appear while connected."))
                        else styled, fontFamily = Mono, fontSize = 11.sp, lineHeight = 16.sp,
                        color = p.ink.copy(alpha = 0.85f), modifier = Modifier.fillMaxWidth().verticalScroll(scroll).padding(12.dp))
                }
            }
        }
    }
}

