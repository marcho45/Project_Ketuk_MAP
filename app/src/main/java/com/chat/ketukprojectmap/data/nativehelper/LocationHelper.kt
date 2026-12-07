package com.chat.ketukprojectmap.data.nativehelper

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val addressLabel: String
)

/**
 * Wrapper aman untuk Google Play Services [FusedLocationProviderClient] dan [Geocoder].
 * Selalu mengecek izin runtime sebelum mengakses GPS dan menjalankan geocoding di [Dispatchers.IO].
 */
object LocationHelper {

    // Koordinat default Gading Serpong sebagai fallback saat belum ada riwayat lokasi
    const val DEFAULT_LAT = -6.241586
    const val DEFAULT_LNG = 106.628530
    const val DEFAULT_ADDRESS_LABEL = "Jl. Syeckh Nawawi Albantani 13, Gading Serpong"

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): LocationSnapshot? {
        if (!hasLocationPermission(context)) return null
        val appContext = context.applicationContext
        val client = LocationServices.getFusedLocationProviderClient(appContext)

        val current = runCatching {
            val tokenSource = CancellationTokenSource()
            awaitTask(
                task = client.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    tokenSource.token
                ),
                onCancel = { tokenSource.cancel() }
            )
        }.getOrNull()

        val resolved: Location = current
            ?: runCatching { awaitTask(client.lastLocation) }.getOrNull()
            ?: return null

        val addressLabel = reverseGeocode(appContext, resolved.latitude, resolved.longitude)
        return LocationSnapshot(
            latitude = resolved.latitude,
            longitude = resolved.longitude,
            addressLabel = addressLabel
        )
    }

    private suspend fun <T> awaitTask(
        task: Task<T>,
        onCancel: (() -> Unit)? = null
    ): T? = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { onCancel?.invoke() }
        task.addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }.addOnFailureListener {
            if (cont.isActive) cont.resume(null)
        }.addOnCanceledListener {
            if (cont.isActive) cont.resume(null)
        }
    }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String = withContext(Dispatchers.IO) {
        val fallback = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        if (!Geocoder.isPresent()) return@withContext fallback

        val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
        val address: Address? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
        }.getOrNull()

        if (address == null) return@withContext fallback

        val parts = listOfNotNull(
            address.thoroughfare?.takeIf { it.isNotBlank() },
            address.subLocality?.takeIf { it.isNotBlank() },
            address.locality?.takeIf { it.isNotBlank() }
        ).distinct()

        when {
            parts.isNotEmpty() -> parts.joinToString(", ")
            !address.getAddressLine(0).isNullOrBlank() -> address.getAddressLine(0)
            else -> fallback
        }
    }
}
