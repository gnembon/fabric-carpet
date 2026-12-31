package carpet.script.exception;

import carpet.script.core.ScriptServer;
import carpet.script.core.exception.ResolvedException;
import carpet.script.core.exception.StacklessRuntimeException;
import carpet.script.external.Carpet;
import carpet.script.core.value.FunctionValue;

import java.util.List;

import net.minecraft.commands.CommandSourceStack;

import org.jspecify.annotations.Nullable;

public class CarpetExpressionException extends StacklessRuntimeException implements ResolvedException
{
    public final List<FunctionValue> stack;

    public CarpetExpressionException(@Nullable ScriptServer scriptServer, String message, List<FunctionValue> stack)
    {
        super(scriptServer, message);
        this.stack = stack;
    }

    public void printStack(CommandSourceStack source)
    {
        if (stack != null && !stack.isEmpty())
        {
            for (FunctionValue fun : stack)
            {
                Carpet.Messenger_message(source, "e  ... in " + fun.fullName(), "e /" + (fun.getToken().lineno + 1) + ":" + (fun.getToken().linepos + 1));
            }
        }
    }
}
