package net.blueva.luak

import net.blueva.luak.lib.TwoArgFunction

/**
 * A host `__index` handler that never yields and never calls back into Lua.
 *
 * The interpreter calls it without the machinery a yield would need, which is
 * what makes a method lookup on a host object cheap.
 */
abstract class DirectFunction : TwoArgFunction()
