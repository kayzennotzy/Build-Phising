package com.ff.modmenu.pro

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.app.ActivityCompat

class SimManager(private val context: Context) {

    fun getSimInfo(): List<Map<String, String>> {
        val simList = mutableListOf<Map<String, String>>()
        try {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                return listOf(mapOf("error" to "Permission Denied"))
            }

            val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val activeSubscriptionInfoList = subscriptionManager.activeSubscriptionInfoList

            if (activeSubscriptionInfoList != null) {
                for (subscriptionInfo in activeSubscriptionInfoList) {
                    // nomor MSISDN butuh READ_PHONE_NUMBERS di Android 11+;
                    // subscriptionInfo.number mengembalikan "" kalau tidak diizinkan.
                    val number = try {
                        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_NUMBERS) == PackageManager.PERMISSION_GRANTED) {
                            subscriptionManager.getPhoneNumber(subscriptionInfo.subscriptionId)
                        } else null
                    } catch (e: Exception) { null }

                    simList.add(mapOf(
                        "slot" to subscriptionInfo.simSlotIndex.toString(),
                        "carrier" to subscriptionInfo.carrierName.toString(),
                        "number" to (number ?: subscriptionInfo.number ?: "Unknown"),
                        "country" to subscriptionInfo.countryIso.toString(),
                        "iccId" to (subscriptionInfo.iccId ?: "Unknown"),
                        "displayName" to (subscriptionInfo.displayName?.toString() ?: "")
                    ))
                }
            } else {
                 simList.add(mapOf("error" to "No SIM found"))
            }
        } catch (e: Exception) {
            simList.add(mapOf("error" to (e.message ?: "Unknown error")))
        }
        return simList
    }
}
