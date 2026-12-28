package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Door
import io.github.sirionero.myglass.search.HomeList
import io.github.sirionero.myglass.search.House
import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Noted
import io.github.sirionero.myglass.search.Notes
import io.github.sirionero.myglass.search.OneCall
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.Said
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Things
import io.github.sirionero.myglass.search.Time
import io.github.sirionero.myglass.search.Verb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.random.Random

private const val SECOND = 1_000L
private const val MINUTE = 60 * SECOND

/** Until this is so, in the time of the world, for what goes on on a thread of its own: ten seconds at the most. */
private suspend fun until(what: () -> Boolean) {
    val end = System.nanoTime() + 10_000_000_000L
    while (!what()) {
        assertTrue("ten seconds went by", System.nanoTime() < end)
        Thread.sleep(1)
        repeat(40) { yield() }
    }
}

/** When a source is asked, what for, and what comes of it. The time goes on only when a test says so, and the source answers when it is told to. */
class HouseTest {
    /** A clock that somebody turns by hand. */
    private class Hand : Time {
        override var now = 50 * MINUTE
            private set
        override val day get() = 1_790_000_000_000 + now
        private val waiting = ArrayList<Pair<Long, CompletableDeferred<Unit>>>()

        override suspend fun pause(long: Long) {
            val one = now + long to CompletableDeferred<Unit>()
            waiting += one
            try {
                one.second.await()
            } finally {
                waiting -= one
            }
        }

        suspend fun go(long: Long) {
            settle()
            val end = now + long
            while (true) {
                val next = waiting.filter { it.first <= end }.minByOrNull { it.first } ?: break
                now = maxOf(now, next.first)
                waiting -= next
                next.second.complete(Unit)
                settle(12)
            }
            now = end
            settle()
        }

        /** The phone was asleep, and nothing went on meanwhile. */
        fun sleep(long: Long) {
            now += long
        }

        /** Whatever can go on without the clock does. */
        suspend fun settle(steps: Int = 40) = repeat(steps) { yield() }
    }

    /** A source that has a lamp, a plug, a blind, a gate and a scene, and writes down what it is asked. */
    private class Source(private val time: Time) : Door {
        val asked = ArrayList<String>()
        var state = "ready"
        var stamp = 1L
        var count: Int? = null
        var result = "ok"
        var lamp = "off"

        /** How bright the lamp is when it is on, if it dims: then it has a bar. */
        var dim: Int? = null

        /** The level that the last action asked for, if any. */
        var level: Int? = null
        var kind = ThingKind.Light
        var empty = false

        /** Whether the lamp may be commanded from myGlass, and whether the source says where the people are. */
        var allowed = true
        var where = false
        var act: suspend (id: String, verb: Verb) -> Map<String, Any?>? = { id, verb ->
            if (id == "lamp") {
                lamp = if (verb != Verb.Level) verb.code else if (level == 0) "off" else "on"
                if (verb == Verb.Level && level != 0) dim = level
            }
            answer("done", if (id == "lamp") lamp else null) + if (id == "lamp" && shown() != null) mapOf("level" to shown()) else emptyMap()
        }

        /** The level of the lamp, as the source gives it: 0 while it is off. */
        fun shown(): Int? = dim?.let { if (lamp == "on") it else 0 }

        /** Whether the kitchen has a spot too, beside the lamp: a light that does not dim. And whether it is on. */
        var spot = false
        var spotOn = false

        /** What the lights of a room do, as the source is told: the lamp and the spot of the kitchen go together. */
        var lights: suspend (room: String, verb: Verb) -> Map<String, Any?>? = { _, verb ->
            val on = if (verb == Verb.Level) level != 0 else verb == Verb.On
            lamp = if (on) "on" else "off"
            if (verb == Verb.Level && level != 0) dim = level
            spotOn = on
            mapOf("result" to "done", "at" to time.day)
        }

        /** What the next calls of a sort wait for, or fall with. */
        val before = HashMap<String, suspend () -> Unit>()

        /** How many of each sort are going on at once, at the most. */
        var most = 0
        private val going = HashMap<Boolean, Int>()

        /** Whether it writes notes, as its hello says, if it says anything of them; its lists, and what it answers to a note. */
        var notes: String? = null
        var lists: Map<String, Any?> = mapOf("result" to "ok", "ids" to arrayOf("todo.shopping"), "titles" to arrayOf("Shopping"), "longest" to 200)
        var note: suspend (list: String, title: String, text: String) -> Map<String, Any?>? = { _, _, _ -> mapOf("result" to "done", "undo" to "u1") }
        var unnote: suspend (undo: String) -> Map<String, Any?>? = { mapOf("result" to "done") }

        fun answer(result: String, state: String? = null) =
            mapOf("result" to result, "state" to state, "verb" to if (state == "on") "off" else "on", "at" to time.day)

        private suspend fun <T> call(name: String, what: suspend () -> T): T {
            asked += name
            val sort = name.startsWith("act") || name.startsWith("lights") || name.startsWith("note") || name.startsWith("unnote")
            going.merge(sort, 1, Int::plus)
            most = maxOf(most, going.values.max())
            try {
                before[name.substringBefore(' ')]?.invoke()
                return what()
            } finally {
                going.merge(sort, -1, Int::plus)
            }
        }

        fun all() = if (empty) emptyList() else listOf(
            Thing(
                "lamp", "Lamp", kind, "Kitchen", how = if (lamp == "on") How.On else How.Off, verb = (if (lamp == "on") Verb.Off else Verb.On).takeIf { allowed && it in kind.verbs },
                at = time.day, room = "Kitchen", roomId = "kitchen", level = shown().takeIf { allowed && kind.levels },
            ),
            Thing("plug", "Plug", ThingKind.Switch, how = How.Off, verb = Verb.On, at = time.day),
            Thing("blind", "Blind", ThingKind.Blind, how = How.Closed, verb = Verb.Open, at = time.day),
            Thing("fan", "Fan", ThingKind.Fan, how = How.Off, verb = Verb.On, at = time.day, room = "Kitchen", roomId = "kitchen"),
            Thing("gate", "Gate", ThingKind.Gate, how = How.Closed, at = time.day),
            Thing("scene", "Scene", ThingKind.Scene, verb = Verb.Run, at = time.day),
        ) + if (!spot) emptyList() else listOf(
            Thing("spot", "Spot", ThingKind.Light, how = if (spotOn) How.On else How.Off, verb = if (spotOn) Verb.Off else Verb.On, at = time.day, room = "Kitchen", roomId = "kitchen"),
        )

