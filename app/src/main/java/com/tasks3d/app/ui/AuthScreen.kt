package com.tasks3d.app.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.tasks3d.app.ui.components.Motion3DBackground
import com.tasks3d.app.ui.theme.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    viewModel: TasksViewModel,
    darkTheme: Boolean,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    var isSignUp by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            runCatching {
                val task = GoogleSignIn.getSignedInAccountFromIntent(res.data)
                val account = task.getResult(ApiException::class.java)
                val token = account?.idToken
                if (token != null) {
                    isLoading = true
                    viewModel.signInWithGoogleToken(token) { err ->
                        isLoading = false
                        if (err == null) onBack() else errorMsg = err
                    }
                } else {
                    errorMsg = "Missing Google ID token (check Web Client ID in google-services.json)"
                }
            }.onFailure { errorMsg = it.localizedMessage }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Motion3DBackground(darkTheme = darkTheme)
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(strings.accountTitle) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !isSignUp, onClick = { isSignUp = false; errorMsg = null }, label = { Text(strings.signInTab) }, modifier = Modifier.weight(1f))
                            FilterChip(selected = isSignUp, onClick = { isSignUp = true; errorMsg = null }, label = { Text(strings.signUpTab) }, modifier = Modifier.weight(1f))
                        }

                        if (isSignUp) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(strings.nameOptionalHint) },
                                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text(strings.emailHint) },
                            leadingIcon = { Icon(Icons.Rounded.Email, null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(strings.passwordHint) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!isSignUp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    if (email.isBlank()) { errorMsg = strings.emailHint; return@TextButton }
                                    viewModel.sendPasswordReset(email) { err ->
                                        if (err == null) Toast.makeText(context, strings.resetSentMsg, Toast.LENGTH_SHORT).show()
                                        else errorMsg = err
                                    }
                                }) {
                                    Text(strings.forgotPassword, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        if (errorMsg != null) {
                            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }

                        Button(
                            enabled = !isLoading && (!isSignUp || name.isNotBlank()) && email.isNotBlank() && password.length >= 6,
                            onClick = {
                                isLoading = true; errorMsg = null
                                if (isSignUp) {
                                    viewModel.signUpWithEmail(name, email, password) { err ->
                                        isLoading = false; if (err == null) onBack() else errorMsg = err
                                    }
                                } else {
                                    viewModel.signInWithEmail(email, password) { err ->
                                        isLoading = false; if (err == null) onBack() else errorMsg = err
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                            else Text(if (isSignUp) strings.signUpTab else strings.signInTab, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider()

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                                    val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).requestEmail()
                                    if (resId != 0) gsoBuilder.requestIdToken(context.getString(resId))
                                    val client = GoogleSignIn.getClient(context, gsoBuilder.build())
                                    googleLauncher.launch(client.signInIntent)
                                }.onFailure { errorMsg = it.localizedMessage }
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            GoogleGLogo(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(strings.continueWithGoogle, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        // Red (top-left to top-right)
        drawArc(Color(0xFFEA4335), startAngle = 205f, sweepAngle = 115f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth, cap = StrokeCap.Butt))
        // Yellow (left)
        drawArc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 68f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth, cap = StrokeCap.Butt))
        // Green (bottom)
        drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 98f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth, cap = StrokeCap.Butt))
        // Blue (right bottom)
        drawArc(Color(0xFF4285F4), startAngle = -5f, sweepAngle = 55f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(strokeWidth, cap = StrokeCap.Butt))
        // Blue horizontal bar
        val cy = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, cy),
            end = Offset(size.width - inset * 0.3f, cy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
