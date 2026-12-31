package carpet.script.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import carpet.script.core.value.Value;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Serves scarpet apps with modules and resources from the filesystem, the way they work outside of Minecraft.
 * Implementations running in a game override the parts that work differently there.
 */
public class ScriptServer
{
    //make static for now, but will change that later:
    public static final Logger LOG = LoggerFactory.getLogger("Scarpet");

    public final Map<Value, Value> systemGlobals = new ConcurrentHashMap<>();

    private final Path root;
    private final List<Path> modulePath;
    private final boolean debugStackTraces;

    /**
     * @param root             folder that resources of apps are resolved against
     * @param modulePath       folders to look for modules in, in order
     * @param debugStackTraces see {@link #debugStackTraces()}
     */
    public ScriptServer(Path root, List<Path> modulePath, boolean debugStackTraces)
    {
        this.root = root;
        this.modulePath = List.copyOf(modulePath);
        this.debugStackTraces = debugStackTraces;
    }

    public Path resolveResource(String suffix)
    {
        return root.resolve(suffix);
    }

    /**
     * Finds an app ({@code .sc}) or, if allowed, a library ({@code .scl}) by name, ignoring case
     *
     * @return the module, or {@code null} if there is none with that name
     */
    public @Nullable Module getModule(String name, boolean allowLibraries)
    {
        for (Path folder : modulePath)
        {
            if (!Files.isDirectory(folder))
            {
                continue;
            }
            try (Stream<Path> folderLister = Files.list(folder))
            {
                Optional<Path> scriptPath = folderLister.filter(script -> isModuleFile(script, name, allowLibraries)).sorted().findFirst();
                if (scriptPath.isPresent())
                {
                    return Module.fromPath(scriptPath.get());
                }
            }
            catch (IOException e)
            {
                LOG.error("Exception while loading the app: ", e);
            }
        }
        return null;
    }

    /**
     * @return whether a file is the app ({@code .sc}) or, if allowed, the library ({@code .scl}) named {@code name}, ignoring case
     */
    public static boolean isModuleFile(Path file, String name, boolean allowLibraries)
    {
        String fileName = file.getFileName().toString();
        return fileName.equalsIgnoreCase(name + ".sc") || (allowLibraries && fileName.equalsIgnoreCase(name + ".scl"));
    }

    /**
     * Whether scarpet exceptions, including control flow ones like {@code break} or {@code return},
     * capture Java stack traces. They are costly and only useful when debugging scarpet itself.
     */
    public boolean debugStackTraces()
    {
        return debugStackTraces;
    }

    /**
     * @return the version of scarpet, as reported by {@code system_info('scarpet_version')}, or {@code null} if unknown
     */
    public @Nullable String scarpetVersion()
    {
        return ScriptServer.class.getPackage().getImplementationVersion();
    }
}
