package net.blueva.luak

import kotlin.test.Test
import kotlin.test.assertEquals
import net.blueva.luak.lib.LuaPlatform

/** The edges between the interpreter's non-suspending fast paths and the general ones. */
class InterpreterFastPathTest {
    private fun run(script: String): String =
        LuaPlatform.standardGlobals().load(script, "fast-path")!!.call()!!.tojstring()

    @Test
    fun indexThroughAChainOfTables() {
        assertEquals("7", run("local a = {v = 7} local b = setmetatable({}, {__index = a}) return setmetatable({}, {__index = b}).v"))
    }

    @Test
    fun indexFunctionAtTheEndOfAChain() {
        assertEquals("k!", run("local a = setmetatable({}, {__index = function(_, k) return k .. '!' end}) return setmetatable({}, {__index = a}).k"))
    }

    @Test
    fun anIndexFunctionCanYield() {
        assertEquals("9", run("""
            local t = setmetatable({}, {__index = function() return coroutine.yield() end})
            local co = coroutine.create(function() return t.x end)
            coroutine.resume(co)
            local _, v = coroutine.resume(co, 9)
            return v
        """))
    }

    @Test
    fun aNewindexFunctionCanYield() {
        assertEquals("nil 3", run("""
            local seen
            local t = setmetatable({}, {__newindex = function(_, _, v) coroutine.yield() seen = v end})
            local co = coroutine.create(function() t.x = 3 end)
            coroutine.resume(co)
            coroutine.resume(co)
            return tostring(rawget(t, 'x')) .. ' ' .. seen
        """))
    }

    @Test
    fun anExistingKeyDoesNotReachNewindex() {
        assertEquals("2", run("local t = setmetatable({x = 1}, {__newindex = function() error('called') end}) t.x = 2 return t.x"))
    }

    @Test
    fun methodLookupKeepsSelf() {
        assertEquals("5", run("local P = {} P.__index = P function P:get() return self.n end return setmetatable({n = 5}, P):get()"))
    }

    @Test
    fun aCallWithOneResultCanYield() {
        assertEquals("4", run("""
            local function inner() return coroutine.yield() end
            local co = coroutine.create(function() local v = inner() return v end)
            coroutine.resume(co)
            local _, v = coroutine.resume(co, 4)
            return v
        """))
    }

    @Test
    fun toBeClosedRunsWhenTheBodyRaises() {
        assertEquals("closed", run("""
            local state = 'open'
            pcall(function()
              local x <close> = setmetatable({}, {__close = function() state = 'closed' end})
              error('boom')
            end)
            return state
        """))
    }
}
