package com.ishtiaquddin.hisaab.ui.screens

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.ishtiaquddin.hisaab.ui.theme.HisaabTheme
import com.ishtiaquddin.hisaab.ui.tr
import kotlinx.coroutines.delay

private object AppLockColors {
    val BgMintTop = Color(0xFFEEF6F1)
    val BgMintBottom = Color(0xFFF8FAF8)

    val HeaderStart = Color(0xFF043D2A)
    val HeaderMid = Color(0xFF066B4A)
    val HeaderEnd = Color(0xFF0A8A5F)

    val GlowGold = Color(0xFFFFCD56)
    val GlowMint = Color(0xFF40C496)
    val GoldBorder = Color(0xFFE8C15A)

    val CardBackground = Color.White
    val CardBorder = Color(0x14066B4A) // rgba(6,107,74,0.08)

    val TitleDarkGreen = Color(0xFF31594A)
    val HintMuted = Color(0xFF7A9186)
    val NoteMuted = Color(0xFF93AA9E)

    val DotEmptyFill = Color(0xFFE2EEE7)
    val DotEmptyBorder = Color(0xFFCFE2D7)
    val DotFilledStart = Color(0xFF0A8A5F)
    val DotFilledEnd = Color(0xFF045C3D)
    val DotError = Color(0xFFDC2626)

    val KeyBgTop = Color.White
    val KeyBgBottom = Color(0xFFF1F7F3)
    val KeyBorder = Color(0xFFE0EDE5)
    val KeyText = Color(0xFF143C2D)
    val KeySubText = Color(0xFF8AA79A)
    val KeyActionBg = Color(0xFFEEF5F1)
    val KeyActionText = Color(0xFF5F7D6F)
    val KeyPressedBg = Color(0xFFDFF2E7)

    val UnlockDisabledBg = Color(0xFFDCEBE2)
    val UnlockDisabledText = Color(0xFF8AA79A)
    val UnlockEnabledStart = Color(0xFF0A8A5F)
    val UnlockEnabledEnd = Color(0xFF045C3D)

    val ErrorText = Color(0xFFB91C1C)
    val ErrorBg = Color(0xFFFEF2F2)
}

