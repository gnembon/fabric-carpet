package carpet.script.core.exception;

import carpet.script.core.Context;
import carpet.script.core.Expression;
import carpet.script.core.ScriptServer;
import carpet.script.core.Token;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.Value;

import org.jspecify.annotations.Nullable;

public class ThrowStatement extends InternalExpressionException
{
    private final Throwables type;
    private final Value data;

    /**
     * Creates a throw exception from a value, and assigns it a specified message.
     * <p>To be used when throwing from Scarpet's {@code throw} function
     *
     * @param scriptServer Decides whether the stack trace is captured
     * @param data The value to pass
     * @param type Exception type
     */
    public ThrowStatement(@Nullable ScriptServer scriptServer, Value data, Throwables type)
    {
        super(scriptServer, type.getId());
        this.data = data;
        this.type = type;
    }

    public ThrowStatement(@Nullable ScriptServer scriptServer, Value data, Throwables parent, String subtype)
    {
        super(scriptServer, subtype);
        this.data = data;
        this.type = new Throwables(subtype, parent);
    }

    /**
     * Creates a throw exception.<br>
     * Conveniently creates a value from the {@code value} String
     * to be used easily in Java code
     *
     * @param scriptServer Decides whether the stack trace is captured
     * @param message The message to display when not handled
     * @param type    An {@link Throwables} containing the inheritance data
     *                for this exception. When throwing from Java,
     *                those exceptions should be pre-registered.
     */
    public ThrowStatement(@Nullable ScriptServer scriptServer, String message, Throwables type)
    {
        super(scriptServer, type.getId());
        this.data = StringValue.of(message);
        this.type = type;
    }

    @Override
    public ExpressionException promote(Context c, Expression e, Token token)
    {
        return new ProcessedThrowStatement(c, e, token, stack, type, data);
    }
}
