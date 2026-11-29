package com.kboard.shahid.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.kboard.shahid.app.data.preferences.ThemePreset

data class KeyboardPalette(
    val background: Color,
    val backgroundGradient: Brush? = null,
    val stripBackground: Color,
    val keyBackground: Color,
    val specialKeyBackground: Color,
    val accentBackground: Color,
    val keyText: Color,
    val subText: Color,
    val accentText: Color,
    val keyBorder: Color,
    val glowColor: Color,
    val isDark: Boolean
)

object ThemePresets {

    fun paletteFor(preset: ThemePreset, materialScheme: ColorScheme, isSystemDark: Boolean): KeyboardPalette {
        return when (preset) {
            ThemePreset.MATERIAL_YOU -> KeyboardPalette(
                background = materialScheme.surfaceContainerLow,
                stripBackground = materialScheme.surfaceContainer,
                keyBackground = materialScheme.surfaceContainerHighest,
                specialKeyBackground = materialScheme.secondaryContainer,
                accentBackground = materialScheme.primary,
                keyText = materialScheme.onSurface,
                subText = materialScheme.onSurfaceVariant,
                accentText = materialScheme.onPrimary,
                keyBorder = materialScheme.outlineVariant,
                glowColor = materialScheme.primary,
                isDark = isSystemDark
            )
            ThemePreset.MIDNIGHT -> KeyboardPalette(
                background = Color(0xFF0F172A),
                stripBackground = Color(0xFF131C33),
                keyBackground = Color(0xFF1E293B),
                specialKeyBackground = Color(0xFF334155),
                accentBackground = Color(0xFF6366F1),
                keyText = Color(0xFFF8FAFC),
                subText = Color(0xFF94A3B8),
                accentText = Color.White,
                keyBorder = Color(0xFF475569),
                glowColor = Color(0xFF818CF8),
                isDark = true
            )
            ThemePreset.AMOLED_BLACK -> KeyboardPalette(
                background = Color(0xFF000000),
                stripBackground = Color(0xFF080808),
                keyBackground = Color(0xFF161618),
                specialKeyBackground = Color(0xFF222226),
                accentBackground = Color(0xFF3B82F6),
                keyText = Color(0xFFFFFFFF),
                subText = Color(0xFF9CA3AF),
                accentText = Color.White,
                keyBorder = Color(0xFF2D2D34),
                glowColor = Color(0xFF60A5FA),
                isDark = true
            )
            ThemePreset.OCEAN -> KeyboardPalette(
                background = Color(0xFF072227),
                backgroundGradient = Brush.verticalGradient(listOf(Color(0xFF072227), Color(0xFF0B3B49))),
                stripBackground = Color(0xFF092C36),
                keyBackground = Color(0xFF114B5F),
                specialKeyBackground = Color(0xFF1A657A),
                accentBackground = Color(0xFF06B6D4),
                keyText = Color(0xFFECFEFF),
                subText = Color(0xFFA5F3FC),
                accentText = Color(0xFF042F2E),
                keyBorder = Color(0xFF22D3EE).copy(alpha = 0.35f),
                glowColor = Color(0xFF22D3EE),
                isDark = true
            )
            ThemePreset.SUNSET -> KeyboardPalette(
                background = Color(0xFF2A1228),
                backgroundGradient = Brush.linearGradient(listOf(Color(0xFF3B1237), Color(0xFF7C2D12), Color(0xFF431407))),
                stripBackground = Color(0xFF3A1633),
                keyBackground = Color(0xFF5A2338).copy(alpha = 0.88f),
                specialKeyBackground = Color(0xFF7A2E3F).copy(alpha = 0.9f),
                accentBackground = Color(0xFFF97316),
                keyText = Color(0xFFFFF7ED),
                subText = Color(0xFFFED7AA),
                accentText = Color.White,
                keyBorder = Color(0xFFFB923C).copy(alpha = 0.4f),
                glowColor = Color(0xFFFB923C),
                isDark = true
            )
            ThemePreset.FOREST -> KeyboardPalette(
                background = Color(0xFF0B1F16),
                backgroundGradient = Brush.verticalGradient(listOf(Color(0xFF0B1F16), Color(0xFF132E21))),
                stripBackground = Color(0xFF10281D),
                keyBackground = Color(0xFF1B3B2B),
                specialKeyBackground = Color(0xFF26523C),
                accentBackground = Color(0xFF10B981),
                keyText = Color(0xFFECFDF5),
                subText = Color(0xFFA7F3D0),
                accentText = Color(0xFF022C22),
                keyBorder = Color(0xFF34D399).copy(alpha = 0.35f),
                glowColor = Color(0xFF34D399),
                isDark = true
            )
            ThemePreset.NEON -> KeyboardPalette(
                background = Color(0xFF090714),
                backgroundGradient = Brush.linearGradient(listOf(Color(0xFF090714), Color(0xFF1A0B2E))),
                stripBackground = Color(0xFF120A24),
                keyBackground = Color(0xFF1B1038),
                specialKeyBackground = Color(0xFF2A1754),
                accentBackground = Color(0xFFEC4899),
                keyText = Color(0xFFF5F3FF),
                subText = Color(0xFF38BDF8),
                accentText = Color.White,
                keyBorder = Color(0xFFEC4899).copy(alpha = 0.65f),
                glowColor = Color(0xFF22D3EE),
                isDark = true
            )
            ThemePreset.PAPER -> KeyboardPalette(
                background = Color(0xFFF1F5F9),
                stripBackground = Color(0xFFE2E8F0),
                keyBackground = Color(0xFFFFFFFF),
                specialKeyBackground = Color(0xFFCBD5E1),
                accentBackground = Color(0xFF2563EB),
                keyText = Color(0xFF0F172A),
                subText = Color(0xFF475569),
                accentText = Color.White,
                keyBorder = Color(0xFFCBD5E1),
                glowColor = Color(0xFF3B82F6),
                isDark = false
            )
            ThemePreset.GLASS -> KeyboardPalette(
                background = Color(0xFF1A2438),
                backgroundGradient = Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF312E81), Color(0xFF0F172A))),
                stripBackground = Color(0x33FFFFFF),
                keyBackground = Color(0x2BFFFFFF),
                specialKeyBackground = Color(0x40FFFFFF),
                accentBackground = Color(0xFF38BDF8),
                keyText = Color.White,
                subText = Color(0xFFE2E8F0),
                accentText = Color(0xFF082F49),
                keyBorder = Color(0x55FFFFFF),
                glowColor = Color(0xFF7DD3FC),
                isDark = true
            )
        }
    }

    fun appColorSchemeFor(preset: ThemePreset, dark: Boolean): ColorScheme {
        return when (preset) {
            ThemePreset.AMOLED_BLACK -> darkColorScheme(
                primary = Color(0xFF60A5FA),
                secondary = Color(0xFF818CF8),
                background = Color(0xFF000000),
                surface = Color(0xFF09090B),
                surfaceVariant = Color(0xFF18181B)
            )
            ThemePreset.OCEAN -> darkColorScheme(
                primary = Color(0xFF22D3EE),
                secondary = Color(0xFF38BDF8),
                background = Color(0xFF051B20),
                surface = Color(0xFF09262E)
            )
            ThemePreset.SUNSET -> darkColorScheme(
                primary = Color(0xFFFB923C),
                secondary = Color(0xFFF43F5E),
                background = Color(0xFF1F0D1D),
                surface = Color(0xFF2C1327)
            )
            ThemePreset.FOREST -> darkColorScheme(
                primary = Color(0xFF34D399),
                secondary = Color(0xFF10B981),
                background = Color(0xFF081710),
                surface = Color(0xFF0F241A)
            )
            ThemePreset.NEON -> darkColorScheme(
                primary = Color(0xFFEC4899),
                secondary = Color(0xFF22D3EE),
                background = Color(0xFF090714),
                surface = Color(0xFF130D26)
            )
            ThemePreset.PAPER -> lightColorScheme(
                primary = Color(0xFF2563EB),
                secondary = Color(0xFF4F46E5),
                background = Color(0xFFF8FAFC),
                surface = Color(0xFFFFFFFF)
            )
            else -> if (dark) {
                darkColorScheme(
                    primary = Color(0xFF818CF8),
                    secondary = Color(0xFF38BDF8),
                    background = Color(0xFF0B1120),
                    surface = Color(0xFF111827)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF4F46E5),
                    secondary = Color(0xFF0284C7),
                    background = Color(0xFFF8FAFC),
                    surface = Color(0xFFFFFFFF)
                )
            }
        }
    }
}
