package com.fixora.app.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fixora.app.R
import com.fixora.app.ScanUi
import com.fixora.app.core.ui.*
import com.fixora.app.data.DiagnosticEntity
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

private val metricNames = mapOf(
    "battery_percent" to R.string.metric_battery_percent,
    "battery_status" to R.string.metric_battery_status,
    "battery_plug" to R.string.metric_battery_plug,
    "battery_voltage" to R.string.metric_battery_voltage,
    "battery_temp" to R.string.metric_battery_temp,
    "battery_health" to R.string.metric_battery_health,
    "battery_current" to R.string.metric_battery_current,
    "battery_counter" to R.string.metric_battery_counter,
    "battery_cycles" to R.string.metric_battery_cycles,
    "battery_time" to R.string.metric_battery_time,
    "battery_power" to R.string.metric_battery_power,
    "ram_total" to R.string.metric_ram_total,
    "ram_available" to R.string.metric_ram_available,
    "ram_low" to R.string.metric_ram_low,
    "storage_total" to R.string.metric_storage_total,
    "storage_available" to R.string.metric_storage_available,
    "storage_used" to R.string.metric_storage_used,
    "brand" to R.string.metric_brand,
    "manufacturer" to R.string.metric_manufacturer,
    "model" to R.string.metric_model,
    "android_version" to R.string.metric_android_version,
    "api_level" to R.string.metric_api_level,
    "security_patch" to R.string.metric_security_patch,
    "abis" to R.string.metric_abis,
    "cpu_cores" to R.string.metric_cpu_cores,
    "soc_model" to R.string.metric_soc_model,
    "soc_manufacturer" to R.string.metric_soc_manufacturer,
    "display_width" to R.string.metric_display_width,
    "display_height" to R.string.metric_display_height,
    "display_density" to R.string.metric_display_density,
    "display_refresh" to R.string.metric_display_refresh,
    "uptime" to R.string.metric_uptime,
    "power_saver" to R.string.metric_power_saver,
    "thermal" to R.string.metric_thermal,
    "screen_lock" to R.string.metric_screen_lock,
    "camera_front" to R.string.metric_camera_front,
    "camera_back" to R.string.metric_camera_back,
    "sensor_types" to R.string.metric_sensor_types,
    "connection" to R.string.metric_connection,
    "gpu" to R.string.metric_gpu,
    "cpu_temp" to R.string.metric_cpu_temp,
    "cpu_frequency" to R.string.metric_cpu_frequency
)
private val stateNames = mapOf(
    "charging" to R.string.value_charging,
    "discharging" to R.string.value_discharging,
    "full" to R.string.value_full,
    "not_charging" to R.string.value_not_charging,
    "unplugged" to R.string.value_unplugged,
    "ac" to R.string.value_ac,
    "usb" to R.string.value_usb,
    "wireless" to R.string.value_wireless,
    "dock" to R.string.value_dock,
    "good" to R.string.value_good,
    "overheat" to R.string.value_overheat,
    "dead" to R.string.value_dead,
    "over_voltage" to R.string.value_over_voltage,
    "failure" to R.string.value_failure,
    "cold" to R.string.value_cold,
    "yes" to R.string.value_yes,
    "no" to R.string.value_no,
    "none" to R.string.value_none,
    "light" to R.string.value_light,
    "moderate" to R.string.value_moderate,
    "severe" to R.string.value_severe,
    "critical" to R.string.value_critical,
    "emergency" to R.string.value_emergency,
    "shutdown" to R.string.value_shutdown
)
@Composable private fun localizedNumber(value: Double): String {
    val locale = LocalCopy.current.resources.configuration.locales[0]
    return NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }.format(value)
}
@Composable fun bytesText(bytes: Long): String = when {
    bytes >= 1073741824L -> localizedNumber(bytes / 1073741824.0) + " GiB"
    bytes >= 1048576L -> localizedNumber(bytes / 1048576.0) + " MiB"
    bytes >= 1024L -> localizedNumber(bytes / 1024.0) + " KiB"
    else -> localizedNumber(bytes.toDouble()) + " B"
}
@Composable fun ScanControls(scan: ScanUi, start: () -> Unit, cancel: () -> Unit, openReports: () -> Unit) {
    when (scan) {
        is ScanUi.Running -> {
            Text(copy(R.string.scan_running, scan.done, scan.total), color = MaterialTheme.colorScheme.onSurface)
            LinearProgressIndicator(progress = { scan.done.toFloat() / scan.total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = cancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scan_cancel")) { Text(copy(R.string.scan_cancel)) }
        }
        ScanUi.Saving -> Supporting(copy(R.string.scan_saving))
        else -> {
            if (scan is ScanUi.Saved) {
                if (scan.partial) Supporting(copy(R.string.scan_partial))
                Text(copy(R.string.scan_done, scan.count, scan.total), color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = openReports, modifier = Modifier.heightIn(min = 48.dp)) { Text(copy(R.string.more_reports)) }
            }
            if (scan == ScanUi.Failed) Text(copy(R.string.scan_error), color = MaterialTheme.colorScheme.error)
            Button(onClick = start, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scan_start"), shape = MaterialTheme.shapes.small) { Text(copy(R.string.scan_start)) }
        }
    }
}
@Composable private fun displayValue(fact: DiagnosticEntity): String {
    val text = fact.textValue
    if (text != null) {
        val coded = fact.testId in setOf("battery_status","battery_plug","battery_health","ram_low","power_saver","thermal","screen_lock","camera_front","camera_back")
        return if (coded) stateNames[text]?.let { copy(it) } ?: text else text
    }
    val n = fact.rawValue ?: return copy(when(fact.reasonCode) {
        "unsupported" -> R.string.reason_unsupported
        "denied" -> R.string.reason_denied
        "timeout" -> R.string.reason_timeout
        "read_error" -> R.string.reason_read_error
        "cancelled" -> R.string.reason_cancelled
        "network_later" -> R.string.reason_network_later
        else -> R.string.reason_unknown
    })
    return when (fact.unit) {
        "bytes" -> bytesText(n)
        "deciC" -> localizedNumber(n / 10.0) + " °C"
        "mHz" -> localizedNumber(n / 1000.0) + " Hz"
        "ms" -> localizedNumber(n / 60000.0) + " min"
        else -> localizedNumber(n.toDouble()) + " " + (fact.unit ?: "")
    }
}
@Composable fun FactRow(fact: DiagnosticEntity, language: Locale) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text((metricNames[fact.testId] ?: inspectionLabels[fact.testId.removePrefix("inspection_")])?.let { copy(it) } ?: fact.testId, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if(fact.testId.startsWith("inspection_")) {
            Text(inspectionStatus(fact.status),style=MaterialTheme.typography.bodyLarge,color=MaterialTheme.colorScheme.onSurface)
            fact.textValue?.let{Supporting(it)}
        } else Text(displayValue(fact), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        val status = when (fact.status) {
            "NORMAL" -> R.string.status_normal
            "REVIEW" -> R.string.status_review
            "ISSUE" -> R.string.status_issue
            "UNAVAILABLE" -> R.string.status_unavailable
            "DENIED" -> R.string.status_denied
            "SKIPPED" -> R.string.status_skipped
            else -> R.string.status_error
        }
        if(!fact.testId.startsWith("inspection_")) Text(copy(status), style = MaterialTheme.typography.labelMedium,
            color = if (fact.status in setOf("ISSUE","ERROR","REVIEW")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        Supporting(copy(R.string.reading_source, fact.source))
        Supporting(copy(R.string.reading_observed, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, language).format(Date(fact.observedAt))))
    }
    Rule()
}
