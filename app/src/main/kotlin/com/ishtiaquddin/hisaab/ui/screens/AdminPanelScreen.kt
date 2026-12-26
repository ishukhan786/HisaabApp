package com.ishtiaquddin.hisaab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.ishtiaquddin.hisaab.ui.tr
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HeroGradientCard
import com.ishtiaquddin.hisaab.ui.components.HeroMetricTile
import com.ishtiaquddin.hisaab.ui.components.HisaabSearchBar
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.MetricChip
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreen
import com.ishtiaquddin.hisaab.ui.theme.HisaabCreditGreenBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRed
import com.ishtiaquddin.hisaab.ui.theme.HisaabDebitRedBg
import com.ishtiaquddin.hisaab.ui.theme.HisaabGold
import com.ishtiaquddin.hisaab.ui.theme.HisaabInk
import com.ishtiaquddin.hisaab.util.UrduUtils
import kotlin.math.abs

@Composable
fun AdminPanelScreen(
    viewModel: HisaabViewModel,
    onBack: (() -> Unit)? = null
) {
    val users by viewModel.adminUsers.collectAsState()
    val isLoading by viewModel.adminLoading.collectAsState()
    val inspected by viewModel.inspectedUser.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadAdminUsers()
    }

    val currentInspected = inspected
    if (currentInspected != null) {
        UserDataInspectorView(
            username = currentInspected.first,
            userState = currentInspected.second,
            isLoading = isLoading,
            onRefresh = { viewModel.inspectUserData(currentInspected.first) },
            onBack = { viewModel.closeInspectedUser() }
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
        // 1. Compact Admin Hero Header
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
                            Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = HisaabGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                tr("ایڈمن پینل", "Admin Panel"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                tr("یوزرز منیج کریں اور کھاتوں کا معائنہ کریں", "Manage users & inspect all ledgers"),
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
                    HeroMetricTile(tr("کل یوزرز", "Users"), users.size.toString(), Modifier.weight(1f), HisaabGold)
                    HeroMetricTile(
                        tr("کل کھاتے", "Khatas"),
                        users.sumOf { it.khataCount }.toString(),
                        Modifier.weight(1f)
                    )
                    HeroMetricTile(
                        tr("کل رجسٹر", "Register"),
                        users.sumOf { it.registerCount }.toString(),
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
                    Surface(
                        onClick = { showCreateUserDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary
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

        // 4. Users List
        if (filteredUsers.isEmpty() && !isLoading) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AdminPanelSettings,
                    title = tr("کوئی یوزر موجود نہیں", "No Users Found"),
                    subtitle = tr("نیا یوزر بنانے کے لیے اوپر «نیا یوزر» بٹن دبائیں", "Tap \"Add User\" above to create a new account")
                )
            }
        } else {
            items(filteredUsers, key = { it.username }) { user ->
                AdminUserCard(
                    user = user,
                    onInspect = { viewModel.inspectUserData(user.username) },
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
private fun AdminUserCard(
    user: AdminUserSummary,
    onInspect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val initial = user.username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    Card(
        onClick = onInspect,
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
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (user.isAdmin) HisaabInk else MaterialTheme.colorScheme.onPrimaryContainer
                        )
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
                            text = tr("ڈیٹا دیکھنے کے لیے کلک کریں", "Tap to inspect account data"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!user.isAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onEdit,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = tr("یوزر ترمیم", "Edit User"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(7.dp).size(17.dp)
                            )
                        }
                        Surface(
                            onClick = onDelete,
                            shape = RoundedCornerShape(10.dp),
                            color = HisaabDebitRedBg
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = tr("یوزر حذف کریں", "Delete User"),
                                tint = HisaabDebitRed,
                                modifier = Modifier.padding(7.dp).size(17.dp)
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricChip(tr("کھاتے", "Khatas"), user.khataCount.toString(), Modifier.weight(1f))
                MetricChip(tr("رجسٹر", "Register"), user.registerCount.toString(), Modifier.weight(1f))
                MetricChip(tr("روزنامچہ", "Journal"), user.journalCount.toString(), Modifier.weight(1f))
            }

            Surface(
                onClick = onInspect,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("مکمل کھاتے اور ڈیٹا دیکھیں", "Inspect Khatas & Records"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private enum class InspectorTab { KHATAS, REGISTER, JOURNAL }

@Composable
private fun UserDataInspectorView(
    username: String,
    userState: HisaabState?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(InspectorTab.KHATAS) }
    var khataQuery by remember { mutableStateOf("") }
    var selectedKhata by remember { mutableStateOf<KhataAccount?>(null) }

    val inspectingKhata = selectedKhata
    if (inspectingKhata != null && userState != null) {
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
                                text = tr("مکمل ریکارڈز (صرف دیکھنے کے لیے)", "Account Inspector (Read-Only)"),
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
                        HeroMetricTile(tr("روزنامچہ", "Journal"), userState.journalEntries.size.toString(), Modifier.weight(1f))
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
                            Triple(InspectorTab.JOURNAL, tr("روزنامچہ", "Journal"), userState.journalEntries.size)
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
                    icon = Icons.Default.AdminPanelSettings,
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
                        // Totals per currency (AED / PKR)
                        val currencyGroups = userState.khataAccounts.groupBy { if (it.currency == "aed") "aed" else "pkr" }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                currencyGroups.forEach { (curr, accounts) ->
                                    var totalRecv = 0.0
                                    var totalPay = 0.0
                                    accounts.forEach { acc ->
                                        val rows = entriesByKhata[acc.id].orEmpty()
                                        val net = rows.sumOf { UrduUtils.parseAmount(it.debit) - UrduUtils.parseAmount(it.credit) }
                                        if (net > 0.005) totalRecv += net
                                        else if (net < -0.005) totalPay += abs(net)
                                    }
                                    val currTag = if (curr == "aed") tr("درہم (AED)", "AED") else tr("روپیہ (PKR)", "PKR")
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
                                                text = "${tr("کھاتوں کا خلاصہ", "Ledgers Summary")} — $currTag",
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
                                                            text = UrduUtils.formatAmount(totalRecv),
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
                                                            text = UrduUtils.formatAmount(totalPay),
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
                                count = filteredKhatas.size
                            )
                        }

                        // Individual Customer Khata Cards
                        items(filteredKhatas, key = { it.id }) { acc ->
                            val rows = entriesByKhata[acc.id].orEmpty()
                            val totalDebit = rows.sumOf { UrduUtils.parseAmount(it.debit) }
                            val totalCredit = rows.sumOf { UrduUtils.parseAmount(it.credit) }
                            val net = totalDebit - totalCredit
                            val currLabel = if (acc.currency == "aed") tr("درہم", "AED") else tr("روپیہ", "PKR")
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
                                                text = "${acc.code} · $currLabel · ${rows.size} ${tr("اندراجات", "entries")}",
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
                    if (userState.registerEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Book,
                                title = tr("کوئی رجسٹر اندراج نہیں", "No Register Entries"),
                                subtitle = tr("اس یوزر کے رجسٹر میں کوئی اندراج موجود نہیں", "No register entries saved yet")
                            )
                        }
                    } else {
                        items(userState.registerEntries.take(80), key = { it.id }) { r ->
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
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        LtrText(
                                            UrduUtils.formatDisplayDate(r.entryDate),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${tr("درہم:", "AED:")} ${UrduUtils.formatAmountString(r.aed).ifBlank { "0" }}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "${tr("روپیہ:", "PKR:")} ${UrduUtils.formatAmountString(r.pkr).ifBlank { "0" }}",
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
                    if (userState.journalEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = tr("کوئی روزنامچہ اندراج نہیں", "No Journal Entries"),
                                subtitle = tr("اس یوزر کے روزنامچہ میں کوئی اندراج موجود نہیں", "No journal entries saved yet")
                            )
                        }
                    } else {
                        items(userState.journalEntries.reversed().take(80), key = { it.id }) { j ->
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
}

@Composable
private fun AdminKhataDetailView(
    username: String,
    account: KhataAccount,
    entries: List<KhataEntry>,
    onBack: () -> Unit
) {
    val totalDebit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.debit) } }
    val totalCredit = remember(entries) { entries.sumOf { UrduUtils.parseAmount(it.credit) } }
    val net = totalDebit - totalCredit
    val currLabel = if (account.currency == "aed") tr("درہم", "AED") else tr("روپیہ", "PKR")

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
                            text = "$username · ${account.code} · $currLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = HisaabGold
                        )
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
}
