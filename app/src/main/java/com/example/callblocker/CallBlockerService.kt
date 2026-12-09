package com.example.callblocker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val prefs = getSharedPreferences("blocker_prefs", Context.MODE_PRIVATE)
        val isBlockerEnabled = prefs.getBoolean("is_enabled", false)
        val notifyEnabled = prefs.getBoolean("notify_blocked", true)
        val lang = prefs.getString("app_lang", "ru") ?: "ru"
        val manualBlocked = prefs.getStringSet("manual_blocked", emptySet()) ?: emptySet()

        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: if (lang == "en") "Hidden number" else "Скрытый номер"
        val isInContacts = isNumberInContacts(phoneNumber)
        val isManuallyBlocked = manualBlocked.contains(phoneNumber)

        val shouldBlock = isManuallyBlocked || (isBlockerEnabled && !isInContacts)
        val responseBuilder = CallResponse.Builder()

        if (shouldBlock) {
            responseBuilder.setDisallowCall(true).setRejectCall(true).setSkipCallLog(false).setSkipNotification(true)
            saveCallLog(phoneNumber, true)
            if (notifyEnabled) showBlockedNotification(phoneNumber, lang)
        } else {
            responseBuilder.setDisallowCall(false).setRejectCall(false)
            saveCallLog(phoneNumber, false)
        }

        respondToCall(callDetails, responseBuilder.build())
    }

    private fun isNumberInContacts(number: String): Boolean {
        if (number.isBlank() || number == "Скрытый номер" || number == "Hidden number") return false
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use {
            if (it.moveToFirst()) return true
        }
        return false
    }

    private fun saveCallLog(number: String, isBlocked: Boolean) {
        val prefs = getSharedPreferences("blocker_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("call_logs_json", "[]") ?: "[]"
        val array = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date())

        val newArray = JSONArray()
        newArray.put(JSONObject().apply {
            put("number", number)
            put("time", time)
            put("blocked", isBlocked)
        })
        for (i in 0 until minOf(array.length(), 200)) {
            newArray.put(array.getJSONObject(i))
        }
        prefs.edit().putString("call_logs_json", newArray.toString()).apply()
    }

    private fun showBlockedNotification(number: String, lang: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val isEn = lang == "en"
        val channelId = "blocked_calls_channel"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                if (isEn) "Blocked calls" else "Заблокированные вызовы",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle(if (isEn) "Call blocked" else "Вызов заблокирован")
            .setContentText(if (isEn) "Number: $number" else "Номер: $number")
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
