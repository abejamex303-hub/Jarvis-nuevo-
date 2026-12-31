package com.example.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Executes real Android phone assistant actions (alarms, timers, battery, time/date,
 * web search, YouTube/music, maps, dialer, installed apps, quick share) using standard
 * least-privilege system intents — no sensitive permissions or background services.
 */
object PhoneAssistantExecutor {
    fun getCurrentTimeSpeech(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.forLanguageTag("es-MX"))
        return "Son las ${fmt.format(Date())}."
    }

    fun getCurrentDateSpeech(): String {
        val fmt = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX"))
        return "Hoy es ${fmt.format(Date())}."
    }

    fun getBatterySpeech(context: Context): String {
        val statusIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = statusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        if (level < 0 || scale <= 0) return "No pude leer el nivel de batería en este momento."
        val pct = (level * 100f / scale).toInt()
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return if (charging) "Tu batería está al $pct por ciento y está cargando."
        else "Tu batería está al $pct por ciento."
    }

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Alarma JARVIS" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val minStr = safeMin.toString().padStart(2, '0')
            "Listo. Configurando alarma a las $safeHour:$minStr."
        }.getOrElse {
            "No encontré una app de reloj compatible para poner la alarma."
        }
    }

    fun showAlarms(context: Context): String {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "Abriendo tus alarmas en el reloj."
        }.getOrElse {
            "No encontré una app de reloj compatible para mostrar las alarmas."
        }
    }

    fun dismissAlarm(context: Context, label: String = ""): String {
        val intent = Intent(AlarmClock.ACTION_DISMISS_ALARM).apply {
            if (label.isNotBlank()) {
                putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_LABEL)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.trim())
            } else {
                putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_NEXT)
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            if (label.isNotBlank()) "Buscando la alarma $label para desactivarla."
            else "Desactivando la próxima alarma en tu reloj."
        }.getOrElse {
            showAlarms(context)
        }
    }

    fun setTimer(context: Context, seconds: Int, label: String): String {
        val safeSec = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeSec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Temporizador JARVIS" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pretty = when {
            safeSec % 3600 == 0 -> "${safeSec / 3600} hora(s)"
            safeSec >= 60 -> {
                val m = safeSec / 60
                val s = safeSec % 60
                if (s == 0) "$m minuto(s)" else "$m minuto(s) y $s segundos"
            }
            else -> "$safeSec segundos"
        }
        return runCatching {
            context.startActivity(intent)
            "Temporizador de $pretty activado."
        }.getOrElse {
            "No encontré una app de reloj compatible para el temporizador."
        }
    }

    fun searchWeb(context: Context, query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "Buscando $query en la web."
        }.getOrElse {
            "No pude abrir el navegador para buscar."
        }
    }

    fun playMedia(context: Context, query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val mediaIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(android.app.SearchManager.QUERY, query.trim())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (mediaIntent.resolveActivity(context.packageManager) != null) {
            return runCatching {
                context.startActivity(mediaIntent)
                "Reproduciendo $query."
            }.getOrElse { openYouTubeFallback(context, query, encoded) }
        }
        return openYouTubeFallback(context, query, encoded)
    }

    private fun openYouTubeFallback(context: Context, query: String, encoded: String): String {
        val yt = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(yt)
            "Buscando $query en YouTube."
        }.getOrElse {
            "No pude abrir YouTube ni un reproductor de música."
        }
    }

    fun openMaps(context: Context, place: String): String {
        val encoded = URLEncoder.encode(place.trim(), "UTF-8")
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(geo)
            "Abriendo el mapa para $place."
        }.getOrElse {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(web)
                "Mostrando $place en mapas."
            }.getOrElse {
                "No pude abrir el mapa en este dispositivo."
            }
        }
    }

    fun openDialer(context: Context, number: String): String {
        val digits = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (digits.isBlank()) return "Decime el número que querés marcar."
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            "Abriendo marcador para $digits."
        }.getOrElse {
            "No pude abrir la app de teléfono."
        }
    }

    fun shareQuickMessage(context: Context, text: String): String {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text.trim())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Enviar mensaje con...").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            "Listo para enviar tu mensaje. Elegí la aplicación."
        }.getOrElse {
            "No pude abrir el selector para compartir."
        }
    }

    fun openApp(context: Context, appQuery: String): String {
        val target = norm(appQuery)
        // Common built-in shortcuts
        when {
            target.contains("camara") || target.contains("foto") -> {
                val i = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (runCatching { context.startActivity(i) }.isSuccess) return "Abriendo la cámara."
            }
            target.contains("ajustes") || target.contains("configuracion") -> {
                val i = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (runCatching { context.startActivity(i) }.isSuccess) return "Abriendo los ajustes del teléfono."
            }
            target.contains("wifi") -> {
                val i = Intent(Settings.ACTION_WIFI_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (runCatching { context.startActivity(i) }.isSuccess) return "Abriendo configuración de Wi-Fi."
            }
            target.contains("bluetooth") -> {
                val i = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (runCatching { context.startActivity(i) }.isSuccess) return "Abriendo Bluetooth."
            }
            target.contains("reloj") || target.contains("alarmas") -> {
                val i = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (runCatching { context.startActivity(i) }.isSuccess) return "Abriendo el reloj."
            }
        }

        // Dynamic lookup across installed launcher apps
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val match = apps.firstOrNull { info ->
            val label = norm(info.loadLabel(pm).toString())
            label == target || label.contains(target) || target.contains(label)
        }
        return if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching {
                    context.startActivity(launch)
                    "Abriendo ${match.loadLabel(pm)}."
                }.getOrElse { "No pude iniciar ${match.loadLabel(pm)}." }
            } else {
                "Encontré ${match.loadLabel(pm)}, pero no tiene acceso directo."
            }
        } else {
            "No encontré la aplicación $appQuery instalada en tu teléfono."
        }
    }

    private fun norm(s: String): String {
        val nfd = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        return nfd
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
