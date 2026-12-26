package com.closeby.app.ui.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType

data class PermissionStatusSnapshot(
    val hasForegroundLocation: Boolean,
    val hasBackgroundLocation: Boolean,
    val hasNotifications: Boolean,
    val isBatteryUnrestricted: Boolean
) {
    val allGranted: Boolean
        get() = hasForegroundLocation && hasBackgroundLocation && hasNotifications && isBatteryUnrestricted
}

fun checkAllPermissions(context: Context): PermissionStatusSnapshot {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val fgLoc = fine || coarse

    val bgLoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        fgLoc
    }

    val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryOk = pm.isIgnoringBatteryOptimizations(context.packageName)

    return PermissionStatusSnapshot(
        hasForegroundLocation = fgLoc,
        hasBackgroundLocation = bgLoc,
        hasNotifications = notif,
        isBatteryUnrestricted = batteryOk
    )
}

@Composable
fun PermissionsSetupDialog(
    onDismiss: () -> Unit,
    onLocationGranted: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = CloseByTheme.colors
    var status by remember { mutableStateOf(checkAllPermissions(context)) }

    // Re-check whenever user returns from system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val prevLoc = status.hasForegroundLocation
                status = checkAllPermissions(context)
                if (!prevLoc && status.hasForegroundLocation) {
                    onLocationGranted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fgLocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        status = checkAllPermissions(context)
        if (status.hasForegroundLocation) onLocationGranted()
    }

    val bgLocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        status = checkAllPermissions(context)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        status = checkAllPermissions(context)
    }

    val grantedCount = listOf(
        status.hasForegroundLocation,
        status.hasBackgroundLocation,
        status.hasNotifications,
        status.isBatteryUnrestricted
    ).count { it }

    Dialog(onDismissRequest = onDismiss) {
        ClayCard(stitched = true, showLip = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Set Up CloseBy",
                        color = colors.text,
                        style = CloseByType.title,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (status.allGranted) colors.sage else colors.butter
                    ) {
                        Text(
                            text = "$grantedCount of 4 ready",
                            color = if (status.allGranted) {
                                if (colors.isNight) Color(0xFFFFFBF5) else Color(0xFF23362C)
                            } else {
                                Color(0xFF4A3928)
                            },
                            style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "Allow these so distance, partner battery alerts, and home widgets stay fresh automatically.",
                    color = colors.subtext,
                    style = CloseByType.caption
                )

                PermissionRow(
                    icon = Icons.Rounded.LocationOn,
                    title = "Precise Location",
                    subtitle = "Shows live distance on the map & widget",
                    granted = status.hasForegroundLocation,
                    onAllow = {
                        fgLocLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )

                PermissionRow(
                    icon = Icons.Rounded.MyLocation,
                    title = "Background Location",
                    subtitle = "Tap \"Allow all the time\" for 15m sync",
                    granted = status.hasBackgroundLocation,
                    enabled = status.hasForegroundLocation,
                    onAllow = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            bgLocLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        } else {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )

                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notifications",
                    subtitle = "Pokes, hearts, low battery & anniversaries",
                    granted = status.hasNotifications,
                    onAllow = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )

                PermissionRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = "Unrestricted Battery",
                    subtitle = "Prevents Android from pausing background sync",
                    granted = status.isBatteryUnrestricted,
                    onAllow = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!status.allGranted) {
                        ClayPrimaryButton(
                            text = "Not Now",
                            onClick = onDismiss,
                            containerColor = colors.surfaceAlt,
                            borderColor = colors.border,
                            contentColor = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ClayPrimaryButton(
                        text = if (status.allGranted) "Enter Room" else "Done",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    enabled: Boolean = true,
    onAllow: () -> Unit
) {
    val colors = CloseByTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceAlt)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (granted) colors.sage.copy(alpha = 0.25f) else colors.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) colors.sageDeep else colors.coral,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                color = colors.subtext,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (granted) {
            Text(
                text = "Done",
                color = colors.sageDeep,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (enabled) colors.coral else colors.border,
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable(enabled = enabled, onClick = onAllow)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Allow",
                        color = if (enabled) Color(0xFFFFFBF5) else colors.subtext,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
