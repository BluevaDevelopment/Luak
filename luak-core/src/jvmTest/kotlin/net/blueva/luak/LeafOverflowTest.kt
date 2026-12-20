package net.blueva.luak

import net.blueva.luak.compiler.LuaC
import net.blueva.luak.lib.BaseLib
import kotlin.test.Test
import kotlin.test.assertTrue

/** Only the JVM can recover from running out of host stack, so only it is asked to. */
class LeafOverflowTest {
    @Test
    fun endlessRecursionOfDirectFunctionsIsALuaError() {
        val globals = Globals()
        globals.load(BaseLib())
        LoadState.install(globals)
        LuaC.install(globals)
        val script = "local function forever(n) local r = forever(n) return r end " +
            "local ok, message = pcall(forever, 1) return tostring(ok) .. ' ' .. message"

        val result = globals.load(script, "test")!!.call()!!.tojstring()

        assertTrue(result.startsWith("false ") && result.contains("stack overflow"), result)
    }
}
