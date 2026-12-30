package carpet.script.language;

import carpet.script.Expression;
import carpet.script.ScriptServer;
import carpet.script.exception.InternalExpressionException;
import carpet.script.value.Value;

import java.util.Locale;

/**
 * Auxiliary functions that work the same wherever scarpet runs, in game or not
 */
public class Auxiliary
{
    public static void apply(Expression expression)
    {
        expression.addImpureFunction("logger", lv ->
        {
            Value res;

            if (lv.size() == 1)
            {
                res = lv.get(0);
                ScriptServer.LOG.info("{}", res.getString());
            }
            else if (lv.size() == 2)
            {
                String level = lv.get(0).getString().toLowerCase(Locale.ROOT);
                res = lv.get(1);
                switch (level)
                {
                    case "debug" -> ScriptServer.LOG.debug("{}", res.getString());
                    case "warn" -> ScriptServer.LOG.warn("{}", res.getString());
                    case "info" -> ScriptServer.LOG.info("{}", res.getString());
                    // Somehow issue deprecation
                    case "fatal", "error" -> ScriptServer.LOG.error("{}", res.getString());
                    default -> throw new InternalExpressionException("Unknown log level for 'logger': " + level);
                }
            }
            else
            {
                throw new InternalExpressionException("logger takes 1 or 2 arguments");
            }

            return res; // pass through for variables
        });
    }
}
