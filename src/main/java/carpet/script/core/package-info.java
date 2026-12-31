/**
 * The scarpet language, without Minecraft: the parser, the interpreter, values and the built-in functions that don't need
 * the game. Its packages, carpet.script.core and the ones in it, may only use the JDK, gson, slf4j and jspecify, which
 * the compileScarpetCore build task checks. The standalone scarpet interpreter, in carpet.script.core.standalone, runs
 * just these packages.
 * Everything working with the game goes in the rest of carpet.script, e.g. its own value or utils packages.
 */
@NullMarked
package carpet.script.core;
import org.jspecify.annotations.NullMarked;
