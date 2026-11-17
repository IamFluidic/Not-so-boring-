package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Widgets
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.WeatherPreferences
import com.example.ui.components.TactileCard
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.WeatherSkin
import com.example.ui.theme.toPalette
import com.example.widget.SkyPopWidgetUpdater

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsStudioSheet(
  preferences: WeatherPreferences,
  onOpenHourlyTimeline: () -> Unit,
  onOpenRadarMap: () -> Unit,
  onOpenFeelsLikeDetails: () -> Unit,
  onOpenMoonPhase: () -> Unit,
  onSelectSkin: (WeatherSkin) -> Unit,
  onSelectAppearanceMode: (ThemeAppearanceMode) -> Unit,
  onToggleFahrenheit: (Boolean) -> Unit,
  onToggleMph: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleSound: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background.copy(alpha = if (colors.isDark) 0.78f else 0.85f),
    contentColor = colors.textPrimary,
    scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.14f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "STUDIO & TOOLS",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "Skins, Radar & Moon",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_studio_button")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close studio",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Quick 2x2 launchers for Timeline Scrubber, Radar Map, Feels-Like Details, and Moon Phase
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TactileCard(
            cornerRadius = 18.dp,
            containerColor = colors.accent,
            borderColor = colors.accent,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = {
              onDismiss()
              onOpenHourlyTimeline()
            },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("studio_open_timeline_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Open hourly forecast timeline",
                tint = colors.onAccent,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Timeline",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onAccent,
              )
            }
          }

          TactileCard(
            cornerRadius = 18.dp,
            containerColor = colors.surfaceElevated,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = {
              onDismiss()
              onOpenRadarMap()
            },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("studio_open_radar_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Map,
                contentDescription = "Open live weather radar",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Radar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TactileCard(
            cornerRadius = 18.dp,
            containerColor = colors.surfaceElevated,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = {
              onDismiss()
              onOpenFeelsLikeDetails()
            },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("studio_open_feels_like_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Thermostat,
                contentDescription = "Open feels like details",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Feels Like",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
              )
            }
          }

          TactileCard(
            cornerRadius = 18.dp,
            containerColor = colors.surfaceElevated,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = {
              onDismiss()
              onOpenMoonPhase()
            },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("studio_open_moon_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.NightsStay,
                contentDescription = "Open moon phase model",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Moon",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "APPEARANCE MODE",
        style = MaterialTheme.typography.labelMedium,
        color = colors.textMuted,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ThemeAppearanceMode.entries.forEach { mode ->
          val isSelected = preferences.appearanceMode == mode
          TactileCard(
            cornerRadius = 16.dp,
            containerColor = if (isSelected) colors.accent else colors.surfaceElevated,
            borderColor = if (isSelected) colors.accent else colors.surfaceBorder,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = { onSelectAppearanceMode(mode) },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("appearance_mode_${mode.id}"),
          ) {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) colors.onAccent else colors.textPrimary,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "COLOR SKIN (DAY & NIGHT)",
        style = MaterialTheme.typography.labelMedium,
        color = colors.textMuted,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WeatherSkin.entries.forEach { skin ->
          val dayPalette = skin.toPalette(isNightAtmosphere = false)
          val nightPalette = skin.toPalette(isNightAtmosphere = true)
          val selected = preferences.skin == skin
          TactileCard(
            cornerRadius = 20.dp,
            borderColor = if (selected) colors.accent else colors.surfaceBorder,
            hapticsEnabled = preferences.hapticsEnabled,
            onClick = { onSelectSkin(skin) },
            modifier = Modifier.fillMaxWidth().testTag("skin_option_${skin.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Show Day Background + Night Background + Signature Accent swatches
                Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
                  Box(
                    modifier =
                      Modifier.size(26.dp)
                        .clip(CircleShape)
                        .background(dayPalette.background)
                        .border(1.5.dp, dayPalette.surfaceBorder, CircleShape)
                  )
                  Box(
                    modifier =
                      Modifier.size(26.dp)
                        .clip(CircleShape)
                        .background(nightPalette.background)
                        .border(1.5.dp, nightPalette.surfaceBorder, CircleShape)
                  )
                  Box(
                    modifier =
                      Modifier.size(26.dp)
                        .clip(CircleShape)
                        .background(dayPalette.accent)
                        .border(1.5.dp, dayPalette.surface, CircleShape)
                  )
                }

                Column {
                  Text(
                    text = skin.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                  )
                  Text(
                    text = skin.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                  )
                }
              }

              if (selected) {
                Box(
                  modifier =
                    Modifier.size(28.dp)
                      .clip(CircleShape)
                      .background(colors.accent),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected skin",
                    tint = colors.onAccent,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Text(
        text = "UNITS & SENSORY",
        style = MaterialTheme.typography.labelMedium,
        color = colors.textMuted,
      )
      Spacer(modifier = Modifier.height(10.dp))

      TactileCard(cornerRadius = 22.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          SettingSwitchRow(
            title = "Fahrenheit (°F)",
            subtitle = if (preferences.useFahrenheit) "Showing °F" else "Showing °C",
            checked = preferences.useFahrenheit,
            testTag = "toggle_fahrenheit",
            onCheckedChange = onToggleFahrenheit,
          )
          SettingSwitchRow(
            title = "Miles per hour (mph)",
            subtitle = if (preferences.useMph) "Wind in mph" else "Wind in km/h",
            checked = preferences.useMph,
            testTag = "toggle_mph",
            onCheckedChange = onToggleMph,
          )
          SettingSwitchRow(
            title = "Tactile Haptics",
            subtitle = "Crisp dial ticks when interacting",
            checked = preferences.hapticsEnabled,
            testTag = "toggle_haptics",
            onCheckedChange = onToggleHaptics,
          )
          SettingSwitchRow(
            title = "Mechanical Sound Clicks",
            subtitle = "Synthesized wooden clicks on taps",
            checked = preferences.soundEffectsEnabled,
            testTag = "toggle_sound",
            onCheckedChange = onToggleSound,
          )
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      val context = LocalContext.current
      Text(
        text = "HOME SCREEN WIDGETS",
        style = MaterialTheme.typography.labelMedium,
        color = colors.textMuted,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TactileCard(
          modifier = Modifier.weight(1f).testTag("pin_compact_widget_card"),
          onClick = {
            val pinned = SkyPopWidgetUpdater.requestPinWidget(context, compactWidget = true)
            if (!pinned) {
              Toast.makeText(
                  context,
                  "Long-press your home screen and choose Widgets → SkyPop",
                  Toast.LENGTH_LONG,
                )
                .show()
            }
          },
          cornerRadius = 18.dp,
          hapticsEnabled = preferences.hapticsEnabled,
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Widgets,
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = "Compact (2×2)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = colors.textPrimary,
            )
            Text(
              text = "3D temp & sun/cloud orb",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
        }

        TactileCard(
          modifier = Modifier.weight(1f).testTag("pin_forecast_widget_card"),
          onClick = {
            val pinned = SkyPopWidgetUpdater.requestPinWidget(context, compactWidget = false)
            if (!pinned) {
              Toast.makeText(
                  context,
                  "Long-press your home screen and choose Widgets → SkyPop",
                  Toast.LENGTH_LONG,
                )
                .show()
            }
          },
          cornerRadius = 18.dp,
          hapticsEnabled = preferences.hapticsEnabled,
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Widgets,
              contentDescription = null,
              tint = colors.secondaryAccent,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = "Forecast (4×2)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = colors.textPrimary,
            )
            Text(
              text = "Hourly strip & witty brief",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = SkyPopTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = colors.textPrimary,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = colors.onAccent,
          checkedTrackColor = colors.accent,
          uncheckedThumbColor = colors.textMuted,
          uncheckedTrackColor = colors.backgroundDeep,
        ),
    )
  }
}
