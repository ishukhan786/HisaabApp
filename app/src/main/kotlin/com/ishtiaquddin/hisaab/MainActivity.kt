package com.ishtiaquddin.hisaab

import android.app.Activity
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.collectAsState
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
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.LocalUsePakistaniCommas
import com.ishtiaquddin.hisaab.ui.MainTab
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.screens.AdminPanelScreen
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
        setContent {
            HisaabAppRoot(viewModel = viewModel)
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
    val state by viewModel.state.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val needsReLogin by viewModel.needsReLogin.collectAsState()
    val offlineReadOnlyMode by viewModel.offlineReadOnlyMode.collectAsState()
    val isAppLocked by viewModel.isAppLocked.collectAsState()
    val syncConflicts by viewModel.syncConflicts.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val loggedInUsername by viewModel.loggedInUsername.collectAsState()
    val isLoggingIn by viewModel.isLoggingIn.collectAsState()
    val loginError by viewModel.loginError.collectAsState()
    val isEnglish by viewModel.isEnglish.collectAsState()
    val usePakistaniCommas by viewModel.usePakistaniCommas.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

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

    val isReadOnlyMode = needsReLogin && offlineReadOnlyMode
    CompositionLocalProvider(
        LocalUsePakistaniCommas provides usePakistaniCommas,
        LocalIsReadOnly provides isReadOnlyMode
    ) {
    HisaabTheme(darkTheme = state.settings.darkTheme, isEnglish = isEnglish) {
        if (!isLoggedIn || (needsReLogin && !offlineReadOnlyMode)) {
            LoginScreen(
                isLoading = isLoggingIn,
                errorMessage = loginError,
                reLoginUsername = if (isLoggedIn && needsReLogin) loggedInUsername else null,
                onContinueOfflineReadOnly = if (isLoggedIn && needsReLogin) {
                    { viewModel.enterOfflineReadOnlyMode() }
                } else null,
                onExportBackupOffline = if (isLoggedIn && needsReLogin) {
                    { offlineBackupExportLauncher.launch("Hisaab-Offline-Backup-${com.ishtiaquddin.hisaab.util.UrduUtils.todayIso()}.json") }
                } else null,
                onLogin = { u, p -> viewModel.login(u, p) }
            )
            return@HisaabTheme
        }
        if (isLoggedIn && isAppLocked) {
            AppLockPinScreen(
                username = loggedInUsername,
                onVerify = { pin -> viewModel.verifyAppLockPin(pin) }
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
                                            MainTab.SETTINGS -> tr("بیک اَپ و ترتیبات", "Backup & Settings")
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val userTag = if (loggedInUsername.isNotBlank()) " · $loggedInUsername" else ""
                                    Text(
                                        text = when (filters.activeTab) {
                                            MainTab.DASHBOARD -> tr("کاروباری ڈیش بورڈ", "Business Dashboard") + userTag
                                            MainTab.REGISTER -> tr("آف لائن روزانہ کھاتہ", "Offline Daily Register") + userTag
                                            MainTab.JOURNAL -> tr("روزانہ کیش بُک", "Daily Cash Book") + userTag
                                            MainTab.KHATA -> tr("کسٹمرز کھاتے", "Customer Accounts") + userTag
                                            MainTab.ADMIN -> tr("یوزرز بنائیں اور ڈیٹا دیکھیں", "Manage users & view data")
                                            MainTab.SETTINGS -> tr("اکاؤنٹ، بیک اَپ اور تھیم", "Account, Backup & Theme")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                            }
                        },
                        actions = {
                            Surface(
                                onClick = { viewModel.syncToMongoNow() },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                                            modifier = Modifier.size(17.dp)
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
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = if (isEnglish) "اردو" else "EN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                            Surface(
                                onClick = { viewModel.toggleDarkTheme() },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.padding(end = 8.dp).size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (state.settings.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = tr("تھیم تبدیل کریں", "Toggle Theme"),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    if (needsReLogin && offlineReadOnlyMode) {
                        Surface(
                            onClick = { viewModel.openReLoginPrompt() },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = tr(
                                    "سیشن ختم — آف لائن موڈ (دوبارہ لاگ اِن کے لیے یہاں دبائیں)",
                                    "Session expired — Offline Read-Only · Tap here to Sign In"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Hisaab3DBottomBar(
                    activeTab = filters.activeTab,
                    isAdmin = isAdmin,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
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
            NavTabSpec(MainTab.DASHBOARD, "ڈیش بورڈ", "Home", Icons.Default.Dashboard, Color(0xFF6366F1), Color(0xFF4338CA)),
            NavTabSpec(MainTab.REGISTER, "رجسٹر", "Register", Icons.Default.Book, Color(0xFF3B82F6), Color(0xFF1D4ED8)),
            NavTabSpec(MainTab.JOURNAL, "روزنامچہ", "Journal", Icons.Default.AccountBalanceWallet, Color(0xFFF59E0B), Color(0xFFD97706)),
            NavTabSpec(MainTab.KHATA, "کھاتے", "Khata", Icons.Default.People, Color(0xFF10B981), Color(0xFF047857)),
            NavTabSpec(MainTab.SETTINGS, "مزید", "Settings", Icons.Default.Settings, Color(0xFF06B6D4), Color(0xFF0E7490))
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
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
            isPressed -> 0.88f
            selected -> 1.12f
            else -> 1.0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_scale"
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-4).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_lift"
    )
    val tiltX by animateFloatAsState(
        targetValue = when {
            isPressed -> 18f
            selected -> -8f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_tilt"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) spec.bottomColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "tab_label_color"
    )
    val badgeShape = remember { RoundedCornerShape(14.dp) }
    val baseSurface = MaterialTheme.colorScheme.surface
    val selectedBrush = remember(spec.topColor, spec.bottomColor) {
        Brush.linearGradient(listOf(spec.topColor, spec.bottomColor))
    }
    val unselectedBrush = remember(baseSurface, spec.topColor, spec.bottomColor) {
        Brush.linearGradient(
            listOf(
                lerp(baseSurface, spec.topColor, 0.18f),
                lerp(baseSurface, spec.bottomColor, 0.28f)
            )
        )
    }
    val selectedSheen = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.24f),
            0.55f to Color.Transparent,
            1.0f to Color.Black.copy(alpha = 0.16f)
        )
    }
    val unselectedSheen = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.30f),
            0.55f to Color.Transparent,
            1.0f to Color.Black.copy(alpha = 0.06f)
        )
    }

    Column(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Clean Opaque 3D Squircle Icon Badge with 3D Embossed Symbol & Interactive Tilt
        Surface(
            modifier = Modifier
                .offset(y = liftY)
                .scale(scale)
                .graphicsLayer {
                    rotationX = tiltX
                    cameraDistance = 10f * density
                }
                .size(40.dp)
                .shadow(
                    elevation = if (selected) 8.dp else 2.dp,
                    shape = badgeShape,
                    ambientColor = spec.bottomColor,
                    spotColor = spec.bottomColor
                ),
            shape = badgeShape,
            color = Color.Transparent,
            border = BorderStroke(
                width = 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.35f) else spec.topColor.copy(alpha = 0.30f)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (selected) selectedBrush else unselectedBrush),
                contentAlignment = Alignment.Center
            ) {
                // Smooth full-height subtle 3D sheen (no abrupt cutoff line)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (selected) selectedSheen else unselectedSheen)
                )
                // 3D Symbol Drop-Shadow Layer (gives floating 3D extrusion depth)
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = if (selected) Color.Black.copy(alpha = 0.32f) else spec.bottomColor.copy(alpha = 0.24f),
                    modifier = Modifier
                        .offset(x = 0.8.dp, y = 2.dp)
                        .size(22.dp)
                )
                // 3D Symbol Top-Left Highlight Rim (bevel shine)
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (selected) 0.45f else 0.55f),
                    modifier = Modifier
                        .offset(x = (-0.6).dp, y = (-0.8).dp)
                        .size(22.dp)
                )
                // Crisp Foreground Symbol
                Icon(
                    imageVector = spec.icon,
                    contentDescription = tr(spec.labelUr, spec.labelEn),
                    tint = if (selected) Color.White else spec.bottomColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Text(
            text = tr(spec.labelUr, spec.labelEn),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AppLockPinScreen(
    username: String,
    onVerify: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val wrongPinMsg = tr("غلط پن — دوبارہ کوشش کریں", "Incorrect PIN — please try again")

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = tr("ایپ لاک", "App Locked"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (username.isNotBlank()) {
                        Text(
                            text = username,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    androidx.compose.material3.OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it; error = null },
                        label = { Text(tr("ایپ لاک پن درج کریں", "Enter App Lock PIN")) },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Button(
                        onClick = {
                            if (!onVerify(pin)) {
                                error = wrongPinMsg
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(tr("ان لاک کریں", "Unlock"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
