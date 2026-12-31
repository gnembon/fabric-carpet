package carpet.script.core.exception;

import carpet.script.core.ScriptServer;
import carpet.script.core.value.Value;
import org.jspecify.annotations.Nullable;

public class BreakStatement extends ExitStatement
{
    public BreakStatement(@Nullable ScriptServer scriptServer, @Nullable Value value)
    {
        super(scriptServer, value);
    }
}
