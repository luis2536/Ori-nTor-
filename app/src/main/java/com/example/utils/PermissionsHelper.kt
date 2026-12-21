package com.example.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionsSummary(
    val notificationsGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val networkAvailable: Boolean,
    val isVpnActive: Boolean
)

object PermissionsHelper {

    fun checkStatus(context: Context): PermissionsSummary {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val networkAvailable = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isVpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        return PermissionsSummary(
            notificationsGranted = notificationsGranted,
            batteryUnrestricted = batteryUnrestricted,
            networkAvailable = networkAvailable,
            isVpnActive = isVpnActive
        )
    }

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
                // Gracefully ignored if settings activity unavailable
            }
        }
    }

    fun openTailscaleOrVpnSettings(context: Context) {
        val tailscaleLaunch = context.packageManager.getLaunchIntentForPackage("com.tailscale.ipn")
        try {
            if (tailscaleLaunch != null) {
                tailscaleLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(tailscaleLaunch)
            } else {
                val vpnIntent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(vpnIntent)
            }
        } catch (_: Exception) {
            // Gracefully ignored
        }
    }
}
