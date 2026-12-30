package carpet.script.exception;

import carpet.script.ScriptServer;
import carpet.script.value.Value;
import org.jspecify.annotations.Nullable;

public class ContinueStatement extends ExitStatement
{
    public ContinueStatement(@Nullable ScriptServer scriptServer, @Nullable Value value)
    {
        super(scriptServer, value);
    }
}
