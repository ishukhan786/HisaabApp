package com.ishtiaquddin.hisaab.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ishtiaquddin.hisaab.util.BitmapMemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishtiaquddin.hisaab.data.AdminUserSummary
import com.ishtiaquddin.hisaab.data.HisaabState
import com.ishtiaquddin.hisaab.data.KhataAccount
import com.ishtiaquddin.hisaab.data.KhataEntry
import com.ishtiaquddin.hisaab.data.sortedChronologically
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.LocalIsReadOnly
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.HisaabSearchBar
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.MetricChip
import com.ishtiaquddin.hisaab.ui.components.PrintPreviewDialog
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreen
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreenBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRed
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRedBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabGold
import com.ishtiaquddin.hisaab.ui.theme.HisaabInk
import com.ishtiaquddin.hisaab.util.HisaabPrintManager
import com.ishtiaquddin.hisaab.util.MonetaryAmount
import com.ishtiaquddin.hisaab.util.UrduUtils
import java.math.BigDecimal
import kotlin.math.abs

enum class AdminSectionMode {
    INSPECTION,
    MANAGEMENT
}

@Composable
fun AdminPanelScreen(
    viewModel: HisaabViewModel,
    mode: AdminSectionMode = AdminSectionMode.INSPECTION,
    onBack: (() -> Unit)? = null
) {
    val users by viewModel.adminUsers.collectAsStateWithLifecycle()
    val isLoading by viewModel.adminLoading.collectAsStateWithLifecycle()
    val inspected by viewModel.inspectedUser.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadAdminUsers()
    }

    if (mode == AdminSectionMode.INSPECTION) {
        val currentInspected = inspected
        if (currentInspected != null) {
            BackHandler { viewModel.closeInspectedUser() }
            UserDataInspectorView(
                username = currentInspected.first,
                userState = currentInspected.second,
                isLoading = isLoading,
                computeOpeningCash = { dateIso ->
                    currentInspected.second?.let { st ->
                        viewModel.repository.computeOpeningCash(st, dateIso)
                    } ?: 0.0
                },
                onRefresh = { viewModel.inspectUserData(currentInspected.first) },
                onBack = { viewModel.closeInspectedUser() }
            )
            return
        }

        UserInspectionDirectoryView(
            users = users,
            isLoading = isLoading,
            onRefresh = { viewModel.loadAdminUsers() },
            onInspectUser = { viewModel.inspectUserData(it) },
            onBack = onBack
        )
        return
    }

    var showCreateUserDialog by remember { mutableStateOf(false) }
    var userSearch by remember { mutableStateOf("") }
    var userToDelete by remember { mutableStateOf<AdminUserSummary?>(null) }
    var userToEdit by remember { mutableStateOf<AdminUserSummary?>(null) }

    val filteredUsers = remember(users, userSearch) {
        val q = userSearch.trim().lowercase()
        if (q.isEmpty()) users else users.filter { it.username.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Compact User Management Hero Header
        item {
            HeroGradientCard(compact = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBack != null) {
                            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr("واپس", "Back"),
                                    tint = Color.White
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ManageAccounts,
                            contentDescription = null,
                            tint = HisaabGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                tr("یوزر منیجمنٹ", "User Management"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                tr("نئے یوزر بنائیں، یوزر نیم و پاس ورڈ بدلیں یا حذف کریں", "Create accounts, update credentials & remove users"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Surface(
                        onClick = { viewModel.loadAdminUsers() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                    ) {
                        Box(
                            modifier = Modifier.padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = tr("تازہ کریں", "Refresh"),
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroMetricTile(tr("کل یوزرز", "Total Users"), users.size.toString(), Modifier.weight(1f), HisaabGold)
                    HeroMetricTile(
                        tr("ایڈمن", "Admins"),
                        users.count { it.isAdmin }.toString(),
                        Modifier.weight(1f)
                    )
                    HeroMetricTile(
                        tr("یوزرز", "Standard"),
                        users.count { !it.isAdmin }.toString(),
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Search Users Bar
        if (users.size > 2) {
            item {
                HisaabSearchBar(
                    value = userSearch,
                    onValueChange = { userSearch = it },
                    placeholder = tr("یوزر تلاش کریں...", "Search users...")
                )
            }
        }

        // 3. Registered Users Section Header + Add User Button
        item {
            SectionHeader(
                title = tr("رجسٹرڈ یوزرز", "Registered Users"),
                count = filteredUsers.size,
                trailing = {
                    val isReadOnlyAdmin = LocalIsReadOnly.current
                    Surface(
                        onClick = { showCreateUserDialog = true },
                        enabled = !isReadOnlyAdmin,
                        shape = RoundedCornerShape(10.dp),
                        color = if (isReadOnlyAdmin) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = tr("نیا یوزر", "Add User"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            )
        }

        // 4. Users List (Management Only)
        if (filteredUsers.isEmpty() && !isLoading) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ManageAccounts,
                    title = tr("کوئی یوزر موجود نہیں", "No Users Found"),
                    subtitle = tr("نیا یوزر بنانے کے لیے اوپر «نیا یوزر» بٹن دبائیں", "Tap \"Add User\" above to create a new account")
                )
            }
        } else {
            items(filteredUsers, key = { it.username }) { user ->
                AdminManageUserCard(
                    user = user,
                    onEdit = { userToEdit = user },
                    onDelete = { userToDelete = user }
                )
            }
        }
    }

    if (showCreateUserDialog) {
        var newUsername by remember { mutableStateOf("") }
        var newPassword by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var createError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreateUserDialog = false },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp).size(24.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("نیا یوزر بنائیں", "Create New User"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newUsername,
                        onValueChange = { newUsername = it; createError = null },
                        label = { Text(tr("یوزر نیم", "Username")) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; createError = null },
                        label = { Text(tr("پاس ورڈ (کم از کم 4 ہندسے)", "Password (min 4 digits)")) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (createError != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = HisaabDebitRedBg
                        ) {
                            Text(
                                createError!!,
                                color = HisaabDebitRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createAdminUser(
                            username = newUsername,
                            password = newPassword,
                            onSuccess = { showCreateUserDialog = false },
                            onError = { createError = it }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("یوزر بنائیں", "Create User"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showCreateUserDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    userToEdit?.let { target ->
        var editUsername by remember(target.username) { mutableStateOf(target.username) }
        var editPassword by remember(target.username) { mutableStateOf("") }
        var editPassVisible by remember(target.username) { mutableStateOf(false) }
        var editError by remember(target.username) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { userToEdit = null },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp).size(24.dp)
                    )
                }
            },
            title = {
                Text(
                    tr("یوزر ترمیم کریں", "Edit User Credentials"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("یوزر «${target.username}» کا یوزر نیم یا پاس ورڈ تبدیل کریں", "Update username and/or password for \"${target.username}\""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = { editUsername = it; editError = null },
                        label = { Text(tr("نیا یوزر نیم", "Username")) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPassword,
                        onValueChange = { editPassword = it; editError = null },
                        label = { Text(tr("نیا پاس ورڈ (اختیاری، 4+ ہندسے)", "New Password (optional, 4+ digits)")) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { editPassVisible = !editPassVisible }) {
                                Icon(
                                    if (editPassVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (editPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editError != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = HisaabDebitRedBg
                        ) {
                            Text(
                                text = editError!!,
                                color = HisaabDebitRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateAdminUserCredentials(
                            targetUsername = target.username,
                            newUsername = editUsername,
                            newPassword = editPassword,
                            onSuccess = { userToEdit = null },
                            onError = { editError = it }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("محفوظ کریں", "Save"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { userToEdit = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }

    userToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            shape = RoundedCornerShape(20.dp),
            icon = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HisaabDebitRedBg
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = HisaabDebitRed,
                        modifier = Modifier.padding(10.dp).size(24.dp)
                    )
                }
            },
            title = { Text(tr("یوزر حذف کریں؟", "Delete User?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    tr(
                        "کیا آپ واقعی یوزر «${target.username}» اور اس کا تمام کلاؤڈ ڈیٹا (رجسٹر، روزنامچہ، کھاتے) مستقل طور پر حذف کرنا چاہتے ہیں؟",
                        "Are you sure you want to permanently delete user \"${target.username}\" and all their cloud data?"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAdminUser(target.username)
                        userToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HisaabDebitRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("ہاں، حذف کریں", "Yes, Delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { userToDelete = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun UserInspectionDirectoryView(
    users: List<AdminUserSummary>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onInspectUser: (String) -> Unit,
    onBack: (() -> Unit)?
) {
    var userSearch by remember { mutableStateOf("") }
    val filteredUsers = remember(users, userSearch) {
        val q = userSearch.trim().lowercase()
        if (q.isEmpty()) users else users.filter { it.username.lowercase().contains(q) }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Unified Fintech Inspection Header Dashboard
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (onBack != null) {
                                Surface(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = tr("واپس", "Back"),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                            Icon(
                                Icons.Default.Visibility,
                                contentDescription = null,
                                tint = emeraldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("یوزر معائنہ اور رپورٹس", "User Inspection & Reports"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    tr("کھاتے، روزنامچہ اور رجسٹر دیکھیں اور رپورٹ پرنٹ کریں", "View Khata, Journal & Register and print reports"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.30f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(17.dp),
                                        strokeWidth = 2.dp,
                                        color = emeraldPrimary
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = tr("تازہ کریں", "Refresh"),
                                        tint = emeraldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InspectionStatTile(tr("کل یوزرز", "Users"), users.size.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                        InspectionStatTile(tr("کل کھاتے", "Khatas"), users.sumOf { it.khataCount }.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                        InspectionStatTile(tr("کل رجسٹر", "Register"), users.sumOf { it.registerCount }.toString(), emeraldPrimary, emeraldSoftBg, Modifier.weight(1f))
                    }
                }
            }
        }

        // 2. Modern Compact Search Field (User ID / Username)
        if (users.isNotEmpty()) {
            item {
                HisaabSearchBar(
                    value = userSearch,
                    onValueChange = { userSearch = it },
                    placeholder = tr("یوزر آئی ڈی یا نام تلاش کریں...", "Search by user ID or username..."),
                    compact = true
                )
            }
        }

        // 3. Section Header
        item {
            SectionHeader(
                title = tr("معائنے کے لیے یوزر منتخب کریں", "Select User to Inspect"),
                count = filteredUsers.size
            )
        }

        // 4. Compact Professional User Account Cards
        if (filteredUsers.isEmpty() && !isLoading) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Visibility,
                    title = tr("کوئی یوزر موجود نہیں", "No Users Found"),
                    subtitle = tr("کوئی یوزر اکاؤنٹ دستیاب نہیں ہے", "No user accounts available to inspect")
                )
            }
        } else {
            items(filteredUsers, key = { it.username }) { user ->
                AdminInspectUserCard(
                    user = user,
                    isDark = isDark,
                    onInspect = { onInspectUser(user.username) }
                )
            }
        }
    }
}

@Composable
private fun InspectionStatTile(
    label: String,
    value: String,
    valueColor: Color,
    containerColor: Color,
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
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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

@Composable
private fun AdminInspectUserCard(
    user: AdminUserSummary,
    isDark: Boolean,
    onInspect: () -> Unit
) {
    val initial = user.username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)
    val amberFg = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF78350F).copy(alpha = 0.40f) else Color(0xFFFEF3C7)

    Card(
        onClick = onInspect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (user.isAdmin) amberBg else emeraldSoftBg),
                    contentAlignment = Alignment.Center
                ) {
                    val photoBmp by produceState<ImageBitmap?>(
                        initialValue = BitmapMemoryCache.getBase64AvatarCached(user.profilePhotoBase64),
                        key1 = user.profilePhotoBase64
                    ) {
                        val raw = user.profilePhotoBase64
                        value = if (raw.isBlank()) null
                        else BitmapMemoryCache.getBase64AvatarCached(raw)
                            ?: withContext(Dispatchers.IO) {
                                BitmapMemoryCache.decodeBase64Avatar(raw)
                            }
                    }
                    val bmp = photoBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = user.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (user.isAdmin) amberFg else emeraldPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LtrText(
                            text = user.username,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (user.isAdmin) amberBg else emeraldSoftBg,
                            border = BorderStroke(1.dp, (if (user.isAdmin) amberFg else emeraldPrimary).copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = if (user.isAdmin) tr("ایڈمن", "Admin") else tr("یوزر", "User"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (user.isAdmin) amberFg else emeraldPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = tr("کھاتہ، روزنامچہ اور رجسٹر دیکھیں", "Khata, Roznamcha & Register records"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact unified 3-metric bar
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("کھاتے", "Khatas"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(user.khataCount.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("رجسٹر", "Register"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(user.registerCount.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("روزنامچہ", "Roznamcha"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LtrText(user.journalCount.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Surface(
                onClick = onInspect,
                shape = RoundedCornerShape(10.dp),
                color = emeraldSoftBg,
                border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = emeraldPrimary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("اندراجات دیکھیں اور رپورٹ پرنٹ کریں", "Inspect Entries & Print Reports"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = emeraldPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminManageUserCard(
    user: AdminUserSummary,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val initial = user.username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (user.isAdmin) HisaabGold else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val photoBmp by produceState<ImageBitmap?>(
                            initialValue = BitmapMemoryCache.getBase64AvatarCached(user.profilePhotoBase64),
                            key1 = user.profilePhotoBase64
                        ) {
                            val raw = user.profilePhotoBase64
                            value = if (raw.isBlank()) null
                            else BitmapMemoryCache.getBase64AvatarCached(raw)
                                ?: withContext(Dispatchers.IO) {
                                    BitmapMemoryCache.decodeBase64Avatar(raw)
                                }
                        }
                        val bmp = photoBmp
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = user.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (user.isAdmin) HisaabInk else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LtrText(
                                text = user.username,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (user.isAdmin) HisaabGold.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = if (user.isAdmin) tr("ایڈمن", "Admin") else tr("یوزر", "User"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (user.isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = if (user.isAdmin) tr("ایڈمن اکاؤنٹ", "Administrator Account") else tr("یوزر نیم یا پاس ورڈ تبدیل کریں", "Manage username, password & account"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val isReadOnlyCard = LocalIsReadOnly.current
            if (!user.isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onEdit,
                        enabled = !isReadOnlyCard,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tr("یوزر نیم / پاس ورڈ", "Edit Credentials"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        onClick = onDelete,
                        enabled = !isReadOnlyCard,
                        shape = RoundedCornerShape(10.dp),
                        color = HisaabDebitRedBg,
                        border = BorderStroke(1.dp, HisaabDebitRed.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = HisaabDebitRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                tr("حذف", "Delete"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = HisaabDebitRed
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class InspectorTab { KHATAS, REGISTER, JOURNAL }

@Composable
private fun InspectorReportFontBar(
    fontPx: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Default.FormatSize,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = tr("سائز", "Size"),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = { if (fontPx > range.first) onChange(fontPx - 1) },
                enabled = fontPx > range.first,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(16.dp))
            }
            Slider(
                value = fontPx.toFloat(),
                onValueChange = { onChange(it.toInt().coerceIn(range.first, range.last)) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first - 1).coerceAtLeast(0),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { if (fontPx < range.last) onChange(fontPx + 1) },
                enabled = fontPx < range.last,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(16.dp))
            }
            LtrText(
                text = "${fontPx}px",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun UserDataInspectorView(
    username: String,
    userState: HisaabState?,
    isLoading: Boolean,
    computeOpeningCash: (String) -> Double,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(InspectorTab.KHATAS) }
    var khataQuery by remember { mutableStateOf("") }
    var selectedKhata by remember { mutableStateOf<KhataAccount?>(null) }

    // Report preview states
    var showAllKhataReport by remember { mutableStateOf(false) }
    var showRegisterReport by remember { mutableStateOf(false) }
    var showJournalReport by remember { mutableStateOf(false) }

    // Register filter states
    var selectedRegisterPartyName by remember(username) { mutableStateOf<String?>(null) } // null = All Parties
    var registerAllDates by remember(username) { mutableStateOf(true) }
    val registerDates = remember(userState?.registerEntries) {
        userState?.registerEntries.orEmpty().map { it.entryDate }.filter { it.isNotBlank() }.distinct().sortedDescending()
    }
    var selectedRegisterDate by remember(username) {
        mutableStateOf(registerDates.firstOrNull() ?: UrduUtils.todayIso())
    }
    LaunchedEffect(registerDates) {
        if (registerDates.isNotEmpty() && selectedRegisterDate !in registerDates) {
            selectedRegisterDate = registerDates.first()
        }
    }

    // Journal filter states
    val journalDates = remember(userState?.journalEntries) {
        userState?.journalEntries.orEmpty().map { it.date }.filter { it.isNotBlank() }.distinct().sortedDescending()
    }
    var selectedJournalDate by remember(username) {
        mutableStateOf(journalDates.firstOrNull() ?: UrduUtils.todayIso())
    }
    LaunchedEffect(journalDates) {
        if (journalDates.isNotEmpty() && selectedJournalDate !in journalDates) {
            selectedJournalDate = journalDates.first()
        }
    }

    val inspectingKhata = selectedKhata
    if (inspectingKhata != null && userState != null) {
        BackHandler { selectedKhata = null }
        val khataEntries = remember(userState.khataEntries, inspectingKhata.id) {
            userState.khataEntries
                .filter { it.khataId == inspectingKhata.id }
                .sortedChronologically()
        }
        AdminKhataDetailView(
            username = username,
            account = inspectingKhata,
            entries = khataEntries,
            onBack = { selectedKhata = null }
        )
        return
    }

    val entriesByKhata = remember(userState?.khataEntries) {
        userState?.khataEntries.orEmpty().groupBy { it.khataId }
    }

    val filteredKhatas = remember(userState?.khataAccounts, khataQuery) {
        val list = userState?.khataAccounts.orEmpty()
        val q = khataQuery.trim().lowercase()
        if (q.isEmpty()) list
        else list.filter {
            it.name.lowercase().contains(q) ||
                it.code.lowercase().contains(q) ||
                it.mobile.lowercase().contains(q)
        }
    }

    val filteredRegisterEntries = remember(
        userState?.registerEntries,
        selectedRegisterPartyName,
        registerAllDates,
        selectedRegisterDate
    ) {
        userState?.registerEntries.orEmpty().filter { r ->
            val partyOk = selectedRegisterPartyName == null || r.branch == selectedRegisterPartyName
            val dateOk = registerAllDates || r.entryDate == selectedRegisterDate
            partyOk && dateOk
        }
    }

    val dayJournalEntries = remember(userState?.journalEntries, selectedJournalDate) {
        userState?.journalEntries.orEmpty().filter { it.date == selectedJournalDate }
    }
    val journalOpeningCash = remember(userState?.journalEntries, userState?.cashCounts, selectedJournalDate) {
        computeOpeningCash(selectedJournalDate)
    }
    val journalCashCount = userState?.cashCounts?.get(selectedJournalDate).orEmpty()
    val journalTotalDebit = remember(dayJournalEntries) { dayJournalEntries.sumOf { UrduUtils.parseAmount(it.debit) } }
    val journalTotalCredit = remember(dayJournalEntries) { dayJournalEntries.sumOf { UrduUtils.parseAmount(it.credit) } }
    val journalExpectedClosing = journalOpeningCash + journalTotalCredit - journalTotalDebit

    val khataSummaryTotals = remember(userState?.khataAccounts, entriesByKhata) {
        var totalRecv = BigDecimal.ZERO
        var totalPay = BigDecimal.ZERO
        val accounts = userState?.khataAccounts.orEmpty()
        val statsByAccount = HashMap<String, DoubleArray>(accounts.size)
        accounts.forEach { acc ->
            val rows = entriesByKhata[acc.id].orEmpty()
            val d = UrduUtils.sumAmounts(rows.map { it.debit })
            val c = UrduUtils.sumAmounts(rows.map { it.credit })
            val net = d.subtract(c)
            statsByAccount[acc.id] = doubleArrayOf(d.toDouble(), c.toDouble(), net.toDouble())
            if (net > BigDecimal("0.005")) totalRecv = totalRecv.add(net)
            else if (net < BigDecimal("-0.005")) totalPay = totalPay.add(net.abs())
        }
        Triple(UrduUtils.formatAmount(totalRecv), UrduUtils.formatAmount(totalPay), statsByAccount)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            HeroGradientCard(compact = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("واپس", "Back"),
                                tint = Color.White
                            )
                        }
                        Column {
                            LtrText(
                                text = username,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = tr("مکمل ریکارڈز اور رپورٹس (صرف معائنہ)", "Account Inspector & Reports (Read-Only)"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Surface(
                        onClick = { if (!isLoading) onRefresh() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                    ) {
                        Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = tr("تازہ کریں", "Refresh"),
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                if (userState != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeroMetricTile(tr("کھاتے", "Khatas"), userState.khataAccounts.size.toString(), Modifier.weight(1f), HisaabGold)
                        HeroMetricTile(tr("رجسٹر", "Register"), userState.registerEntries.size.toString(), Modifier.weight(1f))
                        HeroMetricTile(tr("روزنامچہ", "Roznamcha"), userState.journalEntries.size.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        // Sleek 3-Segment Section Tabs
        if (userState != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabSpecs = listOf(
                            Triple(InspectorTab.KHATAS, tr("کھاتے", "Khatas"), userState.khataAccounts.size),
                            Triple(InspectorTab.REGISTER, tr("رجسٹر", "Register"), userState.registerEntries.size),
                            Triple(InspectorTab.JOURNAL, tr("روزنامچہ", "Roznamcha"), userState.journalEntries.size)
                        )
                        tabSpecs.forEach { (tab, lbl, cnt) ->
                            val selected = activeTab == tab
                            Surface(
                                onClick = { activeTab = tab },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$lbl ($cnt)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (userState == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Visibility,
                    title = tr("اس یوزر کا کوئی ڈیٹا نہیں", "No Data for This User"),
                    subtitle = tr("ابھی اس اکاؤنٹ میں کوئی اندراج محفوظ نہیں ہوا", "No entries saved in this account yet")
                )
            }
        } else {
            when (activeTab) {
                InspectorTab.KHATAS -> {
                    if (userState.khataAccounts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.People,
                                title = tr("کوئی کسٹمر کھاتہ موجود نہیں", "No Customer Ledgers"),
                                subtitle = tr("اس یوزر نے ابھی کوئی کھاتہ نہیں بنایا", "This user has not created any ledgers yet")
                            )
                        }
                    } else {
                        // Khata Totals (exact BigDecimal, clean numbers only)
                        item {
                            val recvText = khataSummaryTotals.first
                            val payText = khataSummaryTotals.second
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tr("کھاتوں کا خلاصہ", "Ledgers Summary"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            color = HisaabDebitRedBg
                                        ) {
                                            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                                Text(tr("کل لینا ہے (بنام)", "Total Receivable"), style = MaterialTheme.typography.labelSmall, color = HisaabDebitRed)
                                                LtrText(
                                                    text = recvText,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = HisaabDebitRed
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            color = HisaabCreditGreenBg
                                        ) {
                                            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                                Text(tr("کل دینا ہے (جمع)", "Total Payable"), style = MaterialTheme.typography.labelSmall, color = HisaabCreditGreen)
                                                LtrText(
                                                    text = payText,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = HisaabCreditGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Search box for customer ledgers
                        item {
                            HisaabSearchBar(
                                value = khataQuery,
                                onValueChange = { khataQuery = it },
                                placeholder = tr("کسٹمر کا نام یا کوڈ تلاش کریں...", "Search customer name or code...")
                            )
                        }

                        item {
                            SectionHeader(
                                title = tr("کسٹمر کھاتے", "Customer Accounts"),
                                count = filteredKhatas.size,
                                trailing = {
                                    Surface(
                                        onClick = { showAllKhataReport = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Description,
                                                contentDescription = tr("فہرست رپورٹ", "List Report"),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = tr("فہرست رپورٹ", "List Report"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            )
                        }

                        // Individual Customer Khata Cards
                        items(filteredKhatas, key = { it.id }) { acc ->
                            val rows = entriesByKhata[acc.id].orEmpty()
                            val stats = khataSummaryTotals.third[acc.id]
                            val totalDebit = stats?.get(0) ?: 0.0
                            val totalCredit = stats?.get(1) ?: 0.0
                            val net = stats?.get(2) ?: 0.0
                            val (statusText, statusColor, statusBg) = when {
                                net > 0.005 -> Triple(tr("لینا ہے (بنام)", "Receivable"), HisaabDebitRed, HisaabDebitRedBg)
                                net < -0.005 -> Triple(tr("دینا ہے (جمع)", "Payable"), HisaabCreditGreen, HisaabCreditGreenBg)
                                else -> Triple(tr("برابر", "Settled"), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                            }
                            Card(
                                onClick = { selectedKhata = acc },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = acc.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            LtrText(
                                                text = "${acc.code} · ${rows.size} ${tr("اندراجات", "entries")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = statusBg
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                LtrText(
                                                    text = UrduUtils.formatAmount(abs(net)),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = statusColor
                                                )
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = statusColor
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${tr("کل بنام:", "Banam:")} ${UrduUtils.formatAmount(totalDebit)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = HisaabDebitRed
                                        )
                                        Text(
                                            text = "${tr("کل جمع:", "Jama:")} ${UrduUtils.formatAmount(totalCredit)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = HisaabCreditGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                InspectorTab.REGISTER -> {
                    // Party pills + Date filter + Report button
                    if (userState.parties.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val allSelected = selectedRegisterPartyName == null
                                Surface(
                                    onClick = { selectedRegisterPartyName = null },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = tr("تمام پارٹیز", "All Parties"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (allSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                userState.parties.forEach { party ->
                                    val sel = selectedRegisterPartyName == party.name
                                    Surface(
                                        onClick = { selectedRegisterPartyName = party.name },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                    ) {
                                        Text(
                                            text = party.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = { registerAllDates = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (registerAllDates) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = tr("تمام تاریخیں", "All Dates"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (registerAllDates) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = { registerAllDates = false },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (!registerAllDates) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = if (!registerAllDates) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            LtrText(
                                                text = UrduUtils.formatDisplayDate(selectedRegisterDate),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (!registerAllDates) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (!registerAllDates) {
                                        IconButton(
                                            onClick = { selectedRegisterDate = UrduUtils.shiftDate(selectedRegisterDate, -1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { selectedRegisterDate = UrduUtils.shiftDate(selectedRegisterDate, 1) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { showRegisterReport = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Description,
                                            contentDescription = tr("رپورٹ", "Report"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = tr("رپورٹ", "Report"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredRegisterEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Book,
                                title = tr("کوئی رجسٹر اندراج نہیں", "No Register Entries"),
                                subtitle = tr("منتخب کردہ فلٹر میں کوئی اندراج موجود نہیں", "No register entries found for this filter")
                            )
                        }
                    } else {
                        val partyCurrencyMap = userState.parties.associate { it.name to it.currency }
                        items(filteredRegisterEntries, key = { it.id }) { r ->
                            val rowCurrCode = (partyCurrencyMap[r.branch] ?: "pkr").lowercase(java.util.Locale.ENGLISH)
                            val rowCurrLabel = UrduUtils.currencyLabel(rowCurrCode)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            listOf(r.sender, r.receiver).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { tr("اندراج", "Entry") },
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        LtrText(
                                            UrduUtils.formatDisplayDate(r.entryDate),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${tr("درہم:", "AED:")} ${UrduUtils.formatAmountString(r.aed).ifBlank { "0" }}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "$rowCurrLabel: ${UrduUtils.formatAmountString(r.pkr).ifBlank { "0" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                InspectorTab.JOURNAL -> {
                    // Date Navigator + Report Button
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { selectedJournalDate = UrduUtils.shiftDate(selectedJournalDate, -1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.CalendarMonth,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                LtrText(
                                                    text = UrduUtils.formatDisplayDate(selectedJournalDate),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { selectedJournalDate = UrduUtils.shiftDate(selectedJournalDate, 1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                                        }
                                    }
                                    Surface(
                                        onClick = { showJournalReport = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Description,
                                                contentDescription = tr("رپورٹ", "Report"),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = tr("رپورٹ", "Report"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricChip(tr("سابقہ", "Opening"), UrduUtils.formatAmount(journalOpeningCash), Modifier.weight(1f))
                                    MetricChip(tr("جمع", "Credit"), UrduUtils.formatAmount(journalTotalCredit), Modifier.weight(1f))
                                    MetricChip(tr("بنام", "Debit"), UrduUtils.formatAmount(journalTotalDebit), Modifier.weight(1f))
                                    MetricChip(tr("بقایا", "Closing"), UrduUtils.formatAmount(journalExpectedClosing), Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (dayJournalEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = tr("اس تاریخ کا کوئی روزنامچہ نہیں", "No Roznamcha Entries for This Date"),
                                subtitle = tr("اوپر تیر کے بٹن سے دوسری تاریخ منتخب کریں", "Use the date arrows above to view another date")
                            )
                        }
                    } else {
                        items(dayJournalEntries, key = { it.id }) { j ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            j.detail.ifBlank { tr("اندراج", "Entry") },
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        LtrText(
                                            UrduUtils.formatDisplayDate(j.date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "${tr("بنام:", "Banam:")} ${UrduUtils.formatAmountString(j.debit).ifBlank { "0" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HisaabDebitRed
                                        )
                                        Text(
                                            "${tr("جمع:", "Jama:")} ${UrduUtils.formatAmountString(j.credit).ifBlank { "0" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = HisaabCreditGreen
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

    // All Customers List Report Preview Dialog
    if (showAllKhataReport && userState != null) {
        var allKhataFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedAllKhataFontSize(context)) }
        val reportAccounts = userState.khataAccounts
        val reportTitle = userState.settings.title.ifBlank { username }
        val filterLbl = "تمام کھاتے"
        val html = remember(reportTitle, reportAccounts, userState.khataEntries, filterLbl, allKhataFontPx) {
            HisaabPrintManager.buildAllKhataListHtml(
                title = reportTitle,
                accounts = reportAccounts,
                entries = userState.khataEntries,
                filterLabel = filterLbl,
                fontSizePx = allKhataFontPx
            )
        }
        PrintPreviewDialog(
            title = "${tr("تمام کھاتوں کی فہرست", "All Customers List")} — $username",
            html = html,
            onDismiss = { showAllKhataReport = false },
            onSharePdf = {
                HisaabPrintManager.shareAllKhataListPdf(context, reportTitle, reportAccounts, userState.khataEntries, filterLbl, allKhataFontPx)
            },
            onShareJpg = {
                HisaabPrintManager.shareAllKhataListJpg(context, reportTitle, reportAccounts, userState.khataEntries, filterLbl, allKhataFontPx)
            },
            onPrint = {
                HisaabPrintManager.printAllKhataList(context, reportTitle, reportAccounts, userState.khataEntries, filterLbl, allKhataFontPx)
            },
            headerContent = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(tr("ٹیکسٹ سائز", "Text Size"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = {
                                val next = (allKhataFontPx - 1).coerceIn(9, 24)
                                allKhataFontPx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                        }
                        Slider(
                            value = allKhataFontPx.toFloat(),
                            onValueChange = { v ->
                                val next = v.toInt().coerceIn(9, 24)
                                allKhataFontPx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            valueRange = 9f..24f,
                            steps = 14,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val next = (allKhataFontPx + 1).coerceIn(9, 24)
                                allKhataFontPx = next
                                HisaabPrintManager.saveAllKhataFontSize(context, next)
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                        }
                        LtrText("${allKhataFontPx}px", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
    }

    // Register Report Preview Dialog
    if (showRegisterReport && userState != null) {
        var registerFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedRegisterFontSize(context)) }
        val selectedParty = userState.parties.firstOrNull { it.name == selectedRegisterPartyName }
        val selectedPartyName = selectedParty?.name
        val dateLabel = if (registerAllDates) tr("تمام تاریخیں", "All Dates") else UrduUtils.formatDisplayDate(selectedRegisterDate)
        val reportTitle = userState.settings.title.ifBlank { username }
        val currencyCode = selectedParty?.currency ?: "pkr"
        val html = remember(reportTitle, selectedPartyName, dateLabel, currencyCode, filteredRegisterEntries, registerFontPx) {
            HisaabPrintManager.buildRegisterHtml(
                title = reportTitle,
                partyName = selectedPartyName,
                dateLabel = dateLabel,
                currencyCode = currencyCode,
                entries = filteredRegisterEntries,
                fontSizePx = registerFontPx,
                forPreview = true
            )
        }
        PrintPreviewDialog(
            title = "${tr("رجسٹر رپورٹ", "Register Report")} — $username",
            html = html,
            viewportWidth = 1122,
            onDismiss = { showRegisterReport = false },
            onSharePdf = {
                HisaabPrintManager.shareRegisterPdf(context, reportTitle, selectedPartyName, dateLabel, currencyCode, filteredRegisterEntries, registerFontPx)
            },
            onShareJpg = {
                HisaabPrintManager.shareRegisterJpg(context, reportTitle, selectedPartyName, dateLabel, currencyCode, filteredRegisterEntries, registerFontPx)
            },
            onPrint = {
                HisaabPrintManager.printRegister(context, reportTitle, selectedPartyName, dateLabel, currencyCode, filteredRegisterEntries, registerFontPx)
            },
            headerContent = {
                InspectorReportFontBar(
                    fontPx = registerFontPx,
                    range = 8..22,
                    onChange = {
                        registerFontPx = it
                        HisaabPrintManager.saveRegisterFontSize(context, it)
                    }
                )
            }
        )
    }

    // Journal Report Preview Dialog
    if (showJournalReport && userState != null) {
        var journalFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedJournalFontSize(context)) }
        val html = remember(selectedJournalDate, journalOpeningCash, journalCashCount, dayJournalEntries, journalFontPx) {
            HisaabPrintManager.buildJournalHtml(
                dateIso = selectedJournalDate,
                openingCash = journalOpeningCash,
                cashCount = journalCashCount,
                entries = dayJournalEntries,
                fontSizePx = journalFontPx
            )
        }
        PrintPreviewDialog(
            title = "${tr("روزنامچہ رپورٹ", "Roznamcha Report")} — $username",
            html = html,
            onDismiss = { showJournalReport = false },
            onSharePdf = {
                HisaabPrintManager.shareJournalPdf(context, selectedJournalDate, journalOpeningCash, journalCashCount, dayJournalEntries, journalFontPx)
            },
            onShareJpg = {
                HisaabPrintManager.shareJournalJpg(context, selectedJournalDate, journalOpeningCash, journalCashCount, dayJournalEntries, journalFontPx)
            },
            onPrint = {
                HisaabPrintManager.printJournal(context, selectedJournalDate, journalOpeningCash, journalCashCount, dayJournalEntries, journalFontPx)
            },
            headerContent = {
                InspectorReportFontBar(
                    fontPx = journalFontPx,
                    range = 9..24,
                    onChange = {
                        journalFontPx = it
                        HisaabPrintManager.saveJournalFontSize(context, it)
                    }
                )
            }
        )
    }
}

@Composable
private fun AdminKhataDetailView(
    username: String,
    account: KhataAccount,
    entries: List<KhataEntry>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showStatementReport by remember { mutableStateOf(false) }

    val totalDebit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.debit) } }
    val totalCredit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.credit) } }
    val net = totalDebit - totalCredit

    val rowsWithRunning = remember(entries) {
        var running = 0.0
        entries.map { e ->
            running += UrduUtils.parseAmount(e.debit) - UrduUtils.parseAmount(e.credit)
            e to running
        }.reversed() // newest first
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            HeroGradientCard(compact = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("واپس", "Back"),
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LtrText(
                            text = "$username · ${account.code}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HisaabGold
                        )
                    }
                    Surface(
                        onClick = { showStatementReport = true },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = tr("رپورٹ", "Report"),
                                tint = HisaabGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tr("رپورٹ", "Report"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeroMetricTile(tr("کل بنام", "Total Banam"), UrduUtils.formatAmount(totalDebit), Modifier.weight(1f))
                    HeroMetricTile(tr("کل جمع", "Total Jama"), UrduUtils.formatAmount(totalCredit), Modifier.weight(1f))
                    HeroMetricTile(
                        when {
                            net > 0.005 -> tr("لینا ہے", "Receivable")
                            net < -0.005 -> tr("دینا ہے", "Payable")
                            else -> tr("برابر", "Settled")
                        },
                        UrduUtils.formatAmount(abs(net)),
                        Modifier.weight(1f),
                        HisaabGold
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = tr("کھاتہ اندراجات", "Khata Entries"),
                count = rowsWithRunning.size
            )
        }

        if (rowsWithRunning.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.People,
                    title = tr("کوئی اندراج نہیں", "No Entries"),
                    subtitle = tr("اس کھاتے میں ابھی کوئی اندراج نہیں ہے", "No entries recorded in this ledger yet")
                )
            }
        } else {
            items(rowsWithRunning, key = { it.first.id }) { (entry, runningBal) ->
                val d = UrduUtils.parseAmount(entry.debit)
                val c = UrduUtils.parseAmount(entry.credit)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.detail.ifBlank { if (d > 0) tr("بنام", "Banam") else tr("جمع", "Jama") },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            LtrText(
                                text = UrduUtils.formatDisplayDate(entry.date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (d > 0) {
                                Text(
                                    text = "${tr("بنام:", "Banam:")} ${UrduUtils.formatAmount(d)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = HisaabDebitRed
                                )
                            } else {
                                Text(
                                    text = "${tr("جمع:", "Jama:")} ${UrduUtils.formatAmount(c)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = HisaabCreditGreen
                                )
                            }
                            val balTag = when {
                                runningBal > 0.005 -> tr("بنام", "Banam")
                                runningBal < -0.005 -> tr("جمع", "Jama")
                                else -> tr("برابر", "Settled")
                            }
                            Text(
                                text = "${tr("بقایا:", "Bal:")} ${UrduUtils.formatAmount(abs(runningBal))} ($balTag)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    runningBal > 0.005 -> HisaabDebitRed
                                    runningBal < -0.005 -> HisaabCreditGreen
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Customer Statement Report Preview Dialog
    if (showStatementReport) {
        var khataFontPx by remember { mutableIntStateOf(HisaabPrintManager.getSavedKhataFontSize(context)) }
        val html = remember(account, entries, khataFontPx) {
            HisaabPrintManager.buildKhataHtml(
                account = account,
                entries = entries,
                openingBalance = 0.0,
                showOpeningRow = false,
                fontSizePx = khataFontPx
            )
        }
        PrintPreviewDialog(
            title = "${account.name} — ${tr("اسٹیٹمنٹ", "Statement")}",
            html = html,
            onDismiss = { showStatementReport = false },
            onSharePdf = {
                HisaabPrintManager.shareKhataPdf(context, account, entries, 0.0, false, khataFontPx)
            },
            onShareJpg = {
                HisaabPrintManager.shareKhataJpg(context, account, entries, 0.0, false, khataFontPx)
            },
            onPrint = {
                HisaabPrintManager.printKhataStatement(context, account, entries, 0.0, false, khataFontPx)
            },
            headerContent = {
                InspectorReportFontBar(
                    fontPx = khataFontPx,
                    range = 9..24,
                    onChange = {
                        khataFontPx = it
                        HisaabPrintManager.saveKhataFontSize(context, it)
                    }
                )
            }
        )
    }
}
