package com.lifeos.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.domain.AsrMethod
import com.lifeos.domain.CalcMethod
import com.lifeos.domain.PrayerConfig

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val saved by viewModel.prayer.collectAsStateWithLifecycle()
    val light by viewModel.lightTheme.collectAsStateWithLifecycle()
    var latitude by remember(saved) { mutableStateOf(saved?.latitude?.toString().orEmpty()) }
    var longitude by remember(saved) { mutableStateOf(saved?.longitude?.toString().orEmpty()) }
    var method by remember(saved) { mutableStateOf(saved?.method ?: CalcMethod.KARACHI) }
    var asr by remember(saved) { mutableStateOf(saved?.asr ?: AsrMethod.HANAFI) }
    val lat = latitude.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lon = longitude.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text("Prayer times (calculated on this phone, Asia/Dhaka)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(latitude, { latitude = it }, Modifier.fillMaxWidth(),
            label = { Text("Latitude") }, keyboardOptions = keyboard, singleLine = true,
            isError = latitude.isNotBlank() && lat == null)
        OutlinedTextField(longitude, { longitude = it }, Modifier.fillMaxWidth(),
            label = { Text("Longitude") }, keyboardOptions = keyboard, singleLine = true,
            isError = longitude.isNotBlank() && lon == null)
        Text("Calculation method")
        CalcMethod.entries.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(method == m, { method = m })
                Text(m.name.replace('_', ' '))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(asr == AsrMethod.HANAFI, { asr = if (it) AsrMethod.HANAFI else AsrMethod.STANDARD })
            Text("  Hanafi Asr")
        }
        Button(
            onClick = { viewModel.save(PrayerConfig(lat!!, lon!!, method, asr)) },
            enabled = lat != null && lon != null
        ) { Text("Save location") }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(light, { viewModel.setLight(it) })
            Text("  Light theme")
        }
    }
}
