package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.crypto.QrCodeEngine
import com.example.data.LocalIdentity
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens

@Composable
fun UsernameSetupScreen(
    identity: LocalIdentity,
    onClaimUsername: (String) -> Unit,
    onShuffleSuggestion: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var step by remember { mutableIntStateOf(0) }
    var username by remember(identity.ephemeralHandle) { mutableStateOf(identity.ephemeralHandle) }
    val normalized = remember(username) { QrCodeEngine.normalizeUsername(username) }
    val isValid = remember(normalized) { QrCodeEngine.isValidUsername(normalized) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.white)
            .testTag("username_setup_screen")
    ) {
        // Ultra-subtle golden light bloom at top of pure white canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tokens.accentSoft.copy(alpha = 0.28f),
                        tokens.accentSoft.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.78f
                ),
                radius = size.width * 0.78f,
                center = Offset(size.width * 0.5f, size.height * 0.14f)
            )
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "onboarding_step"
        ) { currentStep ->
            if (currentStep == 0) {
                WelcomeStep(
                    onContinue = { step = 1 }
                )
            } else {
                ChooseHandleStep(
                    username = username,
                    normalized = normalized,
                    uniqueId = identity.uniqueId,
                    isValid = isValid,
                    onUsernameChange = { raw ->
                        username = raw.lowercase().filter { it.isLetterOrDigit() || it in "_.-" }.take(24)
                    },
                    onShuffle = onShuffleSuggestion,
                    onBack = { step = 0 },
                    onSubmit = { if (isValid) onClaimUsername(normalized) }
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    onContinue: () -> Unit
) {
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.65f))

        // Sculpted œ mark inside delicate white & soft-gold medallion
        Surface(
            modifier = Modifier.size(104.dp),
            shape = CircleShape,
            color = tokens.white,
            border = BorderStroke(1.5.dp, tokens.accentSoft),
            shadowElevation = 10.dp
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(20.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.coeur_logo_mark),
                    contentDescription = "cœur emblem",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Text(
            text = "cœur",
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = CoeurSerifFont,
                fontSize = 46.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.0).sp
            ),
            color = tokens.inkPrimary
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Private messaging, calls & files —\ncrafted like a quiet room.",
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
            color = tokens.inkSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(38.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            OnboardingFeatureRow(
                icon = Icons.Outlined.Lock,
                title = "End-to-end encrypted",
                subtitle = "Messages, live calls, and 4 GB files stay strictly between you."
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.VerifiedUser,
                title = "No phone number or Google login",
                subtitle = "Connect globally with a simple @username or scannable QR code."
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.Palette,
                title = "Made to feel yours",
                subtitle = "Pure white canvas paired with your accent, wallpaper, and doodle."
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .height(56.dp)
                .testTag("onboarding_get_started_button"),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.accentDeep,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
        ) {
            Text(
                text = "Get Started",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Keys stay on your device",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.inkTertiary
        )
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val tokens = LocalCoeurTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = tokens.accentSoft.copy(alpha = 0.42f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.accentDeep,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkSecondary
            )
        }
    }
}

@Composable
private fun ChooseHandleStep(
    username: String,
    normalized: String,
    uniqueId: String,
    isValid: Boolean,
    onUsernameChange: (String) -> Unit,
    onShuffle: () -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit
) {
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("onboarding_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = tokens.inkPrimary
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = tokens.accentSoft.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "Step 2 of 2",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accentDeep,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "Choose your handle",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = CoeurSerifFont,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = tokens.inkPrimary
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Anyone can message or call you with your @username or QR code — no phone number needed.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkSecondary
            )

            Spacer(Modifier.height(28.dp))

            // Live miniature contact card preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = tokens.surfaceTint,
                border = BorderStroke(1.dp, tokens.accentSoft.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSoft.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (normalized.firstOrNull()?.uppercaseChar() ?: 'Œ').toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                            color = tokens.accentDeep
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (normalized.isNotBlank()) "@$normalized" else "@username",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.inkPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "ID · $uniqueId",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.inkSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.white,
                        border = BorderStroke(1.dp, tokens.hairline)
                    ) {
                        Text(
                            text = if (isValid) "Ready" else "3+ chars",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isValid) tokens.accentDeep else tokens.inkTertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                singleLine = true,
                placeholder = { Text("your_handle", color = tokens.inkTertiary) },
                prefix = {
                    Text(
                        "@",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.accentDeep
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = onShuffle,
                        modifier = Modifier.testTag("shuffle_username_button")
                    ) {
                        Icon(
                            Icons.Filled.Casino,
                            contentDescription = "Suggest handle",
                            tint = tokens.accentDeep
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accentDeep,
                    unfocusedBorderColor = tokens.hairline,
                    focusedContainerColor = tokens.white,
                    unfocusedContainerColor = tokens.inputFill,
                    focusedTextColor = tokens.inkPrimary,
                    unfocusedTextColor = tokens.inkPrimary,
                    cursorColor = tokens.accentDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_setup_input")
            )

            Spacer(Modifier.height(26.dp))

            Button(
                onClick = onSubmit,
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("claim_username_button"),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accentDeep,
                    contentColor = Color.White,
                    disabledContainerColor = tokens.inputFill,
                    disabledContentColor = tokens.inkTertiary
                )
            ) {
                Text(
                    text = "Continue to cœur",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp)
                )
            }
        }
    }
}
