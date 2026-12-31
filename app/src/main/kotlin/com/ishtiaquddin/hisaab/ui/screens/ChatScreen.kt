package com.ishtiaquddin.hisaab.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.ishtiaquddin.hisaab.util.BitmapMemoryCache
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ishtiaquddin.hisaab.data.ChatE2EECrypto
import com.ishtiaquddin.hisaab.data.ChatMessageItem
import com.ishtiaquddin.hisaab.data.ChatThreadSummary
import com.ishtiaquddin.hisaab.data.PeerKeyPinStatus
import com.ishtiaquddin.hisaab.ui.HisaabViewModel
import com.ishtiaquddin.hisaab.ui.components.EmptyStateCard
import com.ishtiaquddin.hisaab.ui.components.HisaabSearchBar
import com.ishtiaquddin.hisaab.ui.components.LtrText
import com.ishtiaquddin.hisaab.ui.components.SectionHeader
import com.ishtiaquddin.hisaab.ui.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ChatScreen(
    viewModel: HisaabViewModel
) {
    val threads by viewModel.chatThreads.collectAsState()
    val activePeer by viewModel.activeChatPeer.collectAsState()
    val messages by viewModel.chatMessages.collectAsState()
    val peerOnline by viewModel.chatPeerOnline.collectAsState()
    val peerLastSeenMs by viewModel.chatPeerLastSeenMs.collectAsState()
    val peerTyping by viewModel.chatPeerTyping.collectAsState()
    val isLoading by viewModel.chatLoading.collectAsState()
    val isSending by viewModel.chatSending.collectAsState()
    val mediaPaths by viewModel.chatMediaPaths.collectAsState()
    val unavailableMediaIds by viewModel.chatMediaUnavailable.collectAsState()
    val peerKeyWarning by viewModel.chatPeerKeyWarning.collectAsState()
    val peerTrustStatus by viewModel.chatPeerTrustStatus.collectAsState()
    val safetyNumber by viewModel.chatSafetyNumber.collectAsState()
    val safetyNumberPayload by viewModel.chatSafetyNumberPayload.collectAsState()
    val chatReactions by viewModel.chatReactions.collectAsState()
    val replyingTo by viewModel.replyingToMessage.collectAsState()
    val myUsername by viewModel.loggedInUsername.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshChatThreads()
    }

    val currentPeer = activePeer
    if (currentPeer != null) {
        BackHandler { viewModel.closeChatPeer() }
        val peerInfo = remember(threads, currentPeer) {
            threads.find { it.username.equals(currentPeer, ignoreCase = true) }
        }
        ChatConversationView(
            peerUsername = peerInfo?.username ?: currentPeer,
            peerPhotoBase64 = peerInfo?.profilePhotoBase64.orEmpty(),
            peerIsAdmin = peerInfo?.isAdmin == true,
            isOnline = peerOnline,
            lastSeenMs = peerLastSeenMs,
            isTyping = peerTyping,
            messages = messages,
            chatReactions = chatReactions,
            replyingTo = replyingTo,
            myUsername = myUsername,
            mediaPaths = mediaPaths,
            unavailableMediaIds = unavailableMediaIds,
            peerKeyWarning = peerKeyWarning,
            peerTrustStatus = peerTrustStatus,
            safetyNumber = safetyNumber,
            safetyNumberPayload = safetyNumberPayload,
            onAcceptNewKeyUnverified = { viewModel.acceptChangedPeerKeyUnverified() },
            onVerifyAndAcceptNewKey = { candidate -> viewModel.verifyAndAcceptChangedPeerKey(candidate) },
            onVerifySafetyNumber = { candidate -> viewModel.verifyCurrentPeerSafetyNumber(candidate) },
            isLoading = isLoading,
            isSending = isSending,
            onBack = { viewModel.closeChatPeer() },
            onRefresh = { viewModel.refreshActiveChat() },
            onTypingChanged = { viewModel.onChatInputChanged(it) },
            onSend = { viewModel.sendChatMessage(it) },
            onSetReplyingTo = { msg -> viewModel.setReplyingTo(msg) },
            onClearReplyingTo = { viewModel.clearReplyingTo() },
            onReactToMessage = { msg, emoji -> viewModel.reactToChatMessage(msg, emoji) },
            onSendPhoto = { uri -> viewModel.sendChatPhoto(uri) },
            onBeforeExternalPicker = { viewModel.suppressNextAppLockForExternalFlow() },
            onSendVoice = { file, durationMs -> viewModel.sendChatVoice(file, durationMs) },
            onPlayVoiceStartTone = { viewModel.playVoiceStartTone() },
            onPlayVoiceSendTone = { viewModel.playVoiceSendTone() },
            onDeleteMessage = { msg, forEveryone -> viewModel.deleteChatMessage(msg, forEveryone) },
            onSavePhotoToGallery = { path -> viewModel.saveChatPhotoToGallery(path) },
            onEnsureMediaLoaded = { mediaId, mediaType, durationMs, fromMe ->
                viewModel.ensureChatMediaLoaded(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    durationMs = durationMs,
                    peerUsername = peerInfo?.username ?: currentPeer,
                    isFromMe = fromMe
                )
            }
        )
        return
    }

    var search by remember { mutableStateOf("") }
    val filteredThreads = remember(threads, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) threads else threads.filter { it.username.lowercase().contains(q) }
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)
    val onlineCount = remember(threads) { threads.count { it.isOnline } }
    val unreadTotal = remember(threads) { threads.sumOf { it.unreadCount } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. E2EE Security + Live Presence Summary Pill
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = emeraldSoftBg,
                border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = emeraldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tr("اینڈ ٹو اینڈ انکرپٹڈ چیٹ", "End-to-End Encrypted Chat"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = emeraldPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (onlineCount > 0) Color(0xFF16A34A) else Color(0xFF94A3B8))
                                )
                                LtrText(
                                    text = "$onlineCount ${tr("آن لائن", "Online")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (unreadTotal > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = emeraldPrimary
                            ) {
                                LtrText(
                                    text = "$unreadTotal ${tr("نئے", "New")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Search + Refresh Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    HisaabSearchBar(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = tr("یوزر تلاش کریں...", "Search user..."),
                        compact = true
                    )
                }
                Surface(
                    onClick = { viewModel.refreshChatThreads() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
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
        }

        item {
            SectionHeader(
                title = tr("ٹیم ممبرز", "Team Members"),
                count = filteredThreads.size
            )
        }

        if (filteredThreads.isEmpty() && !isLoading) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = tr("کوئی یوزر موجود نہیں", "No Users Available"),
                    subtitle = tr("دوسرے یوزرز بننے کے بعد آپ یہاں چیٹ کر سکتے ہیں", "Other registered users will appear here for chat")
                )
            }
        } else {
            items(filteredThreads, key = { it.username }) { thread ->
                ChatThreadCard(
                    thread = thread,
                    isDark = isDark,
                    onClick = { viewModel.openChatWith(thread.username) }
                )
            }
        }
    }
}

