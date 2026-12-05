package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

enum class SignalType {
  WIFI,
  CELLULAR,
  ETHERNET,
  OFFLINE,
}

data class DeviceStatus(
  val batteryPercent: Int = 100,
  val isCharging: Boolean = false,
  val signalType: SignalType = SignalType.OFFLINE,
  val signalBars: Int = 0, // 0..4
)

@Composable
fun rememberDeviceStatus(): DeviceStatus {
  val context = LocalContext.current
  var status by remember { mutableStateOf(readInitialStatus(context)) }

  DisposableEffect(context) {
    val mainHandler = Handler(Looper.getMainLooper())

    val batteryReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent == null) return
          val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
          val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
          val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else status.batteryPercent
          val batteryState = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
          val charging =
            batteryState == BatteryManager.BATTERY_STATUS_CHARGING ||
              batteryState == BatteryManager.BATTERY_STATUS_FULL
          status = status.copy(batteryPercent = pct, isCharging = charging)
        }
      }

    ContextCompat.registerReceiver(
      context,
      batteryReceiver,
      IntentFilter(Intent.ACTION_BATTERY_CHANGED),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )

    val connectivityManager =
      context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val networkCallback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          val (type, bars) = readNetworkStatus(connectivityManager)
          mainHandler.post { status = status.copy(signalType = type, signalBars = bars) }
        }

        override fun onCapabilitiesChanged(
          network: Network,
          networkCapabilities: NetworkCapabilities,
        ) {
          val (type, bars) = extractCapabilities(networkCapabilities)
          mainHandler.post { status = status.copy(signalType = type, signalBars = bars) }
        }

        override fun onLost(network: Network) {
          val (type, bars) = readNetworkStatus(connectivityManager)
          mainHandler.post { status = status.copy(signalType = type, signalBars = bars) }
        }
      }

    try {
      connectivityManager?.registerDefaultNetworkCallback(networkCallback)
    } catch (_: Exception) {
      // Fallback to initial snapshot if callback registration fails
    }

    onDispose {
      mainHandler.removeCallbacksAndMessages(null)
      runCatching { context.unregisterReceiver(batteryReceiver) }
      runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
    }
  }

  return status
}

private fun readInitialStatus(context: Context): DeviceStatus {
  val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
  val pct =
    bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 100
  val charging = bm?.isCharging ?: false
  val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  val (type, bars) = readNetworkStatus(cm)
  return DeviceStatus(
    batteryPercent = pct,
    isCharging = charging,
    signalType = type,
    signalBars = bars,
  )
}

private fun readNetworkStatus(cm: ConnectivityManager?): Pair<SignalType, Int> {
  if (cm == null) return SignalType.OFFLINE to 0
  val active = cm.activeNetwork ?: return SignalType.OFFLINE to 0
  val caps = cm.getNetworkCapabilities(active) ?: return SignalType.OFFLINE to 0
  return extractCapabilities(caps)
}

private fun extractCapabilities(caps: NetworkCapabilities): Pair<SignalType, Int> {
  val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  if (!hasInternet) return SignalType.OFFLINE to 0

  val type =
    when {
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> SignalType.WIFI
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> SignalType.CELLULAR
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> SignalType.ETHERNET
      else -> SignalType.OFFLINE
    }

  val bars =
    if (type == SignalType.OFFLINE) {
      0
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val dbm = caps.signalStrength
      when {
        dbm == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED -> 4
        dbm >= -60 -> 4
        dbm >= -75 -> 3
        dbm >= -90 -> 2
        else -> 1
      }
    } else {
      4
    }

  return type to bars
}
