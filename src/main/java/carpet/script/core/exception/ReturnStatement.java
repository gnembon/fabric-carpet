package carpet.script.core.exception;

import carpet.script.core.ScriptServer;
import carpet.script.core.value.Value;
import org.jspecify.annotations.Nullable;

public class ReturnStatement extends ExitStatement
{
    public ReturnStatement(@Nullable ScriptServer scriptServer, Value value)
    {
        super(scriptServer, value);
    }
}
