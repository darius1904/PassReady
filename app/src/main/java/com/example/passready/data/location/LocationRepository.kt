package com.example.passready.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.passready.data.map.EqualEarth
import com.example.passready.data.map.WorldMapRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Why we couldn't find the country. */
class LocationException(message: String) : Exception(message)

interface LocationRepository {
    /** The ISO code of the country the phone is in. Needs the location permission. */
    suspend fun currentCountryCode(): String
}

/**
 * Country lookup without Google Play services:
 * 1. ask Android for a rough (network-level) position,
 * 2. find the country on our own world map (works offline),
 * 3. if that misses (e.g. right on a coastline), ask Android's Geocoder.
 */
@Singleton
class DeviceLocationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val worldMap: WorldMapRepository,
) : LocationRepository {

    private val locationManager = context.getSystemService(LocationManager::class.java)

    override suspend fun currentCountryCode(): String {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) throw LocationException("Location permission is off.")
        if (!locationManager.isLocationEnabled) throw LocationException("Turn on Location in your phone's settings.")

        val location = currentLocation() ?: throw LocationException("Couldn't find your location. Try again.")

        val (x, y) = EqualEarth.project(location.longitude, location.latitude)
        worldMap.getWorldMap().countryAt(x, y)?.let { return it.code }
        return geocodeCountry(location) ?: throw LocationException("Couldn't tell which country you're in.")
    }

    /** A fresh rough fix, or a recent saved one if the fresh one takes too long. */
    @Suppress("MissingPermission") // checked in currentCountryCode()
    private suspend fun currentLocation(): Location? {
        val provider = when {
            locationManager.hasProvider(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> LocationManager.GPS_PROVIDER
        }
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                locationManager.getCurrentLocation(provider, cancel, context.mainExecutor) { cont.resume(it) }
            }
        }
        return fresh ?: locationManager.getProviders(true)
            .mapNotNull { locationManager.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
    }

    private suspend fun geocodeCountry(location: Location): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(location.latitude, location.longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            cont.resume(addresses.firstOrNull()?.countryCode)
                        }

                        override fun onError(errorMessage: String?) = cont.resume(null)
                    })
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()?.countryCode }
                    .getOrNull()
            }
        }
    }
}
