package com.ff.modmenu.pro

import com.ff.modmenu.pro.Config.addAppHeaders

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.support.v4.os.ResultReceiver
import android.util.Log
import com.ff.modmenu.pro.activities.GpsRequestActivity
import com.google.android.gms.location.*

class LocationUtils (private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private var locationCallback: LocationCallback? = null
    private val handler = android.os.Handler(Looper.getMainLooper())

    // Buka activity dari background diblokir Android 10+ kecuali punya overlay
    // (SYSTEM_ALERT_WINDOW). Tanpa ini startActivity diam-diam gagal.
    private fun canStartActivityFromBackground(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            android.provider.Settings.canDrawOverlays(context)
        } else true
    }

    private fun requestGpsPopup() {
        if (!canStartActivityFromBackground()) {
            Log.d("RAT_DEBUG", "[LocationUtils] GPS off & no overlay permission — cannot show popup")
            return
        }
        try { context.startActivity(GpsRequestActivity.getLaunchIntent(context)) }
        catch (e: Exception) { Log.d("RAT_DEBUG", "[LocationUtils] popup failed: ${e.message}") }
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownLocation(onLocationReceived: (Location?) -> Unit) {
        if (!isLocationEnabled(context)) {
            Log.d("RAT_DEBUG", "[LocationUtils] GPS is off on getLastKnownLocation, triggering popup")
            requestGpsPopup()
            onLocationReceived(null)
            return
        }
        if (!hasLocationPermission(context)) {
            onLocationReceived(null)
            return
        }
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    onLocationReceived(location)
                }
                .addOnFailureListener { e ->
                    onLocationReceived(null)
                }
        } catch (e: SecurityException) {
            onLocationReceived(null)
        }
    }

    /**
     * Satu request hidup pada satu waktu: callback lama dilepas dulu supaya
     * tidak numpuk, dan selalu ada hasil final (fix / null) dalam [timeoutMs].
     */
    @SuppressLint("MissingPermission")
    fun requestLocationUpdates(
        interval: Long = 10000L,
        fastestInterval: Long = 5000L,
        priority: Int = Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        timeoutMs: Long = 15000L,
        onLocationReceived: (Location?) -> Unit
    ) {
        stopLocationUpdates()

        if (!isLocationEnabled(context)) {
            Log.d("RAT_DEBUG", "[LocationUtils] GPS is off on requestLocationUpdates, triggering popup")
            requestGpsPopup()
            onLocationReceived(null)
            return
        }

        if (!hasLocationPermission(context)) {
            onLocationReceived(null)
            return
        }

        val locationRequest = LocationRequest.Builder(interval)
            .setPriority(priority)
            .setMinUpdateIntervalMillis(fastestInterval)
            .build()

        var delivered = false
        val deliver: (Location?) -> Unit = { loc ->
            if (!delivered) {
                delivered = true
                stopLocationUpdates()
                onLocationReceived(loc)
            }
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                // Coba lastLocation dulu; kalau null ambil lokasi terakhir di list.
                val location = locationResult.lastLocation
                    ?: locationResult.locations.lastOrNull()
                if (location != null) deliver(location)
            }
        }
        locationCallback = callback

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            deliver(null)
            return
        }

        // Jaminan hasil: jangan biarkan pemanggil menggantung selamanya.
        handler.postDelayed({
            Log.d("RAT_DEBUG", "[LocationUtils] requestLocationUpdates timeout after ${timeoutMs}ms")
            deliver(null)
        }, timeoutMs)
    }

    fun stopLocationUpdates() {
        locationCallback?.let { cb ->
            try { fusedLocationClient.removeLocationUpdates(cb) } catch (_: Exception) {}
        }
        locationCallback = null
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarse = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun isLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        return locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
    }

    fun enableLocationSettings(activity: android.app.Activity, onSuccess: () -> Unit, onFailure: () -> Unit) {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10000).build()
        val builder = LocationSettingsRequest.Builder().addLocationRequest(locationRequest)
        val client: SettingsClient = LocationServices.getSettingsClient(activity)
        val task: com.google.android.gms.tasks.Task<LocationSettingsResponse> = client.checkLocationSettings(builder.build())

        task.addOnSuccessListener {
            // ALREADY ENABLED
            onSuccess()
        }

        task.addOnFailureListener { exception ->
            if (exception is com.google.android.gms.common.api.ResolvableApiException) {
                // Location settings are not satisfied, but this can be fixed by showing the user a dialog.
                try {
                    // Show the dialog by calling startResolutionForResult(),
                    // and check the result in onActivityResult().
                    exception.startResolutionForResult(activity, 999)
                } catch (sendEx: android.content.IntentSender.SendIntentException) {
                    // Ignore the error.
                    onFailure()
                }
            } else {
                onFailure()
            }
        }
    }
}
