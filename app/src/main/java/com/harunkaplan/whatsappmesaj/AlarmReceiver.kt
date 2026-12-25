package com.harunkaplan.whatsappmesaj

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import org.json.JSONArray

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra("text") ?: ""
        val photoUri = intent.getStringExtra("photoUri") ?: ""
        val id = intent.getIntExtra("id",0)
        context.getSharedPreferences("pending",0).edit()
            .putString("text",text).putString("photoUri",photoUri).putInt("id",id).apply()
        val launch = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { context.startActivity(launch) } catch (_: Exception) {
                Toast.makeText(context,"Plan zamanı geldi. WhatsApp'ı açıp hedef sohbeti seç.",Toast.LENGTH_LONG).show()
            }
        } else Toast.makeText(context,"WhatsApp bulunamadı.",Toast.LENGTH_LONG).show()
        if (intent.getBooleanExtra("daily",false)) {
            val arr = JSONArray(context.getSharedPreferences("plans",0).getString("items","[]"))
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                if (p.getInt("id")==id) Scheduler.schedule(context,p)
            }
        }
    }
}
