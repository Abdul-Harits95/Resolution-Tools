package com.hakucho.resolutionchanger

import rikka.shizuku.Shizuku

data class Info(val pw: Int, val ph: Int, val pd: Int, val cw: Int, val ch: Int, val cd: Int)

object Wm {
    @Volatile
    var mode = "root"

    private fun read(p: Process): String {
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor()
        return (out + err).trim()
    }

    private fun rootRun(cmd: String): String = try {
        read(Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)))
    } catch (e: Exception) {
        ""
    }

    private fun shizukuRun(cmd: String): String = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val args: Array<Any?> = arrayOf(arrayOf("sh", "-c", cmd), null, null)
        read(m.invoke(null, *args) as Process)
    } catch (e: Throwable) {
        ""
    }

    fun su(cmd: String): String = if (mode == "shizuku") shizukuRun(cmd) else rootRun(cmd)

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
