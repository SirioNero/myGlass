package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Sink

/** A wallpaper, as far as a shader that isn't there can tell. */
internal class Wall(private val name: String) {
    override fun toString() = name
}

/** A shader that only remembers: what it holds now, and every call that got it there. */
internal class Told : Sink<Wall> {
    /** Each uniform by its name, as the bits of its numbers: a shader must be given the very number. */
    val holds = HashMap<String, List<Int>>()
    val calls = ArrayList<String>()
    var backdrop: Wall? = null
        private set

    override fun one(name: String, a: Float) {
        holds[name] = listOf(a.toRawBits())
        calls += name
    }

    override fun two(name: String, a: Float, b: Float) {
        holds[name] = listOf(a.toRawBits(), b.toRawBits())
        calls += name
    }

    override fun colour(name: String, argb: Int) {
        holds[name] = listOf(argb)
        calls += name
    }

    override fun behind(backdrop: Wall?) {
        this.backdrop = backdrop
        calls += "behind"
    }

    /** The calls made since this was last asked. */
    fun since(): List<String> = calls.toList().also { calls.clear() }
}
