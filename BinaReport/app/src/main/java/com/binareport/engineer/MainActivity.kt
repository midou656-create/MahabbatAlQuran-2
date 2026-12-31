package com.binareport.engineer

import android.app.Activity
import android.app.DatePickerDialog
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("bina_reports", MODE_PRIVATE) }
    private val reports = JSONArray()
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var archiveMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadReports()
        showHome()
    }

    private fun loadReports() {
        val raw = prefs.getString("reports", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) reports.put(arr.getJSONObject(i))
        } catch (_: Exception) { }
    }

    private fun saveReports() { prefs.edit().putString("reports", reports.toString()).apply() }

    private fun base(title: String) {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 18); setBackgroundColor(0xFFF5F6F8.toInt()) }
        val header = TextView(this).apply {
            text = "BINA REPORT\n$title"; textSize = 22f; setTypeface(null, Typeface.BOLD)
            setTextColor(0xFF17324D.toInt()); gravity = Gravity.CENTER; setPadding(8, 12, 8, 18)
        }
        root.addView(header)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(2, 2, 2, 20) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun button(label: String, action: () -> Unit) {
        val b = Button(this).apply { text = label; isAllCaps = false; textSize = 16f; setOnClickListener { action() } }
        content.addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun field(label: String, hint: String = label): EditText {
        content.addView(TextView(this).apply { text = label; textSize = 15f; setTextColor(0xFF24364B.toInt()); setPadding(4, 8, 4, 2) })
        val e = EditText(this).apply { this.hint = hint; textSize = 15f; setPadding(12, 8, 12, 8); minHeight = 48 }
        content.addView(e, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 5 })
        return e
    }

    private fun showHome() {
        archiveMode = false
        base("التقرير اليومي لمتابعة الورشات")
        button("＋ إنشاء تقرير يومي") { showForm() }
        button("▤ أرشيف التقارير") { showArchive() }
        button("مشاركة جميع التقارير") {
            val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, reportsText()) }
            startActivity(Intent.createChooser(share, "مشاركة التقارير"))
        }
        content.addView(TextView(this).apply {
            text = "تقارير الورشة • حفظ محلي دون إنترنت\nعدد التقارير المحفوظة: ${reports.length()}"
            textSize = 14f; setTextColor(0xFF526477.toInt()); setPadding(8, 20, 8, 8)
        })
    }

    private fun showForm() {
        base("تقرير يومي جديد")
        val project = field("المشروع / Project")
        val date = field("التاريخ", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time))
        date.isFocusable = false
        date.setOnClickListener {
            val c = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d -> date.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)) },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }
        val weather = field("حالة الطقس")
        val work = field("الأشغال المنجزة اليوم")
        val progress = field("نسبة تقدم الأشغال (%)")
        progress.inputType = 2
        val workers = field("عدد العمال والتخصصات")
        val equipment = field("العتاد والمعدات")
        val materials = field("المواد المستعملة / المستلمة")
        val issues = field("العراقيل والتأخيرات")
        val notes = field("ملاحظات وتعليمات")
        notes.minLines = 3
        button("حفظ التقرير") {
            if (project.text.isBlank() || work.text.isBlank()) {
                Toast.makeText(this, "يرجى إدخال المشروع والأشغال المنجزة", Toast.LENGTH_LONG).show()
                return@button
            }
            val r = JSONObject()
            r.put("project", project.text.toString()); r.put("date", date.text.toString())
            r.put("weather", weather.text.toString()); r.put("work", work.text.toString())
            r.put("progress", progress.text.toString()); r.put("workers", workers.text.toString())
            r.put("equipment", equipment.text.toString()); r.put("materials", materials.text.toString())
            r.put("issues", issues.text.toString()); r.put("notes", notes.text.toString())
            reports.put(r); saveReports()
            Toast.makeText(this, "تم حفظ التقرير", Toast.LENGTH_SHORT).show()
            showHome()
        }
        button("رجوع") { showHome() }
    }

    private fun showArchive() {
        archiveMode = true
        base("أرشيف التقارير")
        val search = EditText(this).apply { hint = "ابحث باسم المشروع أو التاريخ"; textSize = 15f }
        content.addView(search)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        fun refresh(query: String = "") {
            list.removeAllViews()
            for (i in reports.length() - 1 downTo 0) {
                val r = reports.getJSONObject(i)
                val summary = "${r.optString("project")} • ${r.optString("date")}"
                val details = r.toString()
                if (query.isNotBlank() && !details.contains(query, true)) continue
                val item = TextView(this).apply {
                    text = "$summary\nالتقدم: ${r.optString("progress", "—")}%\nالأشغال: ${r.optString("work")}\nاضغط لعرض التفاصيل"
                    textSize = 15f; setTextColor(0xFF172B3D.toInt()); setPadding(12, 14, 12, 14)
                    setBackgroundColor(0xFFFFFFFF.toInt()); setOnClickListener { showReport(r, i) }
                }
                list.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refresh(s?.toString() ?: "") }
            override fun afterTextChanged(s: Editable?) {}
        })
        refresh()
        button("رجوع") { showHome() }
    }

    private fun showReport(r: JSONObject, index: Int) {
        base("تفاصيل التقرير")
        val labels = listOf("project" to "المشروع", "date" to "التاريخ", "weather" to "الطقس", "work" to "الأشغال",
            "progress" to "نسبة التقدم", "workers" to "العمال", "equipment" to "المعدات", "materials" to "المواد",
            "issues" to "العراقيل", "notes" to "ملاحظات")
        labels.forEach { (key, label) ->
            content.addView(TextView(this).apply {
                text = "$label: ${r.optString(key, "—")}"; textSize = 16f; setTextColor(0xFF172B3D.toInt()); setPadding(8, 8, 8, 8)
            })
        }
        button("مشاركة التقرير") {
            val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, reportText(r)) }
            startActivity(Intent.createChooser(share, "مشاركة التقرير"))
        }
        button("حذف التقرير") {
            AlertDialog.Builder(this).setMessage("هل تريد حذف هذا التقرير؟").setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف") { _, _ ->
                    val updated = JSONArray()
                    for (i in 0 until reports.length()) if (i != index) updated.put(reports.getJSONObject(i))
                    while (reports.length() > 0) reports.remove(0)
                    for (i in 0 until updated.length()) reports.put(updated.getJSONObject(i))
                    saveReports(); showArchive()
                }.show()
        }
        button("رجوع للأرشيف") { showArchive() }
    }

    private fun reportText(r: JSONObject): String {
        val keys = listOf("project", "date", "weather", "work", "progress", "workers", "equipment", "materials", "issues", "notes")
        val names = listOf("المشروع", "التاريخ", "الطقس", "الأشغال", "نسبة التقدم", "العمال", "المعدات", "المواد", "العراقيل", "ملاحظات")
        return "تقرير يومي - Bina Report\n" + keys.indices.joinToString("\n") { "${names[it]}: ${r.optString(keys[it], "—")}" }
    }
    private fun reportsText(): String {
        val out = StringBuilder("أرشيف تقارير Bina Report\n")
        for (i in 0 until reports.length()) out.append("\n----------------\n").append(reportText(reports.getJSONObject(i)))
        return out.toString()
    }
}