@Composable
private fun ChatThreadCard(
    thread: ChatThreadSummary,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)
    val amberFg = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF78350F).copy(alpha = 0.40f) else Color(0xFFFEF3C7)
    val timeLabel = remember(thread.lastMessageAtMs) {
        if (thread.lastMessageAtMs <= 0L) ""
        else runCatching {
            val z = ZoneId.systemDefault()
            val dt = Instant.ofEpochMilli(thread.lastMessageAtMs).atZone(z)
            val today = LocalDate.now(z)
            if (dt.toLocalDate() == today) {
                dt.format(DateTimeFormatter.ofPattern("hh:mm a"))
            } else {
                dt.format(DateTimeFormatter.ofPattern("dd MMM"))
            }
        }.getOrDefault("")
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (thread.unreadCount > 0) 1.3.dp else 1.dp,
            color = if (thread.unreadCount > 0) emeraldPrimary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChatUserAvatar(
                username = thread.username,
                isAdmin = thread.isAdmin,
                profilePhotoBase64 = thread.profilePhotoBase64,
                isOnline = thread.isOnline,
                isDark = isDark,
                sizeDp = 48
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        LtrText(
                            text = thread.username,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (thread.isAdmin) amberBg else emeraldSoftBg
                        ) {
                            Text(
                                text = if (thread.isAdmin) tr("ایڈمن", "Admin") else tr("یوزر", "User"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (thread.isAdmin) amberFg else emeraldPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (timeLabel.isNotBlank()) {
                        LtrText(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontWeight = if (thread.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (thread.unreadCount > 0) emeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewText = when {
                        thread.isTyping -> tr("ٹائپ کر رہے ہیں...", "typing...")
                        thread.lastMessage.startsWith("MEDIA1:image:") -> {
                            val label = tr("📷 تصویر", "📷 Photo")
                            if (thread.lastMessageFromMe) "${tr("آپ:", "You:")} $label" else label
                        }
                        thread.lastMessage.startsWith("MEDIA1:voice:") -> {
                            val label = tr("🎤 وائس میسج", "🎤 Voice message")
                            if (thread.lastMessageFromMe) "${tr("آپ:", "You:")} $label" else label
                        }
                        thread.lastMessage.isNotBlank() -> {
                            if (thread.lastMessageFromMe) "${tr("آپ:", "You:")} ${thread.lastMessage}"
                            else thread.lastMessage
                        }
                        thread.isOnline -> tr("آن لائن · بات چیت کے لیے تیار", "Online · Available to chat")
                        thread.lastSeenMs > 0L -> formatChatLastSeen(thread.lastSeenMs)
                        else -> tr("پیغام بھیجنے کے لیے کلک کریں", "Tap to start encrypted chat")
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                        fontWeight = if (thread.isTyping || thread.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            thread.isTyping -> emeraldPrimary
                            thread.unreadCount > 0 -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (thread.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = emeraldPrimary
                        ) {
                            LtrText(
                                text = thread.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatConversationView(
    peerUsername: String,
    peerPhotoBase64: String,
    peerIsAdmin: Boolean,
    isOnline: Boolean,
    lastSeenMs: Long,
    isTyping: Boolean,
    messages: List<ChatMessageItem>,
    chatReactions: Map<String, Map<String, String>>,
    replyingTo: ChatMessageItem?,
    myUsername: String,
    mediaPaths: Map<String, String>,
    unavailableMediaIds: Set<String>,
    peerKeyWarning: PeerKeyPinStatus.KeyChanged?,
    peerTrustStatus: PeerKeyPinStatus,
    safetyNumber: String,
    safetyNumberPayload: String,
    onAcceptNewKeyUnverified: () -> Unit,
    onVerifyAndAcceptNewKey: (candidateSafetyNumber: String) -> Boolean,
    onVerifySafetyNumber: (candidateSafetyNumber: String) -> Boolean,
    isLoading: Boolean,
    isSending: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTypingChanged: (String) -> Unit,
    onSend: (String) -> Unit,
    onSetReplyingTo: (ChatMessageItem) -> Unit,
    onClearReplyingTo: () -> Unit,
    onReactToMessage: (ChatMessageItem, String) -> Unit,
    onSendPhoto: (Uri) -> Unit,
    onBeforeExternalPicker: () -> Unit,
    onSendVoice: (File, Long) -> Unit,
    onPlayVoiceStartTone: () -> Unit,
    onPlayVoiceSendTone: () -> Unit,
    onDeleteMessage: (ChatMessageItem, Boolean) -> Unit,
    onSavePhotoToGallery: (String) -> Unit,
    onEnsureMediaLoaded: (mediaId: String, mediaType: String, durationMs: Long, fromMe: Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)
    var inputText by remember(peerUsername) { mutableStateOf("") }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<ChatMessageItem?>(null) }
    var actionCandidate by remember { mutableStateOf<ChatMessageItem?>(null) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var isLockedRecording by remember { mutableStateOf(false) }
    var slideCancelHint by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }
    var recordingStartMs by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()
    val latestIsSending by rememberUpdatedState(isSending)
    val latestIsRecording by rememberUpdatedState(isRecordingVoice)
    val latestIsLocked by rememberUpdatedState(isLockedRecording)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && !isSending) onSendPhoto(uri)
    }

    fun startVoiceRecording() {
        runCatching { activeRecorder?.release() }
        activeRecorder = null
        activeRecordingFile = null
        var recorder: MediaRecorder? = null
        var outFile: File? = null
        runCatching {
            onPlayVoiceStartTone()
            outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder!!.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32000)
                setAudioSamplingRate(16000)
                setMaxDuration(60_000)
                setOutputFile(outFile!!.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeRecordingFile = outFile
            recordingStartMs = System.currentTimeMillis()
            recordingSeconds = 0
            isRecordingVoice = true
        }.onFailure {
            runCatching { recorder?.release() }
            runCatching { outFile?.delete() }
            activeRecorder = null
            activeRecordingFile = null
            isRecordingVoice = false
        }
    }

    fun stopVoiceRecording(send: Boolean) {
        val rec = activeRecorder
        val file = activeRecordingFile
        val elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(500L)
        activeRecorder = null
        activeRecordingFile = null
        isRecordingVoice = false
        isLockedRecording = false
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        if (send && file != null && file.exists() && file.length() > 0L) {
            onPlayVoiceSendTone()
            onSendVoice(file, elapsedMs)
        } else {
            runCatching { file?.delete() }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecording()
    }

    LaunchedEffect(isRecordingVoice) {
        while (isRecordingVoice) {
            delay(1000L)
            recordingSeconds++
            if (recordingSeconds >= 60) {
                stopVoiceRecording(send = true)
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activeRecordingFile?.delete() }
        }
    }

    val groupedItems = remember(messages) {
        val z = ZoneId.systemDefault()
        val today = LocalDate.now(z)
        val yesterday = today.minusDays(1)
        val out = mutableListOf<Any>()
        var lastDay: LocalDate? = null
        messages.distinctBy { it.id }.forEach { msg ->
            val d = Instant.ofEpochMilli(msg.createdAtMs).atZone(z).toLocalDate()
            if (d != lastDay) {
                lastDay = d
                val label = when (d) {
                    today -> "Today"
                    yesterday -> "Yesterday"
                    else -> d.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                }
                out.add(label)
            }
            out.add(msg)
        }
        out
    }

    val coroutineScope = rememberCoroutineScope()
    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }
    }
    var unreadWhileScrolledUp by remember(peerUsername) { mutableIntStateOf(0) }
    var lastSeenMsgCount by remember(peerUsername) { mutableIntStateOf(0) }
    var initialScrollDone by remember(peerUsername) { mutableStateOf(false) }

    LaunchedEffect(isAtBottom, messages.size) {
        if (isAtBottom) {
            unreadWhileScrolledUp = 0
            lastSeenMsgCount = messages.size
        } else if (messages.size > lastSeenMsgCount) {
            val addedIncoming = messages.drop(lastSeenMsgCount).count { !it.fromMe }
            if (addedIncoming > 0) {
                unreadWhileScrolledUp += addedIncoming
            }
            lastSeenMsgCount = messages.size
        } else if (messages.size < lastSeenMsgCount) {
            lastSeenMsgCount = messages.size
        }
    }

    LaunchedEffect(groupedItems.size, isTyping) {
        val total = groupedItems.size + if (isTyping) 1 else 0
        if (total > 0) {
            val lastMsgIsMine = messages.lastOrNull()?.fromMe == true
            if (!initialScrollDone) {
                initialScrollDone = true
                listState.scrollToItem(total - 1)
            } else if (isAtBottom || lastMsgIsMine) {
                listState.animateScrollToItem(total - 1)
            }
        }
    }

    val waHeaderBg = if (isDark) Color(0xFF1F2C34) else Color(0xFF075E54)
    val waWallpaperBg = if (isDark) Color(0xFF0B141A) else Color(0xFFEFEAE2)
    val waComposerPillBg = if (isDark) Color(0xFF2A3942) else Color.White
    val waDateChipBg = if (isDark) Color(0xFF182229) else Color.White
    val waActionGreen = Color(0xFF00A884)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(waWallpaperBg)
    ) {
        // 1. Authentic WhatsApp-Style Peer Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = waHeaderBg,
            shadowElevation = 3.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("واپس", "Back"),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    ChatUserAvatar(
                        username = peerUsername,
                        isAdmin = peerIsAdmin,
                        profilePhotoBase64 = peerPhotoBase64,
                        isOnline = isOnline,
                        isDark = isDark,
                        sizeDp = 40
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        LtrText(
                            text = peerUsername,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.combinedClickable(
                                onClick = { if (safetyNumber.isNotBlank()) showSafetyDialog = true },
                                onLongClick = { if (safetyNumber.isNotBlank()) showSafetyDialog = true }
                            )
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp)
                            )
                            val trustTag = when (peerTrustStatus) {
                                is PeerKeyPinStatus.Verified -> tr("✓ تصدیق شدہ", "✓ Verified")
                                is PeerKeyPinStatus.FirstTimeTrusted -> tr("محفوظ · غیر تصدیق شدہ", "Trusted · Unverified")
                                is PeerKeyPinStatus.KeyChanged -> tr("⚠️ چابی بدل گئی", "⚠️ Key Changed")
                                is PeerKeyPinStatus.CorruptedPin -> tr("⚠️ چابی خراب", "⚠️ Pin Corrupted")
                                is PeerKeyPinStatus.StorageFailure -> tr("⚠️ سٹوریج خرابی", "⚠️ Key Storage Error")
                                is PeerKeyPinStatus.VerificationFailed -> tr("⚠️ تصدیق ناکام", "⚠️ Verification Failed")
                                is PeerKeyPinStatus.InvalidKey -> tr("⚠️ غلط چابی", "⚠️ Invalid Key")
                                PeerKeyPinStatus.Missing -> tr("انکرپشن زیر التواء", "E2EE Pending")
                            }
                            val statusText = when {
                                isTyping -> tr("ٹائپ کر رہے ہیں...", "typing...")
                                isOnline -> "${tr("آن لائن", "online")} · $trustTag"
                                lastSeenMs > 0L -> "${formatChatLastSeen(lastSeenMs)} · $trustTag"
                                else -> "${tr("آف لائن", "offline")} · $trustTag"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isTyping) FontWeight.Bold else FontWeight.Normal,
                                color = if (isTyping) Color(0xFF7CF5D1) else Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(36.dp)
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
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (peerKeyWarning != null || peerTrustStatus is PeerKeyPinStatus.CorruptedPin || peerTrustStatus is PeerKeyPinStatus.StorageFailure) {
                    Surface(
                        color = Color(0xFFFEF3C7),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when {
                                peerKeyWarning != null -> {
                                    Text(
                                        text = tr(
                                            "⚠️ ${peerKeyWarning.peerUsername} کی انکرپشن کی تبدیل ہو گئی ہے — بھیجنا بند ہے",
                                            "⚠️ Encryption key changed for ${peerKeyWarning.peerUsername} — sending blocked"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E)
                                    )
                                    Text(
                                        text = "Old: ${peerKeyWarning.oldFingerprint}\nNew: ${peerKeyWarning.newFingerprint}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF78350F)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = { showSafetyDialog = true },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                tr("سیفٹی نمبر ملائیں", "Compare Safety Number"),
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF065F46)
                                            )
                                        }
                                        TextButton(
                                            onClick = { onAcceptNewKeyUnverified() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                tr("بغیر تصدیق قبول کریں", "Accept Without Verification"),
                                                color = Color(0xFF92400E)
                                            )
                                        }
                                    }
                                }
                                peerTrustStatus is PeerKeyPinStatus.CorruptedPin -> {
                                    Text(
                                        text = tr(
                                            "⚠️ محفوظ کردہ سیکیورٹی کی خراب ہو گئی ہے — بھیجنا بند ہے",
                                            "⚠️ Stored security key pin is corrupted — sending blocked"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E)
                                    )
                                    Text(
                                        text = "New: ${peerTrustStatus.newFingerprint}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF78350F)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = { showSafetyDialog = true },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                tr("سیفٹی نمبر ملائیں", "Compare Safety Number"),
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF065F46)
                                            )
                                        }
                                        TextButton(
                                            onClick = { onAcceptNewKeyUnverified() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                tr("بغیر تصدیق قبول کریں", "Accept Without Verification"),
                                                color = Color(0xFF92400E)
                                            )
                                        }
                                    }
                                }
                                peerTrustStatus is PeerKeyPinStatus.StorageFailure -> {
                                    Text(
                                        text = tr(
                                            "⚠️ سیکیورٹی کی محفوظ نہیں ہو سکی — پیغام بھیجنا بند ہے",
                                            "⚠️ Could not persist peer security key — sending blocked"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF991B1B)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Messages Feed with Date Headers, Animated Typing Bubble & Scroll-to-Bottom FAB
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            if (groupedItems.isEmpty() && !isLoading) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(emeraldSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = emeraldPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = tr("اینڈ ٹو اینڈ انکرپٹڈ چیٹ", "End-to-End Encrypted"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tr("آپ کے پیغامات صرف آپ اور $peerUsername پڑھ سکتے ہیں", "Only you and $peerUsername can read these messages"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = groupedItems,
                    key = { index, item -> if (item is ChatMessageItem) item.id else "day_${index}_$item" },
                    contentType = { _, item -> if (item is ChatMessageItem) "msg" else "day" }
                ) { _, item ->
                    if (item is String) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = waDateChipBg,
                                shadowElevation = 0.5.dp
                            ) {
                                LtrText(
                                    text = item,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDark) Color(0xFF8696A0) else Color(0xFF54656F),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else if (item is ChatMessageItem) {
                        val msgReactions = chatReactions[item.id].orEmpty()
                        val myReaction = msgReactions[myUsername].orEmpty()
                        ChatBubble(
                            msg = item,
                            reactions = msgReactions,
                            myReaction = myReaction,
                            isDark = isDark,
                            mediaPaths = mediaPaths,
                            unavailableMediaIds = unavailableMediaIds,
                            onEnsureMediaLoaded = onEnsureMediaLoaded,
                            onOpenPhoto = { path -> previewPhotoPath = path },
                            onSavePhotoToGallery = onSavePhotoToGallery,
                            onToggleReaction = { emoji -> onReactToMessage(item, emoji) },
                            onSwipeReply = { onSetReplyingTo(item) },
                            onLongPress = { actionCandidate = item }
                        )
                    }
                }
            }
                if (isTyping) {
                    item(key = "typing_indicator") {
                        AnimatedTypingBubble(emeraldPrimary = emeraldPrimary, emeraldSoftBg = emeraldSoftBg)
                    }
                }
            }

            // WhatsApp-style floating Scroll-to-Bottom (↓) button with unread count badge
            androidx.compose.animation.AnimatedVisibility(
                visible = !isAtBottom && groupedItems.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 12.dp)
            ) {
                Box(contentAlignment = Alignment.TopCenter) {
                    Surface(
                        onClick = {
                            unreadWhileScrolledUp = 0
                            val total = groupedItems.size + if (isTyping) 1 else 0
                            if (total > 0) {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(total - 1)
                                }
                            }
                        },
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF233138) else Color.White,
                        shadowElevation = 4.dp,
                        border = BorderStroke(0.5.dp, Color.Gray.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .padding(top = if (unreadWhileScrolledUp > 0) 8.dp else 0.dp)
                            .size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = tr("نیچے جائیں", "Scroll to bottom"),
                                tint = if (isDark) Color(0xFFAEBAC1) else Color(0xFF54656F),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    if (unreadWhileScrolledUp > 0) {
                        Surface(
                            shape = CircleShape,
                            color = waActionGreen,
                            shadowElevation = 2.dp
                        ) {
                            LtrText(
                                text = if (unreadWhileScrolledUp > 99) "99+" else unreadWhileScrolledUp.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. WhatsApp-Style Floating Pill Composer (always visible above keyboard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(waWallpaperBg)
        ) {
            if (replyingTo != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = waComposerPillBg,
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(waActionGreen)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (replyingTo.fromMe) tr("آپ", "You") else peerUsername,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = waActionGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ChatE2EECrypto.formatQuoteSnippet(replyingTo.text),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDark) Color(0xFF8696A0) else Color(0xFF54656F),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onClearReplyingTo,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = tr("منسوخ", "Cancel reply"),
                                tint = if (isDark) Color(0xFF8696A0) else Color(0xFF54656F),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                    if (isRecordingVoice) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFFFEE2E2),
                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFDC2626))
                                    )
                                    val mins = recordingSeconds / 60
                                    val secs = recordingSeconds % 60
                                    Text(
                                        text = when {
                                            slideCancelHint -> tr("منسوخ کرنے کے لیے چھوڑیں", "Release to cancel")
                                            isLockedRecording -> "${String.format("%d:%02d", mins, secs)} · ${tr("بھیجنے کے لیے مائیک دبائیں", "Tap Send to finish")}"
                                            else -> "${String.format("%d:%02d", mins, secs)} · ${tr("بائیں سلائیڈ = منسوخ", "Slide left to cancel")}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF991B1B)
                                    )
                                }
                                if (isLockedRecording) {
                                    IconButton(
                                        onClick = { stopVoiceRecording(send = false) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = tr("منسوخ", "Cancel"),
                                            tint = Color(0xFF991B1B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(24.dp),
                                color = waComposerPillBg,
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                text = tr("پیغام لکھیں...", "Message"),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                                color = if (isDark) Color(0xFF8696A0) else Color(0xFF667781)
                                            )
                                        }
                                        BasicTextField(
                                            value = inputText,
                                            onValueChange = { next ->
                                                inputText = next
                                                onTypingChanged(next)
                                            },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 15.sp,
                                                color = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21),
                                                textDirection = TextDirection.Content
                                            ),
                                            maxLines = 5,
                                            cursorBrush = SolidColor(waActionGreen),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(
                                                onSend = {
                                                    if (inputText.isNotBlank() && !isSending) {
                                                        val toSend = inputText
                                                        inputText = ""
                                                        onSend(toSend)
                                                    }
                                                }
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (!isSending) {
                                                onBeforeExternalPicker()
                                                photoPickerLauncher.launch("image/*")
                                            }
                                        },
                                        enabled = !isSending,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Image,
                                            contentDescription = tr("تصویر بھیجیں", "Send photo"),
                                            tint = if (isDark) Color(0xFF8696A0) else Color(0xFF54656F),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val canSend = inputText.isNotBlank() && !isRecordingVoice
                    val whatsappBrush = remember {
                        Brush.linearGradient(listOf(Color(0xFF00A884), Color(0xFF008F6F)))
                    }
                    if (canSend) {
                        Surface(
                            onClick = {
                                if (!isSending) {
                                    val toSend = inputText
                                    inputText = ""
                                    onSend(toSend)
                                }
                            },
                            shape = CircleShape,
                            color = Color.Transparent,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(whatsappBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = tr("بھیجیں", "Send"),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isRecordingVoice) Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFFB91C1C)))
                                    else whatsappBrush
                                )
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (latestIsSending) return@awaitEachGesture
                                        if (latestIsRecording && latestIsLocked) {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: event.changes.firstOrNull()
                                                    ?: break
                                                if (!change.pressed) break
                                            }
                                            stopVoiceRecording(send = true)
                                            return@awaitEachGesture
                                        }
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            onBeforeExternalPicker()
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            return@awaitEachGesture
                                        }
                                        slideCancelHint = false
                                        isLockedRecording = false
                                        startVoiceRecording()
                                        val downTimeMs = System.currentTimeMillis()
                                        val startX = down.position.x
                                        var cancelled = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) break
                                            val dx = change.position.x - startX
                                            cancelled = dx < -120f
                                            slideCancelHint = cancelled
                                        }
                                        slideCancelHint = false
                                        val holdMs = System.currentTimeMillis() - downTimeMs
                                        if (cancelled) {
                                            stopVoiceRecording(send = false)
                                        } else if (holdMs < 350L) {
                                            // Soft tap: keep recording hands-free until user taps again
                                            isLockedRecording = true
                                        } else {
                                            // Long press & release: send recorded voice note
                                            stopVoiceRecording(send = true)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = if (isRecordingVoice && isLockedRecording) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                                    contentDescription = tr("دبا کر وائس ریکارڈ کریں", "Tap or hold to record voice"),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                    }
                }
            }
        }
    }

    val openPath = previewPhotoPath
    if (openPath != null) {
        val fullBmp by produceState(
            initialValue = BitmapMemoryCache.getFileThumbnailCached(openPath, 2048),
            key1 = openPath
        ) {
            if (value == null) {
                value = withContext(Dispatchers.IO) {
                    BitmapMemoryCache.decodeFileThumbnail(openPath, 2048)
                }
            }
        }
        Dialog(
            onDismissRequest = { previewPhotoPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f)),
                contentAlignment = Alignment.Center
            ) {
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp!!,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onSavePhotoToGallery(openPath) }
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = tr("گیلری میں محفوظ کریں", "Save to gallery"),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { previewPhotoPath = null }
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = tr("بند کریں", "Close"),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showSafetyDialog && safetyNumber.isNotBlank()) {
        var compareInput by remember { mutableStateOf("") }
        var copiedNotice by remember { mutableStateOf(false) }
        var verifyErrorNotice by remember { mutableStateOf<String?>(null) }
        val isPendingKeyReplacement = peerKeyWarning != null || peerTrustStatus is PeerKeyPinStatus.CorruptedPin
        val isAlreadyVerified = peerTrustStatus is PeerKeyPinStatus.Verified
        val isInputSyntacticallyValid = ChatE2EECrypto.isSyntacticallyValidSafetyNumberInput(compareInput)
        val mismatchReplaceErrorText = tr(
            "⚠️ سیفٹی نمبر میچ نہیں ہوا! ممکنہ سیکیورٹی خطرہ — نئی کی قبول نہیں کی گئی۔",
            "⚠️ Safety Number does NOT match! Replacement key was NOT accepted."
        )
        val mismatchVerifyErrorText = tr(
            "⚠️ سیفٹی نمبر میچ نہیں ہوا! شناخت تصدیق شدہ نہیں کی گئی۔",
            "⚠️ Safety Number does NOT match! Identity was NOT marked Verified."
        )
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = emeraldPrimary) },
            title = { Text(tr("سیکیورٹی کوڈ کی تصدیق", "Verify Safety Number")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val statusBanner = when (peerTrustStatus) {
                        is PeerKeyPinStatus.Verified -> tr("✓ شناخت تصدیق شدہ ہے (Verified)", "✓ Identity Verified")
                        is PeerKeyPinStatus.FirstTimeTrusted -> tr("اس ڈیوائس پر محفوظ — ابھی آزادانہ تصدیق نہیں ہوئی", "Trusted on this device (Not independently verified)")
                        is PeerKeyPinStatus.KeyChanged -> tr("⚠️ چابی بدل گئی — تصدیق سے پہلے پیغام نہ بھیجیں", "⚠️ Key changed — compare Safety Number before trusting")
                        is PeerKeyPinStatus.CorruptedPin -> tr("⚠️ محفوظ شدہ کی خراب — سیفٹی نمبر ملائیں", "⚠️ Stored pin corrupted — compare Safety Number")
                        else -> tr("غیر تصدیق شدہ", "Unverified")
                    }
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isAlreadyVerified) Color(0xFF065F46) else Color(0xFF92400E)
                    )
                    Text(
                        text = tr(
                            "اینڈ ٹو اینڈ انکرپشن کی تصدیق کے لیے $peerUsername کا 60 ہندسوں کا سیفٹی نمبر نیچے درج کریں:",
                            "Enter or paste $peerUsername's 60-digit Safety Number below to verify End-to-End Encryption:"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LtrText(
                            text = safetyNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    if (!isAlreadyVerified || isPendingKeyReplacement) {
                        OutlinedTextField(
                            value = compareInput,
                            onValueChange = {
                                compareInput = it
                                verifyErrorNotice = null
                            },
                            singleLine = true,
                            isError = verifyErrorNotice != null,
                            label = {
                                Text(
                                    tr(
                                        "دوسرے فون کا 60 ہندسوں کا کوڈ درج کریں (لازمی)",
                                        "Enter peer's 60-digit Safety Number (required)"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (verifyErrorNotice != null) {
                        Text(
                            text = verifyErrorNotice.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val textToCopy = safetyNumberPayload.ifBlank { safetyNumber }
                                cm?.setPrimaryClip(ClipData.newPlainText("Hisaab Safety Number", textToCopy))
                                copiedNotice = true
                            }
                        ) {
                            Text(
                                if (copiedNotice) tr("✓ کاپی ہو گیا", "✓ Copied")
                                else tr("کوڈ کاپی کریں", "Copy Code")
                            )
                        }
                        if (isPendingKeyReplacement) {
                            TextButton(
                                onClick = {
                                    onAcceptNewKeyUnverified()
                                    showSafetyDialog = false
                                }
                            ) {
                                Text(
                                    tr("بغیر تصدیق قبول کریں", "Accept Without Verification"),
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (isPendingKeyReplacement) {
                    TextButton(
                        enabled = isInputSyntacticallyValid,
                        onClick = {
                            if (onVerifyAndAcceptNewKey(compareInput)) {
                                showSafetyDialog = false
                            } else {
                                verifyErrorNotice = mismatchReplaceErrorText
                            }
                        }
                    ) {
                        Text(tr("تصدیق کر کے قبول کریں", "Verify & Accept"))
                    }
                } else if (!isAlreadyVerified) {
                    TextButton(
                        enabled = isInputSyntacticallyValid,
                        onClick = {
                            if (onVerifySafetyNumber(compareInput)) {
                                showSafetyDialog = false
                            } else {
                                verifyErrorNotice = mismatchVerifyErrorText
                            }
                        }
                    ) {
                        Text(tr("تصدیق کریں", "Verify"))
                    }
                } else {
                    TextButton(onClick = { showSafetyDialog = false }) {
                        Text(tr("بند کریں", "Close"))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyDialog = false }) {
                    Text(tr("بند کریں", "Close"))
                }
            }
        )
    }

    val pendingAction = actionCandidate
    if (pendingAction != null) {
        val quickEmojis = remember { listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🎉") }
        val currentMyReaction = chatReactions[pendingAction.id]?.get(myUsername).orEmpty()
        val parsedReply = ChatE2EECrypto.parseReplyPayload(pendingAction.text)
        val copyableText = when {
            pendingAction.text.startsWith("MEDIA1:") -> null
            parsedReply != null -> parsedReply.body
            else -> pendingAction.text
        }
        val menuBg = if (isDark) Color(0xFF233138) else Color.White
        val menuText = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21)
        val menuDivider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
        Dialog(
            onDismissRequest = { actionCandidate = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { actionCandidate = null }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = if (pendingAction.fromMe) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 1. WhatsApp-style floating emoji reaction pill
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = menuBg,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            quickEmojis.forEach { emoji ->
                                val isSelected = currentMyReaction == emoji
                                Surface(
                                    onClick = {
                                        onReactToMessage(pendingAction, emoji)
                                        actionCandidate = null
                                    },
                                    shape = CircleShape,
                                    color = if (isSelected) waActionGreen.copy(alpha = 0.22f) else Color.Transparent,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 23.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Highlighted message preview bubble
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (pendingAction.fromMe) {
                            if (isDark) Color(0xFF005C4B) else Color(0xFFD9FDD3)
                        } else {
                            if (isDark) Color(0xFF202C33) else Color.White
                        },
                        shadowElevation = 6.dp,
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = ChatE2EECrypto.formatQuoteSnippet(pendingAction.text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = menuText,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    // 3. Compact WhatsApp-style action menu card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = menuBg,
                        shadowElevation = 8.dp,
                        modifier = Modifier.width(220.dp)
                    ) {
                        Column {
                            Surface(
                                onClick = {
                                    onSetReplyingTo(pendingAction)
                                    actionCandidate = null
                                },
                                color = Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Reply,
                                        contentDescription = null,
                                        tint = menuText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        tr("جواب دیں", "Reply"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = menuText
                                    )
                                }
                            }
                            if (!copyableText.isNullOrBlank()) {
                                HorizontalDivider(color = menuDivider)
                                Surface(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Message", copyableText))
                                        actionCandidate = null
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            tint = menuText,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            tr("کاپی کریں", "Copy"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = menuText
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = menuDivider)
                            Surface(
                                onClick = {
                                    deleteCandidate = pendingAction
                                    actionCandidate = null
                                },
                                color = Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        tr("حذف کریں", "Delete"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = deleteCandidate
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFDC2626)) },
            title = { Text(tr("پیغام حذف کریں؟", "Delete message?")) },
            text = {
                Text(
                    if (pendingDelete.fromMe) {
                        tr("آپ یہ پیغام صرف اپنے لیے یا سب کے لیے حذف کر سکتے ہیں۔", "Delete this message for yourself only or for everyone.")
                    } else {
                        tr("کیا آپ یہ پیغام اپنے فون سے حذف کرنا چاہتے ہیں؟", "Delete this message from your device?")
                    }
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            onDeleteMessage(pendingDelete, false)
                            deleteCandidate = null
                        }
                    ) {
                        Text(tr("میرے لیے حذف", "Delete for me"))
                    }
                    if (pendingDelete.fromMe) {
                        TextButton(
                            onClick = {
                                onDeleteMessage(pendingDelete, true)
                                deleteCandidate = null
                            }
                        ) {
                            Text(tr("سب کے لیے حذف", "Delete for everyone"), color = Color(0xFFDC2626))
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun AnimatedTypingBubble(
    emeraldPrimary: Color,
    emeraldSoftBg: Color
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val d1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "d1"
    )
    val d2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150), RepeatMode.Reverse),
        label = "d2"
    )
    val d3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300), RepeatMode.Reverse),
        label = "d3"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp),
            color = emeraldSoftBg,
            border = BorderStroke(1.dp, emeraldPrimary.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(d1, d2, d3).forEach { alphaVal ->
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(alphaVal)
                            .clip(CircleShape)
                            .background(emeraldPrimary)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubble(
    msg: ChatMessageItem,
    reactions: Map<String, String>,
    myReaction: String,
    isDark: Boolean,
    mediaPaths: Map<String, String>,
    unavailableMediaIds: Set<String>,
    onEnsureMediaLoaded: (mediaId: String, mediaType: String, durationMs: Long, fromMe: Boolean) -> Unit,
    onOpenPhoto: (String) -> Unit,
    onSavePhotoToGallery: (String) -> Unit,
    onToggleReaction: (String) -> Unit,
    onSwipeReply: () -> Unit,
    onLongPress: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var rawSwipePx by remember(msg.id) { mutableFloatStateOf(0f) }
    var hapticFired by remember(msg.id) { mutableStateOf(false) }
    val swipeThresholdPx = 110f
    val maxSwipePx = 170f
    val animatedSwipePx by animateFloatAsState(
        targetValue = rawSwipePx,
        animationSpec = tween(durationMillis = if (rawSwipePx == 0f) 180 else 0),
        label = "swipe_reply_offset"
    )
    val latestOnSwipeReply by rememberUpdatedState(onSwipeReply)
    val parsedReply = remember(msg.text) { ChatE2EECrypto.parseReplyPayload(msg.text) }
    val displayText = parsedReply?.body ?: msg.text
    val parsedMedia = remember(msg.text) {
        if (msg.text.startsWith("MEDIA1:")) {
            val parts = msg.text.split(':')
            if (parts.size >= 4) {
                Triple(parts[1], parts[2], parts[3].toLongOrNull() ?: 0L)
            } else null
        } else null
    }
    if (parsedMedia != null) {
        LaunchedEffect(parsedMedia.second) {
            onEnsureMediaLoaded(parsedMedia.second, parsedMedia.first, parsedMedia.third, msg.fromMe)
        }
    }
    val timeLabel = remember(msg.createdAtMs) {
        runCatching {
            Instant.ofEpochMilli(msg.createdAtMs)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("hh:mm a"))
        }.getOrDefault("")
    }
    val outgoingBg = if (isDark) Color(0xFF005C4B) else Color(0xFFD9FDD3)
    val incomingBg = if (isDark) Color(0xFF202C33) else Color.White
    val bubbleShape = RoundedCornerShape(
        topStart = if (msg.fromMe) 12.dp else 3.dp,
        topEnd = if (msg.fromMe) 3.dp else 12.dp,
        bottomStart = 12.dp,
        bottomEnd = 12.dp
    )
    val textColor = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21)
    val metaColor = if (isDark) Color(0xFF8696A0) else Color(0xFF667781)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(msg.id) {
                detectHorizontalDragGestures(
                    onDragStart = { hapticFired = false },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (rawSwipePx + dragAmount).coerceIn(0f, maxSwipePx)
                        rawSwipePx = next
                        if (next >= swipeThresholdPx && !hapticFired) {
                            hapticFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDragEnd = {
                        if (rawSwipePx >= swipeThresholdPx) {
                            latestOnSwipeReply()
                        }
                        rawSwipePx = 0f
                        hapticFired = false
                    },
                    onDragCancel = {
                        rawSwipePx = 0f
                        hapticFired = false
                    }
                )
            }
    ) {
        // WhatsApp Reply circle icon revealed on right-swipe
        val swipeProgress = (animatedSwipePx / swipeThresholdPx).coerceIn(0f, 1f)
        if (swipeProgress > 0.08f) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF233138) else Color.White.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size((28f + 6f * swipeProgress).dp)
                    .alpha(swipeProgress)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = if (swipeProgress >= 1f) Color(0xFF00A884) else metaColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedSwipePx.roundToInt(), 0) },
            horizontalAlignment = if (msg.fromMe) Alignment.End else Alignment.Start
        ) {
        Surface(
            shape = bubbleShape,
            color = if (msg.fromMe) outgoingBg else incomingBg,
            shadowElevation = if (isDark) 0.5.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 296.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (parsedReply != null) {
                    val quoteBg = if (isDark) Color.Black.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.06f)
                    val quoteAccent = if (msg.fromMe) Color(0xFF00A884) else Color(0xFF0284C7)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = quoteBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(quoteAccent)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                if (parsedReply.sender.isNotBlank()) {
                                    Text(
                                        text = parsedReply.sender,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = quoteAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = parsedReply.snippet,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = metaColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (parsedMedia != null) {
                    val (mediaType, mediaId, durationMs) = parsedMedia
                    val localPath = mediaPaths[mediaId]
                    if (mediaType == "image") {
                        val thumbBmp by produceState(
                            initialValue = localPath?.let { BitmapMemoryCache.getFileThumbnailCached(it, 768) },
                            key1 = localPath
                        ) {
                            value = if (localPath.isNullOrBlank()) null
                            else BitmapMemoryCache.getFileThumbnailCached(localPath, 768)
                                ?: withContext(Dispatchers.IO) {
                                    BitmapMemoryCache.decodeFileThumbnail(localPath, 768)
                                }
                        }
                        if (thumbBmp != null && localPath != null) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 160.dp, max = 230.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        onClick = { onOpenPhoto(localPath) },
                                        onLongClick = onLongPress
                                    )
                            ) {
                                Image(
                                    bitmap = thumbBmp!!,
                                    contentDescription = tr("تصویر", "Photo"),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    onClick = { onSavePhotoToGallery(localPath) },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = tr("ڈاؤن لوڈ", "Download"),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        } else if (mediaId in unavailableMediaIds) {
                            Text(
                                text = tr("تصویر دستیاب نہیں", "Photo expired or unavailable"),
                                style = MaterialTheme.typography.bodySmall,
                                color = metaColor
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = textColor
                                )
                                Text(
                                    text = tr("تصویر لوڈ ہو رہی ہے...", "Loading photo..."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColor
                                )
                            }
                        }
                    } else if (mediaType == "voice") {
                        if (localPath.isNullOrBlank() && mediaId in unavailableMediaIds) {
                            Text(
                                text = tr("وائس میسج دستیاب نہیں", "Voice message expired or unavailable"),
                                style = MaterialTheme.typography.bodySmall,
                                color = metaColor
                            )
                        } else {
                            VoiceMessagePlayerRow(
                                localPath = localPath,
                                durationMs = durationMs,
                                fromMe = msg.fromMe,
                                textColor = textColor,
                                metaColor = metaColor
                            )
                        }
                    }
                } else {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 20.sp,
                            textDirection = TextDirection.Content
                        ),
                        color = textColor
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LtrText(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = metaColor
                    )
                    if (msg.fromMe) {
                        val tickIcon = if (msg.isRead || msg.isDelivered) Icons.Default.DoneAll else Icons.Default.Done
                        val tickTint = if (msg.isRead) Color(0xFF53BDEB) else metaColor
                        Icon(
                            imageVector = tickIcon,
                            contentDescription = when {
                                msg.isRead -> tr("دیکھ لیا گیا", "Seen")
                                msg.isDelivered -> tr("پہنچ گیا", "Delivered")
                                else -> tr("بھیج دیا گیا", "Sent")
                            },
                            tint = tickTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        if (reactions.isNotEmpty()) {
            val grouped = reactions.values.groupingBy { it }.eachCount().entries.toList()
            Surface(
                onClick = {
                    val toggleTarget = myReaction.ifBlank { grouped.firstOrNull()?.key.orEmpty() }
                    if (toggleTarget.isNotBlank()) onToggleReaction(toggleTarget)
                },
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) Color(0xFF202C33) else Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(
                    width = 0.8.dp,
                    color = if (myReaction.isNotBlank()) Color(0xFF00A884).copy(alpha = 0.55f)
                    else Color.Gray.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .offset(y = (-6).dp)
                    .padding(start = 8.dp, end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (emoji, count) ->
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            fontSize = 12.sp,
                            color = textColor
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun VoiceMessagePlayerRow(
    localPath: String?,
    durationMs: Long,
    fromMe: Boolean,
    textColor: Color,
    metaColor: Color
) {
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(localPath) {
        onDispose {
            runCatching { player?.stop() }
            runCatching { player?.release() }
            player = null
            isPlaying = false
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            val mp = player ?: break
            val nextProgress = runCatching {
                val total = mp.duration.coerceAtLeast(1)
                (mp.currentPosition.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }.getOrNull() ?: break
            progress = nextProgress
            delay(150L)
        }
    }

    val totalSec = ((durationMs / 1000L).toInt()).coerceAtLeast(1)
    val durText = String.format("%d:%02d", totalSec / 60, totalSec % 60)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.widthIn(min = 175.dp, max = 230.dp)
    ) {
        Surface(
            onClick = {
                if (localPath.isNullOrBlank()) return@Surface
                if (isPlaying) {
                    runCatching { player?.pause() }
                    isPlaying = false
                } else {
                    val current = player
                    if (current != null) {
                        runCatching { current.start() }
                        isPlaying = true
                    } else {
                        var createdMp: MediaPlayer? = null
                        runCatching {
                            val mp = MediaPlayer()
                            createdMp = mp
                            mp.setDataSource(localPath)
                            mp.prepare()
                            mp.setOnCompletionListener { finished ->
                                isPlaying = false
                                progress = 0f
                                if (player === finished) player = null
                                runCatching { finished.release() }
                            }
                            mp.start()
                            player = mp
                            isPlaying = true
                        }.onFailure {
                            runCatching { createdMp?.release() }
                            player = null
                            isPlaying = false
                        }
                    }
                }
            },
            shape = CircleShape,
            color = if (fromMe) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (localPath.isNullOrBlank()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = textColor
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                color = textColor,
                trackColor = metaColor.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
            LtrText(
                text = durText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = metaColor
            )
        }
    }
}

@Composable
private fun ChatUserAvatar(
    username: String,
    isAdmin: Boolean,
    profilePhotoBase64: String,
    isOnline: Boolean,
    isDark: Boolean,
    sizeDp: Int = 44
) {
    val initial = username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    val emeraldPrimary = if (isDark) Color(0xFF34D399) else Color(0xFF08745D)
    val emeraldSoftBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.42f) else Color(0xFFDDF3EA)
    val amberFg = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF78350F).copy(alpha = 0.40f) else Color(0xFFFEF3C7)
    val photoBmp by produceState(
        initialValue = BitmapMemoryCache.getBase64AvatarCached(profilePhotoBase64),
        key1 = profilePhotoBase64
    ) {
        value = if (profilePhotoBase64.isBlank()) null
        else BitmapMemoryCache.getBase64AvatarCached(profilePhotoBase64)
            ?: withContext(Dispatchers.IO) {
                BitmapMemoryCache.decodeBase64Avatar(profilePhotoBase64)
            }
    }

    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (isAdmin) amberBg else emeraldSoftBg)
                .border(1.dp, emeraldPrimary.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val bmp = photoBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isAdmin) amberFg else emeraldPrimary
                )
            }
        }
        val statusDotColor = if (isOnline) Color(0xFF16A34A) else Color(0xFF9CA3AF)
        Box(
            modifier = Modifier
                .size(13.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 1.dp, y = 1.dp)
                .clip(CircleShape)
                .background(statusDotColor)
                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
        )
    }
}

@Composable
private fun formatChatLastSeen(lastSeenMs: Long): String {
    val z = ZoneId.systemDefault()
    val dt = runCatching { Instant.ofEpochMilli(lastSeenMs).atZone(z) }.getOrNull() ?: return tr("آف لائن", "Offline")
    val today = LocalDate.now(z)
    val d = dt.toLocalDate()
    val timeStr = dt.format(DateTimeFormatter.ofPattern("hh:mm a"))
    return when (d) {
        today -> tr("آخری بار آج $timeStr", "Last seen today at $timeStr")
        today.minusDays(1) -> tr("آخری بار کل $timeStr", "Last seen yesterday at $timeStr")
        else -> {
            val dateStr = d.format(DateTimeFormatter.ofPattern("dd MMM"))
            tr("آخری بار $dateStr · $timeStr", "Last seen $dateStr at $timeStr")
        }
    }
}
