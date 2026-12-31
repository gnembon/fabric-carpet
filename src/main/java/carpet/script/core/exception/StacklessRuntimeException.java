package carpet.script.core.exception;

import carpet.script.core.ScriptServer;

import org.jspecify.annotations.Nullable;

/**
 * A type of {@link RuntimeException} that doesn't spend time producing and filling a stacktrace,
 * unless the {@link ScriptServer} it is created for has {@link ScriptServer#debugStackTraces()} enabled
 */
public abstract class StacklessRuntimeException extends RuntimeException
{
    /**
     * @param scriptServer decides whether the stack trace is captured, it never is when {@code null}
     */
    public StacklessRuntimeException(@Nullable ScriptServer scriptServer, @Nullable String message)
    {
        // the stack trace has to be decided here, Throwable fills it in before subclass fields are initialized
        super(message, null, true, scriptServer != null && scriptServer.debugStackTraces());
    }
}
