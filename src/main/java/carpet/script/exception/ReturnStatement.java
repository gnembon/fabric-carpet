package carpet.script.exception;

import carpet.script.ScriptServer;
import carpet.script.value.Value;
import org.jspecify.annotations.Nullable;

public class ReturnStatement extends ExitStatement
{
    public ReturnStatement(@Nullable ScriptServer scriptServer, Value value)
    {
        super(scriptServer, value);
    }
}
