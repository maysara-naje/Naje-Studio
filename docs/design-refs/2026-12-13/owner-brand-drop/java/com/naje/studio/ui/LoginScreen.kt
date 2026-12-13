@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.naje.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// النص والشكل المرافق له، والبداية من "لا أحد يعلم"
private val scenes = listOf(
    "لا أحد يعلم ما حدود ما أستطيع فعله" to 0,
    "من فكرة واحدة إلى صورة وصوت وفيديو" to 1,
    "أبني معك، طبقةً فوق طبقة" to 2,
    "اكتب ما تتخيّله، والباقي عليّ" to 3,
    "بنية تحتية لكل ما تريد أن تصنعه" to 4,
)

private data class Palette(val top: Color, val bottom: Color, val ink: Color, val paper: Color, val muted: Color)

private val DarkPalette = Palette(Color(0xFF2E2C2A), Color(0xFF1B1A19), Color(0xFFF4F0E8), Color(0xFF1B1A19), Color(0xFFBDB3A4))
private val LightPalette = Palette(Color(0xFFFBF9F4), Color(0xFFEFEAE0), Color(0xFF161412), Color(0xFFF8F5EF), Color(0xFF6B645A))

@Composable
fun LoginScreen(
    dark: Boolean = isSystemInDarkTheme(),
    loading: Boolean = false,
    onGoogle: () -> Unit,
    onEmailLogin: (email: String, password: String) -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onTerms: () -> Unit,
    onPrivacy: () -> Unit,
) {
    val c = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(primary = c.ink, onPrimary = c.paper, surface = c.bottom, onSurface = c.ink)
    } else {
        lightColorScheme(primary = c.ink, onPrimary = c.paper, surface = c.bottom, onSurface = c.ink)
    }

    var scene by rememberSaveable { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(600)
        while (true) {
            val text = scenes[scene].first
            for (i in 1..text.length) { typed = text.take(i); delay(55) }
            delay(2200)
            for (i in text.length downTo 0) { typed = text.take(i); delay(22) }
            scene = (scene + 1) % scenes.size
            delay(250)
        }
    }

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            BoxWithConstraints(
                Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.top, c.bottom))).safeDrawingPadding()
            ) {
                val screen = maxHeight
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = screen).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NajeBrand(dark, logoSize = if (screen < 700.dp) 190.dp else 260.dp)
                        Spacer(Modifier.height(8.dp))
                        LineMorph(scenes[scene].second, c.ink, Modifier.fillMaxWidth().height(if (screen < 700.dp) 100.dp else 140.dp))
                        Text(
                            "$typed|", color = c.muted, fontSize = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 44.dp),
                        )
                    }

                    Column(Modifier.padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = onGoogle, enabled = agreed && !loading,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = c.paper, strokeWidth = 2.dp)
                            else Text("G", fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text("المتابعة باستخدام Google", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { sheet = true }, enabled = agreed && !loading,
                            border = BorderStroke(1.dp, c.ink.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text("@  الدخول بالبريد", fontWeight = FontWeight.Bold) }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                            Text("أوافق على", color = c.muted, fontSize = 12.sp)
                            Link("شروط الخدمة", c.ink, onTerms)
                            Text("و", color = c.muted, fontSize = 12.sp)
                            Link("سياسة الخصوصية", c.ink, onPrivacy)
                        }
                    }
                }
            }

            if (sheet) {
                ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = c.bottom) {
                    EmailForm(c, loading, onEmailLogin, onRegister, onForgotPassword, onGoogle)
                }
            }
        }
    }
}

@Composable
private fun Link(text: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 4.dp)) {
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
    }
}

@Composable
private fun EmailForm(
    c: Palette,
    loading: Boolean,
    onLogin: (String, String) -> Unit,
    onRegister: () -> Unit,
    onForgot: (String) -> Unit,
    onGoogle: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("أهلًا فيك من جديد", color = c.muted)
        OutlinedTextField(
            email, { email = it }, label = { Text("البريد الإلكتروني") }, singleLine = true, shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            password, { password = it }, label = { Text("كلمة المرور") }, singleLine = true, shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "إخفاء" else "إظهار") } },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onLogin(email.trim(), password) },
            enabled = !loading && email.contains("@") && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("دخول", fontWeight = FontWeight.Bold) }
        Text("أو", color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = onGoogle, enabled = !loading, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("المتابعة مع Google")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onRegister) { Text("حساب جديد", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { onForgot(email.trim()) }) { Text("نسيت كلمة المرور") }
        }
        Text(
            "نفس حسابك على naje-ai.qelvaai.com", color = c.muted, fontSize = 11.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
    }
}
