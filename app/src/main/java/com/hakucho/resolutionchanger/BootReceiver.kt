package com.hakucho.resolutionchanger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val w = p.getInt("w", 0)
        val h = p.getInt("h", 0)
        val d = p.getInt("d", 0)
        if (!p.getBoolean("boot", true) || w <= 0 || h <= 0 || d <= 0) return
        Wm.mode = p.getString("mode", "root") ?: "root"
        Thread {
            Thread.sleep(8000)
            val cur = Wm.info()
            if (cur == null || cur.cw != w || cur.ch != h || cur.cd != d) Wm.apply(w, h, d)
        }.start()
    }
}
