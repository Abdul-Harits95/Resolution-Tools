package com.hakucho.resolutionchanger

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private var info: Info? = null
    private var first = true
    private var muted = false
    private lateinit var tvInfo: TextView
    private lateinit var tvScale: TextView
    private lateinit var tvPrev: TextView
    private lateinit var tvMsg: TextView
    private lateinit var sb: SeekBar
    private lateinit var swManual: Switch
    private lateinit var swBoot: Switch
    private lateinit var swShizuku: Switch
    private lateinit var etW: EditText
    private lateinit var etH: EditText
    private lateinit var etD: EditText
    private lateinit var manualBox: LinearLayout
    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        runOnUiThread {
            if (result == PackageManager.PERMISSION_GRANTED) activateShizuku()
            else { tvMsg.text = "Izin Shizuku ditolak"; uncheckShizuku() }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun EditText.onChange(f: () -> Unit) = addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { f() }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })

    private fun edit(hint: String) = EditText(this).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_NUMBER
        onChange { updatePreview() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Wm.mode = prefs.getString("mode", "root") ?: "root"
        Shizuku.addRequestPermissionResultListener(permListener)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(40), dp(16), dp(24))
        }
        tvInfo = TextView(this).apply { textSize = 16f; text = "Membaca layar..." }
        tvScale = TextView(this).apply { textSize = 15f; setPadding(0, dp(16), 0, 0) }
        sb = SeekBar(this).apply {
            max = 60
            progress = 35
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { updatePreview() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        swManual = Switch(this).apply {
            text = "Mode manual"
            setPadding(0, dp(12), 0, dp(4))
            setOnCheckedChangeListener { _, on ->
                manualBox.visibility = if (on) View.VISIBLE else View.GONE
                sb.isEnabled = !on
                updatePreview()
            }
        }
        etW = edit("Lebar")
        etH = edit("Tinggi")
        etD = edit("DPI (kosong = otomatis)")
        manualBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(etW); addView(etH); addView(etD)
        }
        tvPrev = TextView(this).apply { textSize = 15f; setPadding(0, dp(8), 0, dp(8)) }
        swShizuku = Switch(this).apply {
            text = "Akses via Shizuku (bukan root)"
            setPadding(0, dp(4), 0, dp(4))
            isChecked = Wm.mode == "shizuku"
            setOnCheckedChangeListener { _, on -> if (!muted) setAccess(on) }
        }
        swBoot = Switch(this).apply {
            text = "Terapkan ulang saat boot"
            isChecked = prefs.getBoolean("boot", true)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("boot", on).apply() }
        }
        val bApply = Button(this).apply { text = "Terapkan"; setOnClickListener { applyAndConfirm() } }
        val bReset = Button(this).apply { text = "Kembalikan asli"; setOnClickListener { resetAll() } }
        tvMsg = TextView(this).apply { setPadding(0, dp(8), 0, 0) }

        listOf(tvInfo, tvScale, sb, swManual, manualBox, tvPrev, swShizuku, swBoot, bApply, bReset, tvMsg)
            .forEach { root.addView(it) }
        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun uncheckShizuku() {
        muted = true
        swShizuku.isChecked = false
        muted = false
    }

    private fun activateShizuku() {
        Wm.mode = "shizuku"
        prefs.edit().putString("mode", "shizuku").apply()
        tvMsg.text = "Mode Shizuku aktif"
        refresh()
    }

    private fun setAccess(on: Boolean) {
        if (!on) {
            Wm.mode = "root"
            prefs.edit().putString("mode", "root").apply()
            tvMsg.text = "Mode root aktif"
            refresh()
            return
        }
        try {
            if (!Shizuku.pingBinder()) {
                tvMsg.text = "Shizuku belum jalan. Buka aplikasi Shizuku dan jalankan dulu."
                uncheckShizuku()
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                activateShizuku()
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                tvMsg.text = "Izin Shizuku ditolak permanen. Aktifkan manual di aplikasi Shizuku."
                uncheckShizuku()
            } else {
                Shizuku.requestPermission(100)
            }
        } catch (e: Throwable) {
            tvMsg.text = "Shizuku error: ${e.message}"
            uncheckShizuku()
        }
    }

    private fun refresh() {
        Thread {
            val i = Wm.info()
            runOnUiThread {
                info = i
                if (i == null) {
                    tvInfo.text = "Gagal membaca layar. Cek izin root atau Shizuku."
                    return@runOnUiThread
                }
                tvInfo.text = "Asli: ${i.pw}x${i.ph} @${i.pd}dpi\nSekarang: ${i.cw}x${i.ch} @${i.cd}dpi"
                if (first) {
                    first = false
                    sb.progress = (i.cw * 100 / i.pw).coerceIn(40, 100) - 40
                }
                updatePreview()
            }
        }.start()
    }

    private fun target(): Triple<Int, Int, Int>? {
        val i = info ?: return null
        if (swManual.isChecked) {
            val w = etW.text.toString().toIntOrNull() ?: return null
            val h = etH.text.toString().toIntOrNull() ?: return null
            val d = etD.text.toString().toIntOrNull() ?: (i.pd * w / i.pw)
            return Triple(w, h, d)
        }
        val s = 40 + sb.progress
        val w = i.pw * s / 100 / 2 * 2
        val h = i.ph * s / 100 / 2 * 2
        return Triple(w, h, i.pd * w / i.pw)
    }

    private fun updatePreview() {
        val i = info
        tvScale.text = "Skala: ${40 + sb.progress}%"
        val t = target()
        if (i == null || t == null) { tvPrev.text = "Hasil: -"; return }
        var s = "Hasil: ${t.first}x${t.second} @${t.third}dpi"
        if (swManual.isChecked && t.second > 0 &&
            Math.abs(t.first.toFloat() / t.second - i.pw.toFloat() / i.ph) > 0.01f
        ) s += "  ⚠ rasio beda dari layar asli"
        tvPrev.text = s
    }

    private fun applyAndConfirm() {
        val i = info ?: return
        val t = target()
        if (t == null) { tvMsg.text = "Nilai tidak valid"; return }
        if (t.first < 320 || t.second < 320 || t.third < 100) {
            tvMsg.text = "Nilai terlalu kecil, dibatalkan"; return
        }
        val old = Triple(i.cw, i.ch, i.cd)
        tvMsg.text = "Menerapkan..."
        Thread {
            val ok = Wm.apply(t.first, t.second, t.third)
            runOnUiThread {
                refresh()
                if (ok) { tvMsg.text = ""; confirm(old, t) } else tvMsg.text = "Gagal menerapkan"
            }
        }.start()
    }

    private fun confirm(old: Triple<Int, Int, Int>, t: Triple<Int, Int, Int>) {
        var timer: CountDownTimer? = null
        val dlg = AlertDialog.Builder(this).setCancelable(false)
            .setMessage("Pertahankan pengaturan ini? (15)")
            .setPositiveButton("Pertahankan") { _, _ -> timer?.cancel(); save(t) }
            .setNegativeButton("Batalkan") { _, _ -> timer?.cancel(); revert(old) }
            .create()
        dlg.show()
        timer = object : CountDownTimer(15000, 1000) {
            override fun onTick(ms: Long) { dlg.setMessage("Pertahankan pengaturan ini? (${ms / 1000 + 1})") }
            override fun onFinish() { if (dlg.isShowing) { dlg.dismiss(); revert(old) } }
        }.start()
    }

    private fun save(t: Triple<Int, Int, Int>) {
        prefs.edit().putInt("w", t.first).putInt("h", t.second).putInt("d", t.third).apply()
        tvMsg.text = "Disimpan"
    }

    private fun revert(old: Triple<Int, Int, Int>) {
        val i = info
        Thread {
            if (i != null && old.first == i.pw && old.second == i.ph && old.third == i.pd) Wm.reset()
            else Wm.apply(old.first, old.second, old.third)
            runOnUiThread { refresh(); tvMsg.text = "Dibatalkan" }
        }.start()
    }

    private fun resetAll() {
        Thread {
            Wm.reset()
            prefs.edit().putInt("w", 0).putInt("h", 0).putInt("d", 0).apply()
            runOnUiThread { refresh(); tvMsg.text = "Dikembalikan ke resolusi asli" }
        }.start()
    }
}
