package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FeelsLikeFactor
import com.example.data.model.FeelsLikeResult
import com.example.data.model.UnitFormatter
import com.example.ui.theme.SkyPopTheme
import kotlin.math.roundToInt

/**
 * Displays the personalized Feels-Like calculation breakdown combining current air temperature,
 * relative humidity, and wind speed.
 */
@Composable
fun FeelsLikeBreakdownCard(
  airTempC: Double,
  humidity: Int,
  windSpeedKmh: Double,
  feelsLikeResult: FeelsLikeResult,
  useFahrenheit: Boolean,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onCardPop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  val airDisplay = UnitFormatter.formatTemp(airTempC, useFahrenheit)
  val feelsDisplay = UnitFormatter.formatTemp(feelsLikeResult.feelsLikeC, useFahrenheit)
  val deltaDisplay = feelsDisplay - airDisplay
  val deltaText =
    when {
      deltaDisplay > 0 -> "+$deltaDisplay°"
      deltaDisplay < 0 -> "$deltaDisplay°"
      else -> "0°"
    }
  val factorColor =
    when (feelsLikeResult.factor) {
      FeelsLikeFactor.WIND_CHILL -> colors.rainBlue
      FeelsLikeFactor.HUMIDITY -> colors.accent
      FeelsLikeFactor.BALANCED -> colors.mintGood
    }

  TactileCard(
    modifier = modifier.fillMaxWidth().testTag("feels_like_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = onCardPop,
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "PERSONALIZED FEELS LIKE",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "$feelsDisplay°",
              style = MaterialTheme.typography.displayMedium,
              color = colors.textPrimary,
            )
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(999.dp))
                  .background(factorColor.copy(alpha = 0.14f))
                  .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
              Text(
                text = "${feelsLikeResult.factor.badgeLabel} ($deltaText)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = factorColor,
              )
            }
          }
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "AIR TEMP",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
          Text(
            text = "$airDisplay°",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = feelsLikeResult.summary,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
      )

      Spacer(modifier = Modifier.height(12.dp))

      // 3-factor input breakdown chips
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FactorChip(
          label = "TEMP",
          value = "$airDisplay${UnitFormatter.tempUnitSymbol(useFahrenheit)}",
          modifier = Modifier.weight(1f),
        )
        FactorChip(
          label = "HUMIDITY",
          value = "$humidity%",
          modifier = Modifier.weight(1f),
        )
        FactorChip(
          label = "WIND",
          value =
            "${UnitFormatter.formatWind(windSpeedKmh, useMph)} ${UnitFormatter.windUnitLabel(useMph)}",
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun FactorChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(colors.backgroundDeep.copy(alpha = 0.65f))
        .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = colors.textPrimary,
    )
  }
}
