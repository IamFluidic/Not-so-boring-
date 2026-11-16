package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.MoonPhaseInfo
import com.example.ui.theme.SkyPopTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Interactive Moon Phase explorer modal displaying the true 3D Moon sphere for the city's
 * current astronomical lunar phase plus a 29.5-day cycle preview slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoonPhaseModalSheet(
  cityName: String,
  currentMoonPhase: MoonPhaseInfo,
  onTick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var previewPhase by remember(currentMoonPhase) {
    mutableFloatStateOf(currentMoonPhase.phase.toFloat())
  }

  val displayedPhase = remember(previewPhase) {
    val p = ((previewPhase.toDouble() % 1.0) + 1.0) % 1.0
    val illum = (((1.0 - cos(2.0 * PI * p)) * 0.5) * 100.0).roundToInt().coerceIn(0, 100)
    val age = p * 29.530588853
    val name =
      when {
        p < 0.03 || p >= 0.97 -> "New Moon"
        p < 0.22 -> "Waxing Crescent"
        p < 0.28 -> "First Quarter"
        p < 0.47 -> "Waxing Gibbous"
        p < 0.53 -> "Full Moon"
        p < 0.72 -> "Waning Gibbous"
        p < 0.78 -> "Last Quarter"
        else -> "Waning Crescent"
      }
    MoonPhaseInfo(
      phase = p,
      illuminationPct = illum,
      ageDays = age,
      phaseName = name,
      isWaxing = p < 0.5,
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background.copy(alpha = if (colors.isDark) 0.78f else 0.85f),
    contentColor = colors.textPrimary,
    scrimColor = Color.Black.copy(alpha = 0.14f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "LUNAR MODEL · ${cityName.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = displayedPhase.phaseName,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_moon_sheet")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close moon phase",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF18191D)),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.size(180.dp).testTag("moon_phase_preview_canvas")) {
          drawTrue3DMoon(
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.44f,
            moonPhase = displayedPhase,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TactileCard(cornerRadius = 16.dp, modifier = Modifier.weight(1f)) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "ILLUMINATION",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textMuted,
            )
            Text(
              text = "${displayedPhase.illuminationPct}%",
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = colors.textPrimary,
            )
          }
        }
        TactileCard(cornerRadius = 16.dp, modifier = Modifier.weight(1f)) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "LUNAR AGE",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textMuted,
            )
            Text(
              text = String.format(Locale.US, "%.1f d", displayedPhase.ageDays),
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = colors.textPrimary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "CYCLE EXPLORER",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
        Text(
          text = "Tonight: ${currentMoonPhase.phaseName} (${currentMoonPhase.illuminationPct}%)",
          style = MaterialTheme.typography.labelSmall,
          color = colors.accent,
        )
      }

      Slider(
        value = previewPhase,
        onValueChange = { next ->
          if (kotlin.math.abs(next - previewPhase) > 0.02f) {
            onTick()
          }
          previewPhase = next
        },
        valueRange = 0f..1f,
        modifier = Modifier.fillMaxWidth().testTag("moon_cycle_slider"),
        colors =
          SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.surfaceBorder,
          ),
      )
    }
  }
}