@Composable
fun AppLockPinScreen(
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
    var isErrorFlash by remember { mutableStateOf(false) }
    var isUnlockedSuccess by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableLongStateOf(0L) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotPassword by remember { mutableStateOf("") }
    var forgotShowPassword by remember { mutableStateOf(false) }
    var forgotBusy by remember { mutableStateOf(false) }
    var forgotError by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = remainingSec > 0L
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    // Light status bar icons over the deep-emerald header; dark nav icons over the light mint bottom
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatusLight = controller?.isAppearanceLightStatusBars
        val prevNavLight = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = true
        onDispose {
            if (prevStatusLight != null) controller.isAppearanceLightStatusBars = prevStatusLight
            if (prevNavLight != null) controller.isAppearanceLightNavigationBars = prevNavLight
        }
    }

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    LaunchedEffect(isErrorFlash) {
        if (isErrorFlash) {
            delay(420L)
            isErrorFlash = false
        }
    }

    val wrongPinMsg = tr("غلط پن — دوبارہ کوشش کریں", "Incorrect PIN — please try again")
    val lockoutMsg = tr(
        "بہت زیادہ غلط کوششیں ($failedAttempts) — $remainingSec سیکنڈ انتظار کریں",
        "Too many failed attempts ($failedAttempts) — try again in ${remainingSec}s"
    )

    fun triggerWrongPin() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        isErrorFlash = true
        shakeTrigger++
        pin = ""
        nowMs = System.currentTimeMillis()
        error = wrongPinMsg
    }

    AppLockPinContent(
        username = username,
        pin = pin,
        errorMessage = if (isLockedOut) lockoutMsg else error,
        isLockedOut = isLockedOut,
        remainingSec = remainingSec,
        isErrorFlash = isErrorFlash,
        isUnlockedSuccess = isUnlockedSuccess,
        shakeTrigger = shakeTrigger,
        canResetWithPassword = canResetWithPassword,
        onDigit = { digit ->
            if (isLockedOut || isUnlockedSuccess || isSubmitting) return@AppLockPinContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            error = null
            if (pin.length < 8) {
                val nextPin = pin + digit
                pin = nextPin
                if (nextPin.length >= 4 && onTryAutoUnlock(nextPin)) {
                    isUnlockedSuccess = true
                }
            }
        },
        onClear = {
            if (isLockedOut || isUnlockedSuccess) return@AppLockPinContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            error = null
            pin = ""
        },
        onBackspace = {
            if (isLockedOut || isUnlockedSuccess) return@AppLockPinContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            error = null
            if (pin.isNotEmpty()) pin = pin.dropLast(1)
        },
        onUnlockClick = {
            if (isLockedOut || isSubmitting || isUnlockedSuccess || pin.length < 4) return@AppLockPinContent
            isSubmitting = true
            try {
                if (onVerify(pin)) {
                    isUnlockedSuccess = true
                } else {
                    triggerWrongPin()
                }
            } finally {
                isSubmitting = false
            }
        },
        onForgotClick = {
            forgotPassword = ""
            forgotError = null
            forgotBusy = false
            showForgotDialog = true
        }
    )

    if (showForgotDialog) {
        AlertDialog(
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
                    OutlinedTextField(
                        value = forgotPassword,
                        onValueChange = { forgotPassword = it; forgotError = null },
                        enabled = !forgotBusy,
                        label = { Text(tr("اکاؤنٹ پاس ورڈ", "Account Password")) },
                        singleLine = true,
                        visualTransformation = if (forgotShowPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            TextButton(onClick = { forgotShowPassword = !forgotShowPassword }) {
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
                Button(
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
                TextButton(
                    enabled = !forgotBusy,
                    onClick = { showForgotDialog = false }
                ) {
                    Text(tr("منسوخ", "Cancel"))
                }
            }
        )
    }
}

@Composable
internal fun AppLockPinContent(
    username: String,
    pin: String,
    errorMessage: String?,
    isLockedOut: Boolean,
    remainingSec: Long,
    isErrorFlash: Boolean,
    isUnlockedSuccess: Boolean,
    shakeTrigger: Long,
    canResetWithPassword: Boolean,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onUnlockClick: () -> Unit,
    onForgotClick: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val headerAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "header_alpha"
    )
    val headerSlideY by animateFloatAsState(
        targetValue = if (entered) 0f else -24f,
        animationSpec = tween(durationMillis = 360),
        label = "header_slide"
    )
    val cardSlideY by animateFloatAsState(
        targetValue = if (entered) 0f else 48f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "card_slide"
    )

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0L) {
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 380
                    -7f at 55
                    7f at 115
                    -7f at 175
                    7f at 235
                    -4f at 300
                    0f at 380
                }
            )
        }
    }

    val bgBrush = remember {
        Brush.verticalGradient(listOf(AppLockColors.BgMintTop, AppLockColors.BgMintBottom))
    }
    val canUnlock = !isLockedOut && !isUnlockedSuccess && pin.length >= 4

    val unlockBgStart by animateColorAsState(
        targetValue = if (canUnlock || isUnlockedSuccess) AppLockColors.UnlockEnabledStart else AppLockColors.UnlockDisabledBg,
        animationSpec = tween(220),
        label = "unlock_bg_start"
    )
    val unlockBgEnd by animateColorAsState(
        targetValue = if (canUnlock || isUnlockedSuccess) AppLockColors.UnlockEnabledEnd else AppLockColors.UnlockDisabledBg,
        animationSpec = tween(220),
        label = "unlock_bg_end"
    )
    val unlockTextColor by animateColorAsState(
        targetValue = if (canUnlock || isUnlockedSuccess) Color.White else AppLockColors.UnlockDisabledText,
        animationSpec = tween(220),
        label = "unlock_text"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .navigationBarsPadding()
    ) {
        val isCompactScreen = maxHeight < 740.dp
        val keyHeight = if (isCompactScreen) 50.dp else 56.dp
        val keyGap = if (isCompactScreen) 8.dp else 10.dp
        val cardOverlap = if (isCompactScreen) (-26).dp else (-32).dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LockHeader(
                username = username,
                compact = isCompactScreen,
                modifier = Modifier.graphicsLayer {
                    alpha = headerAlpha
                    translationY = headerSlideY
                }
            )

            // White PIN Card overlapping the emerald header
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = AppLockColors.CardBackground,
                border = BorderStroke(1.dp, AppLockColors.CardBorder),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .offset(y = cardOverlap)
                    .graphicsLayer {
                        translationY = cardSlideY
                        translationX = shakeOffset.value * density
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (isCompactScreen) 14.dp else 18.dp,
                            bottom = if (isCompactScreen) 12.dp else 14.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tr("اپنا پن درج کریں", "Enter your PIN"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppLockColors.TitleDarkGreen,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = tr("4 تا 8 ہندسے", "4–8 digits"),
                        fontSize = 12.sp,
                        color = AppLockColors.HintMuted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(if (isCompactScreen) 10.dp else 12.dp))

                    PinDots(
                        pinLength = pin.length,
                        isError = isErrorFlash || isLockedOut
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AppLockColors.ErrorBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                color = AppLockColors.ErrorText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(if (isCompactScreen) 12.dp else 14.dp))

                    PinKeypad(
                        enabled = !isLockedOut && !isUnlockedSuccess,
                        keyHeight = keyHeight,
                        keyGap = keyGap,
                        onDigit = onDigit,
                        onClear = onClear,
                        onBackspace = onBackspace
                    )

                    Spacer(Modifier.height(if (isCompactScreen) 12.dp else 14.dp))

                    // Full-width Unlock CTA Button
                    val unlockInteraction = remember { MutableInteractionSource() }
                    val unlockPressed by unlockInteraction.collectIsPressedAsState()
                    val unlockScale by animateFloatAsState(
                        targetValue = if (unlockPressed && canUnlock) 0.98f else 1f,
                        animationSpec = tween(90),
                        label = "unlock_scale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactScreen) 48.dp else 52.dp)
                            .graphicsLayer {
                                scaleX = unlockScale
                                scaleY = unlockScale
                            }
                            .then(
                                if (canUnlock || isUnlockedSuccess) {
                                    Modifier.shadow(
                                        elevation = 8.dp,
                                        shape = RoundedCornerShape(18.dp),
                                        ambientColor = AppLockColors.HeaderMid,
                                        spotColor = AppLockColors.HeaderMid
                                    )
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.horizontalGradient(listOf(unlockBgStart, unlockBgEnd)))
                            .clickable(
                                interactionSource = unlockInteraction,
                                indication = null,
                                enabled = canUnlock,
                                role = Role.Button,
                                onClick = onUnlockClick
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isUnlockedSuccess) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = when {
                                    isUnlockedSuccess -> tr("ان لاک ہو گیا", "Unlocked")
                                    isLockedOut -> tr("انتظار کریں (${remainingSec}s)", "Wait (${remainingSec}s)")
                                    else -> tr("ان لاک کریں", "Unlock")
                                },
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = unlockTextColor
                            )
                        }
                    }

                    if (canResetWithPassword) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tr("پن بھول گئے؟ اکاؤنٹ پاس ورڈ سے کھولیں", "Forgot PIN? Verify with Account Password"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppLockColors.HeaderMid,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onForgotClick)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = tr(
                            "اینڈرائیڈ کی اسٹور سے محفوظ · پن کبھی اس ڈیوائس سے باہر نہیں جاتا",
                            "Protected by Android Keystore · PIN never leaves this device"
                        ),
                        fontSize = 10.5.sp,
                        color = AppLockColors.NoteMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun LockHeader(
    username: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val headerGradient = remember {
        Brush.linearGradient(
            colors = listOf(
                AppLockColors.HeaderStart,
                AppLockColors.HeaderMid,
                AppLockColors.HeaderEnd
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 760f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
            .background(headerGradient)
    ) {
        // Decorative radial glows + faint white outline circles partially off-screen
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Top-right warm gold radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AppLockColors.GlowGold.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.12f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.92f, h * 0.12f)
            )
            // Bottom-left soft mint radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AppLockColors.GlowMint.copy(alpha = 0.50f), Color.Transparent),
                    center = Offset(w * 0.08f, h * 0.92f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.08f, h * 0.92f)
            )
            // Two faint white outline circles (alpha 0.16) partially off-screen
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.34f,
                center = Offset(w * 0.96f, h * 0.10f),
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.28f,
                center = Offset(w * 0.04f, h * 0.95f),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    top = if (compact) 12.dp else 16.dp,
                    bottom = if (compact) 40.dp else 48.dp,
                    start = 20.dp,
                    end = 20.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val outerRingSize = if (compact) 74.dp else 82.dp
            val innerCircleSize = if (compact) 62.dp else 70.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(outerRingSize)
                    .clip(CircleShape)
                    .background(AppLockColors.GoldBorder.copy(alpha = 0.14f))
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(innerCircleSize)
                        .shadow(elevation = 6.dp, shape = CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(2.dp, AppLockColors.GoldBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = tr("ایپ لاک", "App Locked"),
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 26.dp else 30.dp)
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 8.dp else 10.dp))

            Text(
                text = tr("ایپ لاک", "App Locked"),
                fontSize = if (compact) 22.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = tr("خوش آمدید — آپ کا حساب محفوظ ہے", "Welcome back — your hisaab is safe"),
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.86f),
                textAlign = TextAlign.Center
            )

            if (username.isNotBlank()) {
                Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = AppLockColors.GoldBorder,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = username,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun PinDots(
    pinLength: Int,
    isError: Boolean
) {
    val dotCount = pinLength.coerceIn(4, 8)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(dotCount) { idx ->
                val filled = idx < pinLength
                val scale by animateFloatAsState(
                    targetValue = if (filled) 1.14f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "pin_dot_scale"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isError -> AppLockColors.DotError
                        filled -> AppLockColors.GoldBorder
                        else -> AppLockColors.DotEmptyBorder
                    },
                    animationSpec = tween(160),
                    label = "pin_dot_border"
                )
                val fillTop by animateColorAsState(
                    targetValue = when {
                        isError -> AppLockColors.DotError
                        filled -> AppLockColors.DotFilledStart
                        else -> AppLockColors.DotEmptyFill
                    },
                    animationSpec = tween(160),
                    label = "pin_dot_fill_top"
                )
                val fillBottom by animateColorAsState(
                    targetValue = when {
                        isError -> AppLockColors.DotError
                        filled -> AppLockColors.DotFilledEnd
                        else -> AppLockColors.DotEmptyFill
                    },
                    animationSpec = tween(160),
                    label = "pin_dot_fill_bottom"
                )
                Box(
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(
                            if (filled && !isError) {
                                Modifier.shadow(
                                    elevation = 4.dp,
                                    shape = CircleShape,
                                    ambientColor = AppLockColors.GoldBorder,
                                    spotColor = AppLockColors.DotFilledEnd
                                )
                            } else Modifier
                        )
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
                        .border(1.5.dp, borderColor, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PinKeypad(
    enabled: Boolean,
    keyHeight: androidx.compose.ui.unit.Dp = 56.dp,
    keyGap: androidx.compose.ui.unit.Dp = 10.dp,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit
) {
    val rows = remember {
        listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("C" to "", "0" to "", "⌫" to "")
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            verticalArrangement = Arrangement.spacedBy(keyGap),
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(keyGap),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    row.forEach { (label, letters) ->
                        PinKey(
                            label = label,
                            subLetters = letters,
                            enabled = enabled,
                            keyHeight = keyHeight,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                when (label) {
                                    "C" -> onClear()
                                    "⌫" -> onBackspace()
                                    else -> onDigit(label)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKey(
    label: String,
    subLetters: String,
    enabled: Boolean,
    keyHeight: androidx.compose.ui.unit.Dp = 56.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isAction = label == "C" || label == "⌫"
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = tween(durationMillis = 85),
        label = "key_scale"
    )
    val a11yDescription = when (label) {
        "C" -> "Clear PIN"
        "⌫" -> "Delete"
        else -> label
    }

    val shape = RoundedCornerShape(19.dp)
    val bgBrush = if (pressed && enabled) {
        Brush.verticalGradient(listOf(AppLockColors.KeyPressedBg, AppLockColors.KeyPressedBg))
    } else if (isAction) {
        Brush.verticalGradient(listOf(AppLockColors.KeyActionBg, AppLockColors.KeyActionBg))
    } else {
        Brush.verticalGradient(listOf(AppLockColors.KeyBgTop, AppLockColors.KeyBgBottom))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(keyHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (!isAction && enabled) {
                    Modifier.shadow(
                        elevation = 3.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.08f)
                    )
                } else Modifier
            )
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, AppLockColors.KeyBorder, shape)
            .semantics { contentDescription = a11yDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        when (label) {
            "⌫" -> Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "Delete",
                tint = AppLockColors.KeyActionText.copy(alpha = if (enabled) 1f else 0.45f),
                modifier = Modifier.size(21.dp)
            )
            "C" -> Text(
                text = "C",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = AppLockColors.KeyActionText.copy(alpha = if (enabled) 1f else 0.45f)
            )
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppLockColors.KeyText.copy(alpha = if (enabled) 1f else 0.45f),
                    lineHeight = 24.sp
                )
                if (subLetters.isNotEmpty()) {
                    Text(
                        text = subLetters,
                        fontSize = 8.5.sp,
                        letterSpacing = 2.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppLockColors.KeySubText.copy(alpha = if (enabled) 1f else 0.45f),
                        lineHeight = 10.sp
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "App Lock - Empty PIN")
@Composable
private fun AppLockPinEmptyPreview() {
    HisaabTheme(darkTheme = false, isEnglish = true) {
        AppLockPinContent(
            username = "mussafah",
            pin = "",
            errorMessage = null,
            isLockedOut = false,
            remainingSec = 0L,
            isErrorFlash = false,
            isUnlockedSuccess = false,
            shakeTrigger = 0L,
            canResetWithPassword = true,
            onDigit = {},
            onClear = {},
            onBackspace = {},
            onUnlockClick = {},
            onForgotClick = {}
        )
    }
}

@Preview(showBackground = true, name = "App Lock - 4-Digit PIN")
@Composable
private fun AppLockPinFilledPreview() {
    HisaabTheme(darkTheme = false, isEnglish = true) {
        AppLockPinContent(
            username = "mussafah",
            pin = "1234",
            errorMessage = null,
            isLockedOut = false,
            remainingSec = 0L,
            isErrorFlash = false,
            isUnlockedSuccess = false,
            shakeTrigger = 0L,
            canResetWithPassword = true,
            onDigit = {},
            onClear = {},
            onBackspace = {},
            onUnlockClick = {},
            onForgotClick = {}
        )
    }
}

@Preview(showBackground = true, name = "App Lock - Error State")
@Composable
private fun AppLockPinErrorPreview() {
    HisaabTheme(darkTheme = false, isEnglish = true) {
        AppLockPinContent(
            username = "mussafah",
            pin = "",
            errorMessage = "Incorrect PIN — please try again",
            isLockedOut = false,
            remainingSec = 0L,
            isErrorFlash = true,
            isUnlockedSuccess = false,
            shakeTrigger = 1L,
            canResetWithPassword = true,
            onDigit = {},
            onClear = {},
            onBackspace = {},
            onUnlockClick = {},
            onForgotClick = {}
        )
    }
}