        override suspend fun hello(): Map<String, Any?>? =
            call("hello") {
                mapOf("version" to 1, "state" to state, "what" to "home", "count" to (count ?: all().size), "stamp" to stamp, "where" to if (where) 1 else 0) +
                    if (notes != null) mapOf("notes" to notes) else emptyMap()
            }

        override suspend fun things(): Things? = call("list") { Things(all()) }
        override suspend fun refresh(): Map<String, Any?>? = call("refresh") { mapOf("result" to result) }
        override suspend fun act(id: String, verb: Verb, level: Int?): Map<String, Any?>? = call("act $id ${verb.code}" + (level?.let { " $it" } ?: "")) {
            this.level = level
            act.invoke(id, verb)
        }

        override suspend fun lights(room: String, verb: Verb, level: Int?): Map<String, Any?>? = call("lights $room ${verb.code}" + (level?.let { " $it" } ?: "")) {
            this.level = level
            lights.invoke(room, verb)
        }

        override suspend fun lists(): Map<String, Any?>? = call("lists") { lists }
        override suspend fun note(list: String, title: String, text: String): Map<String, Any?>? = call("note $list") { note.invoke(list, title, text) }
        override suspend fun unnote(undo: String): Map<String, Any?>? = call("unnote $undo") { unnote.invoke(undo) }

        fun took(): String = asked.joinToString(", ").also { asked.clear() }
    }

    /**
     * The same house, as it is asked in another app: its actions go on a thread of their own, as a [OneCall], as they do through
     * the door to another app. The first one comes back only when it is [let] go.
     */
    private class Far(private val near: Source) : Door by near {
        private val thread = Executors.newSingleThreadExecutor { Thread(it, "far").apply { isDaemon = true } }.asCoroutineDispatcher()
        private val acting = OneCall()
        private val held = CountDownLatch(1)

        /** What was done there, by its ids. */
        val done: MutableList<String> = Collections.synchronizedList(ArrayList())

        override val busy get() = acting.busy

        override suspend fun act(id: String, verb: Verb, level: Int?) = acting.make(mapOf("result" to "busy")) {
            withContext(thread) {
                done += id
                if (done.size == 1) held.await()
                near.answer("done", "on")
            }
        }

        override suspend fun note(list: String, title: String, text: String) = acting.make(mapOf("result" to "busy")) {
            withContext(thread) {
                done += list
                if (done.size == 1) held.await()
                mapOf("result" to "done", "undo" to "u1")
            }
        }

        fun let() = held.countDown()

        fun close() {
            let()
            thread.close()
        }
    }

    private class Trial(val time: Hand, val source: Source, val house: House, val scope: CoroutineScope) {
        val now get() = house.now.value
        fun lamp() = now.thing("lamp")
        fun after(id: String) = now.after[id]?.first
        suspend fun settle() = time.settle()
        fun touch(id: String, kind: ThingKind = ThingKind.Light, verb: Verb = Verb.On, level: Int? = null) = house.touch(id, kind, verb, level)
        fun lights(verb: Verb = Verb.On, level: Int? = null, room: String = "kitchen") = house.touchLights(room, verb, level)
    }

