package carpet.script.core.exception;

import java.util.List;

import carpet.script.core.Context;
import carpet.script.core.Expression;
import carpet.script.core.Token;
import carpet.script.core.value.FunctionValue;
import carpet.script.core.value.Value;

public class ProcessedThrowStatement extends ExpressionException
{
    public final Throwables thrownExceptionType;
    public final Value data;

    public ProcessedThrowStatement(Context c, Expression e, Token token, List<FunctionValue> stack, Throwables thrownExceptionType, Value data)
    {
        super(c, e, token, () -> "Unhandled " + thrownExceptionType.getId() + " exception: " + data.getString(), stack);
        this.thrownExceptionType = thrownExceptionType;
        this.data = data;
    }
}
