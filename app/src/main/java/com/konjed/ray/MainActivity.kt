package com.konjed.ray

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.konjed.ray.core.Status
import com.konjed.ray.data.Profile
import com.konjed.ray.data.Repository
import com.konjed.ray.parser.ServerConfig
import com.konjed.ray.service.RayVpnService
import com.konjed.ray.ui.AppViewModel
import com.konjed.ray.ui.UiEvent
import com.konjed.ray.ui.t
import com.konjed.ray.ui.rememberHaptics
import com.konjed.ray.ui.screens.AddMenu
import com.konjed.ray.ui.screens.AppsDialog
import com.konjed.ray.ui.screens.ChainDialog
import com.konjed.ray.ui.screens.DnsDialog
import com.konjed.ray.ui.screens.EditMenu
import com.konjed.ray.ui.screens.JsonDialog
import com.konjed.ray.ui.screens.AppearanceSheet
import com.konjed.ray.ui.screens.EditDialog
import com.konjed.ray.ui.screens.LogDialog
import com.konjed.ray.ui.screens.MainActions
import com.konjed.ray.ui.screens.MainScreen
import com.konjed.ray.ui.screens.SettingsSheet
import com.konjed.ray.ui.screens.ShareDialog
import com.konjed.ray.ui.screens.SubscriptionDialog
import com.konjed.ray.ui.theme.KonjedTheme
import com.konjed.ray.ui.theme.LocalPalette
import com.konjed.ray.ui.theme.ThemePrefs
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        com.konjed.ray.ui.theme.AppIcon.sync(this) // repairs the icon if a switch was interrupted
        setContent {
            val paletteId by ThemePrefs.paletteId.collectAsState()
            KonjedTheme(paletteId) {
                val dark = LocalPalette.current.dark
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                App(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        com.konjed.ray.core.VpnState.uiVisible = true
        com.konjed.ray.data.Usage.refresh()
        com.konjed.ray.service.AutoUpdate.runDue()
    }

    override fun onStop() {
        super.onStop()
        com.konjed.ray.core.VpnState.uiVisible = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        i?.dataString?.let { vm.importText(it) }
    }
}

private data class EditTarget(val base: Profile?, val cfg: ServerConfig)
private data class ChainTarget(val base: Profile?)

@Composable
private fun App(vm: AppViewModel) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val h = rememberHaptics()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val updates = remember { SnackbarHostState() }
    val snackbar = remember { SnackbarHostState() }
    val status by vm.status.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var showSub by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var sharing by remember { mutableStateOf<Profile?>(null) }
    var editMenu by remember { mutableStateOf<Profile?>(null) }
    var jsonEdit by remember { mutableStateOf<Profile?>(null) }
    var chainEdit by remember { mutableStateOf<ChainTarget?>(null) }
    var showApps by remember { mutableStateOf(false) }
    var showDns by remember { mutableStateOf(false) }
    var showKonjed by remember { mutableStateOf(false) }
    var subMenu by remember { mutableStateOf<com.konjed.ray.data.Subscription?>(null) }
    var subShare by remember { mutableStateOf<com.konjed.ray.data.Subscription?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e.kind) { UiEvent.Kind.Success -> h.success(); UiEvent.Kind.Error -> h.error(); else -> {} }
            val host = if (e.atTop) updates else snackbar
            launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(e.message, duration = SnackbarDuration.Short)
            }
        }
    }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val vpnPerm = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) RayVpnService.start(ctx) else vm.emit(t("VPN permission is needed to connect"), UiEvent.Kind.Error)
    }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { vm.importText(it) } }

    val toggle: () -> Unit = {
        when (status) {
            Status.Connected, Status.Connecting, Status.Blocked -> RayVpnService.stop(ctx)
            Status.Disconnected -> {
                if (Repository.selected == null) vm.emit(t("Add a server first"), UiEvent.Kind.Error)
                else {
                    if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                    val prep = VpnService.prepare(ctx)
                    if (prep != null) vpnPerm.launch(prep) else RayVpnService.start(ctx)
                }
            }
            else -> {}
        }
    }

    Box(Modifier.fillMaxSize()) {
        MainScreen(vm, MainActions(
            onToggleConnection = toggle,
            onAdd = { showAdd = true },
            onAppearance = { showAppearance = true },
            onSettings = { showSettings = true },
            onEdit = { prof -> editMenu = prof },
            onSubscription = { subMenu = it },
            onLogo = { showKonjed = true },
            onShare = { sharing = it },
            onDelete = { prof, index ->
                vm.delete(prof)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    if (snackbar.showSnackbar(t("Deleted %s", prof.name), t("Undo"), duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        h.tick(); vm.restore(prof, index)
                    }
                }
            },
        ))
        SnackbarHost(updates, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)) { data ->
            Snackbar(data, shape = RoundedCornerShape(16.dp), containerColor = p.ink, contentColor = p.onInk, actionColor = p.accent)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 142.dp)) { data ->
            Snackbar(data, shape = RoundedCornerShape(16.dp), containerColor = p.ink, contentColor = p.onInk, actionColor = p.accent)
        }
    }

    if (showAdd) AddMenu(h, onDismiss = { showAdd = false },
        onManual = { showAdd = false; editing = EditTarget(null, ServerConfig()) },
        onPaste = { showAdd = false; vm.importText(clipboard.getText()?.text.orEmpty()) },
        onScan = {
            showAdd = false
            scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setBeepEnabled(false)
                .setOrientationLocked(false).setPrompt(t("Scan a server QR code")))
        },
        onSubscription = { showAdd = false; showSub = true },
        onChain = { showAdd = false; chainEdit = ChainTarget(null) })
    if (showSub) SubscriptionDialog({ showSub = false }) { name, url -> showSub = false; vm.addSubscription(name, url) }
    if (showKonjed) com.konjed.ray.ui.screens.KonjedDialog { showKonjed = false }
    if (showAppearance) AppearanceSheet { showAppearance = false }
    if (showSettings) SettingsSheet(vm, { showSettings = false }, onLogs = { showSettings = false; showLogs = true },
        onApps = { showSettings = false; showApps = true }, onDns = { showSettings = false; showDns = true })
    if (showApps) AppsDialog(vm) { showApps = false }
    if (showDns) DnsDialog(vm) { showDns = false }
    subMenu?.let { s -> com.konjed.ray.ui.screens.SubscriptionMenu(vm, s, onDismiss = { subMenu = null }) { subMenu = null; subShare = s } }
    subShare?.let { s ->
        com.konjed.ray.ui.screens.ShareSheet(com.konjed.ray.ui.t("Share %s", s.name), com.konjed.ray.ui.t("Subscription URL"), s.url,
            com.konjed.ray.ui.t("Scan to add this subscription"), com.konjed.ray.ui.t("Copy URL"), s.url) { subShare = null }
    }
    editMenu?.let { prof ->
        EditMenu(prof, h, onDismiss = { editMenu = null },
            onFields = {
                editMenu = null
                if (prof.isChain) chainEdit = ChainTarget(prof)
                else {
                    val cfg = Repository.editable(prof)
                    if (cfg == null) vm.emit(t("This server is pasted JSON, so it can only be edited as JSON"), UiEvent.Kind.Error)
                    else editing = EditTarget(prof, cfg)
                }
            },
            onJson = { editMenu = null; jsonEdit = prof })
    }
    jsonEdit?.let { prof -> JsonDialog(vm, prof, onDismiss = { jsonEdit = null }) { msg -> jsonEdit = null; vm.emit(msg) } }
    chainEdit?.let { ct -> ChainDialog(vm, ct.base, onDismiss = { chainEdit = null }) { msg -> chainEdit = null; vm.emit(msg) } }
    if (showLogs) LogDialog(vm) { showLogs = false }
    editing?.let { et -> EditDialog(vm, et.base, et.cfg, onDismiss = { editing = null }) { msg -> editing = null; vm.emit(msg) } }
    sharing?.let { ShareDialog(it) { sharing = null } }
}
