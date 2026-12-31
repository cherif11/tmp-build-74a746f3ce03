package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.GameHudState
import com.example.ui.theme.HudActionBlue
import com.example.ui.theme.HudActionBlueDark
import com.example.ui.theme.HudCrimson
import com.example.ui.theme.HudNavy
import com.example.ui.theme.HudNavyDark
import kotlin.math.roundToInt

/**
 * Formats coin balances compactly once they reach 1,000 (e.g. 999 -> "999", 1000 -> "1k", 1250 -> "1.2k", 12000 -> "12k").
 */
internal fun formatCompactCoins(value: Int): String {
    if (value < 0) return "0"
    if (value < 1_000) return value.toString()
    if (value < 1_000_000) {
        val thousands = value / 1_000
        val tenths = (value % 1_000) / 100
        return if (value < 10_000 && tenths > 0) {
            "${thousands}.${tenths}k"
        } else {
            "${thousands}k"
        }
    }
    val millions = value / 1_000_000
    val tenths = (value % 1_000_000) / 100_000
    return if (value < 10_000_000 && tenths > 0) {
        "${millions}.${tenths}m"
    } else {
        "${millions}m"
    }
}

/**
 * Glossy 3D comic-arcade pill button with a tactile bottom bevel lip,
 * vertical sheen gradient, and crisp white rim highlight.
 */
@Composable
internal fun ArcadeBevelButton(
    text: String,
    topColor: Color,
    bottomColor: Color,
    lipColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    contentColor: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.85f),
    cornerRadius: Dp = 26.dp,
    height: Dp = 56.dp,
    fontSizeSp: Float = 18f,
    bevelDepth: Dp = 5.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .height(height)
            .shadow(if (enabled) 10.dp else 4.dp, shape)
            .clip(shape)
            .background(lipColor)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        // Raised glossy face sitting above the bottom bevel lip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - bevelDepth)
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(topColor, bottomColor))
                )
                .border(2.2.dp, borderColor, shape),
            contentAlignment = Alignment.Center
        ) {
            // Subtle upper specular gloss strip matching superhero comic buttons
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.90f)
                    .padding(top = 4.dp)
                    .height((height - bevelDepth) * 0.34f)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (enabled) 0.38f else 0.14f), Color.Transparent)
                        )
                    )
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(Modifier.width(8.dp))
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = fontSizeSp.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = contentColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun ArcadeTogglePill(
    label: String,
    active: Boolean,
    icon: ImageVector,
    activeTop: Color,
    activeBottom: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(
                if (active) {
                    Brush.verticalGradient(listOf(activeTop, activeBottom))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF283760), HudNavyDark))
                }
            )
            .border(
                width = 2.dp,
                color = if (active) Color.White.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.24f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else Color(0xFF9EB0D9),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = if (active) Color.White else Color(0xFFB5C4E8),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LanguageSelectorSection(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HudNavyDark.copy(alpha = 0.82f))
            .border(1.5.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AppIcons.Language,
                contentDescription = stringResource(R.string.language_label),
                tint = Color(0xFF70BAFF),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.language_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (lang in AppLanguage.entries) {
                val isSelected = lang == selectedLanguage
                val chipShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(chipShape)
                        .background(
                            if (isSelected) {
                                Brush.verticalGradient(listOf(Color(0xFF42B2FF), HudActionBlue))
                            } else {
                                Brush.verticalGradient(listOf(HudNavy, Color(0xFF1A284F)))
                            }
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = chipShape
                        )
                        .clickable { onSelectLanguage(lang) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("lang_chip_${lang.code}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lang.nativeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.5.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
internal fun MenuSettingsDialog(
    hud: GameHudState,
    onToggleSound: () -> Unit,
    onSoundVolumeChange: (Float) -> Unit,
    onToggleHaptics: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    ModalScrim {
        ArcadeModalCard(
            title = stringResource(R.string.settings_title),
            accentColor = HudActionBlue
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArcadeTogglePill(
                    label = if (hud.soundEnabled) stringResource(R.string.sound_on) else stringResource(R.string.sound_off),
                    active = hud.soundEnabled,
                    icon = if (hud.soundEnabled) AppIcons.VolumeUp else AppIcons.VolumeOff,
                    activeTop = Color(0xFF42B2FF),
                    activeBottom = HudActionBlue,
                    contentDescription = stringResource(R.string.cd_toggle_sound),
                    onClick = onToggleSound,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_toggle_sound_button")
                )
                ArcadeTogglePill(
                    label = if (hud.hapticsEnabled) stringResource(R.string.haptics_on) else stringResource(R.string.haptics_off),
                    active = hud.hapticsEnabled,
                    icon = AppIcons.Vibration,
                    activeTop = Color(0xFFFF5A6B),
                    activeBottom = HudCrimson,
                    contentDescription = stringResource(R.string.cd_toggle_haptics),
                    onClick = onToggleHaptics,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_toggle_haptics_button")
                )
            }

            Spacer(Modifier.height(12.dp))

            LanguageSelectorSection(
                selectedLanguage = hud.language,
                onSelectLanguage = onSelectLanguage
            )

            Spacer(Modifier.height(16.dp))

            ArcadeBevelButton(
                text = stringResource(R.string.close_label),
                topColor = Color(0xFF42B2FF),
                bottomColor = HudActionBlue,
                lipColor = HudActionBlueDark,
                icon = Icons.Rounded.Close,
                height = 52.dp,
                fontSizeSp = 16f,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("close_settings_button")
            )
        }
    }
}
