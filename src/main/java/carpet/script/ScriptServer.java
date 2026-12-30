package carpet.script;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import carpet.script.value.Value;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// WIP
public abstract class ScriptServer
{
    //make static for now, but will change that later:
    public static final Logger LOG = LoggerFactory.getLogger("Scarpet");

    public final Map<Value, Value> systemGlobals = new ConcurrentHashMap<>();

    public abstract Path resolveResource(String suffix);

    /**
     * Whether scarpet exceptions, including control flow ones like {@code break} or {@code return},
     * capture Java stack traces. Off by default since they are costly and only useful when debugging scarpet itself.
     */
    public boolean debugStackTraces()
    {
        return false;
    }
}
