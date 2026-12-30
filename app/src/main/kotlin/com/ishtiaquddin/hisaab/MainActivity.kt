package com.ishtiaquddin.hisaab

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishtiaquddin.hisaab.data.ChatNotificationWorker
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.LocalUsePakistaniCommas
import com.ishtiaquddin.hisaab.ui.MainTab
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.screens.AdminPanelScreen
import com.ishtiaquddin.hisaab.ui.screens.ChatScreen
import com.ishtiaquddin.hisaab.ui.screens.DashboardScreen
import com.ishtiaquddin.hisaab.ui.screens.JournalScreen
import com.ishtiaquddin.hisaab.ui.screens.KhataScreen
import com.ishtiaquddin.hisaab.ui.screens.LoginScreen
import com.ishtiaquddin.hisaab.ui.screens.RegisterScreen
import com.ishtiaquddin.hisaab.ui.screens.SettingsScreen
import com.ishtiaquddin.hisaab.ui.theme.HisaabTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HisaabViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ChatNotificationWorker.ensureChannel(applicationContext)
        handleChatIntent(intent)
        setContent {
            HisaabAppRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleChatIntent(intent)
    }

    private fun handleChatIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ChatNotificationWorker.EXTRA_OPEN_CHAT, false) == true) {
            intent.removeExtra(ChatNotificationWorker.EXTRA_OPEN_CHAT)
            viewModel.selectTab(MainTab.CHAT)
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForeground(true)
    }

    override fun onStop() {
        // A rotation recreates the activity; the app itself never left the foreground
        if (!isChangingConfigurations) viewModel.onAppForeground(false)
        super.onStop()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisaabAppRoot(viewModel: HisaabViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val needsReLogin by viewModel.needsReLogin.collectAsStateWithLifecycle()
    val offlineReadOnlyMode by viewModel.offlineReadOnlyMode.collectAsStateWithLifecycle()
    val offlinePinUnlocked by viewModel.offlinePinUnlocked.collectAsStateWithLifecycle()
    val isLocalOfflineMode by viewModel.isLocalOfflineMode.collectAsStateWithLifecycle()
    val promptingCloudSignIn by viewModel.promptingCloudSignIn.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val appLockFailedAttempts by viewModel.appLockFailedAttempts.collectAsStateWithLifecycle()
    val appLockoutUntilMs by viewModel.appLockoutUntilMs.collectAsStateWithLifecycle()
    val syncConflicts by viewModel.syncConflicts.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val loggedInUsername by viewModel.loggedInUsername.collectAsStateWithLifecycle()
    val isLoggingIn by viewModel.isLoggingIn.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val isEnglish by viewModel.isEnglish.collectAsStateWithLifecycle()
    val usePakistaniCommas by viewModel.usePakistaniCommas.collectAsStateWithLifecycle()
    val chatUnreadTotal by viewModel.chatUnreadTotal.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ChatNotificationWorker.hasNotificationPermission(context)
        ) {
            viewModel.suppressNextAppLockForExternalFlow()
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val offlineBackupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupJson(uri)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val isReadOnlyMode = com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.isReadOnly(
        needsReLogin = needsReLogin,
        offlineReadOnlyMode = offlineReadOnlyMode,
        offlinePinUnlocked = offlinePinUnlocked,
        isLocalOfflineMode = isLocalOfflineMode
    )
    val showLogin = com.ishtiaquddin.hisaab.ui.OfflineAccessPolicy.shouldShowLoginScreen(
        isLoggedIn = isLoggedIn,
        needsReLogin = needsReLogin,
        offlineReadOnlyMode = offlineReadOnlyMode,
        offlinePinUnlocked = offlinePinUnlocked,
        isLocalOfflineMode = isLocalOfflineMode,
        promptingCloudSignIn = promptingCloudSignIn
    )
    val activeChatPeer by viewModel.activeChatPeer.collectAsStateWithLifecycle()
    val inActiveChat = filters.activeTab == MainTab.CHAT && activeChatPeer != null
    CompositionLocalProvider(
        LocalUsePakistaniCommas provides usePakistaniCommas,
        LocalIsReadOnly provides isReadOnlyMode
    ) {
    HisaabTheme(darkTheme = state.settings.darkTheme, isEnglish = isEnglish) {
        if (showLogin) {
            LoginScreen(
                isLoading = isLoggingIn,
                errorMessage = loginError,
                reLoginUsername = if (isLoggedIn && needsReLogin) loggedInUsername else null,
                hasAppLockPin = appLockEnabled,
                canReturnToLocalOffline = isLocalOfflineMode,
                onContinueOfflineReadOnly = if (isLoggedIn && needsReLogin) {
                    { viewModel.enterOfflineReadOnlyMode() }
                } else null,
                onUnlockOfflineWithPin = if (isLoggedIn && needsReLogin && appLockEnabled) {
                    { viewModel.enterOfflineFullModeWithExistingPin() }
                } else null,
                onSetupPinAndEnterOffline = { pin, localName ->
                    viewModel.setupPinAndEnterOfflineFullMode(pin, localName)
                },
                onReturnToLocalOffline = if (isLocalOfflineMode) {
                    { viewModel.cancelCloudSignInPrompt() }
                } else null,
                onExportBackupOffline = if (isLoggedIn && needsReLogin) {
                    {
                        viewModel.suppressNextAppLockForExternalFlow()
                        offlineBackupExportLauncher.launch("Hisaab-Offline-Backup-${com.ishtiaquddin.hisaab.util.UrduUtils.todayIso()}.json")
                    }
                } else null,
                onLogin = { u, p -> viewModel.login(u, p) }
            )
            return@HisaabTheme
        }
        if ((isLoggedIn || isLocalOfflineMode) && isAppLocked) {
            AppLockPinScreen(
                username = loggedInUsername,
                failedAttempts = appLockFailedAttempts,
                lockoutUntilMs = appLockoutUntilMs,
                canResetWithPassword = isLoggedIn && loggedInUsername.isNotBlank(),
                onTryAutoUnlock = { pin -> viewModel.tryAutoUnlockAppLockPin(pin) },
                onVerify = { pin -> viewModel.verifyAppLockPin(pin) },
                onResetWithPassword = { pwd, cb -> viewModel.resetAppLockPinWithAccountPassword(pwd, cb) }
            )
            return@HisaabTheme
        }
        if (syncConflicts.isNotEmpty()) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { viewModel.dismissSyncConflicts() },
                title = { Text(tr("سنک اطلاعات و تنازعات", "Sync Conflict / Recovery Notices"), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        syncConflicts.forEach { notice ->
                            Text("• $notice", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(onClick = { viewModel.dismissSyncConflicts() }) {
                        Text(tr("ٹھیک ہے", "OK"))
                    }
                }
            )
        }
        val context = LocalContext.current
        var lastBackPressMs by remember { mutableLongStateOf(0L) }
        val exitPrompt = tr("ایپ بند کرنے کے لیے دوبارہ بیک دبائیں", "Press Back again to exit")
        BackHandler {
            if (!viewModel.navigateBack()) {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, exitPrompt, Toast.LENGTH_SHORT).show()
                }
            }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!inActiveChat) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Column {
                                Text(
                                        text = when (filters.activeTab) {
                                            MainTab.DASHBOARD -> state.settings.title.ifBlank { tr("ڈیش بورڈ", "Dashboard") }
                                            MainTab.REGISTER -> state.settings.title
                                            MainTab.JOURNAL -> tr("روزنامچہ", "Journal")
                                            MainTab.KHATA -> tr("کسٹمرز کھاتے", "Customer Khata")
                                            MainTab.ADMIN -> tr("ایڈمن پینل", "Admin Panel")
                                            MainTab.CHAT -> tr("یوزر چیٹ", "Team Chat")
                                            MainTab.SETTINGS -> tr("بیک اَپ و ترتیبات", "Backup & Settings")
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val userTag = if (loggedInUsername.isNotBlank()) {
                                        " · " + loggedInUsername.replaceFirstChar { it.uppercase() }
                                    } else ""
                                    Text(
                                        text = when (filters.activeTab) {
                                            MainTab.DASHBOARD -> tr("کاروباری ڈیش بورڈ", "Business Dashboard") + userTag
                                            MainTab.REGISTER -> tr("آف لائن روزانہ کھاتہ", "Offline Daily Register") + userTag
                                            MainTab.JOURNAL -> tr("روزانہ کیش بُک", "Daily Cash Book") + userTag
                                            MainTab.KHATA -> tr("کسٹمرز کھاتے", "Customer Accounts") + userTag
                                            MainTab.ADMIN -> tr("یوزرز بنائیں اور ڈیٹا دیکھیں", "Manage users & view data")
                                            MainTab.CHAT -> tr("یوزرز کے ساتھ براہِ راست چیٹ", "Direct messaging with users") + userTag
                                            MainTab.SETTINGS -> tr("اکاؤنٹ، بیک اَپ اور تھیم", "Account, Backup & Theme")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                            }
                        },
                        actions = {
                            Box(modifier = Modifier.padding(end = 6.dp)) {
                                Surface(
                                    onClick = { viewModel.openChatScreen() },
                                    shape = CircleShape,
                                    color = if (filters.activeTab == MainTab.CHAT) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = tr("چیٹ", "Chat"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (chatUnreadTotal > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                    ) {
                                        Text(
                                            text = if (chatUnreadTotal > 99) "99+" else chatUnreadTotal.toString(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = { viewModel.syncToMongoNow() },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = tr("سنک...", "Sync..."),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CloudUpload,
                                            contentDescription = tr("MongoDB سنک", "Sync to Cloud"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = tr("سنک", "Sync"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = { viewModel.toggleLanguage() },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .height(36.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp)
                                ) {
                                    Text(
                                        text = if (isEnglish) "اردو" else "EN",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                onClick = { viewModel.toggleDarkTheme() },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (state.settings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = tr("تھیم تبدیل کریں", "Toggle Theme"),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    if (isLocalOfflineMode || (needsReLogin && (offlineReadOnlyMode || offlinePinUnlocked))) {
                        val isPinProtectedFullOffline = isLocalOfflineMode || offlinePinUnlocked
                        Surface(
                            onClick = { viewModel.openReLoginPrompt() },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (isPinProtectedFullOffline) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = if (isPinProtectedFullOffline) {
                                    tr(
                                        "آف لائن مکمل موڈ (پن لاک محفوظ) — سرور بحال ہونے پر کلاؤڈ لاگ اِن کے لیے یہاں دبائیں",
                                        "Offline Full Mode (PIN Protected) · Tap here to Sign In to Cloud"
                                    )
                                } else {
                                    tr(
                                        "سیشن ختم — آف لائن ریڈ اونلی موڈ (دوبارہ لاگ اِن کے لیے یہاں دبائیں)",
                                        "Session expired — Offline Read-Only · Tap here to Sign In"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPinProtectedFullOffline) Color(0xFF166534) else Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                }
            },
            bottomBar = {
                if (!inActiveChat) {
                    Hisaab3DBottomBar(
                        activeTab = filters.activeTab,
                        isAdmin = isAdmin,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                Crossfade(
                    targetState = filters.activeTab,
                    animationSpec = tween(durationMillis = 180),
                    label = "tab_crossfade"
                ) { tab ->
                    when (tab) {
                        MainTab.DASHBOARD -> DashboardScreen(state = state, viewModel = viewModel)
                        MainTab.REGISTER -> RegisterScreen(state = state, filters = filters, viewModel = viewModel)
                        MainTab.JOURNAL -> JournalScreen(state = state, filters = filters, viewModel = viewModel)
                        MainTab.KHATA -> KhataScreen(state = state, filters = filters, viewModel = viewModel)
                        MainTab.ADMIN -> AdminPanelScreen(viewModel = viewModel)
                        MainTab.CHAT -> ChatScreen(viewModel = viewModel)
                        MainTab.SETTINGS -> SettingsScreen(state = state, filters = filters, viewModel = viewModel)
                    }
                }
            }
        }
    }
    }
}

private data class NavTabSpec(
    val tab: MainTab,
    val labelUr: String,
    val labelEn: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color
)

@Composable
private fun Hisaab3DBottomBar(
    activeTab: MainTab,
    isAdmin: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val tabs = remember {
        listOf(
            NavTabSpec(MainTab.DASHBOARD, "ڈیش بورڈ", "Home", Icons.Default.Dashboard, Color(0xFF0A876D), Color(0xFF065F46)),
            NavTabSpec(MainTab.REGISTER, "رجسٹر", "Register", Icons.Default.Book, Color(0xFF0A876D), Color(0xFF065F46)),
            NavTabSpec(MainTab.JOURNAL, "روزنامچہ", "Journal", Icons.Default.AccountBalanceWallet, Color(0xFF0A876D), Color(0xFF065F46)),
            NavTabSpec(MainTab.KHATA, "کھاتے", "Khata", Icons.Default.People, Color(0xFF0A876D), Color(0xFF065F46)),
            NavTabSpec(MainTab.SETTINGS, "مزید", "Settings", Icons.Default.Settings, Color(0xFF0A876D), Color(0xFF065F46))
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { spec ->
                    NavTab3DItem(
                        spec = spec,
                        selected = activeTab == spec.tab,
                        onClick = { onSelectTab(spec.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavTab3DItem(
    spec: NavTabSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.90f
            selected -> 1.04f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_scale"
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-2).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_lift"
    )
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelColor by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = tween(180),
        label = "tab_label_color"
    )
    val activeBrush = remember(spec.topColor, spec.bottomColor) {
        Brush.linearGradient(listOf(spec.topColor, spec.bottomColor))
    }
    val pillShape = remember { RoundedCornerShape(14.dp) }

    Column(
        modifier = modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(y = liftY)
                .shadow(
                    elevation = if (selected) 6.dp else 0.dp,
                    shape = pillShape,
                    ambientColor = spec.bottomColor,
                    spotColor = spec.bottomColor
                )
                .clip(pillShape)
                .then(
                    if (selected) Modifier.background(activeBrush)
                    else Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                )
                .padding(horizontal = 15.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = tr(spec.labelUr, spec.labelEn),
                tint = if (selected) Color.White else inactiveColor,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = tr(spec.labelUr, spec.labelEn),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AppLockPinScreen(
    username: String,
    failedAttempts: Int,
    lockoutUntilMs: Long,
    canResetWithPassword: Boolean,
    onTryAutoUnlock: (String) -> Boolean,
    onVerify: (String) -> Boolean,
    onResetWithPassword: (password: String, onResult: (Result<Unit>) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotPassword by remember { mutableStateOf("") }
    var forgotShowPassword by remember { mutableStateOf(false) }
    var forgotBusy by remember { mutableStateOf(false) }
    var forgotError by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = remainingSec > 0L
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val wrongPinMsg = tr("غلط پن — دوبارہ کوشش کریں", "Incorrect PIN — please try again")
    val emeraldGradient = remember {
        Brush.horizontalGradient(
            listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF059669))
        )
    }
    val heroGradient = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF064E3B), Color(0xFF047857))
        )
    }
    val canUnlock = !isLockedOut && pin.length >= 4

    fun submitPin() {
        if (!canUnlock) return
        if (!onVerify(pin)) {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            pin = ""
            nowMs = System.currentTimeMillis()
            error = wrongPinMsg
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Curved Emerald Hero Backdrop (matches Hisaab Login design language)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(heroGradient)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Shield / Lock Badge + Account Pill
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B).copy(alpha = 0.75f)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = tr("ایپ لاک", "App Locked"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                if (username.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = username,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Elevated PIN Pad Card
                androidx.compose.material3.Card(
                    shape = RoundedCornerShape(26.dp),
                    elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 8.dp),
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = tr("اپنا 4 سے 8 ہندسوں کا پن درج کریں", "Enter your 4–8 digit PIN"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Visual PIN Dots Row (LTR so dots fill left-to-right naturally)
                        CompositionLocalProvider(
                            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                        ) {
                            val displaySlots = pin.length.coerceIn(4, 8)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                repeat(displaySlots) { idx ->
                                    val filled = idx < pin.length
                                    val dotColor = when {
                                        isLockedOut || error != null -> MaterialTheme.colorScheme.error
                                        filled -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(if (filled) 16.dp else 14.dp)
                                            .clip(CircleShape)
                                            .background(if (filled) dotColor else Color.Transparent)
                                            .then(
                                                if (!filled) Modifier.background(
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                ) else Modifier
                                            )
                                    )
                                }
                            }
                        }

                        // Error or Lockout Banner
                        if (isLockedOut) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = tr(
                                        "بہت زیادہ غلط کوششیں ($failedAttempts) — $remainingSec سیکنڈ انتظار کریں",
                                        "Too many failed attempts ($failedAttempts) — try again in ${remainingSec}s"
                                    ),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        } else if (error != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = error!!,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        // Built-in Tactile Banking Numeric Keypad (always LTR)
                        CompositionLocalProvider(
                            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                        ) {
                            val rows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("C", "0", "⌫")
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rows.forEach { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        row.forEach { key ->
                                            val isAction = key == "C" || key == "⌫"
                                            Surface(
                                                onClick = {
                                                    if (isLockedOut) return@Surface
                                                    haptic.performHapticFeedback(
                                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                                    )
                                                    error = null
                                                    when (key) {
                                                        "C" -> pin = ""
                                                        "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                        else -> if (pin.length < 8) {
                                                            val nextPin = pin + key
                                                            pin = nextPin
                                                            if (nextPin.length >= 4 && onTryAutoUnlock(nextPin)) {
                                                                return@Surface
                                                            }
                                                        }
                                                    }
                                                },
                                                enabled = !isLockedOut,
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (isAction) {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(54.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (key == "⌫") {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                            contentDescription = "Backspace",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = key,
                                                            style = MaterialTheme.typography.titleLarge,
                                                            fontWeight = if (isAction) FontWeight.Bold else FontWeight.ExtraBold,
                                                            color = if (isAction) {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Emerald Gradient Unlock CTA
                        androidx.compose.material3.Button(
                            onClick = { submitPin() },
                            enabled = canUnlock,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = Color.White,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (canUnlock) Modifier.background(emeraldGradient) else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isLockedOut) {
                                        tr("انتظار کریں (${remainingSec}s)", "Wait (${remainingSec}s)")
                                    } else {
                                        tr("ان لاک کریں", "Unlock")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (canResetWithPassword) {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    forgotPassword = ""
                                    forgotError = null
                                    forgotBusy = false
                                    showForgotDialog = true
                                }
                            ) {
                                Text(
                                    text = tr("پن بھول گئے؟ اکاؤنٹ پاس ورڈ سے کھولیں", "Forgot PIN? Verify with Account Password"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!forgotBusy) showForgotDialog = false },
            title = {
                Text(
                    text = tr("ایپ لاک پن ری سیٹ کریں", "Reset Forgotten PIN"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr(
                            "اپنے اکاؤنٹ ($username) کا پاس ورڈ درج کریں۔ تصدیق ہوتے ہی پرانا پن ہٹ جائے گا اور آپ کا مقامی ڈیٹا 100% محفوظ رہے گا۔",
                            "Enter the password for account ($username). Once verified, the forgotten PIN will be cleared and all local data remains 100% safe."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = forgotPassword,
                        onValueChange = { forgotPassword = it; forgotError = null },
                        enabled = !forgotBusy,
                        label = { Text(tr("اکاؤنٹ پاس ورڈ", "Account Password")) },
                        singleLine = true,
                        visualTransformation = if (forgotShowPassword) {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        } else {
                            androidx.compose.ui.text.input.PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            androidx.compose.material3.TextButton(
                                onClick = { forgotShowPassword = !forgotShowPassword }
                            ) {
                                Text(
                                    text = if (forgotShowPassword) tr("چھپائیں", "Hide") else tr("دکھائیں", "Show"),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!forgotError.isNullOrBlank()) {
                        Text(
                            text = forgotError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    enabled = !forgotBusy && forgotPassword.isNotBlank(),
                    onClick = {
                        forgotBusy = true
                        forgotError = null
                        onResetWithPassword(forgotPassword) { result ->
                            forgotBusy = false
                            result.fold(
                                onSuccess = { showForgotDialog = false },
                                onFailure = { err -> forgotError = err.message ?: "Verification failed" }
                            )
                        }
                    }
                ) {
                    if (forgotBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(tr("تصدیق اور ان لاک", "Verify & Unlock"), fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    enabled = !forgotBusy,
                    onClick = { showForgotDialog = false }
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}
