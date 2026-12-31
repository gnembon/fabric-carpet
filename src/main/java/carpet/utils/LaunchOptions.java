package carpet.utils;

import carpet.script.utils.ControllerApp;
import joptsimple.OptionParser;
import joptsimple.OptionSet;
import joptsimple.OptionSpec;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/**
 * Options of a dedicated server with carpet, given after a {@code --} separator in its launch arguments,
 * so that the game doesn't reject them, e.g. {@code --nogui -- -carpetControllerApp tests.sc -carpetNoSave}:
 * <ul>
 * <li>{@code -carpetControllerApp <app>}: a scarpet app, by its name or the path of its {@code .sc} file, that controls
 * the server, which runs until the app calls {@code exit()}, it's unloaded, or the server is stopped,
 * see {@link carpet.script.utils.ControllerApp}</li>
 * <li>{@code -carpetNoSave}: doesn't save chunks, entities or points of interest of the world, like the game's
 * own {@code MC_DEBUG_DONT_SAVE_WORLD} debug option</li>
 * </ul>
 */
public class LaunchOptions implements DedicatedServerModInitializer
{
    private static @Nullable String controllerApp = null;
    private static @Nullable Path controllerAppFolder = null;
    private static boolean noSave = false;

    @Override
    public void onInitializeServer()
    {
        // the game rejects options it doesn't know, so ours come after a "--", which our parser would stop at
        String[] args = Arrays.stream(FabricLoader.getInstance().getLaunchArguments(true)).filter(opt -> !opt.equals("--")).toArray(String[]::new);
        OptionParser parser = new OptionParser();
        OptionSpec<String> controllerAppSpec = parser.accepts("carpetControllerApp").withRequiredArg();
        OptionSpec<Void> noSaveSpec = parser.accepts("carpetNoSave");
        parser.allowsUnrecognizedOptions();
        OptionSet options = parser.parse(args);

        noSave = options.has(noSaveSpec);
        String app = options.valueOf(controllerAppSpec);
        if (app != null)
        {
            // when the server doesn't get to run the app, e.g. without an accepted EULA, the process fails too
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (ControllerApp.neverStarted())
                {
                    Runtime.getRuntime().halt(1);
                }
            }, "Carpet controller app check"));
            Path file = Path.of(app);
            if (app.toLowerCase(Locale.ROOT).endsWith(".sc") || Files.isRegularFile(file))
            {
                // an app file, outside of the world's scripts folder: its folder is searched for it and its imports
                if (!Files.isRegularFile(file))
                {
                    throw new IllegalArgumentException("-carpetControllerApp: no such app file: " + app);
                }
                controllerAppFolder = file.toAbsolutePath().getParent();
                String fileName = file.getFileName().toString();
                controllerApp = fileName.substring(0, fileName.lastIndexOf('.'));
            }
            else
            {
                controllerApp = app;
            }
        }
    }

    /**
     * @return the name of the controller app, see {@link carpet.script.utils.ControllerApp}, or {@code null} if there's none
     */
    public static @Nullable String controllerApp()
    {
        return controllerApp;
    }

    /**
     * @return the folder of the controller app when given as a file, or {@code null}
     */
    public static @Nullable Path controllerAppFolder()
    {
        return controllerAppFolder;
    }

    /**
     * @return whether chunks, entities and points of interest of the world aren't saved
     */
    public static boolean noSave()
    {
        return noSave;
    }
}
