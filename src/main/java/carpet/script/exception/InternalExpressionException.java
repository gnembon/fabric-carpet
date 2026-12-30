package carpet.script.exception;

import carpet.script.Context;
import carpet.script.Expression;
import carpet.script.ScriptServer;
import carpet.script.Token;
import carpet.script.value.FunctionValue;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

/* The internal expression evaluators exception class. */
public class InternalExpressionException extends StacklessRuntimeException
{
    public List<FunctionValue> stack = new ArrayList<>();

    public InternalExpressionException(String message)
    {
        super(null, message);
    }

    public InternalExpressionException(@Nullable ScriptServer scriptServer, String message)
    {
        super(scriptServer, message);
    }

    /**
     * <p>Promotes this simple exception into one with context and extra information.
     *
     * <p>Provides a cleaner way of handling similar exceptions, in this case
     * {@link InternalExpressionException} and {@link ThrowStatement}
     *
     * @param c     Context
     * @param e     Expression
     * @param token Token
     * @return The new {@link ExpressionException} (or {@link ProcessedThrowStatement}),
     * depending on the implementation.
     */
    public ExpressionException promote(Context c, Expression e, Token token)
    {
        return new ExpressionException(c, e, token, getMessage(), stack);
    }
}
