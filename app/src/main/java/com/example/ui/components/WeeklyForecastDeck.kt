package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyForecast
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.ui.theme.SkyPopTheme
import kotlin.math.roundToInt

@Composable
fun WeeklyForecastDeck(
  daily: List<DailyForecast>,
  useFahrenheit: Boolean,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onRowPop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (daily.isEmpty()) return
  val colors = SkyPopTheme.colors
  val weekMin = daily.minOf { it.tempMinC }
  val weekMax = daily.maxOf { it.tempMaxC }
  val weekSpan = (weekMax - weekMin).coerceAtLeast(1.0)

  var expandedIso by remember { mutableStateOf<String?>(null) }

  TactileCard(modifier = modifier.fillMaxWidth().testTag("weekly_forecast_card")) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "7-DAY OUTLOOK",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textMuted,
        )
        Text(
          text = "Tap a day for details",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        daily.forEach { day ->
          val isExpanded = expandedIso == day.dateIso
          val lowPos = ((day.tempMinC - weekMin) / weekSpan).toFloat().coerceIn(0f, 1f)
          val highPos = ((day.tempMaxC - weekMin) / weekSpan).toFloat().coerceIn(lowPos + 0.08f, 1f)

          TactileCard(
            cornerRadius = 18.dp,
            containerColor =
              if (isExpanded) colors.surfaceElevated
              else colors.backgroundDeep.copy(alpha = 0.52f),
            lipColor = colors.surfaceShadow.copy(alpha = 0.55f),
            hapticsEnabled = hapticsEnabled,
            onClick = {
              expandedIso = if (isExpanded) null else day.dateIso
              onRowPop()
            },
            modifier = Modifier.fillMaxWidth().testTag("daily_row_${day.dateIso}"),
          ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.width(64.dp)) {
                  Text(
                    text = day.dayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                  )
                  Text(
                    text = day.shortDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                  )
                }

                // Weather glyph + rain badge
                Row(
                  modifier = Modifier.width(66.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = conditionIcon(day.condition),
                    contentDescription = day.condition.label,
                    tint =
                      when (day.condition) {
                        WeatherCondition.CLEAR -> colors.sunGold
                        WeatherCondition.RAIN,
                        WeatherCondition.HEAVY_RAIN,
                        WeatherCondition.DRIZZLE -> colors.rainBlue
                        WeatherCondition.THUNDERSTORM -> colors.accent
                        else -> colors.textSecondary
                      },
                    modifier = Modifier.size(20.dp),
                  )
                  if (day.precipProbMax >= 20) {
                    Text(
                      text = "${day.precipProbMax}%",
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.rainBlue,
                    )
                  }
                }

                // Low temp
                Text(
                  text = "${UnitFormatter.formatTemp(day.tempMinC, useFahrenheit)}°",
                  style = MaterialTheme.typography.labelLarge,
                  color = colors.textMuted,
                  modifier = Modifier.width(34.dp),
                )

                // Relative temperature bar
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(8.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .background(colors.surfaceBorder.copy(alpha = 0.65f))
                ) {
                  Row(modifier = Modifier.fillMaxWidth()) {
                    if (lowPos > 0.01f) {
                      Spacer(modifier = Modifier.weight(lowPos))
                    }
                    Box(
                      modifier =
                        Modifier.weight((highPos - lowPos).coerceAtLeast(0.08f))
                          .height(8.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(
                            Brush.horizontalGradient(
                              colors = listOf(colors.secondaryAccent, colors.accent)
                            )
                          )
                    )
                    val trailing = (1f - highPos).coerceAtLeast(0f)
                    if (trailing > 0.01f) {
                      Spacer(modifier = Modifier.weight(trailing))
                    }
                  }
                }

                // High temp
                Text(
                  text = "${UnitFormatter.formatTemp(day.tempMaxC, useFahrenheit)}°",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = colors.textPrimary,
                  modifier = Modifier.padding(start = 10.dp),
                )
              }

              AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    DetailChip(label = "CONDITION", value = day.condition.label)
                    DetailChip(label = "UV MAX", value = "${day.uvIndexMax.roundToInt()}")
                    DetailChip(
                      label = "WIND MAX",
                      value =
                        "${UnitFormatter.formatWind(day.windSpeedMaxKmh, useMph)} ${UnitFormatter.windUnitLabel(useMph)}",
                    )
                  }
                  Spacer(modifier = Modifier.height(8.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    DetailChip(label = "SUNRISE", value = day.sunrise)
                    DetailChip(label = "SUNSET", value = day.sunset)
                    DetailChip(
                      label = "PRECIP",
                      value = String.format("%.1f mm", day.precipSumMm),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DetailChip(label: String, value: String) {
  val colors = SkyPopTheme.colors
  Column {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
    Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
  }
}

fun conditionIcon(condition: WeatherCondition): ImageVector =
  when (condition) {
    WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.OVERCAST -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.Grain
    WeatherCondition.DRIZZLE -> Icons.Rounded.WaterDrop
    WeatherCondition.RAIN,
    WeatherCondition.HEAVY_RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.THUNDERSTORM -> Icons.Rounded.Thunderstorm
  }
