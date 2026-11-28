package com.apkscode.neontranslate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apkscode.neontranslate.ui.TranslateScreen

private val CyberDark = darkColorScheme(
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF04060D),
    primaryContainer = Color(0xFF0A2B33),
    onPrimaryContainer = Color(0xFFB8FBFF),
    secondary = Color(0xFFFF2BD6),
    onSecondary = Color(0xFF04060D),
    secondaryContainer = Color(0xFF3A0A33),
    onSecondaryContainer = Color(0xFFFFC7F2),
    tertiary = Color(0xFF39FF14),
    onTertiary = Color(0xFF04060D),
    background = Color(0xFF04060D),
    onBackground = Color(0xFFE6F7FF),
    surface = Color(0xFF0A1020),
    onSurface = Color(0xFFE6F7FF),
    surfaceVariant = Color(0xFF111A30),
    onSurfaceVariant = Color(0xFF7C93B4),
    outline = Color(0xFF43566F),
    error = Color(0xFFFF3B5C),
    onError = Color(0xFF04060D),
)

private val CyberTypography = Typography(
    bodyLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = CyberDark, typography = CyberTypography) {
                TranslateScreen(viewModel())
            }
        }
    }
}
