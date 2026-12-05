package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.BobiLanguages
import com.example.core.BobiSound
import com.example.core.BobiSoundEngine
import com.example.core.LocalBobiStrings
import com.example.core.MediaStorageHelper
import com.example.data.BobiRepository
import com.example.data.UserEntity
import com.example.ui.components.BobiMediaImage
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.BobiCoffeeMilk
import com.example.ui.theme.BobiDarkBrown
import com.example.ui.theme.BobiLightPink
import com.example.ui.theme.BobiSoftBeige
import com.example.ui.theme.BobiWarmCream
import com.example.ui.theme.BobiYellow
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context as? Activity
                ?: throw IllegalStateException("Google Sign-In requires an Activity context")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google Sign-In failed")
        }
    }
}

@Composable
fun AuthScreen(
    selectedLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        BobiWarmCream,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BobiSoftBeige,
                    modifier = Modifier
                        .clickable {
                            BobiSoundEngine.play(BobiSound.TAP)
                            showLanguageDialog = true
                        }
                        .testTag("auth_language_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Language,
                            contentDescription = "Language",
                            tint = BobiDarkBrown,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            BobiLanguages.byCode(selectedLanguageCode).nativeName,
                            color = BobiDarkBrown,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            Image(
                painter = painterResource(id = R.drawable.bobi_logo),
                contentDescription = "Bobi Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(3.dp, BobiYellow, RoundedCornerShape(28.dp))
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = strings.appName,
                style = MaterialTheme.typography.displayLarge,
                color = BobiDarkBrown
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.welcomeTagline,
                style = MaterialTheme.typography.bodyLarge,
                color = BobiCoffeeMilk,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Real-Time Social Cloud",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BobiDarkBrown
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sign in with Google to sync posts, stories, chats, groups, QR friends, live streams & WebRTC calls across all devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BobiCoffeeMilk,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(20.dp))

                    if (errorMessage != null) {
                        Surface(
                            color = BobiLightPink,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = BobiDarkBrown,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            BobiSoundEngine.play(BobiSound.SEND)
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BobiYellow,
                            contentColor = BobiDarkBrown
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_signin_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = BobiDarkBrown,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = BobiDarkBrown,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = selectedLanguageCode,
            onSelect = {
                onSelectLanguage(it.code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
fun ProfileOnboardingScreen(
    repository: BobiRepository,
    selectedLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalBobiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseUser = remember { Firebase.auth.currentUser }

    val defaultUsername = remember(firebaseUser?.uid) {
        val raw = firebaseUser?.email?.substringBefore('@')
            ?: firebaseUser?.displayName
            ?: "bobi_${firebaseUser?.uid?.take(6).orEmpty()}"
        raw.lowercase().replace(Regex("[^a-z0-9_.]"), "").take(24).ifBlank { "bobiuser" }
    }

    var fullName by remember { mutableStateOf(firebaseUser?.displayName.orEmpty()) }
    var username by remember { mutableStateOf(defaultUsername) }
    var bio by remember { mutableStateOf("") }
    var pickedPhotoPath by remember {
        mutableStateOf(firebaseUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() } ?: UserEntity.DEFAULT_AVATAR_TOKEN)
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                MediaStorageHelper.copyUriToInternalFile(context, uri, "avatar", "jpg")
                    .onSuccess { pickedPhotoPath = it.absolutePath }
                    .onFailure { Toast.makeText(context, "Could not load image", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        BobiWarmCream,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = BobiCoffeeMilk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Switch Account", color = BobiCoffeeMilk, fontWeight = FontWeight.Bold)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BobiSoftBeige,
                    modifier = Modifier.clickable {
                        BobiSoundEngine.play(BobiSound.TAP)
                        showLanguageDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Language, contentDescription = "Language", tint = BobiDarkBrown, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            BobiLanguages.byCode(selectedLanguageCode).nativeName,
                            color = BobiDarkBrown,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Create Your Bobi Profile",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = BobiDarkBrown
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = firebaseUser?.email ?: "Choose your unique @username & photo",
                style = MaterialTheme.typography.bodySmall,
                color = BobiCoffeeMilk
            )

            Spacer(Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(BobiSoftBeige)
                            .border(2.5.dp, BobiCoffeeMilk, CircleShape)
                            .clickable {
                                BobiSoundEngine.play(BobiSound.CAMERA)
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("onboarding_pick_photo"),
                        contentAlignment = Alignment.Center
                    ) {
                        BobiMediaImage(
                            pathOrToken = pickedPhotoPath,
                            contentDescription = strings.addPhoto,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(BobiYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = strings.addPhoto,
                                tint = BobiDarkBrown,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(strings.addPhoto, style = MaterialTheme.typography.labelSmall, color = BobiCoffeeMilk)
                    Spacer(Modifier.height(14.dp))

                    BobiProfileInputField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = strings.fullName,
                        icon = { Icon(Icons.Default.Person, contentDescription = null, tint = BobiCoffeeMilk) },
                        tag = "onboarding_full_name"
                    )
                    Spacer(Modifier.height(10.dp))

                    BobiProfileInputField(
                        value = username,
                        onValueChange = { username = it },
                        label = strings.username,
                        icon = { Text("@", fontWeight = FontWeight.Bold, color = BobiCoffeeMilk) },
                        tag = "onboarding_username"
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio (optional)") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = BobiCoffeeMilk) },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BobiCoffeeMilk,
                            unfocusedBorderColor = BobiSoftBeige
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_bio")
                    )

                    if (errorMessage != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = BobiLightPink,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = BobiDarkBrown,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Button(
                        onClick = {
                            BobiSoundEngine.play(BobiSound.SEND)
                            errorMessage = null
                            isSaving = true
                            scope.launch {
                                repository.completeProfileSetup(
                                    fullName = fullName,
                                    username = username,
                                    bio = bio,
                                    photoPathOrUri = pickedPhotoPath
                                ).onSuccess {
                                    isSaving = false
                                }.onFailure { err ->
                                    isSaving = false
                                    errorMessage = err.message ?: "Could not save profile"
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BobiYellow,
                            contentColor = BobiDarkBrown
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("complete_profile_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = BobiDarkBrown,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = "Join Bobi",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = selectedLanguageCode,
            onSelect = {
                onSelectLanguage(it.code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun BobiProfileInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = icon,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BobiCoffeeMilk,
            unfocusedBorderColor = BobiSoftBeige
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}
