package com.chat.ketukprojectmap.data.nativehelper

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Helper aman untuk meluncurkan Android Native Intents (Peta `geo:` dan Dialer `tel:`).
 */
object NativeIntentHelper {

    fun openMapsRoute(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ): Boolean {
        val encodedLabel = Uri.encode(label.ifBlank { "Lokasi Oma/Opa" })
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(mapIntent)
            true
        }.getOrElse {
            // Fallback ke URL OpenStreetMap di browser jika tidak ada aplikasi peta
            val webUri = Uri.parse("https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=17/$latitude/$longitude")
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
                true
            }.getOrDefault(false)
        }
    }

    fun openPhoneDialer(context: Context, phoneNumber: String): Boolean {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleaned.isBlank()) return false
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)
    }
}
