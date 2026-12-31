package com.ishtiaquddin.hisaab.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ishtiaquddin.hisaab.util.BitmapMemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ishtiaquddin.hisaab.data.BackupManager
import com.ishtiaquddin.hisaab.data.DriveBackupFile
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.UiFilters
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.theme.HisaabGold
import com.ishtiaquddin.hisaab.ui.theme.HisaabInk
import com.ishtiaquddin.hisaab.util.UrduUtils

@Composable
fun SettingsScreen(
    state: HisaabState,
    filters: UiFilters,
    viewModel: HisaabViewModel
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val safeLaunch: (() -> Unit) -> Unit = { action ->
        try {
            action()
        } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(
                context,
                "یہ عمل کھولنے کے لیے کوئی ایپ دستیاب نہیں",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val loggedInUsername by viewModel.loggedInUsername.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isEnglish by viewModel.isEnglish.collectAsStateWithLifecycle()
    val usePakistaniCommas by viewModel.usePakistaniCommas.collectAsStateWithLifecycle()
    val driveAccount by viewModel.driveAccount.collectAsStateWithLifecycle()
    val driveAutoBackup by viewModel.driveAutoBackup.collectAsStateWithLifecycle()
    val driveLastBackupAt by viewModel.driveLastBackupAt.collectAsStateWithLifecycle()
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()
    val driveBackups by viewModel.driveBackups.collectAsStateWithLifecycle()
    val driveConsentIntent by viewModel.driveConsentIntent.collectAsStateWithLifecycle()
    val isLoggingOut by viewModel.isLoggingOut.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val appLockTimeoutMs by viewModel.appLockTimeoutMs.collectAsStateWithLifecycle()
    val chatSoundsMuted by viewModel.chatSoundsMuted.collectAsStateWithLifecycle()
    val isReadOnly = LocalIsReadOnly.current
    var showAppLockPinDialog by remember { mutableStateOf(false) }
    var showProfilePhotoDialog by remember { mutableStateOf(false) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setProfilePhoto(uri)
    }
    val profileBitmap by produceState<ImageBitmap?>(
        initialValue = BitmapMemoryCache.getBase64AvatarCached(state.settings.profilePhotoBase64),
        key1 = state.settings.profilePhotoBase64
    ) {
        val raw = state.settings.profilePhotoBase64
        value = if (raw.isBlank()) null
        else BitmapMemoryCache.getBase64AvatarCached(raw)
            ?: withContext(Dispatchers.IO) {
                BitmapMemoryCache.decodeBase64Avatar(raw)
            }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportBackupJson(uri) }
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importBackupJson(uri) }
    val exportRegCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportRegisterCsv(uri) }
    val exportJournalCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportJournalCsv(uri) }
    var titleInput by remember(state.settings.title) { mutableStateOf(state.settings.title) }
    var showPartyManager by remember { mutableStateOf(false) }
    var showChangeAccount by remember { mutableStateOf(false) }
    var showDriveBackupsSheet by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var logoutSecondWarning by remember { mutableStateOf<String?>(null) }
    var logoutError by remember { mutableStateOf<String?>(null) }
    var activeAdminMode by remember { mutableStateOf<AdminSectionMode?>(null) }

    if (isAdmin && activeAdminMode != null) {
        BackHandler {
            viewModel.closeInspectedUser()
            activeAdminMode = null
        }
        AdminPanelScreen(
            viewModel = viewModel,
            mode = activeAdminMode!!,
            onBack = {
                viewModel.closeInspectedUser()
                activeAdminMode = null
            }
        )
        return
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onGoogleDriveSignInResult(result.data)
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.loadGoogleDriveBackups()
        }
    }

    LaunchedEffect(driveConsentIntent) {
        val intent = driveConsentIntent
        if (intent != null) {
            viewModel.consumeDriveConsentIntent()
            viewModel.suppressNextAppLockForExternalFlow()
            safeLaunch { driveConsentLauncher.launch(intent) }
        }
    }

    val isDark = state.settings.darkTheme
    val emeraldPrimary = if (isDark) androidx.compose.ui.graphics.Color(0xFF34D399) else androidx.compose.ui.graphics.Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) androidx.compose.ui.graphics.Color(0xFF064E3B).copy(alpha = 0.42f) else androidx.compose.ui.graphics.Color(0xFFDDF3EA)
    val amberFg = if (isDark) androidx.compose.ui.graphics.Color(0xFFFBBF24) else androidx.compose.ui.graphics.Color(0xFFB45309)
    val amberBg = if (isDark) androidx.compose.ui.graphics.Color(0xFF78350F).copy(alpha = 0.40f) else androidx.compose.ui.graphics.Color(0xFFFEF3C7)
    val dangerRed = if (isDark) androidx.compose.ui.graphics.Color(0xFFF87171) else androidx.compose.ui.graphics.Color(0xFFDC2626)
    val dangerSoftBg = if (isDark) androidx.compose.ui.graphics.Color(0xFF7F1D1D).copy(alpha = 0.36f) else androidx.compose.ui.graphics.Color(0xFFFEF2F2)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: User Profile & Access
        item {
            SectionHeader(title = tr("یوزر پروفائل", "User Profile"))
        }
        // 1. Dedicated User Profile Card (Photo, Profile Details, Username/Password & Logout)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Strip with Avatar + Name + Role + Logout
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(emeraldSoftBg.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clickable(enabled = !isReadOnly) {
                                        if (profileBitmap != null) {
                                            showProfilePhotoDialog = true
                                        } else {
                                            viewModel.suppressNextAppLockForExternalFlow()
                                            safeLaunch {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(if (isAdmin) amberBg else emeraldSoftBg)
                                        .border(2.dp, emeraldPrimary.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val pBmp = profileBitmap
                                    if (pBmp != null) {
                                        Image(
                                            bitmap = pBmp,
                                            contentDescription = tr("پروفائل فوٹو", "Profile Photo"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = tr("پروفائل فوٹو", "Profile Photo"),
                                            tint = if (isAdmin) amberFg else emeraldPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                if (!isReadOnly) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(emeraldPrimary)
                                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.CameraAlt,
                                            contentDescription = tr("فوٹو تبدیل کریں", "Change Photo"),
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LtrText(
                                        text = loggedInUsername.ifBlank { "User" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isAdmin) amberBg else emeraldSoftBg,
                                        border = BorderStroke(1.dp, (if (isAdmin) amberFg else emeraldPrimary).copy(alpha = 0.28f))
                                    ) {
                                        LtrText(
                                            text = if (isAdmin) tr("ایڈمن", "Admin") else tr("یوزر", "User"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAdmin) amberFg else emeraldPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                LtrText(
                                    text = if (isAdmin) "Full Admin Access · Cloud Sync" else "Personal Database · Cloud Sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                logoutError = null
                                logoutSecondWarning = null
                                showLogoutConfirm = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = dangerSoftBg,
                            border = BorderStroke(1.dp, dangerRed.copy(alpha = 0.30f)),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = tr("لاگ آؤٹ", "Logout"),
                                    tint = dangerRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("لاگ آؤٹ", "Logout"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = dangerRed
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                    // Profile Details Block
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileDetailRow(
                            label = tr("یوزر نیم", "Username"),
                            value = loggedInUsername.ifBlank { "User" }
                        )
                        ProfileDetailRow(
                            label = tr("اکاؤنٹ قسم", "Account Role"),
                            value = if (isAdmin) tr("ایڈمن (مکمل اختیار)", "Admin (Full Access)") else tr("اسٹینڈرڈ یوزر", "Standard User")
                        )
                        ProfileDetailRow(
                            label = tr("کھاتہ عنوان", "Ledger Title"),
                            value = state.settings.title.ifBlank { "Hisaab Register" }
                        )
                        ProfileDetailRow(
                            label = tr("پروفائل فوٹو", "Profile Photo"),
                            value = if (profileBitmap != null) tr("محفوظ (سنک شدہ)", "Saved & Synced") else tr("کوئی فوٹو نہیں", "Not set")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                    // Profile Actions: Photo + Username/Password
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (profileBitmap != null) {
                                        showProfilePhotoDialog = true
                                    } else {
                                        viewModel.suppressNextAppLockForExternalFlow()
                                        safeLaunch {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    }
                                },
                                enabled = !isReadOnly,
                                border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = emeraldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (profileBitmap != null) tr("فوٹو تبدیل", "Change Photo") else tr("فوٹو لگائیں", "Add Photo"),
                                    color = emeraldPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { showChangeAccount = true },
                                enabled = !isReadOnly,
                                border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(42.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.ManageAccounts,
                                    contentDescription = null,
                                    tint = emeraldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAdmin) tr("یوزر نیم / پاس ورڈ", "Username & Password")
                                    else tr("پاس ورڈ تبدیل", "Change Password"),
                                    color = emeraldPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1.5 Admin Controls (Unified Emerald Design System)
        if (isAdmin) {
            item {
                SectionHeader(title = tr("ایڈمن کنٹرولز", "Admin Controls"))
            }
            item {
                Card(
                    onClick = { activeAdminMode = AdminSectionMode.INSPECTION },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(emeraldSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = emeraldPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = tr("یوزر معائنہ اور رپورٹس", "User Inspection & Reports"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tr("کسی بھی یوزر کے کھاتے، روزنامچہ اور رجسٹر دیکھیں اور رپورٹ پرنٹ کریں", "Inspect any user's Khata, Journal & Register and print reports"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = emeraldPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            item {
                Card(
                    onClick = { activeAdminMode = AdminSectionMode.MANAGEMENT },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(emeraldSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.ManageAccounts,
                                    contentDescription = null,
                                    tint = emeraldPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = tr("یوزر منیجمنٹ", "User Management"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tr("نئے یوزر بنائیں، یوزر نیم و پاس ورڈ بدلیں یا اکاؤنٹ حذف کریں", "Create users, update username/password & delete accounts"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = emeraldPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Section 2: Database Summary (Unified Emerald-and-White Overview Card)
        item {
            SectionHeader(title = tr("ڈیٹا بیس کا خلاصہ", "Database Summary"))
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(emeraldSoftBg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Storage,
                                contentDescription = null,
                                tint = emeraldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr("ڈیٹا کا خلاصہ", "Database Overview"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.28f))
                        ) {
                            LtrText(
                                text = "Offline SQLite",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = emeraldPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsStatTile(tr("پارٹیاں", "Parties"), state.parties.size.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                        SettingsStatTile(tr("رجسٹر", "Register"), state.registerEntries.size.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                        SettingsStatTile(tr("روزنامچہ", "Roznamcha"), state.journalEntries.size.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                        SettingsStatTile(tr("کھاتے", "Ledgers"), state.khataAccounts.size.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                    }

                    val lastBackupDisplay = state.settings.lastBackupAt.ifBlank { driveLastBackupAt }
                    if (lastBackupDisplay.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = emeraldPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    tr("آخری بیک اَپ:", "Last Backup:"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LtrText(
                                text = lastBackupDisplay,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Section 3: App Preferences
        item {
            SectionHeader(title = tr("ایپ کی ترتیبات", "App Preferences"))
        }
        // 3. General Settings
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(tr("عمومی ترتیبات", "General Settings"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    // Language Switch (اردو / English)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(tr("زبان (Language)", "Language"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (isEnglish) "English (LTR)" else "اردو (RTL)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    onClick = { viewModel.setEnglishLanguage(false) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!isEnglish) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                                ) {
                                    Text(
                                        text = "اردو",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!isEnglish) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    onClick = { viewModel.setEnglishLanguage(true) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isEnglish) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                                ) {
                                    Text(
                                        text = "English",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isEnglish) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    tr("اکاؤنٹنگ نمبر فارمیٹ", "Accounting Number System"),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    tr("امریکن (1,000,000) یا پاکستانی (10,00,000) کومہ سسٹم منتخب کریں", "Choose American (1,000,000) or Pakistani (10,00,000) comma style"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = { viewModel.setUsePakistaniCommas(false) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!usePakistaniCommas) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = tr("امریکن سسٹم", "American"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (!usePakistaniCommas) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LtrText(
                                            text = "1,000,000",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (!usePakistaniCommas) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { viewModel.setUsePakistaniCommas(true) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (usePakistaniCommas) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = tr("پاکستانی سسٹم", "Pakistani"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (usePakistaniCommas) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LtrText(
                                            text = "10,00,000",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (usePakistaniCommas) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(tr("نائٹ موڈ", "Dark Mode"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                LtrText(
                                    text = if (isEnglish) "Dark Theme" else "Dark Mode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.settings.darkTheme,
                            onCheckedChange = { viewModel.toggleDarkTheme() }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (chatSoundsMuted) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (chatSoundsMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    tr("چیٹ اور نوٹیفیکیشن ساؤنڈ", "Chat & Notification Tones"),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    if (chatSoundsMuted) tr("تمام چیٹ اور وائس ٹونز سائلنٹ ہیں", "All chat, voice & notification tones are muted")
                                    else tr("پیغام، وائس اور نوٹیفیکیشن ٹونز آن ہیں", "Message, voice & notification tones enabled"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = !chatSoundsMuted,
                            onCheckedChange = { enabled -> viewModel.toggleChatSoundsMuted(!enabled) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { if (!isReadOnly) titleInput = it },
                        enabled = !isReadOnly,
                        readOnly = isReadOnly,
                        label = { Text(tr("رجسٹر کا عنوان", "Register Title")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.updateTitle(titleInput) },
                            enabled = !isReadOnly,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("عنوان محفوظ کریں", "Save Title"))
                        }
                        OutlinedButton(
                            onClick = { showPartyManager = true },
                            enabled = !isReadOnly,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("پارٹیاں (${state.parties.size})", "Parties (${state.parties.size})"))
                        }
                    }
                }
            }
        }

        // Section 4: Cloud Backup
        item {
            SectionHeader(title = tr("کلاؤڈ بیک اَپ", "Cloud Backup"))
        }
        // 3.5 Google Drive Cloud Backup
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (driveAccount != null) Icons.Default.CloudDone else Icons.Default.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                tr("گوگل ڈرائیو بیک اَپ", "Google Drive Backup"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (driveAccount != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (driveAccount != null) tr("کنیکٹڈ", "Connected") else tr("آف", "Not Linked"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (driveAccount != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    val currentDriveAccount = driveAccount
                    if (currentDriveAccount == null) {
                        Text(
                            tr(
                                "اپنا Gmail اکاؤنٹ لاگ ان کریں تاکہ آپ کے تمام کھاتے، رجسٹر اور روزنامچہ کا بیک اَپ آپ کی اپنی گوگل ڈرائیو (Hisaab App Backups فولڈر) میں محفوظ رہے۔",
                                "Sign in with your Gmail account to safely back up and restore your ledgers, register & journal directly in your Google Drive (Hisaab App Backups folder)."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                viewModel.suppressNextAppLockForExternalFlow()
                                viewModel.launchGoogleDriveSignIn { intent -> safeLaunch { googleSignInLauncher.launch(intent) } }
                            },
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("گوگل اکاؤنٹ سے لاگ ان کریں", "Sign in with Google"))
                        }
                    } else {
                        val acct = currentDriveAccount
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    LtrText(
                                        text = acct.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    LtrText(
                                        text = acct.email,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (driveLastBackupAt.isNotBlank()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = tr("آخری ڈرائیو بیک اَپ:", "Last Drive Backup:"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            LtrText(
                                                text = driveLastBackupAt,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { viewModel.signOutGoogleDrive() },
                                    enabled = !driveBusy
                                ) {
                                    Text(
                                        tr("لاگ آؤٹ", "Disconnect"),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("خودکار گوگل ڈرائیو بیک اَپ", "Smart Auto Backup"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    tr("اندراجات کے بعد اور ایپ بند ہونے پر خودکار تازہ بیک اَپ محفوظ ہوگا", "Auto-saves latest backup after entries & when closing app"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = driveAutoBackup,
                                onCheckedChange = { viewModel.setDriveAutoBackup(it) }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.backupToGoogleDriveNow() },
                                enabled = !driveBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (driveBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(tr("ڈرائیو بیک اَپ", "Backup Now"), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.restoreLatestFromGoogleDrive() },
                                enabled = !driveBusy && !isReadOnly,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("ڈرائیو سے بحال", "Restore"), maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.loadGoogleDriveBackups()
                                showDriveBackupsSheet = true
                            },
                            enabled = !driveBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("گوگل ڈرائیو بیک اَپس کی فہرست دیکھیں", "View Google Drive Backups List"))
                        }
                    }
                }
            }
        }

        // Section 4.5: Local Backup (JSON / CSV) & App Lock Security
        item {
            SectionHeader(title = tr("مقامی بیک اَپ اور ایپ لاک", "Local Backup & App Lock"))
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.suppressNextAppLockForExternalFlow()
                                safeLaunch { exportJsonLauncher.launch("Hisaab-Backup-${UrduUtils.todayIso()}.json") }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("JSON ایکسپورٹ", "Export JSON"), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.suppressNextAppLockForExternalFlow()
                                safeLaunch { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                            },
                            enabled = !isReadOnly,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("JSON امپورٹ", "Import JSON"), maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.suppressNextAppLockForExternalFlow()
                                safeLaunch { exportRegCsvLauncher.launch("Hisaab-Register-${UrduUtils.todayIso()}.csv") }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("رجسٹر CSV", "Register CSV"), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.suppressNextAppLockForExternalFlow()
                                safeLaunch { exportJournalCsvLauncher.launch("Hisaab-Journal-${UrduUtils.todayIso()}.csv") }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("روزنامچہ CSV", "Roznamcha CSV"), maxLines = 1)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val timeoutDesc = when (appLockTimeoutMs) {
                            0L -> tr("ایپ بند کرتے ہی فوراً پن مانگے گا", "Locks immediately on background/close")
                            60_000L -> tr("1 منٹ بعد خودکار لاک", "Auto-locks after 1 minute")
                            5 * 60_000L -> tr("5 منٹ بعد خودکار لاک", "Auto-locks after 5 minutes")
                            15 * 60_000L -> tr("15 منٹ بعد خودکار لاک", "Auto-locks after 15 minutes")
                            else -> tr("30 منٹ بعد خودکار لاک", "Auto-locks after 30 minutes")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("ایپ لاک پن (App Lock PIN)", "App Lock PIN"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (appLockEnabled) timeoutDesc
                                else tr("اضافی حفاظت کے لیے 4-8 ہندسوں کا پن لگائیں", "Protect local records with a 4-8 digit PIN"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) showAppLockPinDialog = true
                                else viewModel.disableAppLock()
                            }
                        )
                    }
                    if (appLockEnabled) {
                        val timeoutOptions = listOf(
                            0L to tr("فوراً", "Immediately"),
                            60_000L to tr("1 منٹ", "1 min"),
                            5 * 60_000L to tr("5 منٹ", "5 min"),
                            15 * 60_000L to tr("15 منٹ", "15 min"),
                            30 * 60_000L to tr("30 منٹ", "30 min")
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("خودکار لاک کا وقت (Auto-Lock After)", "Auto-Lock After"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                timeoutOptions.forEach { (ms, label) ->
                                    val selected = appLockTimeoutMs == ms
                                    Surface(
                                        onClick = { viewModel.setAppLockTimeoutMs(ms) },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) emeraldSoftBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) emeraldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) emeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. App Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LtrText(
                    text = "Hisaab App v${com.ishtiaquddin.hisaab.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr("آف لائن روزانہ کھاتہ، اندراج رجسٹر اور روزنامچہ", "Offline Daily Register, Cash Journal & Customer Ledger"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showProfilePhotoDialog) {
        AlertDialog(
            onDismissRequest = { showProfilePhotoDialog = false },
            title = { Text(tr("پروفائل فوٹو", "Profile Photo"), fontWeight = FontWeight.Bold) },
            text = {
                Text(tr("کیا آپ نیا فوٹو لگانا چاہتے ہیں یا موجودہ فوٹو ہٹانا چاہتے ہیں؟", "Would you like to change your profile photo or remove it?"))
            },
            confirmButton = {
                Button(onClick = {
                    showProfilePhotoDialog = false
                    viewModel.suppressNextAppLockForExternalFlow()
                    safeLaunch {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }) {
                    Text(tr("نیا فوٹو منتخب کریں", "Choose New Photo"))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showProfilePhotoDialog = false
                    viewModel.clearProfilePhoto()
                }) {
                    Text(tr("فوٹو ہٹائیں", "Remove Photo"), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showLogoutConfirm) {
        val inSecondWarning = !logoutSecondWarning.isNullOrBlank()
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutConfirm = false
                    logoutSecondWarning = null
                }
            },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    if (inSecondWarning) {
                        tr("انتباہ: غیر سنک شدہ تبدیلیاں", "Warning: Unsynced Changes")
                    } else {
                        tr("لاگ آؤٹ کی تصدیق", "Confirm Logout")
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (inSecondWarning) {
                        Text(
                            text = logoutSecondWarning!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = tr(
                                "بہتر ہے کہ پہلے دوبارہ لاگ ان کر کے کلاؤڈ پر سنک کریں۔ اگر آپ پھر بھی لاگ آؤٹ کرنا چاہتے ہیں تو گوگل ڈرائیو یا JSON بیک اَپ ضروری ہوگا۔",
                                "We strongly recommend signing in to sync to Cloud first. Even if you continue, a Google Drive or exported JSON backup is still required before wiping local data."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                showLogoutConfirm = false
                                logoutSecondWarning = null
                                viewModel.openReLoginPrompt()
                            },
                            enabled = !isLoggingOut,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                tr("پہلے دوبارہ لاگ ان کر کے سنک کریں", "Sign In to Sync First"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            tr(
                                "لاگ آؤٹ کرنے سے پہلے آپ کا تمام ڈیٹا کلاؤڈ پر سنک اور گوگل ڈرائیو پر بیک اَپ کیا جائے گا۔ اگر سنک یا بیک اَپ ناکام ہوا تو آپ کا مقامی ڈیٹا حذف نہیں ہوگا۔",
                                "Before signing out, your data will be synced to Cloud and backed up to Google Drive. If either fails, your local data will NOT be wiped."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (isLoggingOut) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                tr("ڈیٹا سنک اور بیک اَپ ہو رہا ہے...", "Syncing & backing up data..."),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (!logoutError.isNullOrBlank()) {
                        Text(
                            text = logoutError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        logoutError = null
                        viewModel.logout(
                            acknowledgedUnsyncedRisk = inSecondWarning,
                            onSuccess = {
                                showLogoutConfirm = false
                                logoutSecondWarning = null
                            },
                            onNeedsSecondWarning = { warning ->
                                logoutSecondWarning = warning
                            },
                            onError = { logoutError = it }
                        )
                    },
                    enabled = !isLoggingOut,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        if (inSecondWarning) {
                            tr("میں سمجھتا ہوں — لاگ آؤٹ کریں", "I Understand — Logout")
                        } else {
                            tr("سنک کر کے لاگ آؤٹ کریں", "Sync & Logout")
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        logoutSecondWarning = null
                    },
                    enabled = !isLoggingOut
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showPartyManager) {
        val partyCounts = remember(state.registerEntries) {
            state.registerEntries.groupingBy { it.branch }.eachCount()
        }
        PartyManagerDialog(
            parties = state.parties,
            partyEntryCounts = partyCounts,
            onAdd = { name, curr, onOk, onErr -> viewModel.addParty(name, curr, onOk, onErr) },
            onUpdate = { old, new, curr, onErr -> viewModel.updateParty(old, new, curr, onErr) },
            onDelete = { viewModel.deleteParty(it) },
            onDismiss = { showPartyManager = false }
        )
    }

    if (showDriveBackupsSheet) {
        DriveBackupsBottomSheet(
            backups = driveBackups,
            isLoading = driveBusy,
            onRefresh = { viewModel.loadGoogleDriveBackups() },
            onRestore = { file ->
                showDriveBackupsSheet = false
                viewModel.restoreFromGoogleDrive(file)
            },
            onDelete = { file -> viewModel.deleteGoogleDriveBackup(file) },
            onDismiss = { showDriveBackupsSheet = false }
        )
    }

    if (showChangeAccount) {
        ChangeAccountBottomSheet(
            currentUsername = loggedInUsername,
            allowUsernameChange = isAdmin,
            onDismiss = { showChangeAccount = false },
            onSubmit = { currentPass, newUser, newPass, onDone, onErr ->
                viewModel.changeAccountCredentials(
                    currentPassword = currentPass,
                    newUsername = if (isAdmin) newUser else loggedInUsername,
                    newPassword = newPass,
                    onSuccess = {
                        onDone()
                        showChangeAccount = false
                    },
                    onError = onErr
                )
            }
        )
    }

    pendingRestore?.let { (candidateState, preview) ->
        val safetyWarning = remember(state, candidateState) {
            BackupManager.validateRestoreSafety(state, candidateState)
        }
        AlertDialog(
            onDismissRequest = { viewModel.cancelRestore() },
            title = { Text(tr("بیک اَپ بحال کریں؟", "Restore Backup?")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (safetyWarning != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = safetyWarning.message,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Text(tr("عنوان: ${preview.title}", "Title: ${preview.title}"), fontWeight = FontWeight.Bold)
                    if (preview.sourceFileName.isNotBlank()) {
                        Text(
                            tr("فائل: ${preview.sourceFileName}", "File: ${preview.sourceFileName}"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (preview.sourceUsername.isNotBlank()) {
                        Text(
                            tr("بیک اَپ اکاؤنٹ: ${preview.sourceUsername}", "Backup Account: ${preview.sourceUsername}"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(tr("تاریخوں کا دورانیہ: ${preview.dateRange}", "Date Range: ${preview.dateRange}"))
                    if (preview.warnings.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                preview.warnings.forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text(tr("بیک اَپ میں موجود ریکارڈز:", "Records in Backup:"), fontWeight = FontWeight.SemiBold)
                    Text(tr("• پارٹیاں: ${preview.partyCount} (موجودہ: ${state.parties.size})", "• Parties: ${preview.partyCount} (Current: ${state.parties.size})"))
                    Text(tr("• رجسٹر اندراجات: ${preview.registerCount} (موجودہ: ${state.registerEntries.size})", "• Register Entries: ${preview.registerCount} (Current: ${state.registerEntries.size})"))
                    Text(tr("• روزنامچہ اندراجات: ${preview.journalCount} (موجودہ: ${state.journalEntries.size})", "• Journal Entries: ${preview.journalCount} (Current: ${state.journalEntries.size})"))
                    Text(tr("• کیش کاؤنٹ دن: ${preview.cashCountDays} (موجودہ: ${state.cashCounts.size})", "• Cash Count Days: ${preview.cashCountDays} (Current: ${state.cashCounts.size})"))
                    Text(tr("• کسٹمر کھاتے: ${preview.khataCount} (موجودہ: ${state.khataAccounts.size})", "• Customer Ledgers: ${preview.khataCount} (Current: ${state.khataAccounts.size})"))
                    HorizontalDivider()
                    Text(
                        tr("نوٹ: بحال کرنے پر موجودہ ڈیٹا اس بیک اَپ سے تبدیل ہو جائے گا۔", "Note: Restoring will replace current data with this backup."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestore() }) {
                    Text(tr("ہاں، بحال کریں", "Yes, Restore"))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelRestore() }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    if (showAppLockPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmPinInput by remember { mutableStateOf("") }
        var showPinText by remember { mutableStateOf(false) }
        var pinError by remember { mutableStateOf<String?>(null) }
        val pinValid = pinInput.length in 4..8 && pinInput == confirmPinInput
        val pinsMismatch = confirmPinInput.isNotEmpty() && pinInput != confirmPinInput

        androidx.compose.ui.window.Dialog(onDismissRequest = { showAppLockPinDialog = false }) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = emeraldSoftBg,
                        border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.35f)),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = emeraldPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("ایپ لاک پن سیٹ کریں", "Set App Lock PIN"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tr(
                                "اپنے کھاتوں اور آف لائن ڈیٹا کی حفاظت کے لیے 4 سے 8 ہندسوں کا پن بنائیں",
                                "Create a 4–8 digit PIN to protect your ledgers & offline data"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            val clean = com.ishtiaquddin.hisaab.util.UrduUtils.normalizeDigits(raw)
                                .filter { it.isDigit() }
                                .take(8)
                            pinInput = clean
                            pinError = null
                        },
                        label = { Text(tr("نیا پن (4–8 ہندسے)", "New PIN (4–8 digits)")) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = emeraldPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPinText = !showPinText }) {
                                Icon(
                                    imageVector = if (showPinText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPinText) tr("پن چھپائیں", "Hide PIN") else tr("پن دکھائیں", "Show PIN"),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        },
                        supportingText = {
                            Text(
                                text = "${pinInput.length}/8 " + tr("ہندسے", "digits"),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { raw ->
                            val clean = com.ishtiaquddin.hisaab.util.UrduUtils.normalizeDigits(raw)
                                .filter { it.isDigit() }
                                .take(8)
                            confirmPinInput = clean
                            pinError = null
                        },
                        label = { Text(tr("پن کی تصدیق کریں", "Confirm PIN")) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (pinValid) emeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        isError = pinsMismatch,
                        supportingText = when {
                            pinsMismatch -> ({
                                Text(
                                    tr("دونوں پن ایک جیسے نہیں ہیں", "PINs do not match"),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            })
                            pinValid -> ({
                                Text(
                                    tr("✓ پن میچ ہو گیا", "✓ PIN matched"),
                                    color = emeraldPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            })
                            else -> null
                        },
                        singleLine = true,
                        visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (pinError != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pinError!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    val errMinDigits = tr("پن کم از کم 4 ہندسوں کا ہونا چاہیے", "PIN must be at least 4 digits")
                    val errMismatch = tr("دونوں پن ایک جیسے نہیں ہیں", "PINs do not match")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAppLockPinDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(tr("منسوخ", "Cancel"), fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                if (pinInput.length < 4) {
                                    pinError = errMinDigits
                                    return@Button
                                }
                                if (pinInput != confirmPinInput) {
                                    pinError = errMismatch
                                    return@Button
                                }
                                viewModel.setAppLockPin(pinInput).fold(
                                    onSuccess = { showAppLockPinDialog = false },
                                    onFailure = { pinError = it.message }
                                )
                            },
                            enabled = pinValid,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(46.dp)
                        ) {
                            Text(tr("پن محفوظ کریں", "Save PIN"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangeAccountBottomSheet(
    currentUsername: String,
    allowUsernameChange: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentPassword by remember { mutableStateOf("") }
    var newUsername by remember(currentUsername) { mutableStateOf(currentUsername) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrentPass by remember { mutableStateOf(false) }
    var showNewPass by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.ManageAccounts,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = if (allowUsernameChange) {
                            tr("یوزر نیم اور پاس ورڈ تبدیل کریں", "Change Username & Password")
                        } else {
                            tr("پاس ورڈ تبدیل کریں", "Change Password")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = tr("موجودہ اکاؤنٹ: ${currentUsername.ifBlank { "User" }}", "Current Account: ${currentUsername.ifBlank { "User" }}"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            OutlinedTextField(
                value = currentPassword,
                onValueChange = {
                    currentPassword = it
                    errorMsg = null
                },
                label = { Text(tr("موجودہ پاس ورڈ *", "Current Password *")) },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showCurrentPass = !showCurrentPass }) {
                        Icon(
                            if (showCurrentPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null
                        )
                    }
                },
                visualTransformation = if (showCurrentPass) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            if (allowUsernameChange) {
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = {
                        newUsername = it
                        errorMsg = null
                    },
                    label = { Text(tr("نیا یوزر نیم (کم از کم 3 حروف)", "New Username (min 3 chars)")) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    errorMsg = null
                },
                label = {
                    Text(
                        if (allowUsernameChange) tr("نیا پاس ورڈ (اختیاری، کم از کم 4 ہندسے)", "New Password (optional, min 4 digits)")
                        else tr("نیا پاس ورڈ (کم از کم 4 ہندسے) *", "New Password (min 4 digits) *")
                    )
                },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showNewPass = !showNewPass }) {
                        Icon(
                            if (showNewPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null
                        )
                    }
                },
                visualTransformation = if (showNewPass) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            if (newPassword.isNotBlank()) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text(tr("نئے پاس ورڈ کی تصدیق", "Confirm New Password")) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = if (showNewPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!errorMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
                val isEn = LocalIsEnglish.current
                Button(
                    onClick = {
                        val curr = currentPassword.trim()
                        val user = newUsername.trim()
                        val pass = newPassword.trim()
                        val conf = confirmPassword.trim()
                        when {
                            curr.isEmpty() -> errorMsg = tr(isEn, "موجودہ پاس ورڈ درج کریں", "Enter current password")
                            user == currentUsername && pass.isEmpty() ->
                                errorMsg = tr(isEn, "تبدیلی کے لیے نیا یوزر نیم یا نیا پاس ورڈ درج کریں", "Enter a new username or password")
                            user.length < 3 ->
                                errorMsg = tr(isEn, "نیا یوزر نیم کم از کم 3 حروف کا ہونا چاہیے", "Username must be at least 3 characters")
                            pass.isNotEmpty() && pass.length < 4 ->
                                errorMsg = tr(isEn, "نیا پاس ورڈ کم از کم 4 ہندسوں/حروف کا ہونا چاہیے", "Password must be at least 4 characters")
                            pass.isNotEmpty() && pass != conf ->
                                errorMsg = tr(isEn, "نیا پاس ورڈ اور تصدیقی پاس ورڈ ایک جیسے نہیں ہیں", "Passwords do not match")
                            else -> {
                                errorMsg = null
                                isSaving = true
                                onSubmit(
                                    curr,
                                    user,
                                    pass,
                                    { isSaving = false },
                                    { err ->
                                        isSaving = false
                                        errorMsg = err
                                    }
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1.4f)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(tr("محفوظ کریں", "Save"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveBackupsBottomSheet(
    backups: List<DriveBackupFile>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onRestore: (DriveBackupFile) -> Unit,
    onDelete: (DriveBackupFile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        tr("گوگل ڈرائیو بیک اَپس", "Google Drive Backups"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        tr("بحال کرنے کے لیے کوئی بیک اَپ منتخب کریں", "Select a backup to preview and restore"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = tr("ریفریش", "Refresh"))
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (backups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tr(
                            "گوگل ڈرائیو میں ابھی کوئی بیک اَپ موجود نہیں۔ پہلے 'ڈرائیو بیک اَپ' بٹن دبائیں۔",
                            "No backups found in Google Drive yet. Tap 'Backup Now' first."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    backups.forEach { file ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    LtrText(
                                        text = file.formattedDate(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    LtrText(
                                        text = "${file.name} · ${file.formattedSize()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val isReadOnlyDriveSheet = LocalIsReadOnly.current
                                    Button(
                                        onClick = { onRestore(file) },
                                        enabled = !isReadOnlyDriveSheet,
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(tr("بحال", "Restore"), style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(
                                        onClick = { onDelete(file) },
                                        enabled = !isReadOnlyDriveSheet
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = tr("حذف", "Delete"),
                                            tint = if (isReadOnlyDriveSheet) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SettingsStatTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, valueColor.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            LtrText(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            )
        }
    }
}