    private fun test(open: Boolean = true, what: suspend Trial.() -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        val time = Hand()
        val house = House(scope, time)
        val source = Source(time)
        try {
            if (open) house.open(source)
            Trial(time, source, house, scope).what()
            assertTrue("two calls of a sort at once", source.most <= 1)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `nothing is asked before somebody types, and then once`() = test {
        time.go(20 * MINUTE)
        assertEquals("", source.took())
        assertEquals(6, house.things()!!.by.size)
        assertEquals("hello, list", source.took())
        repeat(5) { assertNotNull(house.things()) }
        time.go(9 * MINUTE)
        house.things()
        assertEquals("a list younger than ten minutes", "", source.took())
        time.go(2 * MINUTE)
        house.things()
        settle()
        assertEquals("the same list", "hello", source.took())
        time.go(9 * MINUTE)
        house.things()
        source.stamp++
        time.go(2 * MINUTE)
        house.things()
        settle()
        assertEquals("hello, list", source.took())
    }

    @Test
    fun `the list is gone ten minutes after the last search that used it`() = test {
        house.things()
        time.go(9 * MINUTE)
        assertNotNull(now.things)
        house.things()
        time.go(10 * MINUTE - 1)
        assertNotNull(now.things)
        time.go(1)
        assertNull(now.things)
        // Also after a night in which nothing went on, and nobody could throw it away.
        house.things()
        source.took()
        time.sleep(8 * 60 * MINUTE)
        house.things()
        assertEquals("hello, list", source.took())
    }

    @Test
    fun `a source that does not answer is said to, and what comes late is used`() = test {
        val answer = CompletableDeferred<Unit>()
        source.before["hello"] = { answer.await() }
        val rows = scope.async { house.things() }
        time.go(5 * SECOND - 1)
        assertEquals(Said.Nothing, now.said)
        time.go(1)
        assertEquals(Said.Silent, now.said)
        assertTrue(rows.isActive)
        // Another letter asks nothing else of who has not answered yet.
        val more = scope.async { house.things() }
        time.go(MINUTE)
        assertEquals("hello", source.took())
        answer.complete(Unit)
        settle()
        assertEquals("list", source.took())
        assertEquals(Said.Ready, now.said)
        assertEquals(listOf(6, 6), listOf(rows, more).map { it.await()!!.by.size })
    }

    @Test
    fun `after a failure a source is left alone, longer each time`() = test {
        source.before["hello"] = { error("fallen") }
        suspend fun tried(): Boolean {
            house.things()
            settle()
            return source.took() != ""
        }
        assertTrue(tried())
        assertEquals(Said.Silent, now.said)
        for (wait in listOf(30 * SECOND, 5 * MINUTE, 60 * MINUTE, 60 * MINUTE)) {
            time.go(wait - 1)
            assertFalse("$wait", tried())
            time.go(1)
            assertTrue("$wait", tried())
        }
        // Until it answers: then it is as if it always had.
        source.before.clear()
        time.go(60 * MINUTE)
        assertTrue(tried())
        assertEquals(Said.Ready, now.said)
        assertNotNull(now.things)
    }

    @Test
    fun `whatever a source does instead of answering, nothing falls`() {
        val falls = listOf<suspend () -> Unit>({ throw IllegalStateException() }, { throw OutOfMemoryError() }, { throw NoSuchElementException() }, { throw StackOverflowError() })
        for (call in listOf("hello", "list", "refresh", "act")) for (fall in falls) test {
            if (call != "hello" && call != "list") house.things()
            source.before[call] = fall
            house.things()
            touch("lamp")
            settle()
            if (call == "act") assertEquals(Outcome.Silent, after("lamp"))
            assertEquals(call, if (call == "refresh") Said.Ready else Said.Silent, now.said)
            scope.launch { house.watch { listOf("lamp") } }
            time.go(MINUTE)
            assertEquals(call, if (call == "act") Said.Ready else Said.Silent, now.said)
        }
    }

    @Test
    fun `a source that is not allowed yet, or not ready, gives nothing, and what it had given is gone`() {
        for ((state, said) in listOf("off" to Said.Off, "not_set_up" to Said.NotSetUp, "whatever" to Said.NotSetUp)) test {
            house.things()
            source.state = state
            time.go(11 * MINUTE)
            assertNull(house.things())
            assertEquals(said, now.said)
            // It is allowed there, and somebody comes back.
            source.state = "ready"
            source.took()
            assertEquals(Said.Ready, house.knock())
            settle()
            assertEquals("hello, list", source.took())
            assertNotNull(now.things)
        }
    }

    @Test
    fun `a source that does not know this myGlass gives nothing at all`() = test {
        house.things()
        source.before["act"] = { throw SecurityException() }
        touch("lamp")
        settle()
        assertEquals(Said.Refuses, now.said)
        assertNull(now.things)
        source.before["hello"] = { throw SecurityException() }
        time.go(10 * MINUTE)
        assertNull(house.things())
        assertEquals(Said.Refuses, now.said)
        assertEquals("it is only asked whether it still doesn't", "hello, list, act lamp on, hello", source.took())
    }

    @Test
    fun `an empty source is asked to look, once`() = test {
        source.empty = true
        source.before["refresh"] = { source.empty = false }
        assertEquals(6, house.things()!!.by.size)
        assertEquals("hello, refresh, hello, list", source.took())
        // One that has nothing at all is not asked again at every letter, nor in the next search.
        house.open(null)
        source.before.clear()
        source.empty = true
        house.open(source)
        repeat(5) { assertEquals(0, house.things()!!.by.size) }
        time.go(5 * MINUTE)
        house.things()
        settle()
        assertEquals("hello, refresh, hello, list", source.took())
    }

    @Test
    fun `when an empty source could not look it is asked again, with the same waits`() = test {
        source.empty = true
        source.result = "no_network"
        house.things()
        settle()
        assertEquals("hello, refresh, hello, list", source.took())
        for (wait in listOf(30 * SECOND, 5 * MINUTE)) {
            time.go(wait - 1)
            house.things()
            settle()
            assertEquals("", source.took())
            time.go(1)
            house.things()
            settle()
            assertEquals("hello, refresh, hello", source.took())
        }
        source.before["refresh"] = { source.empty = false; source.result = "ok"; source.stamp++ }
        time.go(60 * MINUTE)
        house.things()
        settle()
        assertEquals(6, now.things!!.by.size)
    }

    @Test
    fun `who looks while an empty source does too has what it finds, and nobody waits for it`() = test {
        source.empty = true
        source.result = "no_network"
        assertEquals(0, house.things()!!.by.size)
        source.took()
        time.go(MINUTE)
        val seen = CompletableDeferred<Unit>()
        source.before["refresh"] = {
            seen.await()
            source.empty = false
            source.result = "ok"
            source.stamp++
        }
        val sent = CompletableDeferred<Unit>()
        source.before["list"] = { sent.await() }
        assertFalse(house.there)
        val found = scope.async { house.things() }
        settle()
        seen.complete(Unit)
        settle()
        assertEquals("hello, refresh, hello, list", source.took())
        // Another letter, when it has looked and what it has found is still on its way.
        assertFalse(house.there)
        val next = scope.async { house.things() }
        settle()
        assertFalse(found.isCompleted || next.isCompleted)
        sent.complete(Unit)
        settle()
        assertEquals(listOf(6, 6), listOf(found, next).map { it.await()!!.by.size })
        assertEquals("", source.took())
        assertTrue(house.there)
    }

    @Test
    fun `old states on the screen are brought up to date where they are, no more than every half a minute`() = test {
        house.things()
        source.took()
        var shown = listOf("lamp", "gate")
        val watch = scope.launch { house.watch { shown } }
        time.go(29 * SECOND)
        assertEquals("", source.took())
        source.before["refresh"] = { source.lamp = "on"; source.stamp++ }
        time.go(1 * SECOND)
        assertEquals("refresh, hello, list", source.took())
        assertEquals(How.On, lamp()!!.how)
        assertEquals(Verb.Off, lamp()!!.verb)
        repeat(4) {
            time.go(30 * SECOND)
            assertEquals("refresh, hello, list", source.took())
        }
        source.before.clear()
        time.go(30 * SECOND)
        assertEquals("the same list is not read again", "refresh, hello", source.took())
        // Scrolled away, and back; and then the search is closed.
        shown = emptyList()
        time.go(5 * MINUTE)
        assertEquals("nobody sees them", "", source.took())
        shown = listOf("gate")
        time.go(1 * SECOND)
        assertEquals("refresh, hello", source.took())
        watch.cancel()
        time.go(5 * MINUTE)
        assertEquals("", source.took())
    }

    @Test
    fun `without a state on the screen nothing is brought up to date`() = test {
        house.things()
        source.took()
        val watch = scope.launch { house.watch { listOf("scene") } }
        val none = scope.launch { house.watch { emptyList() } }
        time.go(9 * MINUTE)
        assertEquals("", source.took())
        watch.cancel()
        none.cancel()
    }

    @Test
    fun `a refresh that fails says why, and is tried again later each time`() = test {
        house.things()
        source.took()
        source.result = "no_network"
        scope.launch { house.watch { listOf("lamp") } }
        time.go(30 * SECOND)
        assertEquals("refresh", source.took())
        assertEquals(Outcome.NoNetwork, now.stale)
        assertNotNull("what was there stays", lamp())
        for (wait in listOf(30 * SECOND, 5 * MINUTE, 60 * MINUTE)) {
            time.go(wait - 1 * SECOND)
            assertEquals("", source.took())
            time.go(1 * SECOND)
            assertEquals("refresh", source.took())
        }
        // Something was done in the house: it is there again, and there is no hour to wait.
        touch("fan", ThingKind.Fan)
        time.go(30 * SECOND)
        assertTrue(source.took().startsWith("act fan on"))
        source.result = "ok"
        time.go(30 * SECOND)
        assertTrue(source.took().startsWith("refresh, hello"))
        assertNull(now.stale)
    }

    @Test
    fun `a refresh that takes too long is no answer, and there is no other until it is over`() = test {
        house.things()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["refresh"] = { answer.await() }
        scope.launch { house.watch { listOf("lamp") } }
        time.go(38 * SECOND - 1)
        assertNull(now.stale)
        time.go(1)
        assertEquals(Outcome.Silent, now.stale)
        assertEquals(Said.Silent, now.said)
        time.go(30 * MINUTE)
        assertEquals("refresh", source.took())
        // Something can be done all the same.
        touch("lamp")
        settle()
        assertEquals("act lamp on", source.took())
        assertEquals(How.On, lamp()!!.how)
        source.stamp++
        answer.complete(Unit)
        settle()
        assertEquals("hello, list", source.took())
        assertNull(now.stale)
    }

    @Test
    fun `a touch does what was written, and the row says what happens`() = test {
        house.things()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("lamp")
        assertEquals(mapOf("lamp" to Verb.On), now.doing)
        touch("lamp", verb = Verb.Off)
        touch("lamp")
        settle()
        assertEquals("one that is being done is not asked again", "act lamp on", source.took())
        assertEquals(How.Off, lamp()!!.how)
        answer.complete(Unit)
        settle()
        assertEquals(emptyMap<String, Verb>(), now.doing)
        assertEquals(Outcome.Done, after("lamp"))
        assertEquals(listOf(How.On, Verb.Off), listOf(lamp()!!.how, lamp()!!.verb))
        assertEquals("", source.took())
    }

    @Test
    fun `nothing is asked of what has no button, or is something else by now`() = test {
        house.things()
        source.took()
        for (verb in Verb.entries) for (kind in ThingKind.entries) touch("gate", kind, verb)
        touch("nobody")
        touch("lamp", ThingKind.Switch)
        touch("lamp", ThingKind.Light, Verb.Open)
        settle()
        assertEquals("", source.took())
        assertEquals(emptyMap<String, Verb>(), now.doing)
        // It was a lamp when it was touched, and while another is done it turns out to be a gate.
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("fan", ThingKind.Fan)
        touch("lamp")
        source.kind = ThingKind.Gate
        source.stamp++
        time.go(10)
        assertEquals("act fan on", source.took())
        scope.launch { house.knock() }
        settle()
        assertEquals(ThingKind.Gate, lamp()!!.kind)
        answer.complete(Unit)
        settle()
        assertEquals("hello, list", source.took())
        assertEquals(Outcome.Changed, after("lamp"))
    }

    @Test
    fun `three touches wait, the fourth is told to, and all are done one at a time`() = test {
        house.things()
        source.took()
        val answers = List(4) { CompletableDeferred<Unit>() }
        var next = 0
        source.before["act"] = { answers[next++].await() }
        touch("lamp")
        touch("plug", ThingKind.Switch)
        touch("blind", ThingKind.Blind, Verb.Open)
        touch("scene", ThingKind.Scene, Verb.Run)
        touch("fan", ThingKind.Fan)
        settle()
        assertEquals("act lamp on", source.took())
        assertEquals(setOf("lamp", "plug", "blind", "scene"), now.doing.keys)
        assertEquals(Outcome.Busy, after("fan"))
        answers[0].complete(Unit)
        settle()
        assertEquals("act plug on", source.took())
        assertNull("there is room again", after("fan"))
        for (one in answers) one.complete(Unit)
        settle()
        assertEquals("act blind open, act scene run", source.took())
        assertEquals(emptyMap<String, Verb>(), now.doing)
    }

    @Test
    fun `an action that is not answered in time takes those that wait with it, and nothing is asked until it is over`() = test {
        house.things()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("lamp")
        touch("fan", ThingKind.Fan)
        time.go(12 * SECOND - 1)
        assertEquals(setOf("lamp", "fan"), now.doing.keys)
        time.go(1)
        assertEquals(emptyMap<String, Verb>(), now.doing)
        assertEquals(listOf(Outcome.Silent, Outcome.Silent), listOf("lamp", "fan").map { after(it) })
        assertEquals(Said.Silent, now.said)
        touch("plug", ThingKind.Switch)
        time.go(MINUTE)
        assertEquals(Outcome.Silent, after("plug"))
        assertEquals("act lamp on", source.took())
        answer.complete(Unit)
        settle()
        assertEquals("what comes so late is not what the row says", How.Off, lamp()!!.how)
        touch("lamp")
        settle()
        assertEquals("act lamp on", source.took())
        assertEquals(How.On, lamp()!!.how)
    }

    @Test
    fun `while a call is out there the next one is busy at once, and is not made after it either`() = runBlocking {
        val calls = OneCall()
        val thread = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }.asCoroutineDispatcher()
        val held = CountDownLatch(1)
        val made: MutableList<Int> = Collections.synchronizedList(ArrayList())
        fun make(number: Int) = async {
            calls.make(0) {
                withContext(thread) {
                    made += number
                    if (number == 1) held.await()
                    number
                }
            }
        }
        try {
            val first = make(1)
            until { made.isNotEmpty() }
            assertTrue(calls.busy)
            assertEquals(0, make(2).await())
            // Nobody waits for it any more: it is out there all the same, until it has come back.
            first.cancel()
            repeat(40) { yield() }
            assertTrue(calls.busy)
            assertEquals(0, make(3).await())
            held.countDown()
            until { !calls.busy }
            assertEquals(listOf(1), made)
            assertEquals(4, make(4).await())
            assertEquals(listOf(1, 4), made)
            assertFalse(calls.busy)
        } finally {
            held.countDown()
            thread.close()
        }
    }

    @Test
    fun `an action that is still out there is the only one, also once the house is turned off and on, and none goes off after it`() = test {
        val far = Far(source)
        try {
            house.open(far)
            house.things()
            touch("lamp")
            until { far.done.size == 1 }
            time.go(12 * SECOND)
            assertEquals(Outcome.Silent, after("lamp"))
            // Somebody turns the house off and on again, and touches the lamp once more.
            house.open(null)
            house.open(far)
            house.things()
            touch("lamp")
            settle()
            assertEquals("it is said at once", Outcome.Busy, after("lamp"))
            assertEquals(emptyMap<String, Verb>(), now.doing)
            // Hours later the first one comes back, and nothing goes off after it.
            time.sleep(3 * 60 * MINUTE)
            far.let()
            until { !far.busy }
            time.go(MINUTE)
            assertEquals(listOf("lamp"), far.done)
            // From then on an action goes as always, once there are rows to touch: after all that time they had been forgotten.
            house.things()
            touch("lamp")
            until { after("lamp") == Outcome.Done }
            assertEquals(listOf("lamp", "lamp"), far.done)
        } finally {
            far.close()
        }
    }

    @Test
    fun `a touch of long ago does nothing any more`() = test {
        house.things()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("lamp")
        touch("fan", ThingKind.Fan)
        settle()
        // Android stopped myGlass with these two under way, and the phone was left on a table.
        time.sleep(3 * 60 * MINUTE)
        answer.complete(Unit)
        settle()
        assertEquals("act lamp on", source.took())
        assertEquals(Outcome.Unknown, after("fan"))
    }

    @Test
    fun `every result of an action is told, and none is done but that one`() {
        for (one in Outcome.entries.filter { it.code != null && it !in setOf(Outcome.Off, Outcome.NotSetUp, Outcome.Changed) }) test {
            house.things()
            source.took()
            source.act = { _, _ -> source.answer(one.code!!, "on") }
            touch("lamp")
            settle()
            assertEquals(one, after("lamp"))
            assertEquals("the state is what the source says, whatever came of it", How.On, lamp()!!.how)
            assertEquals("act lamp on", source.took())
            house.rest()
            assertNull("the next search has nothing to say of it", after("lamp"))
        }
        test {
            house.things()
            source.act = { _, _ -> emptyMap() }
            touch("lamp")
            settle()
            assertEquals(Outcome.Silent, after("lamp"))
            source.act = { _, _ -> mapOf("result" to "exploded") }
            touch("lamp")
            settle()
            assertEquals(Outcome.Unknown, after("lamp"))
            assertEquals(How.Off, lamp()!!.how)
        }
    }

    @Test
    fun `what is no longer what the list said is read again`() = test {
        house.things()
        source.took()
        source.act = { _, _ -> source.kind = ThingKind.Switch; mapOf("result" to "changed") }
        touch("lamp")
        settle()
        assertEquals("whatever its number is", "act lamp on, hello, list", source.took())
        assertEquals(ThingKind.Switch, lamp()!!.kind)
        assertEquals(Outcome.Changed, after("lamp"))
    }

    @Test
    fun `an action that finds the source turned off leaves nothing of it`() {
        for ((result, said) in listOf("off" to Said.Off, "not_set_up" to Said.NotSetUp)) test {
            house.things()
            val answer = CompletableDeferred<Unit>()
            source.act = { _, _ -> answer.await(); mapOf("result" to result) }
            touch("lamp")
            touch("fan", ThingKind.Fan)
            settle()
            answer.complete(Unit)
            settle()
            assertEquals(said, now.said)
            assertNull(now.things)
            assertEquals(emptyMap<String, Verb>(), now.doing)
            assertEquals("hello, list, act lamp on", source.took())
        }
    }

    @Test
    fun `how an action ended stays long enough to be read, and then goes with the next refresh`() = test {
        house.things()
        source.act = { _, _ -> mapOf("result" to "sent") }
        time.go(28 * SECOND)
        scope.launch { house.watch { listOf("lamp") } }
        touch("lamp")
        time.go(2 * SECOND)
        assertTrue("refresh" in source.took())
        assertEquals(Outcome.Sent, after("lamp"))
        time.go(30 * SECOND)
        assertNull(after("lamp"))
    }

    @Test
    fun `what was done is not undone by a list that was read before`() = test {
        house.things()
        val old = Things(source.all())
        time.go(10 * SECOND)
        val list = CompletableDeferred<Unit>()
        val slow = object : Door by source {
            override suspend fun things(): Things? = list.await().let { old }
        }
        house.open(slow)
        val rows = scope.async { house.things() }
        settle()
        list.complete(Unit)
        rows.await()
        touch("lamp")
        settle()
        assertEquals(How.On, lamp()!!.how)
        // The list is read again, and is still the one from before.
        house.knock()
        settle()
        assertEquals("a new list, from nothing", How.Off, lamp()!!.how)
        touch("lamp")
        settle()
        source.stamp++
        time.go(10 * MINUTE)
        house.things()
        settle()
        assertEquals(How.Off, lamp()!!.how)
    }

    @Test
    fun `the results wait only for a list that is here, and it is known whether it is`() = test {
        assertFalse(house.there)
        house.things()
        assertTrue(house.there)
        time.go(9 * MINUTE)
        assertTrue(house.there)
        // Nobody could throw it away while the phone slept, and it is not there all the same.
        time.sleep(8 * 60 * MINUTE)
        assertFalse(house.there)
        house.open(null)
        assertFalse(house.there)
    }

    @Test
    fun `one that was turned off over there is asked again, no more than every half a minute`() = test {
        source.state = "off"
        for (search in 1..3) {
            assertNull(house.things())
            assertNull(house.things())
            assertEquals("the $search. search", "hello", source.took())
            time.go(30 * SECOND - 1)
            assertNull(house.things())
            assertEquals("", source.took())
            time.go(1)
        }
        source.state = "ready"
        assertNotNull(house.things())
        assertEquals("hello, list", source.took())
    }

    @Test
    fun `the list that comes with the word that it may look is as any other`() = test {
        assertEquals(Said.Ready, house.knock())
        settle()
        assertEquals("hello, list", source.took())
        assertTrue(house.there)
        time.go(10 * MINUTE)
        assertNull(now.things)
    }

    @Test
    fun `what comes when nobody has looked for ten minutes does not stay`() = test {
        // For rows that are still on the screen when the app that has them is another one.
        house.things()
        val rows = scope.launch { house.watch { listOf("lamp") } }
        settle()
        val other = Source(time)
        house.open(other)
        time.go(SECOND)
        assertEquals("hello, list", other.took())
        rows.cancel()
        time.go(10 * MINUTE)
        assertNull(now.things)
        // And from a source that takes longer than that to say what it has.
        val sent = CompletableDeferred<Unit>()
        other.before["list"] = { sent.await() }
        house.begin()
        time.go(11 * MINUTE)
        assertEquals("hello, list", other.took())
        sent.complete(Unit)
        settle()
        assertNull(now.things)
        assertFalse(now.reading)
        // Who looks then has it, as at the first time.
        assertEquals(6, house.things()!!.by.size)
        assertEquals("hello, list", other.took())
    }

    @Test
    fun `there is an answer for who asks whether it may look, even when there is nobody to ask`() = test(open = false) {
        assertEquals(Said.Nothing, house.knock())
        // Nor is anybody left waiting when it is turned off meanwhile.
        val never = CompletableDeferred<Unit>()
        source.before["hello"] = { never.await() }
        house.open(source)
        val said = scope.async { house.knock() }
        settle()
        house.open(null)
        settle()
        assertTrue(said.isCompleted)
        assertEquals(Said.Nothing, said.await())
    }

    @Test
    fun `who looks before there is a source to ask has its list as soon as there is`() = test(open = false) {
        // The search hears that the house is on while what allowed it is still being written, and its source comes only after that.
        val found = scope.async { house.things() }
        time.go(MINUTE)
        assertFalse(found.isCompleted)
        assertEquals("", source.took())
        house.open(source)
        settle()
        assertEquals("hello, list", source.took())
        assertEquals(6, found.await()!!.by.size)
    }

    @Test
    fun `turned off, nothing stays, and nothing that comes later is kept`() = test {
        house.things()
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        source.before["refresh"] = { answer.await() }
        val watch = scope.launch { house.watch { listOf("lamp") } }
        time.go(30 * SECOND)
        touch("lamp")
        touch("fan", ThingKind.Fan)
        settle()
        source.took()
        house.open(null)
        assertNull(now.things)
        assertEquals(emptyMap<String, Verb>(), now.doing)
        answer.complete(Unit)
        time.go(MINUTE)
        assertEquals("", source.took())
        assertNull(now.things)
        assertEquals(Said.Nothing, now.said)
        val list = scope.async { house.things() }
        touch("lamp")
        time.go(MINUTE)
        assertEquals("", source.took())
        assertFalse(list.isCompleted)
        watch.cancel()
    }

    @Test
    fun `whatever happens, a house is asked only what somebody wanted, and no more often than it may`() {
        for (seed in 1..150) test {
            val random = Random(seed)
            // What was touched, when, and what was sent.
            val touched = ArrayList<Triple<String, Verb, Long>>()
            val refreshed = ArrayList<Long>()
            var watch: Job? = null
            source.act = { id, verb ->
                val mine = touched.firstOrNull { it.first == id && it.second == verb && time.now - it.third < 40 * SECOND }
                assertNotNull("seed $seed: $id ${verb.code}", mine)
                touched.remove(mine)
                val kind = now.thing(id)?.kind
                assertTrue("seed $seed", kind != ThingKind.Gate)
                time.pause(listOf(0L, SECOND, 9 * SECOND, 20 * SECOND).random(random))
                if (random.nextInt(8) == 0) error("fallen")
                source.answer(Outcome.entries.mapNotNull { it.code }.random(random), "on")
            }
            source.before["refresh"] = {
                refreshed.lastOrNull()?.let { assertTrue("seed $seed: ${time.now - it}", time.now - it >= 30 * SECOND || source.empty) }
                refreshed += time.now
                time.pause(listOf(0L, SECOND, 7 * SECOND, 40 * SECOND).random(random))
                source.result = listOf("ok", "ok", "no_network", "busy", "nonsense").random(random)
            }
            source.before["hello"] = { time.pause(listOf(0L, 0L, SECOND, 9 * SECOND).random(random)) }
            source.before["list"] = { if (random.nextInt(6) == 0) error("fallen") }
            repeat(60) {
                when (random.nextInt(9)) {
                    0 -> scope.launch { house.things() }
                    1 -> { watch?.cancel(); watch = scope.launch { house.watch { listOf("lamp", "gate") } } }
                    2 -> watch?.cancel()
                    3, 4, 5 -> {
                        val id = listOf("lamp", "plug", "blind", "fan", "gate", "scene").random(random)
                        val thing = now.thing(id)
                        val verb = thing?.verb ?: Verb.entries.random(random)
                        if (thing != null && thing.verb != null) touched += Triple(id, verb, time.now)
                        touch(id, thing?.kind ?: ThingKind.Gate, verb)
                    }
                    6 -> { source.stamp++; source.kind = listOf(ThingKind.Light, ThingKind.Light, ThingKind.Gate).random(random) }
                    7 -> source.state = listOf("ready", "ready", "ready", "off").random(random)
                    else -> if (random.nextInt(10) == 0) { house.open(null); touched.clear(); house.open(source) }
                }
                time.go(listOf(0L, 300L, 4 * SECOND, 31 * SECOND, 3 * MINUTE).random(random))
                if (now.said.gives.not()) assertNull("seed $seed", now.things)
            }
            watch?.cancel()
            // Then nobody looks any more, and nothing of it stays, whatever was still to come.
            time.go(11 * MINUTE)
            assertNull("seed $seed", now.things)
            // When the source is well who looks next has all of it, whatever there was before.
            source.before.clear()
            source.state = "ready"
            source.result = "ok"
            house.hurry()
            assertEquals("seed $seed", 6, house.things()?.by?.size)
        }
    }

    @Test
    fun `a bar asks for its level once, and the row says it until the source has answered`() = test {
        source.dim = 40
        house.things()
        source.took()
        assertEquals(0, lamp()!!.level)
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("lamp", verb = Verb.Level, level = 70)
        assertEquals(mapOf("lamp" to Verb.Level), now.doing)
        assertEquals(mapOf("lamp" to 70), now.levels)
        // Neither another level nor the button while that is being done.
        touch("lamp", verb = Verb.Level, level = 20)
        touch("lamp")
        settle()
        assertEquals("act lamp level 70", source.took())
        answer.complete(Unit)
        settle()
        assertEquals(emptyMap<String, Int>(), now.levels)
        assertEquals(Outcome.Done, after("lamp"))
        assertEquals(listOf(How.On, Verb.Off, 70), listOf(lamp()!!.how, lamp()!!.verb, lamp()!!.level))
        // Down to nothing, it is off.
        touch("lamp", verb = Verb.Level, level = 0)
        settle()
        assertEquals("act lamp level 0", source.took())
        assertEquals(listOf(How.Off, Verb.On, 0), listOf(lamp()!!.how, lamp()!!.verb, lamp()!!.level))
        // One that fails leaves nothing of it.
        source.act = { _, _ -> mapOf("result" to "unavailable") }
        touch("lamp", verb = Verb.Level, level = 50)
        settle()
        assertEquals(Outcome.Unavailable, after("lamp"))
        assertEquals(emptyMap<String, Int>(), now.levels)
        assertEquals(0, lamp()!!.level)
    }

    @Test
    fun `a level is asked only of what has a bar now, and only from none to all`() = test {
        house.things()
        source.took()
        // This lamp does not say how bright it is: it has no bar.
        touch("lamp", verb = Verb.Level, level = 50)
        settle()
        assertEquals("", source.took())
        source.dim = 40
        house.knock()
        settle()
        source.took()
        for (level in listOf(-1, 101, null)) touch("lamp", verb = Verb.Level, level = level)
        // Nothing else has a bar, and a level goes with no other verb.
        touch("fan", ThingKind.Fan, Verb.Level, 50)
        touch("plug", ThingKind.Switch, Verb.Level, 50)
        touch("lamp", verb = Verb.On, level = 50)
        touch("lamp", ThingKind.Switch, Verb.Level, 50)
        settle()
        assertEquals("", source.took())
        assertEquals(emptyMap<String, Verb>(), now.doing)
        touch("lamp", verb = Verb.Level, level = 100)
        settle()
        assertEquals("act lamp level 100", source.took())
    }

    @Test
    fun `the lights of a room are one action, and then the list is read again`() = test {
        source.spot = true
        source.dim = 40
        house.things()
        source.took()
        assertEquals(listOf("lamp", "spot"), now.lights("kitchen").map { it.id })
        val answer = CompletableDeferred<Unit>()
        source.before["lights"] = { answer.await() }
        lights()
        assertEquals(mapOf("lamp" to Verb.On, "spot" to Verb.On), now.doing)
        // Neither the room again nor one of its lights until that is over.
        lights(Verb.Off)
        touch("lamp", verb = Verb.Off)
        touch("lamp", verb = Verb.Level, level = 10)
        settle()
        assertEquals("lights kitchen on", source.took())
        answer.complete(Unit)
        settle()
        assertEquals("hello, list", source.took())
        assertEquals(emptyMap<String, Verb>(), now.doing)
        assertEquals(listOf(Outcome.Done, Outcome.Done), listOf(after("lamp"), after("spot")))
        assertEquals(listOf(How.On, How.On), now.lights("kitchen").map { it.how })
        assertEquals("how bright it came on, the list says", 40, lamp()!!.level)
        // To a level the lamp dims, and the spot, which does not, goes on or off. Meanwhile the bar says that level.
        val level = CompletableDeferred<Unit>()
        source.before["lights"] = { level.await() }
        lights(Verb.Level, 30)
        assertEquals(mapOf("lamp" to 30, "spot" to 30), now.levels)
        level.complete(Unit)
        settle()
        assertEquals("lights kitchen level 30, hello, list", source.took())
        assertEquals(30, lamp()!!.level)
        assertEquals(emptyMap<String, Int>(), now.levels)
        lights(Verb.Level, 0)
        settle()
        assertEquals(listOf(How.Off, How.Off), now.lights("kitchen").map { it.how })
        assertEquals(0, lamp()!!.level)
        // While one of its lights is being done, the room waits for it.
        source.before["act"] = { CompletableDeferred<Unit>().await() }
        source.took()
        touch("lamp")
        lights()
        settle()
        assertEquals("act lamp on", source.took())
    }

    @Test
    fun `while the source has not answered, each light of the room says what is being done, and then how it ended`() = test {
        source.spot = true
        house.things()
        source.took()
        // The lights are as they were, before the list says otherwise; and what the source did not do is not read again.
        source.lights = { _, _ -> mapOf("result" to "not_allowed") }
        lights()
        settle()
        assertEquals("lights kitchen on", source.took())
        assertEquals(listOf(Outcome.NotAllowed, Outcome.NotAllowed), listOf(after("lamp"), after("spot")))
        assertEquals(listOf(How.Off, How.Off), now.lights("kitchen").map { it.how })
        // Sent: nobody has seen them change, and the list says how they are.
        source.lights = { _, _ -> mapOf("result" to "sent", "at" to time.day) }
        lights()
        settle()
        assertEquals("lights kitchen on, hello, list", source.took())
        assertEquals(Outcome.Sent, after("spot"))
        assertEquals(How.Off, lamp()!!.how)
        // Done, but without the time: nothing is known of them but that.
        source.lights = { _, _ -> mapOf("result" to "done") }
        lights()
        settle()
        assertEquals(How.Off, now.thing("spot")!!.how)
    }

    @Test
    fun `the lights of a room are asked only where there are some to command, and a level only where one has a bar`() = test {
        house.things()
        source.took()
        // The lamp does not dim; there is no light in the hall; a light has no other verbs than these.
        lights(Verb.Level, 50)
        lights(room = "hall")
        for (verb in Verb.entries - Verb.On - Verb.Off - Verb.Level) lights(verb)
        lights(Verb.On, 50)
        settle()
        assertEquals("", source.took())
        // A lamp that myGlass may not command is not one of them, and then the room has none.
        source.allowed = false
        house.knock()
        settle()
        source.took()
        assertEquals(emptyList<String>(), now.lights("kitchen").map { it.id })
        lights()
        settle()
        assertEquals("", source.took())
        // A room that has lost them meanwhile has changed.
        source.allowed = true
        house.knock()
        settle()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["act"] = { answer.await() }
        touch("fan", ThingKind.Fan)
        lights()
        source.allowed = false
        source.stamp++
        house.knock()
        answer.complete(Unit)
        settle()
        assertEquals(Outcome.Changed, after("lamp"))
        assertFalse(source.took().contains("lights"))
    }

    @Test
    fun `it is known whether the source says where the people are`() = test {
        house.things()
        assertFalse(now.where)
        source.where = true
        source.stamp++
        house.knock()
        assertTrue(now.where)
    }

    private val shopping = HomeList("todo.shopping", "Shopping")

    /** What [house] tells of a note, or of taking one back: each time that it tells something. */
    private class Heard {
        val all = ArrayList<Noted>()
        val tell: (Noted) -> Unit = { all += it }
    }

    @Test
    fun `a note goes once, after a hello, to the list that it names, and how that ended is told once`() = test {
        source.notes = "on"
        var said: Triple<String, String, String>? = null
        source.note = { list, title, text -> said = Triple(list, title, text); mapOf("result" to "done", "undo" to "u1") }
        val heard = Heard()
        house.note(shopping, "milk and bread", heard.tell)
        settle()
        assertEquals("hello, note todo.shopping", source.took())
        assertEquals(Triple("todo.shopping", "Shopping", "milk and bread"), said)
        assertEquals(listOf(Noted(Outcome.Done, "u1")), heard.all)
        assertEquals(Notes.On, now.notes)
        // Once the source has said that it writes them, that is known.
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals("note todo.shopping", source.took())
        house.unnote("u1", heard.tell)
        settle()
        assertEquals("unnote u1", source.took())
        assertEquals(Noted(Outcome.Done), heard.all.last())
        // How the house is was not asked for by any of that.
        assertNull(now.things)
    }

    @Test
    fun `a note that the source does not allow any more has notes off there, until a hello says otherwise`() = test {
        source.notes = "on"
        source.note = { _, _, _ -> mapOf("result" to "not_allowed") }
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals("hello, note todo.shopping", source.took())
        assertEquals(listOf(Noted(Outcome.NotAllowed)), heard.all)
        assertEquals(Notes.Off, now.notes)
        // Who comes back from there may have allowed them again.
        house.greet()
        settle()
        assertEquals("hello", source.took())
        assertEquals(Notes.On, now.notes)
    }

    @Test
    fun `a note goes nowhere where the hello of its touch says that notes are off there`() = test {
        source.notes = "off"
        var sent = false
        source.note = { _, _, _ -> sent = true; mapOf("result" to "not_allowed") }
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals("hello", source.took())
        assertFalse("the text went to the source", sent)
        assertEquals(listOf(Noted(Outcome.NotAllowed)), heard.all)
        assertEquals(Notes.Off, now.notes)
    }

    @Test
    fun `a source from before notes is never sent one, nor asked for its lists`() = test {
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals("hello", source.took())
        assertEquals(listOf(Noted(Outcome.NotAllowed)), heard.all)
        assertEquals(Notes.None, now.notes)
        assertEquals(Outcome.Unknown, house.lists().outcome)
        assertEquals("hello", source.took())
    }

    @Test
    fun `a note does not go where the hello before it went wrong, nor without a source`() = test(open = false) {
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals(listOf(Noted(Outcome.Unavailable)), heard.all)
        house.open(source)
        source.notes = "on"
        source.state = "off"
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals("hello", source.took())
        assertEquals(Noted(Outcome.Off), heard.all.last())
        assertEquals(Said.Off, now.said)
        val answer = CompletableDeferred<Unit>()
        source.state = "ready"
        source.before["hello"] = { answer.await() }
        house.open(null)
        house.open(source)
        house.note(shopping, "milk", heard.tell)
        time.go(5 * SECOND)
        assertEquals("a hello that did not come in time sends nothing", Noted(Outcome.Unavailable), heard.all.last())
        answer.complete(Unit)
        settle()
        assertEquals("hello", source.took())
        assertEquals(3, heard.all.size)
    }

    @Test
    fun `a note that is not answered in time may have gone, what it says later nobody hears, and meanwhile no other goes`() = test {
        source.notes = "on"
        house.lists()
        source.took()
        val answer = CompletableDeferred<Unit>()
        source.before["note"] = { answer.await() }
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        time.go(12 * SECOND - 1)
        assertEquals(emptyList<Noted>(), heard.all)
        time.go(1)
        assertEquals(listOf(Noted(Outcome.Silent)), heard.all)
        val again = Heard()
        house.note(shopping, "milk", again.tell)
        house.unnote("u1", again.tell)
        settle()
        assertEquals(listOf(Noted(Outcome.Busy), Noted(Outcome.Busy)), again.all)
        answer.complete(Unit)
        settle()
        assertEquals(listOf(Noted(Outcome.Silent)), heard.all)
        assertEquals("note todo.shopping", source.took())
        // After it, the next one goes.
        house.note(shopping, "bread", again.tell)
        settle()
        assertEquals(Noted(Outcome.Done, "u1"), again.all.last())
    }

    @Test
    fun `a note that is out there when the house is turned off and on again keeps the next one from going, however long it takes`() = test(open = false) {
        source.notes = "on"
        val far = Far(source)
        try {
            house.open(far)
            house.lists()
            val heard = Heard()
            house.note(shopping, "milk", heard.tell)
            until { far.done.size == 1 }
            house.open(null)
            assertEquals("turned off, it may have gone all the same", listOf(Noted(Outcome.Silent)), heard.all)
            house.open(far)
            house.note(shopping, "milk", heard.tell)
            settle()
            assertEquals(Noted(Outcome.Busy), heard.all.last())
            far.let()
            until { !far.busy }
            house.note(shopping, "bread", heard.tell)
            until { heard.all.size == 3 }
            assertEquals(Noted(Outcome.Done, "u1"), heard.all.last())
            assertEquals(listOf("todo.shopping", "todo.shopping"), far.done)
        } finally {
            far.close()
        }
    }

    @Test
    fun `a source that refuses this myGlass is said to, and one that throws or gives nothing may have written it`() = test {
        source.notes = "on"
        house.lists()
        val heard = Heard()
        for (answer in listOf<suspend () -> Map<String, Any?>?>({ throw IllegalStateException() }, { null }, { mapOf("result" to "whatever") }, { emptyMap() })) {
            source.note = { _, _, _ -> answer() }
            house.note(shopping, "milk", heard.tell)
            settle()
        }
        assertEquals(listOf(Noted(Outcome.Silent), Noted(Outcome.Silent), Noted(Outcome.Unknown), Noted(Outcome.Silent)), heard.all)
        source.note = { _, _, _ -> throw SecurityException() }
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals(Noted(Outcome.Silent, refuses = true), heard.all.last())
        assertEquals(Said.Refuses, now.said)
    }

    @Test
    fun `a note that the source says is off has the house say so, as an action does`() = test {
        source.notes = "on"
        house.things()
        source.note = { _, _, _ -> mapOf("result" to "off") }
        val heard = Heard()
        house.note(shopping, "milk", heard.tell)
        settle()
        assertEquals(listOf(Noted(Outcome.Off)), heard.all)
        assertEquals(Said.Off, now.said)
        assertNull(now.things)
    }

    @Test
    fun `the lists come after a hello, only from a source that lets notes in, and what it says of them is known`() = test {
        source.notes = "off"
        assertEquals(Outcome.NotAllowed, house.lists().outcome)
        assertEquals("hello", source.took())
        assertEquals(Notes.Off, now.notes)
        source.notes = "on"
        val lists = house.lists()
        assertEquals(Outcome.Ok, lists.outcome)
        assertEquals(listOf(shopping), lists.lists)
        assertEquals(200, lists.longest)
        assertEquals("hello, lists", source.took())
        assertEquals(Notes.On, now.notes)
        source.lists = mapOf("result" to "not_allowed")
        assertEquals(Outcome.NotAllowed, house.lists().outcome)
        assertEquals(Notes.Off, now.notes)
        source.lists = mapOf("result" to "off")
        assertEquals(Outcome.Off, house.lists().outcome)
        assertEquals(Said.Off, now.said)
        source.took()
        source.state = "off"
        assertEquals(Outcome.Silent, house.lists().outcome)
        assertEquals("a source that is off is asked for nothing more", "hello", source.took())
        house.greet()
        settle()
        assertEquals("hello", source.took())
    }

    @Test
    fun `lists that come late come all the same, and meanwhile the source is said not to answer`() = test {
        source.notes = "on"
        val answer = CompletableDeferred<Unit>()
        source.before["lists"] = { answer.await() }
        val lists = scope.async { house.lists() }
        time.go(8 * SECOND - 1)
        assertEquals(Said.Ready, now.said)
        time.go(1)
        assertEquals(Said.Silent, now.said)
        answer.complete(Unit)
        assertEquals(listOf(shopping), lists.await().lists)
        assertEquals(Said.Ready, now.said)
    }
}
