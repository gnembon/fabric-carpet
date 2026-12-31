package carpet.script.core.language;

import carpet.script.core.Expression;
import carpet.script.core.ScriptServer;
import carpet.script.core.argument.FileArgument;
import carpet.script.core.exception.InternalExpressionException;
import carpet.script.core.utils.ScarpetJsonDeserializer;
import carpet.script.core.value.BooleanValue;
import carpet.script.core.value.ListValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.StyledTextValue;
import carpet.script.core.value.Value;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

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

        // in game, this makes Minecraft text components, outside of it, text that shows its styles on a terminal
        expression.addFunction("format", values -> {
            if (values.isEmpty())
            {
                throw new InternalExpressionException("'format' requires at least one component");
            }
            if (values.get(0) instanceof final ListValue list && values.size() == 1)
            {
                values = list.getItems();
            }
            return StyledTextValue.compose(values.stream().map(Value::getString).toList());
        });

        // nbt files hold data of Minecraft, so the host takes care of them, and outside of the game it can't
        expression.addContextFunction("list_files", 2, (c, t, lv) ->
        {
            FileArgument fdesc = FileArgument.from(c, lv, true, FileArgument.Reason.READ);
            Stream<String> files = c.host.listFolder(fdesc);
            return files == null ? Value.NULL : ListValue.wrap(files.map(StringValue::of));
        });

        expression.addContextFunction("read_file", 2, (c, t, lv) ->
        {
            FileArgument fdesc = FileArgument.from(c, lv, false, FileArgument.Reason.READ);
            if (fdesc.type == FileArgument.Type.NBT)
            {
                return c.host.readNbtFile(fdesc);
            }
            else if (fdesc.type == FileArgument.Type.JSON)
            {
                JsonElement json;
                json = c.host.readJsonFile(fdesc);
                Value parsedJson = ScarpetJsonDeserializer.GSON.fromJson(json, Value.class);
                return parsedJson == null ? Value.NULL : parsedJson;
            }
            else
            {
                List<String> content = c.host.readTextResource(fdesc);
                return content == null ? Value.NULL : ListValue.wrap(content.stream().map(StringValue::new));
            }
        });

        expression.addContextFunction("delete_file", 2, (c, t, lv) ->
                BooleanValue.of(c.host.removeResourceFile(FileArgument.from(c, lv, false, FileArgument.Reason.DELETE))));

        expression.addContextFunction("write_file", -1, (c, t, lv) -> {
            if (lv.size() < 3)
            {
                throw new InternalExpressionException("'write_file' requires three or more arguments");
            }
            FileArgument fdesc = FileArgument.from(c, lv, false, FileArgument.Reason.CREATE);

            boolean success;
            if (fdesc.type == FileArgument.Type.NBT)
            {
                success = c.host.writeNbtFile(fdesc, lv.get(2));
            }
            else if (fdesc.type == FileArgument.Type.JSON)
            {
                List<String> data = Collections.singletonList(ScarpetJsonDeserializer.GSON.toJson(lv.get(2).toJson()));
                c.host.removeResourceFile(fdesc);
                success = c.host.appendLogFile(fdesc, data);
            }
            else
            {
                List<String> data = new ArrayList<>();
                if (lv.size() == 3)
                {
                    Value val = lv.get(2);
                    if (val instanceof final ListValue list)
                    {
                        List<Value> lval = list.getItems();
                        lval.forEach(v -> data.add(v.getString()));
                    }
                    else
                    {
                        data.add(val.getString());
                    }
                }
                else
                {
                    for (int i = 2; i < lv.size(); i++)
                    {
                        data.add(lv.get(i).getString());
                    }
                }
                success = c.host.appendLogFile(fdesc, data);
            }
            return BooleanValue.of(success);
        });
    }
}
