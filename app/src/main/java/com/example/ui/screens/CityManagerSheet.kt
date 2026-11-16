package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.CityLoadState
import com.example.data.model.SavedCity
import com.example.data.model.UnitFormatter
import com.example.ui.components.TactileCard
import com.example.ui.theme.SkyPopTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityManagerSheet(
  cities: List<SavedCity>,
  activeCityId: String,
  weatherByCity: Map<String, CityLoadState>,
  useFahrenheit: Boolean,
  hapticsEnabled: Boolean,
  searchQuery: String,
  searchResults: List<SavedCity>,
  isSearching: Boolean,
  searchError: String?,
  isLocatingGps: Boolean,
  locationBannerMessage: String?,
  onSearchQueryChange: (String) -> Unit,
  onSelectCity: (String) -> Unit,
  onAddCity: (SavedCity) -> Unit,
  onRemoveCity: (String) -> Unit,
  onUseGpsLocation: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
      val granted =
        perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        onUseGpsLocation()
      }
    }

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
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 24.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "PLACES",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "Switch or add cities",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_cities_button")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close places",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Live City Search Field
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("city_search_input"),
        placeholder = { Text("Search any city worldwide...") },
        leadingIcon = {
          Icon(imageVector = Icons.Rounded.Search, contentDescription = "Search cities")
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChange("") }) {
              Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.surfaceBorder,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
          ),
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Use Current Location Tactile Action
      TactileCard(
        cornerRadius = 18.dp,
        containerColor = colors.accent,
        lipColor = colors.surfaceShadow,
        borderColor = colors.accent,
        hapticsEnabled = hapticsEnabled,
        onClick = {
          val fineGranted =
            ContextCompat.checkSelfPermission(
              context,
              Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
          val coarseGranted =
            ContextCompat.checkSelfPermission(
              context,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
          if (fineGranted || coarseGranted) {
            onUseGpsLocation()
          } else {
            locationPermissionLauncher.launch(
              arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
              )
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("use_gps_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (isLocatingGps) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = colors.onAccent,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.MyLocation,
              contentDescription = "Use GPS location",
              tint = colors.onAccent,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = if (isLocatingGps) "Pinpointing your sky..." else "Use Current Location",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onAccent,
          )
        }
      }

      if (!locationBannerMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = locationBannerMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.accent,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      LazyColumn(
        modifier = Modifier.fillMaxWidth().height(340.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (searchQuery.trim().length >= 2) {
          if (isSearching) {
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.Center,
              ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = colors.accent)
              }
            }
          } else if (searchError != null) {
            item {
              Text(
                text = searchError,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.coralAlert,
                modifier = Modifier.padding(8.dp),
              )
            }
          } else if (searchResults.isEmpty()) {
            item {
              Text(
                text = "No matching places found.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                modifier = Modifier.padding(8.dp),
              )
            }
          } else {
            items(searchResults, key = { it.id }) { result ->
              TactileCard(
                cornerRadius = 18.dp,
                hapticsEnabled = hapticsEnabled,
                onClick = {
                  onAddCity(result)
                  onDismiss()
                },
                modifier = Modifier.fillMaxWidth().testTag("search_result_${result.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = result.name,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = colors.textPrimary,
                    )
                    Text(
                      text =
                        listOf(result.region, result.country)
                          .filter { it.isNotBlank() }
                          .joinToString(", "),
                      style = MaterialTheme.typography.bodyMedium,
                      color = colors.textSecondary,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.size(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Add,
                      contentDescription = "Add ${result.name}",
                      tint = colors.accent,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        } else {
          items(cities, key = { it.id }) { city ->
            val isActive = city.id == activeCityId
            val weather = (weatherByCity[city.id] as? CityLoadState.Success)?.data
            TactileCard(
              cornerRadius = 20.dp,
              containerColor = if (isActive) colors.surfaceElevated else colors.surface,
              borderColor = if (isActive) colors.accent else colors.surfaceBorder,
              hapticsEnabled = hapticsEnabled,
              onClick = {
                onSelectCity(city.id)
                onDismiss()
              },
              modifier = Modifier.fillMaxWidth().testTag("saved_city_${city.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (city.isCurrentLocation) {
                      Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Current GPS location",
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                    Text(
                      text = city.name,
                      style = MaterialTheme.typography.titleLarge,
                      color = colors.textPrimary,
                    )
                    if (isActive) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Active city",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                  Text(
                    text =
                      weather?.condition?.label
                        ?: listOf(city.region, city.country)
                          .filter { it.isNotBlank() }
                          .joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (weather != null) {
                    Text(
                      text = "${UnitFormatter.formatTemp(weather.currentTempC, useFahrenheit)}°",
                      style = MaterialTheme.typography.headlineMedium,
                      color = colors.textPrimary,
                    )
                  }
                  if (cities.size > 1) {
                    IconButton(
                      onClick = { onRemoveCity(city.id) },
                      modifier = Modifier.testTag("remove_city_${city.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${city.name}",
                        tint = colors.textMuted,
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
}
