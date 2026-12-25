package com.harunkaplan.whatsappmesaj

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("plans", MODE_PRIVATE) }
    private lateinit var plans: LinearLayout
    private lateinit var message: EditText
    private lateinit var time: TimePicker
    private lateinit var daily: CheckBox
    private lateinit var photoLabel: TextView
    private var selectedPhoto: Uri? = null

    companion object { private const val PICK_PHOTO = 4102 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24) }
        page.addView(TextView(this).apply { text = "WhatsApp Hatırlatıcı"; textSize = 25f })
        page.addView(TextView(this).apply { text = "Zamanı gelince WhatsApp paylaşım ekranını açar. Fotoğrafı dosyalardan seçebilirsin."; textSize = 15f })
        message = EditText(this).apply { hint = "Gönderilecek mesaj"; minLines = 3; gravity = Gravity.TOP }
        page.addView(message)
        page.addView(Button(this).apply { text = "Fotoğraf seç (Dosyalar)"; setOnClickListener {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(pick, PICK_PHOTO)
        } })
        photoLabel = TextView(this).apply { text = "Fotoğraf seçilmedi" }
        page.addView(photoLabel)
        page.addView(Button(this).apply { text = "Fotoğrafı kaldır"; setOnClickListener { selectedPhoto=null; photoLabel.text="Fotoğraf seçilmedi" } })
        time = TimePicker(this).apply { setIs24HourView(true) }
        page.addView(time)
        daily = CheckBox(this).apply { text = "Her gün tekrarla"; isChecked = true }
        page.addView(daily)
        page.addView(Button(this).apply { text = "Planı kaydet"; setOnClickListener { savePlan() } })
        page.addView(Button(this).apply { text = "Erişilebilirlik iznini aç"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        page.addView(Button(this).apply { text = "Tam alarm iznini aç"; setOnClickListener {
            if (android.os.Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        } })
        page.addView(TextView(this).apply { text = "Kayıtlı planlar"; textSize = 20f })
        plans = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(plans)
        setContentView(ScrollView(this).apply { addView(page) })
        refresh()
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_PHOTO && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            selectedPhoto = uri
            photoLabel.text = "Seçilen fotoğraf: " + (uri.lastPathSegment ?: "Fotoğraf")
        }
    }

    private fun savePlan() {
        val body = message.text.toString().trim()
        if (body.isEmpty() && selectedPhoto == null) { Toast.makeText(this,"Mesaj veya fotoğraf ekle.",Toast.LENGTH_SHORT).show(); return }
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val hour = if (android.os.Build.VERSION.SDK_INT >= 23) time.hour else time.currentHour
        val minute = if (android.os.Build.VERSION.SDK_INT >= 23) time.minute else time.currentMinute
        val item = JSONObject().put("id",id).put("text",body).put("hour",hour).put("minute",minute)
            .put("daily",daily.isChecked).put("photoUri",selectedPhoto?.toString() ?: "")
        val all = JSONArray(prefs.getString("items","[]"))
        all.put(item); prefs.edit().putString("items",all.toString()).apply()
        Scheduler.schedule(this,item)
        message.text.clear(); selectedPhoto=null; photoLabel.text="Fotoğraf seçilmedi"
        Toast.makeText(this,"Plan kaydedildi. Fotoğraflı plan zamanı gelince WhatsApp paylaşım ekranını açar; alıcıyı seçip Gönder'e dokunman gerekir.",Toast.LENGTH_LONG).show()
        refresh()
    }

    private fun refresh() {
        if (!::plans.isInitialized) return
        plans.removeAllViews()
        val all = JSONArray(prefs.getString("items","[]"))
        for (i in 0 until all.length()) {
            val p = all.getJSONObject(i)
            val hasPhoto = p.optString("photoUri").isNotBlank()
            plans.addView(TextView(this).apply { text = "%02d:%02d  %s%s".format(p.getInt("hour"),p.getInt("minute"),p.optString("text"),if(hasPhoto) " [Fotoğraf]" else "") + if(p.getBoolean("daily")) " (her gün)" else "" })
            plans.addView(Button(this).apply { text = "Sil"; setOnClickListener {
                val updated = JSONArray()
                for (j in 0 until all.length()) if (all.getJSONObject(j).getInt("id") != p.getInt("id")) updated.put(all.getJSONObject(j))
                prefs.edit().putString("items",updated.toString()).apply()
                Scheduler.cancel(this@MainActivity,p.getInt("id")); refresh()
            } })
        }
    }
}
