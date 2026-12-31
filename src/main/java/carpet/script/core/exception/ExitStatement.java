package carpet.script.core.exception;

import carpet.script.core.ScriptServer;
import carpet.script.core.value.NumericValue;
import carpet.script.core.value.Value;
import org.jspecify.annotations.Nullable;

/* Exception thrown to terminate execution mid expression (aka return statement) */
public class ExitStatement extends StacklessRuntimeException
{
    public final @Nullable Value retval;

    public ExitStatement(@Nullable ScriptServer scriptServer, @Nullable Value value)
    {
        super(scriptServer, null);
        retval = value;
    }

    /**
     * @return the value passed to {@code exit()}, as the result of the program it ended
     */
    public Value value()
    {
        return retval == null ? Value.NULL : retval;
    }

    /**
     * @return the exit status of a process that {@code exit()} ended, see {@link #statusOf(Value)}
     */
    public int status()
    {
        return statusOf(value());
    }

    /**
     * Like in Python, a value passed to {@code exit()} sets the exit status of the process it ends:
     * none or {@code null} for success, a number for that status, and other values are errors, with status 1,
     * which the process reports
     */
    public static int statusOf(Value value)
    {
        if (value.isNull())
        {
            return 0;
        }
        return value instanceof final NumericValue number ? (int) number.getLong() : 1;
    }

    /**
     * @return whether the value passed to {@code exit()} is an error message to report, see {@link #statusOf(Value)}
     */
    public static boolean isErrorMessage(Value value)
    {
        return !value.isNull() && !(value instanceof NumericValue);
    }
}
