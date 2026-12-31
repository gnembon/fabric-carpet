package carpet.script.api;

import carpet.script.CarpetContext;
import carpet.script.core.Expression;
import carpet.script.core.exception.ExpressionException;
import carpet.script.core.exception.InternalExpressionException;
import carpet.script.utils.ServerThread;
import carpet.script.core.value.ThreadValue;
import carpet.script.core.value.Value;
import net.minecraft.server.MinecraftServer;

public class Threading
{
    public static void apply(Expression expression)
    {
        //"overridden" native call to cancel if on main thread
        expression.addContextFunction("task_join", 1, (c, t, lv) -> {
            if (((CarpetContext) c).server().isSameThread())
            {
                throw new InternalExpressionException("'task_join' cannot be called from main thread to avoid deadlocks");
            }
            Value v = lv.get(0);
            if (!(v instanceof final ThreadValue tv))
            {
                throw new InternalExpressionException("'task_join' could only be used with a task value");
            }
            return tv.join();
        });

        // has to be lazy due to deferred execution of the expression
        expression.addLazyFunctionWithDelegation("task_dock", 1, false, true, (c, t, expr, tok, lv) -> {
            CarpetContext cc = (CarpetContext) c;
            MinecraftServer server = cc.server();
            if (server.isSameThread())
            {
                return lv.get(0); // pass through for on thread tasks
            }
            Value result = ServerThread.call(server, () -> {
                try
                {
                    return lv.get(0).evalValue(c, t);
                }
                catch (InternalExpressionException exc)
                {
                    throw new ExpressionException(c, expr, tok, exc.getMessage(), exc.stack);
                }
                catch (ArithmeticException exc)
                {
                    throw new ExpressionException(c, expr, tok, "Your math is wrong, " + exc.getMessage());
                }
            });
            return (ct, tt) -> result;
        });
    }
}
