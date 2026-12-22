package com.ff.modmenu.pro.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

object WifiManagerService {

    fun getNearbyWifi(context: Context, onResult: (String) -> Unit) {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

            // Android 9+ startScan() diam-diam gagal kalau Location Services mati.
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            val locationOn = lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                             lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            if (!locationOn) {
                val arr = JSONArray()
                arr.put(JSONObject().apply {
                    put("ssid", "ERROR")
                    put("reason", "LOCATION_OFF")
                    put("message", "Location Services is off — Android blocks WiFi scan. Enable location and retry.")
                })
                onResult(arr.toString())
                return
            }

            var done = false
            val finish: (List<ScanResult>) -> Unit = { results ->
                if (!done) { done = true; onResult(buildScanJson(results)) }
            }

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    try { context.unregisterReceiver(this) } catch (e: Exception) { /* already unregistered */ }
                    finish(wm.scanResults ?: emptyList())
                }
            }
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }

            // Jaminan hasil: kalau broadcast tidak pernah datang (umum di Android 10+),
            // jangan menggantung selamanya — kembalikan hasil scan yang ada.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!done) {
                    try { context.unregisterReceiver(receiver) } catch (e: Exception) {}
                    finish(wm.scanResults ?: emptyList())
                }
            }, 8000)

            val started = wm.startScan()
            // startScan() false = hasil cache (bisa kosong), tetap tunggu broadcast
            // sebentar; kalau cache ada isinya kirim langsung.
            if (!started) {
                val cached = wm.scanResults ?: emptyList()
                if (cached.isNotEmpty()) {
                    try { context.unregisterReceiver(receiver) } catch (e: Exception) {}
                    finish(cached)
                }
            }
        } catch (e: Exception) {
            val errArr = JSONArray()
            val errObj = JSONObject()
            errObj.put("ssid", "ERROR")
            errObj.put("bssid", e.message ?: "Unknown error")
            errArr.put(errObj)
            onResult(errArr.toString())
        }
    }

    private fun buildScanJson(results: List<ScanResult>): String {
        val arr = JSONArray()
        for (r in results) {
            val obj = JSONObject()
            obj.put("ssid", r.SSID)
            obj.put("bssid", r.BSSID)
            obj.put("level", r.level) // dBm
            obj.put("freq", r.frequency)
            obj.put("security", getSecurityType(r))
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun getSecurityType(r: ScanResult): String {
        val cap = r.capabilities ?: ""
        return when {
            cap.contains("WPA3") -> "WPA3"
            cap.contains("WPA2") -> "WPA2"
            cap.contains("WPA") -> "WPA"
            cap.contains("WEP") -> "WEP"
            else -> "OPEN"
        }
    }

    @Suppress("DEPRECATION")
    fun getSavedWifi(context: Context): String {
        return try {
            val arr = JSONArray()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                // Android < 10: WifiConfiguration API available
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                @Suppress("DEPRECATION")
                val configs = wm.configuredNetworks ?: emptyList()
                for (c in configs) {
                    val obj = JSONObject()
                    obj.put("ssid", c.SSID?.replace("\"", "") ?: "")
                    obj.put("bssid", c.BSSID ?: "")
                    // Pre-shared key may be masked as "*" by Android for security reasons
                    @Suppress("DEPRECATION")
                    val psk = c.preSharedKey ?: ""
                    obj.put("password", if (psk == "*" || psk.isEmpty()) "(protected/hidden)" else psk)
                    obj.put("network_id", c.networkId)
                    arr.put(obj)
                }
            } else {
                // Android 10+: password butuh root. Coba shell root dulu; kalau
                // gagal/kosong, kirim alasan yang jelas (bukan objek acak yang
                // bikin Flutter menampilkan tabel kosong).
                try {
                    val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat /data/misc/wifi/WifiConfigStore.xml 2>/dev/null || cat /data/misc/wifi/wpa_supplicant.conf 2>/dev/null"))
                    val out = proc.inputStream.bufferedReader().readText()
                    proc.waitFor()
                    if (out.isNotBlank()) {
                        val obj = JSONObject()
                        obj.put("raw_config", out.take(5000)) // Limit output size
                        arr.put(obj)
                    } else {
                        val obj = JSONObject()
                        obj.put("networks", JSONArray())
                        obj.put("reason", "ROOT_REQUIRED")
                        obj.put("message", "Android 10+: saved WiFi passwords need root access.")
                        arr.put(obj)
                    }
                } catch (e: Exception) {
                    val obj = JSONObject()
                    obj.put("networks", JSONArray())
                    obj.put("reason", "ROOT_REQUIRED")
                    obj.put("message", "Android 10+: Saved WiFi passwords require root access. Error: ${e.message}")
                    arr.put(obj)
                }
            }
            arr.toString()
        } catch (e: Exception) {
            val errArr = JSONArray()
            val errObj = JSONObject()
            errObj.put("ssid", "ERROR")
            errObj.put("password", e.message ?: "Unknown error")
            errArr.put(errObj)
            errArr.toString()
        }
    }
}
