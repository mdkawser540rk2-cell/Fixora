package com.fixora.app.core.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fixora.app.core.Language
import com.fixora.app.core.ThemeMode
import java.util.Locale

val LocalCopy = staticCompositionLocalOf<Context> { error("Localized resources not installed") }
@Composable fun CopyProvider(language: Language, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val localized = remember(base, language, configuration) {
        base.createConfigurationContext(Configuration(configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) })
    }
    CompositionLocalProvider(LocalCopy provides localized, content = content)
}
@Composable fun copy(id: Int, vararg args: Any): String = LocalCopy.current.getString(id, *args)
private val light = lightColorScheme(primary=Color(0xFF17634F), onPrimary=Color(0xFFFFFFFF), primaryContainer=Color(0xFFE0EEE7), onPrimaryContainer=Color(0xFF172C27), background=Color(0xFFF5F7F5), onBackground=Color(0xFF172C27), surface=Color.White, onSurface=Color(0xFF172C27), surfaceVariant=Color(0xFFE8EEEA), onSurfaceVariant=Color(0xFF51645C), outline=Color(0xFF51645C), outlineVariant=Color(0xFFD9E2DC), error=Color(0xFFA52B35), onError=Color(0xFFFFFFFF), errorContainer=Color(0xFFFCE8E9), onErrorContainer=Color(0xFFA52B35))
private val dark = darkColorScheme(primary=Color(0xFF8DD9B9), onPrimary=Color(0xFF122B21), primaryContainer=Color(0xFF29443A), onPrimaryContainer=Color(0xFFEAF2EE), background=Color(0xFF101715), onBackground=Color(0xFFEAF2EE), surface=Color(0xFF18221F), onSurface=Color(0xFFEAF2EE), surfaceVariant=Color(0xFF25332D), onSurfaceVariant=Color(0xFFA9BAB2), outline=Color(0xFFA9BAB2), outlineVariant=Color(0xFF34433D), error=Color(0xFFFFB4AB), onError=Color(0xFF69000C), errorContainer=Color(0xFF48272A), onErrorContainer=Color(0xFFFFB4AB))
private val type = Typography(
    headlineMedium=TextStyle(fontSize=28.sp, lineHeight=42.sp, fontWeight=FontWeight.SemiBold),
    headlineSmall=TextStyle(fontSize=22.sp, lineHeight=33.sp, fontWeight=FontWeight.SemiBold),
    titleMedium=TextStyle(fontSize=18.sp, lineHeight=27.sp, fontWeight=FontWeight.SemiBold),
    bodyLarge=TextStyle(fontSize=16.sp, lineHeight=24.sp), bodyMedium=TextStyle(fontSize=14.sp,lineHeight=21.sp),
    labelLarge=TextStyle(fontSize=14.sp,lineHeight=21.sp,fontWeight=FontWeight.Medium), labelMedium=TextStyle(fontSize=12.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium))
@Composable fun isDark(mode: ThemeMode) = when(mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
@Composable fun FixoraTheme(darkMode: Boolean, content: @Composable () -> Unit) = MaterialTheme(colorScheme=if(darkMode) dark else light, typography=type, shapes=Shapes(small=RoundedCornerShape(8.dp),medium=RoundedCornerShape(12.dp),large=RoundedCornerShape(16.dp)),content=content)
@Composable fun PrimaryAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick=onClick, enabled=enabled, modifier=Modifier.fillMaxWidth().heightIn(min=48.dp), shape=MaterialTheme.shapes.small) { Text(label, style=MaterialTheme.typography.bodyLarge, modifier=Modifier.padding(vertical=4.dp)) }
}
@Composable fun SectionHeader(label: String) { Text(label, style=MaterialTheme.typography.titleMedium, color=MaterialTheme.colorScheme.onBackground) }
@Composable fun Supporting(text: String) { Text(text, style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable fun EmptyState(title: String, body: String) { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.headlineSmall); Supporting(body) } }
@Composable fun Rule() { HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant) }
