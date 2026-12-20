package net.blueva.luak

import net.blueva.luak.compiler.LuaC
import net.blueva.luak.lib.BaseLib
import net.blueva.luak.lib.OneArgFunction
import kotlin.test.Test
import kotlin.test.assertEquals

class DirectFunctionTest {
    @Test
    fun methodsOfAHostValueAreLookedUpThroughIt() {
        val globals = Globals()
        globals.load(BaseLib())
        LoadState.install(globals)
        LuaC.install(globals)
        val echo = object : OneArgFunction() {
            override fun call(arg: LuaValue?): LuaValue? = LuaValue.valueOf("called")
        }
        val metatable = LuaTable()
        metatable.set("__index", object : DirectFunction() {
            override fun call(arg1: LuaValue?, arg2: LuaValue?): LuaValue? =
                if (arg2!!.tojstring() == "name") LuaValue.valueOf("héllo") else echo
        })
        globals.set("host", LuaValue.userdataOf(Any(), metatable))

        val result = globals.load("return host:run() .. ' ' .. host.name .. ' ' .. host.name", "test")!!.call()!!

        assertEquals("called héllo héllo", result.tojstring())
    }
}
