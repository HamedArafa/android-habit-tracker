package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.ui.theme.logoDrawable
import com.example.habittracker.ui.theme.ThemeChoice
import com.example.habittracker.ui.theme.ThemeSetting

private const val LogoRatio = 1120f / 1180f

@Composable
fun SettingsScreen(theme: ThemeSetting, version: String) {
    val choice by theme.choice.collectAsStateWithLifecycle()
    SettingsScreenContent(choice, phoneIsDark = isSystemInDarkTheme(), version = version, onChoose = theme::choose)
}

/**
 * The theme, and the whole logo with the app's version: nothing else for now, and no empty sections (009 R16).
 * The page may move later without changing anything else (009 R4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(choice: ThemeChoice, phoneIsDark: Boolean, version: String, onChoose: (ThemeChoice) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings), fontSize = 22.sp, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
        containerColor = colors.background,
    ) { padding ->
        Column(
            // Scrolls if a large font doesn't fit; otherwise the logo sits at the bottom.
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.appearance),
                Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
            )
            ThemeCard(choice, phoneIsDark, onChoose)
            Spacer(Modifier.weight(1f).heightIn(min = 32.dp))
            Image(
                painterResource(logoDrawable),
                contentDescription = stringResource(R.string.app_name), // what its lettering says
                Modifier.align(Alignment.CenterHorizontally).size(width = 120.dp, height = (120 / LogoRatio).dp),
            )
            Text(
                stringResource(R.string.version, version),
                Modifier.align(Alignment.CenterHorizontally).padding(bottom = 32.dp),
                fontSize = 13.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** System, Light and Dark in one segmented button. The chosen one has a check, not only its fill (009 R16). */
@Composable
private fun ThemeCard(choice: ThemeChoice, phoneIsDark: Boolean, onChoose: (ThemeChoice) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.theme), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(themeHint(choice, phoneIsDark)),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
            val options = ThemeChoice.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == choice,
                        onClick = { onChoose(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = colors.primaryContainer,
                            activeContentColor = colors.onPrimaryContainer,
                            activeBorderColor = colors.outline,
                            inactiveContainerColor = colors.surfaceContainerLowest,
                            inactiveContentColor = colors.onSurface,
                            inactiveBorderColor = colors.outline,
                        ),
                        icon = {
                            if (option == choice) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(themeLabel(option)), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) },
                    )
                }
            }
        }
    }
}

internal fun themeLabel(choice: ThemeChoice): Int = when (choice) {
    ThemeChoice.System -> R.string.theme_system
    ThemeChoice.Light -> R.string.theme_light
    ThemeChoice.Dark -> R.string.theme_dark
}

/** What the choice means, and with System, what the phone uses now (the canvas's Settings). */
internal fun themeHint(choice: ThemeChoice, phoneIsDark: Boolean): Int = when (choice) {
    ThemeChoice.System -> if (phoneIsDark) R.string.theme_system_hint_dark else R.string.theme_system_hint_light
    ThemeChoice.Light -> R.string.theme_light_hint
    ThemeChoice.Dark -> R.string.theme_dark_hint
}
