package io.github.sirionero.myglass.glass

/**
 * The few compiled shaders every pane is drawn with, and what each of them was last told.
 *
 * Telling a shader anything is a call into Android, and its native shader is made again at the next draw. So a
 * pane takes the shader that last drew a pane cut like it, which needs to hear only where this one is; a pane
 * like none of them takes the shader that has waited longest, and tells it what differs. [more] gives one more
 * shader, up to [max], or null when none is ready; its `first` is true when there is none at all, and without
 * one nothing can be drawn.
 */
internal class Slots<B : Any, S : Sink<B>>(private val max: Int, private val more: (first: Boolean) -> S?) {
    private class Slot<S>(val sink: S) {
        var cut: Cut? = null
        var placed = false
        var originX = 0f
        var originY = 0f
        var lightX = 0f
        var lightY = 0f
        var used = 0L
    }

    private val slots = ArrayList<Slot<S>>(max)
    private var behind: B? = null
    private var clock = 0L

    /**
     * The shader to draw [cut] with, told all it didn't know: that the pane is at [originX], [originY] in the
     * window, lit from [lightX], [lightY], over [backdrop]. Null only while there is no shader at all.
     */
    fun ready(backdrop: B, cut: Cut, originX: Float, originY: Float, lightX: Float, lightY: Float): S? {
        // One backdrop in all of them, the one drawn over last. A shader left with an older one would keep a
        // whole wallpaper alive, the largest thing myGlass has, for as long as no pane happened to take it.
        if (backdrop !== behind) {
            behind = backdrop
            for (i in slots.indices) slots[i].sink.behind(backdrop)
        }
        val slot = slotFor(cut) ?: return null
        val sink = slot.sink
        slot.used = ++clock
        cut.send(sink, slot.cut)
        slot.cut = cut
        if (!slot.placed || differ(slot.originX, originX) || differ(slot.originY, originY)) {
            sink.two("origin", originX, originY)
            slot.originX = originX
            slot.originY = originY
        }
        if (!slot.placed || differ(slot.lightX, lightX) || differ(slot.lightY, lightY)) {
            sink.two("light", lightX, lightY)
            slot.lightX = lightX
            slot.lightY = lightY
        }
        slot.placed = true
        return sink
    }

    /** Lets go of the backdrop when nothing is on screen to draw over it. The next pane drawn says it again. */
    fun forget() {
        if (behind == null) return
        behind = null
        for (i in slots.indices) slots[i].sink.behind(null)
    }

    /** The same for [backdrop] alone, which is going for good: no pane may be drawn after it to say another. */
    fun forget(backdrop: B) {
        if (backdrop === behind) forget()
    }

    private fun slotFor(cut: Cut): Slot<S>? {
        var oldest: Slot<S>? = null
        for (i in slots.indices) {
            val slot = slots[i]
            if (slot.cut == cut) return slot
            if (oldest == null || slot.used < oldest.used) oldest = slot
        }
        if (slots.size < max) {
            val sink = more(slots.isEmpty())
            if (sink != null) {
                sink.behind(behind)
                return Slot(sink).also { slots.add(it) }
            }
        }
        return oldest
    }

    private fun differ(a: Float, b: Float) = a.toRawBits() != b.toRawBits()
}
