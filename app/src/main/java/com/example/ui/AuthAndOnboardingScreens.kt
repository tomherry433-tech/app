package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.sendPasswordReset
import com.example.auth.signInWithEmail
import com.example.auth.signUpWithEmail
import com.example.data.DefaultMedicalSubjects
import com.example.data.ExamType
import com.example.data.PreferredSlot
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.LavenderBorder
import com.example.ui.theme.MistLavender
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showWelcome by remember { mutableStateOf(true) }
    var isSignUpMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var suggestCreateAccount by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val anyLoading = isEmailLoading || isGoogleLoading

    fun submitEmailAuth() {
        focusManager.clearFocus()
        errorMessage = null
        suggestCreateAccount = false
        infoMessage = null
        if (isSignUpMode) {
            if (password != confirmPassword) {
                errorMessage = "Passwords do not match."
                return
            }
            isEmailLoading = true
            signUpWithEmail(
                email = email,
                password = password,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
                scope = scope
            )
        } else {
            isEmailLoading = true
            signInWithEmail(
                email = email,
                password = password,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg, suggestSignUp ->
                    isEmailLoading = false
                    errorMessage = msg
                    suggestCreateAccount = suggestSignUp
                },
                scope = scope
            )
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SoftLavender, PureWhite, MistLavender.copy(alpha = 0.55f))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        if (showWelcome) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(32.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_doctor_1797005197505),
                        contentDescription = "Medical student welcome illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Welcome to",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Doctors Study App",
                        style = MaterialTheme.typography.headlineLarge,
                        color = RoyalIndigo,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Study Smart. Stay Consistent. Become a Doctor.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = DeepPurple,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Turn textbook chapter photos into MCQs, Q&As, printable PDFs, smart schedules, and real study alarms.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = { showWelcome = false },
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("welcome_get_started_button")
                ) {
                    Text("Get Started", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(2.dp, LavenderBorder, RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_app_logo_1797005196811),
                        contentDescription = "Doctors Study App Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Doctors Study App",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoyalIndigo,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isSignUpMode) "Create your study account" else "Sign in to continue",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = SoftLavender,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Button(
                                    onClick = {
                                        isSignUpMode = false
                                        confirmPassword = ""
                                        errorMessage = null
                                        suggestCreateAccount = false
                                        infoMessage = null
                                    },
                                    enabled = !anyLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!isSignUpMode) DeepPurple else Color.Transparent,
                                        contentColor = if (!isSignUpMode) PureWhite else TextSecondary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tab_sign_in")
                                ) {
                                    Text("Sign In", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = {
                                        isSignUpMode = true
                                        errorMessage = null
                                        suggestCreateAccount = false
                                        infoMessage = null
                                    },
                                    enabled = !anyLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSignUpMode) DeepPurple else Color.Transparent,
                                        contentColor = if (isSignUpMode) PureWhite else TextSecondary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tab_sign_up")
                                ) {
                                    Text("Create Account", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it.take(120)
                                errorMessage = null
                            },
                            label = { Text("Email Address") },
                            placeholder = { Text("student@example.com") },
                            leadingIcon = {
                                Icon(Icons.Filled.Email, contentDescription = null, tint = DeepPurple)
                            },
                            singleLine = true,
                            enabled = !anyLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it.take(128)
                                errorMessage = null
                            },
                            label = { Text("Password") },
                            placeholder = { Text(if (isSignUpMode) "At least 6 characters" else "Enter your password") },
                            leadingIcon = {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = DeepPurple)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            enabled = !anyLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (isSignUpMode) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isSignUpMode && !anyLoading) submitEmailAuth() }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_input")
                        )

                        if (isSignUpMode) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it.take(128)
                                    errorMessage = null
                                },
                                label = { Text("Confirm Password") },
                                placeholder = { Text("Re-enter your password") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = DeepPurple)
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                enabled = !anyLoading,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (!anyLoading) submitEmailAuth() }
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_password_input")
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        errorMessage = null
                                        infoMessage = null
                                        isEmailLoading = true
                                        sendPasswordReset(
                                            email = email,
                                            onSuccess = { msg ->
                                                isEmailLoading = false
                                                infoMessage = msg
                                            },
                                            onError = { msg ->
                                                isEmailLoading = false
                                                errorMessage = msg
                                            },
                                            scope = scope
                                        )
                                    },
                                    enabled = !anyLoading,
                                    modifier = Modifier.testTag("forgot_password_button")
                                ) {
                                    Text(
                                        text = "Forgot password?",
                                        color = DeepPurple,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(if (isSignUpMode) 18.dp else 6.dp))

                        Button(
                            onClick = { submitEmailAuth() },
                            enabled = !anyLoading,
                            shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("email_auth_submit_button")
                        ) {
                            if (isEmailLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = if (isSignUpMode) "Sign Up with Email" else "Sign In with Email",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = LavenderBorder)
                            Text(
                                text = "  or continue with  ",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = LavenderBorder)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                errorMessage = null
                                infoMessage = null
                                isGoogleLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isGoogleLoading = false
                                    }
                                )
                            },
                            enabled = !anyLoading,
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(1.5.dp, LavenderBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isGoogleLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = DeepPurple,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    Icons.Filled.MedicalServices,
                                    contentDescription = null,
                                    tint = DeepPurple
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Sign in with Google",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RoyalIndigo
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = RoseContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        color = RoseError,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (suggestCreateAccount && !isSignUpMode) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        TextButton(
                                            onClick = {
                                                isSignUpMode = true
                                                confirmPassword = ""
                                                errorMessage = null
                                                suggestCreateAccount = false
                                            },
                                            modifier = Modifier.testTag("switch_to_create_account_button")
                                        ) {
                                            Text(
                                                text = "Create Account with this email →",
                                                color = DeepPurple,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!infoMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = MintContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    color = MintGreen,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (isSignUpMode) "Already have an account?" else "Don't have an account?",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            TextButton(
                                onClick = {
                                    isSignUpMode = !isSignUpMode
                                    confirmPassword = ""
                                    errorMessage = null
                                    infoMessage = null
                                },
                                enabled = !anyLoading,
                                modifier = Modifier.testTag("toggle_auth_mode_button")
                            ) {
                                Text(
                                    text = if (isSignUpMode) "Sign In" else "Sign Up",
                                    color = DeepPurple,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = { showWelcome = true },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, LavenderBorder)
                ) {
                    Text("Back to Welcome", color = DeepPurple)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    initialEmail: String,
    onSaveOnboarding: (
        fullName: String,
        email: String,
        examType: String,
        subjects: List<String>,
        targetExamDate: String,
        dailyStudyHours: Double,
        preferredSlot: String,
        dailyMcqGoal: Long
    ) -> Unit
) {
    var fullName by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var selectedExam by remember { mutableStateOf(ExamType.MDCAT) }
    val selectedSubjects = remember {
        mutableStateListOf("Biology", "Chemistry", "Physics")
    }
    var targetExamDate by remember { mutableStateOf("2026-12-31") }
    var dailyHours by remember { mutableFloatStateOf(4.0f) }
    var preferredSlot by remember { mutableStateOf(PreferredSlot.MORNING) }
    var dailyMcqGoal by remember { mutableIntStateOf(50) }
    var isSaving by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Tell us about you",
                style = MaterialTheme.typography.headlineLarge,
                color = RoyalIndigo
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Let's personalize your medical entrance study plan",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Image(
                painter = painterResource(id = R.drawable.img_onboarding_target_1797005199443),
                contentDescription = "Study goal target illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(130.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(80) },
                        label = { Text("Your Name") },
                        placeholder = { Text("e.g., Dr. Ayesha") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = DeepPurple) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )

                    // Select Exam
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Target Examination", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExamType.entries.forEach { exam ->
                                FilterChip(
                                    selected = selectedExam == exam,
                                    onClick = { selectedExam = exam },
                                    label = { Text(exam.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepPurple,
                                        selectedLabelColor = PureWhite
                                    ),
                                    modifier = Modifier.testTag("onboarding_exam_${exam.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Select Subjects
                    Column {
                        Text("Select Subjects", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DefaultMedicalSubjects.forEach { subj ->
                                val picked = subj in selectedSubjects
                                FilterChip(
                                    selected = picked,
                                    onClick = {
                                        if (picked && selectedSubjects.size > 1) {
                                            selectedSubjects.remove(subj)
                                        } else if (!picked) {
                                            selectedSubjects.add(subj)
                                        }
                                    },
                                    leadingIcon = if (picked) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(subj) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MistLavender,
                                        selectedLabelColor = DeepPurple
                                    )
                                )
                            }
                        }
                    }

                    // Target Exam Date
                    OutlinedTextField(
                        value = targetExamDate,
                        onValueChange = { targetExamDate = it.take(30) },
                        label = { Text("Target Exam Date") },
                        placeholder = { Text("YYYY-MM-DD (e.g., 2026-12-31)") },
                        leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = DeepPurple) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_exam_date_input")
                    )

                    // Daily Study Hours
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Daily Study Hours", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text(
                                "${String.format("%.1f", dailyHours)} hrs/day",
                                style = MaterialTheme.typography.titleSmall,
                                color = DeepPurple
                            )
                        }
                        Slider(
                            value = dailyHours,
                            onValueChange = { dailyHours = (it * 2f).roundToInt() / 2f },
                            valueRange = 1f..12f,
                            steps = 21,
                            colors = SliderDefaults.colors(thumbColor = DeepPurple, activeTrackColor = DeepPurple)
                        )
                    }

                    // Preferred Study Schedule
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preferred Study Schedule", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PreferredSlot.entries.forEach { slot ->
                                FilterChip(
                                    selected = preferredSlot == slot,
                                    onClick = { preferredSlot = slot },
                                    label = { Text(slot.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepPurple,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }

                    // Daily MCQ Target
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Daily MCQ Goal", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text("$dailyMcqGoal MCQs/day", style = MaterialTheme.typography.titleSmall, color = DeepPurple)
                        }
                        Slider(
                            value = dailyMcqGoal.toFloat(),
                            onValueChange = { dailyMcqGoal = (it / 5f).roundToInt() * 5 },
                            valueRange = 10f..200f,
                            colors = SliderDefaults.colors(thumbColor = DeepPurple, activeTrackColor = DeepPurple)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    isSaving = true
                    onSaveOnboarding(
                        fullName.ifBlank { initialName.ifBlank { "Future Doctor" } },
                        initialEmail,
                        selectedExam.name,
                        selectedSubjects.toList(),
                        targetExamDate.ifBlank { "2026-12-31" },
                        dailyHours.toDouble(),
                        preferredSlot.name,
                        dailyMcqGoal.toLong()
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("onboarding_continue_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PureWhite, strokeWidth = 2.dp)
                } else {
                    Text("Continue to Dashboard", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
