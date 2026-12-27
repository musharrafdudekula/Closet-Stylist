package com.example.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedDeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val region: String = "",
    val countryCode: String = "",
    val countryName: String = "",
)

object LocationHelper {
    private const val LOCATION_TIMEOUT_MS = 6_000L
    private const val MAX_LAST_KNOWN_AGE_MS = 2L * 60L * 60L * 1000L // 2 hours

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun getApproximateLocation(context: Context): ResolvedDeviceLocation? = withContext(Dispatchers.IO) {
        if (!hasCoarseLocationPermission(context)) return@withContext null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null

        val lastKnown = getBestLastKnownLocation(lm)
        val location = if (lastKnown != null && (System.currentTimeMillis() - lastKnown.time) <= MAX_LAST_KNOWN_AGE_MS) {
            lastKnown
        } else {
            fetchCurrentCoarseLocation(context, lm) ?: lastKnown
        } ?: return@withContext null

        val place = reverseGeocodePlace(context, location.latitude, location.longitude)
        ResolvedDeviceLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            cityName = place.cityName,
            region = place.region,
            countryCode = place.countryCode,
            countryName = place.countryName,
        )
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        return providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchCurrentCoarseLocation(
        context: Context,
        lm: LocationManager,
    ): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val provider = when {
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) }.getOrDefault(false) ->
                LocationManager.PASSIVE_PROVIDER
            else -> return null
        }

        return withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    lm.getCurrentLocation(
                        provider,
                        signal,
                        context.mainExecutor,
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private data class GeocodedPlace(
        val cityName: String = "Current location",
        val region: String = "",
        val countryCode: String = "",
        val countryName: String = "",
    )

    private suspend fun reverseGeocodePlace(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): GeocodedPlace {
        if (!Geocoder.isPresent()) return GeocodedPlace()
        val geocoder = Geocoder(context, Locale.getDefault())
        return try {
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(4_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
            val city = address?.locality
                ?.takeIf { it.isNotBlank() }
                ?: address?.subAdminArea?.takeIf { it.isNotBlank() }
                ?: address?.adminArea?.takeIf { it.isNotBlank() }
                ?: "Current location"
            GeocodedPlace(
                cityName = city,
                region = address?.adminArea?.trim().orEmpty(),
                countryCode = address?.countryCode?.trim()?.uppercase(Locale.US).orEmpty(),
                countryName = address?.countryName?.trim().orEmpty(),
            )
        } catch (_: Exception) {
            GeocodedPlace()
        }
    }
}
