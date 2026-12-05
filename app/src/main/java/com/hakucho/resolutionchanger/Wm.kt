package com.hakucho.resolutionchanger

data class Info(val pw: Int, val ph: Int, val pd: Int, val cw: Int, val ch: Int, val cd: Int)

object Wm {
    fun su(cmd: String): String = try {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor()
        (out + err).trim()
    } catch (e: Exception) {
        ""
    }

    fun info(): Info? {
        val s = su("wm size")
        val d = su("wm density")
        val phys = Regex("Physical size: *(\\d+)x(\\d+)").find(s) ?: return null
        val over = Regex("Override size: *(\\d+)x(\\d+)").find(s)
        val pd = Regex("Physical density: *(\\d+)").find(d)?.groupValues?.get(1)?.toInt() ?: return null
        val od = Regex("Override density: *(\\d+)").find(d)?.groupValues?.get(1)?.toInt()
        val pw = phys.groupValues[1].toInt()
        val ph = phys.groupValues[2].toInt()
        return Info(
            pw, ph, pd,
            over?.groupValues?.get(1)?.toInt() ?: pw,
            over?.groupValues?.get(2)?.toInt() ?: ph,
            od ?: pd
        )
    }

    fun apply(w: Int, h: Int, d: Int): Boolean {
        su("wm size ${w}x$h; wm density $d")
        Thread.sleep(1500)
        val i = info() ?: return false
        return i.cw == w && i.ch == h
    }

    fun reset() {
        su("wm size reset; wm density reset")
    }
}
