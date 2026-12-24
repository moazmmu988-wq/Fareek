package com.moaz.fareek

/**
 * كل خطوة في الحلقة بتاخد التقاط جديد للشاشة، وبنرقّم الالتقاطات عشان اللوج يوضّح
 * الخطوة دي شغالة على أنهي صورة من الشاشة.
 */
object ScreenCapture {

    data class Shot(val number: Int, val pkg: String, val tree: Nodes.BrainTree)

    private var counter = 0

    @Synchronized
    fun take(): Shot {
        counter++
        val pkg = Foreground.refresh()
        val tree = Nodes.brainTree()
        return Shot(counter, pkg.ifBlank { "مش معروف" }, tree)
    }

    @Synchronized
    fun current(): Int = counter

    fun describe(shot: Shot): String = "التقاط #${shot.number} • ${shot.pkg} • ${shot.tree.nodes.size} عنصر"
}
