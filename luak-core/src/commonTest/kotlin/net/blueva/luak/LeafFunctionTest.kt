package net.blueva.luak

import net.blueva.luak.compiler.LuaC
import net.blueva.luak.lib.BaseLib
import net.blueva.luak.lib.CoroutineLib
import net.blueva.luak.lib.StringLib
import kotlin.test.Test
import kotlin.test.assertEquals

/** Functions without calls run without a coroutine frame until a metamethod is needed. */
class LeafFunctionTest {
    private fun run(script: String): String {
        val globals = Globals()
        globals.load(BaseLib())
        globals.load(StringLib())
        globals.load(CoroutineLib())
        LoadState.install(globals)
        LuaC.install(globals)
        return globals.load(script, "test")!!.call()!!.tojstring()
    }

    @Test
    fun aLeafHandsOverToTheInterpreterHalfWayThrough() {
        val result = run(
            """
            local V = setmetatable({}, { __add = function(_, n) return n * 10 end })
            local function f(x, v)
                local total = 0
                for i = 1, 3 do total = total + i end
                total = total + (v + x)
                return total + x
            end
            return f(2, V) .. " " .. f(2, 1)
            """,
        )
        assertEquals("28 11", result)
    }

    @Test
    fun aMetamethodOfALeafCanYield() {
        val result = run(
            """
            local proxy = setmetatable({}, { __index = function(_, key) return coroutine.yield(key) end })
            local function read(t) local before = 1 return before + t.answer end
            local co = coroutine.create(function() return read(proxy) end)
            local _, asked = coroutine.resume(co)
            local _, got = coroutine.resume(co, 41)
            return asked .. " " .. got
            """,
        )
        assertEquals("answer 42", result)
    }

    @Test
    fun errorsFromALeafStillNameTheLineAndTheValue() {
        val result = run(
            """
            local function f(t) local n = 1
                return n + t.missing end
            local _, message = pcall(f, {})
            return message
            """,
        )
        assertEquals(true, result.contains(":3:") && result.contains("'missing'"), result)
    }

    @Test
    fun concatenationInALeafStillReachesMetamethodsAndReportsNil() {
        val result = run(
            """
            local V = setmetatable({}, { __concat = function(a, b) return "meta" end })
            local function join(x, y) return "a" .. 1 .. x .. y end
            local ok, message = pcall(join, "b", nil)
            return join("b", "c") .. " " .. join(V, "c") .. " " .. tostring(ok) .. " " .. message
            """,
        )
        assertEquals(true, result.startsWith("a1bc a1meta false ") && result.contains("concatenate a nil value"), result)
    }

    @Test
    fun integersJoinToStringsOnEitherSide() {
        val result = run("local t = { k1 = 'found' } local n = -9223372036854775807 - 1 return t['k' .. 1] .. ' ' .. 'n=' .. n .. ' ' .. 7 .. 'x' .. 0")
        assertEquals("found n=-9223372036854775808 7x0", result)
    }
}
