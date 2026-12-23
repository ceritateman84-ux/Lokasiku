package com.example.sos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SosHelper {
    const val CHANNEL_ID = "lokasiku_alerts"

    fun ensureNotificationChannel(context: Context, name: String, description: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    name,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    this.description = description
                    enableVibration(true)
                }
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.createNotificationChannel(channel)
            } catch (_: Exception) {
                // Ignore OEM channel creation quirks safely
            }
        }
    }

    fun showAlertNotification(context: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notif)
        } catch (_: Exception) {
            // Permission revoked or OEM rejected notification; ignore safely
        }
    }

    fun vibrateUrgent(context: Context) {
        try {
            val pattern = longArrayOf(0, 220, 120, 220, 120, 320)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
            // Device may lack vibrator hardware
        }
    }

    fun buildSosSmsBody(
        message: String,
        latitude: Double?,
        longitude: Double?,
        batteryPercent: Int?,
        locationWord: String,
        batteryLabel: String
    ): String {
        val timeText = SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.append("SOS! ").append(message.trim())
        if (latitude != null && longitude != null) {
            val mapUrl = String.format(
                Locale.US,
                "https://maps.google.com/?q=%.6f,%.6f",
                latitude,
                longitude
            )
            sb.append("\n").append(locationWord).append(": ").append(mapUrl)
        }
        if (batteryPercent != null) {
            sb.append("\n").append(batteryLabel).append(": ").append(batteryPercent).append("%")
        }
        sb.append("\n(").append(timeText).append(")")
        return sb.toString()
    }

    /** Play-policy compliant offline SMS composer using ACTION_SENDTO smsto: */
    fun openSmsComposer(context: Context, phones: List<String>, body: String): Boolean {
        val cleaned = phones.map { it.trim().replace(" ", "") }.filter { it.isNotBlank() }
        val recipients = cleaned.joinToString(";")
        val uri = Uri.parse("smsto:$recipients")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDialer(context: Context, phone: String): Boolean {
        val clean = phone.trim()
        if (clean.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openInMaps(context: Context, latitude: Double, longitude: Double, label: String): Boolean {
        val encodedLabel = Uri.encode(label)
        val uri = Uri.parse(
            String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", latitude, longitude, latitude, longitude, encodedLabel)
        )
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            // Fallback to browser URL if no maps app installed
            val webUri = Uri.parse(String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude))
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun shareLocationText(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String,
        batteryPercent: Int? = null
    ): Boolean {
        val coords = String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
        val mapUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
        val batteryPart = batteryPercent?.let { "\nBaterai: $it%" } ?: ""
        val shareText = "$label — Lokasiku\nKoordinat: $coords$batteryPart\nPeta: $mapUrl"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            val chooser = Intent.createChooser(intent, label).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
