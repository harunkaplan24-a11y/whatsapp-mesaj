package com.harunkaplan.whatsappmesaj

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val all = JSONArray(context.getSharedPreferences("plans",0).getString("items","[]"))
        for (i in 0 until all.length()) Scheduler.schedule(context,all.getJSONObject(i))
    }
}
