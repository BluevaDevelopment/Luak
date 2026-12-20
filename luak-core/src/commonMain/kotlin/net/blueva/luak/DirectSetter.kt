package net.blueva.luak

import net.blueva.luak.lib.ThreeArgFunction

/**
 * A host `__newindex` handler that never yields, the writing side of [DirectFunction].
 */
abstract class DirectSetter : ThreeArgFunction()
