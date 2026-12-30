package carpet.script.exception;

import carpet.script.ScriptServer;
import carpet.script.value.Value;
import org.jspecify.annotations.Nullable;

public class BreakStatement extends ExitStatement
{
    public BreakStatement(@Nullable ScriptServer scriptServer, @Nullable Value value)
    {
        super(scriptServer, value);
    }
}
