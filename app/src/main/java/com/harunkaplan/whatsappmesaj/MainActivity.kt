package com.harunkaplan.whatsappmesaj

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("plans", MODE_PRIVATE) }
    private lateinit var plans: LinearLayout
    private lateinit var message: EditText
    private lateinit var time: TimePicker
    private lateinit var daily: CheckBox
    private lateinit var photoLabel: TextView
    private lateinit var contactLabel: TextView
    private lateinit var appChoice: Spinner
    private lateinit var dateButton: Button
    private lateinit var plansToggle: Button
    private var selectedPhoto: Uri? = null
    private var selectedNumber = ""
    private val chosenDate = Calendar.getInstance()

    companion object { private const val PICK_PHOTO = 4102; private const val PICK_CONTACT = 4103 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        askAccessibilityPermissionOnFirstLaunch()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9001)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24) }
        page.addView(TextView(this).apply { text = "WhatsApp Mesaj Planlayıcı"; textSize = 25f })
        page.addView(TextView(this).apply { text = "Mesajı, fotoğrafı, alıcıyı ve gönderim tarihini seçerek plan oluştur."; textSize = 15f })
        page.addView(TextView(this).apply { text = "Gönderilecek uygulama"; textSize = 16f })
        appChoice = Spinner(this)
        appChoice.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("WhatsApp", "WhatsApp Business"))
        page.addView(appChoice)
        page.addView(Button(this).apply { text = "Telefon rehberinden kişi seç"; setOnClickListener {
            try { startActivityForResult(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), PICK_CONTACT) }
            catch (_: Exception) { Toast.makeText(this@MainActivity,"Kişi seçici açılamadı.",Toast.LENGTH_SHORT).show() }
        } })
        contactLabel = TextView(this).apply { text = "Alıcı seçilmedi" }
        page.addView(contactLabel)
        message = EditText(this).apply { hint = "Gönderilecek mesaj"; minLines = 3; gravity = Gravity.TOP }
        page.addView(message)
        page.addView(Button(this).apply { text = "Fotoğraf seç (Telefon Dosyaları)"; setOnClickListener {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(pick, PICK_PHOTO)
        } })
        photoLabel = TextView(this).apply { text = "Fotoğraf seçilmedi" }
        page.addView(photoLabel)
        page.addView(Button(this).apply { text = "Fotoğrafı kaldır"; setOnClickListener { selectedPhoto=null; photoLabel.text="Fotoğraf seçilmedi" } })
        dateButton = Button(this).apply { text = dateText(); setOnClickListener { DatePickerDialog(this@MainActivity,
            { _, y, m, d -> chosenDate.set(y,m,d); text=dateText() },
            chosenDate.get(Calendar.YEAR),chosenDate.get(Calendar.MONTH),chosenDate.get(Calendar.DAY_OF_MONTH)).show() } }
        page.addView(TextView(this).apply { text = "Gönderim tarihi" })
        page.addView(dateButton)
        page.addView(TextView(this).apply { text = "Gönderim saati" })
        time = TimePicker(this).apply { setIs24HourView(true) }
        page.addView(time)
        daily = CheckBox(this).apply { text = "Her gün tekrarla"; isChecked = false }
        page.addView(daily)
        daily.setOnCheckedChangeListener { _, checked -> dateButton.isEnabled = !checked; dateButton.alpha = if (checked) 0.45f else 1f }
        page.addView(Button(this).apply { text = "Planı kaydet"; setOnClickListener { savePlan() } })
        page.addView(Button(this).apply { text = "Erişilebilirlik iznini ayarla"; setOnClickListener { openAccessibilitySettings() } })
        page.addView(Button(this).apply { text = "Tam alarm izni"; setOnClickListener {
            if (android.os.Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        } })
        plansToggle = Button(this).apply { text = "Kayıtlı planları göster"; setOnClickListener {
            val show = plans.visibility != android.view.View.VISIBLE
            plans.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
            text = if (show) "Kayıtlı planları gizle" else "Kayıtlı planları göster"
            refresh()
        } }
        page.addView(plansToggle)
        plans = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = android.view.View.GONE }
        page.addView(plans)
        setContentView(ScrollView(this).apply { addView(page) })
        refresh()
    }

    private fun askAccessibilityPermissionOnFirstLaunch() {
        val setupPrefs = getSharedPreferences("setup", MODE_PRIVATE)
        if (setupPrefs.getBoolean("accessibility_prompt_shown", false)) return
        setupPrefs.edit().putBoolean("accessibility_prompt_shown", true).apply()
        AlertDialog.Builder(this)
            .setTitle("Arka planda otomatik işlem izni")
            .setMessage("Uygulamanın belirlediğin saatte WhatsApp'ta senin adına işlem yapabilmesi için Erişilebilirlik Hizmeti izni gerekiyor. İzin verdiğinde Android'in Erişilebilirlik ayarları açılacak; hizmeti oradan kendin etkinleştireceksin. İzin vermek istiyor musun?")
            .setPositiveButton("Evet, ayarlara git") { _, _ -> openAccessibilitySettings() }
            .setNegativeButton("Şimdi değil", null)
            .setCancelable(false)
            .show()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Erişilebilirlik ayarları açılamadı. Telefon Ayarları içinden Erişilebilirlik bölümünü aç.", Toast.LENGTH_LONG).show()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("delivery_status", "Mesaj durumu", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun dateText(): String = SimpleDateFormat("dd.MM.yyyy", Locale("tr","TR")).format(chosenDate.time)

    @Deprecated("Deprecated Android API retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == PICK_PHOTO) {
            val uri = data.data ?: return
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            selectedPhoto = uri; photoLabel.text = "Fotoğraf seçildi: " + (uri.lastPathSegment ?: "Görsel")
        } else if (requestCode == PICK_CONTACT) {
            val uri = data.data ?: return
            contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME), null,null,null)?.use { c ->
                if (c.moveToFirst()) {
                    selectedNumber = c.getString(0)?.replace(Regex("[^0-9+]"),"") ?: ""
                    val name = c.getString(1) ?: "Kişi"
                    contactLabel.text = "$name • $selectedNumber"
                }
            }
        }
    }

    private fun savePlan() {
        val body = message.text.toString().trim()
        if (body.isEmpty() && selectedPhoto == null) { Toast.makeText(this,"Mesaj veya fotoğraf ekle.",Toast.LENGTH_SHORT).show(); return }
        if (selectedNumber.isBlank()) { Toast.makeText(this,"Önce rehberden alıcı seç.",Toast.LENGTH_SHORT).show(); return }
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val hour = if (android.os.Build.VERSION.SDK_INT >= 23) time.hour else time.currentHour
        val minute = if (android.os.Build.VERSION.SDK_INT >= 23) time.minute else time.currentMinute
        val cal = (chosenDate.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY,hour); set(Calendar.MINUTE,minute); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) }
        if (cal.timeInMillis <= System.currentTimeMillis()) { Toast.makeText(this,"Geçmiş bir tarih ve saat seçtin.",Toast.LENGTH_SHORT).show(); return }
        val pkg = if (appChoice.selectedItemPosition == 1) "com.whatsapp.w4b" else "com.whatsapp"
        val item = JSONObject().put("id",id).put("text",body).put("hour",hour).put("minute",minute)
            .put("year",cal.get(Calendar.YEAR)).put("month",cal.get(Calendar.MONTH)).put("day",cal.get(Calendar.DAY_OF_MONTH))
            .put("daily",daily.isChecked).put("photoUri",selectedPhoto?.toString() ?: "")
            .put("phone",selectedNumber).put("package",pkg)
        val all = JSONArray(prefs.getString("items","[]")); all.put(item)
        prefs.edit().putString("items",all.toString()).apply()
        Scheduler.schedule(this,item)
        message.text.clear(); selectedPhoto=null; photoLabel.text="Fotoğraf seçilmedi"
        Toast.makeText(this,"Plan kaydedildi. WhatsApp'ın otomatik ve ekran kapalı gönderimi Android tarafından garanti edilmez; fotoğraflı gönderimde son onay gerekebilir.",Toast.LENGTH_LONG).show()
        refresh()
    }

    private fun refresh() {
        if (!::plans.isInitialized) return
        plans.removeAllViews()
        val all = JSONArray(prefs.getString("items","[]"))
        if (all.length() == 0) { plans.addView(TextView(this).apply { text = "Henüz kayıtlı plan yok." }); return }
        for (i in 0 until all.length()) {
            val p = all.getJSONObject(i)
            val date = "%02d.%02d.%04d".format(p.optInt("day",1),p.optInt("month",0)+1,p.optInt("year",Calendar.getInstance().get(Calendar.YEAR)))
            val photo = if(p.optString("photoUri").isNotBlank()) " • Fotoğraf" else ""
            val target = p.optString("phone")
            plans.addView(TextView(this).apply { text = "$date  %02d:%02d • $target%s".format(p.getInt("hour"),p.getInt("minute"),photo) + if(p.optBoolean("daily")) " • Her gün" else "" })
            plans.addView(TextView(this).apply { text = p.optString("text") })
            plans.addView(Button(this).apply { text = "Planı sil"; setOnClickListener {
                val updated = JSONArray()
                for (j in 0 until all.length()) if (all.getJSONObject(j).getInt("id") != p.getInt("id")) updated.put(all.getJSONObject(j))
                prefs.edit().putString("items",updated.toString()).apply()
                Scheduler.cancel(this@MainActivity,p.getInt("id")); refresh()
            } })
        }
    }
}
