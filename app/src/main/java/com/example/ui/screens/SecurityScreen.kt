package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SecurityReportEntity
import com.example.security.DeviceSecurityReport
import com.example.security.ThreatSeverity
import com.example.ui.theme.GuardianDanger
import com.example.ui.theme.GuardianSafe
import com.example.ui.theme.GuardianWarning

@Composable
fun SecurityScreen(
    report: DeviceSecurityReport?,
    history: List<SecurityReportEntity>,
    isBusy: Boolean,
    onRunAudit: (Boolean) -> Unit,
    onOpenAppPermissions: (String) -> Unit,
    onOpenDeviceSecuritySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Cyber Security Guardian", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Audits visible apps, high-risk permissions, device lock, ADB, network & battery.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val score = report?.overallRiskScore ?: 0
                        RiskGauge(score = score)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report?.riskLevel ?: "NOT SCANNED YET",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (report != null) {
                                    "Audited ${report.auditedAppsCount} launcher apps • ${report.flaggedApps.size} flagged"
                                } else {
                                    "Tap Scan Now to inspect installed apps & system posture."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Patch: ${report?.securityPatch ?: "Pending scan"}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRunAudit(true) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("run_security_scan_button")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBusy) "Scanning..." else "Scan & Voice Report")
                        }
                        OutlinedButton(
                            onClick = onOpenDeviceSecuritySettings,
                            modifier = Modifier.testTag("open_security_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("OS Security")
                        }
                    }
                }
            }
        }

        if (report != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryTile(
                        icon = Icons.Default.Lock,
                        label = "Screen Lock",
                        value = if (report.isScreenLockSecure) "PIN/Bio Protected" else "UNSECURED",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        icon = Icons.Default.Warning,
                        label = "ADB Debug",
                        value = if (report.isAdbDebuggingEnabled) "Enabled" else "Off",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryTile(
                        icon = Icons.Default.Wifi,
                        label = "Network",
                        value = report.networkStatus,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        icon = Icons.Default.BatteryChargingFull,
                        label = "Battery",
                        value = report.batteryStatus,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Recommendations", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        report.recommendations.forEach { rec ->
                            Text("• $rec", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = report.osLimitationsNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.flaggedApps.isNotEmpty()) {
                item {
                    Text("High-Permission Apps (${report.flaggedApps.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(report.flaggedApps, key = { it.packageName }) { app ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${app.packageName} • Risk ${app.riskScore}/100",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (app.severity) {
                                            ThreatSeverity.HIGH -> GuardianDanger
                                            ThreatSeverity.MEDIUM -> GuardianWarning
                                            ThreatSeverity.LOW -> GuardianSafe
                                        }
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onOpenAppPermissions(app.packageName) },
                                    modifier = Modifier.testTag("review_app_${app.packageName}")
                                ) {
                                    Text("Review")
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = app.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text("Recent Audit Log", style = MaterialTheme.typography.titleMedium)
            }
            items(history.take(4), key = { it.id }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Risk ${item.riskScore}/100 (${item.riskLevel})", style = MaterialTheme.typography.labelLarge)
                            Text(item.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiskGauge(score: Int) {
    val color = when {
        score >= 65 -> GuardianDanger
        score >= 35 -> GuardianWarning
        else -> GuardianSafe
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = color.copy(alpha = 0.2f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = (score / 100f) * 270f,
                useCenter = false,
                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(score.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("RISK", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
