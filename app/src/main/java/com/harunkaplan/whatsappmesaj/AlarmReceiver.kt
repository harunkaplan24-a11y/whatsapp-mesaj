package com.harunkaplan.whatsappmesaj

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.json.JSONArray
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra("text") ?: ""
        val photoUri = intent.getStringExtra("photoUri") ?: ""
        val phone = intent.getStringExtra("phone") ?: ""
        val pkg = intent.getStringExtra("package") ?: "com.whatsapp"
        val id = intent.getIntExtra("id",0)
        context.getSharedPreferences("pending",0).edit()
            .putString("text",text).putString("photoUri",photoUri).putString("phone",phone).putString("package",pkg).putInt("id",id).apply()
        try {
            val launch = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone")).setPackage(pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        } catch (_: Exception) {
            Toast.makeText(context,"Plan zamanı geldi ancak seçilen WhatsApp uygulaması açılamadı.",Toast.LENGTH_LONG).show()
        }
        if (intent.getBooleanExtra("daily",false)) {
            val arr = JSONArray(context.getSharedPreferences("plans",0).getString("items","[]"))
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                if (p.getInt("id")==id) {
                    val next = JSONObjectCompat.copy(p)
                    val c = Calendar.getInstance().apply { set(p.optInt("year"),p.optInt("month"),p.optInt("day")); add(Calendar.DAY_OF_YEAR,1) }
                    next.put("year",c.get(Calendar.YEAR)).put("month",c.get(Calendar.MONTH)).put("day",c.get(Calendar.DAY_OF_MONTH))
                    val all=JSONArray()
                    for(j in 0 until arr.length()) all.put(if(j==i) next else arr.getJSONObject(j))
                    context.getSharedPreferences("plans",0).edit().putString("items",all.toString()).apply()
                    Scheduler.schedule(context,next)
                }
            }
        }
    }
}

private object JSONObjectCompat {
    fun copy(source: org.json.JSONObject) = org.json.JSONObject(source.toString())
}