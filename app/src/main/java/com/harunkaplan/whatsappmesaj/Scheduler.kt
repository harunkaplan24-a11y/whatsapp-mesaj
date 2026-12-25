package com.harunkaplan.whatsappmesaj

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.util.Calendar

object Scheduler {
    fun schedule(context: Context, plan: JSONObject) {
        val id = plan.getInt("id")
        val intent = Intent(context,AlarmReceiver::class.java)
            .putExtra("id",id).putExtra("text",plan.optString("text"))
            .putExtra("photoUri",plan.optString("photoUri"))
            .putExtra("phone",plan.optString("phone"))
            .putExtra("package",plan.optString("package","com.whatsapp"))
            .putExtra("daily",plan.optBoolean("daily"))
        val pi = PendingIntent.getBroadcast(context,id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = Calendar.getInstance().apply {
            set(plan.optInt("year",get(Calendar.YEAR)),plan.optInt("month",get(Calendar.MONTH)),plan.optInt("day",get(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY,plan.getInt("hour")); set(Calendar.MINUTE,plan.getInt("minute")); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0)
            if (timeInMillis <= System.currentTimeMillis() && plan.optBoolean("daily")) add(Calendar.DAY_OF_YEAR,1)
        }.timeInMillis
        val alarm = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 23) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi) else alarm.setExact(AlarmManager.RTC_WAKEUP,at,pi)
    }
    fun cancel(context: Context,id: Int) {
        val pi = PendingIntent.getBroadcast(context,id,Intent(context,AlarmReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) context.getSystemService(AlarmManager::class.java).cancel(pi)
    }
}