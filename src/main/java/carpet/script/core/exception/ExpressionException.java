package carpet.script.core.exception;

import carpet.script.core.Context;
import carpet.script.core.Expression;
import carpet.script.core.ScriptServer;
import carpet.script.core.Token;
import carpet.script.core.value.FunctionValue;

import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/* The expression evaluators exception class. */
public class ExpressionException extends StacklessRuntimeException implements ResolvedException
{
    public final Context context;
    public final Token token;
    public final List<FunctionValue> stack = new ArrayList<>();
    private final Supplier<String> lazyMessage;
    private String cachedMessage = null;

    /**
     * Loads and initializes this class ahead of time. Meant to be called on startup, so that a first error raised
     * deep in a stack overflow doesn't fail the initialization of this class for good, see fabric-carpet#1172
     */
    public static void prepareForDoom()
    {
    }

    public ExpressionException(Context c, Expression e, String message)
    {
        this(c, e, Token.NONE, message);
    }

    public ExpressionException(Context c, Expression e, Token t, String message)
    {
        this(c, e, t, message, Collections.emptyList());
    }

    public ExpressionException(Context c, Expression e, Token t, String message, List<FunctionValue> stack)
    {
        super(scriptServerOf(c), "Error");
        this.stack.addAll(stack);
        lazyMessage = () -> makeMessage(c, e, t, message);
        token = t;
        context = c;
    }

    public ExpressionException(Context c, Expression e, Token t, Supplier<String> messageSupplier, List<FunctionValue> stack)
    {
        super(scriptServerOf(c), "Error");
        this.stack.addAll(stack);
        lazyMessage = () -> makeMessage(c, e, t, messageSupplier.get());
        token = t;
        context = c;
    }

    private static @Nullable ScriptServer scriptServerOf(@Nullable Context c)
    {
        return c == null ? null : c.scriptServer();
    }

    private static List<String> makeError(Expression expr, @Nullable Token token, String errmessage)
    {
        List<String> errMsg = new ArrayList<>();
        errmessage += expr.getModuleName() == null ? "" : (" in " + expr.getModuleName());
        if (token != null)
        {
            List<String> snippet = expr.getExpressionSnippet(token);
            errMsg.addAll(snippet);

            if (snippet.size() != 1)
            {
                errmessage += " at line " + (token.lineno + 1) + ", pos " + (token.linepos + 1);
            }
            else
            {
                errmessage += " at pos " + (token.pos + 1);
            }
        }
        errMsg.add(errmessage);
        return errMsg;
    }

    private static synchronized String makeMessage(Context c, Expression e, Token t, String message) throws ExpressionException
    {
        if (c.getErrorSnooper() != null)
        {
            List<String> alternative = c.getErrorSnooper().apply(e, t, c, message);
            if (alternative != null)
            {
                return String.join("\n", alternative);
            }
        }
        return String.join("\n", makeError(e, t, message));
    }

    @Override
    public String getMessage()
    {
        if (cachedMessage == null)
        {
            cachedMessage = lazyMessage.get();
        }
        return cachedMessage;
    }
}
