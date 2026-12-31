package carpet.script.utils;

import carpet.script.CarpetScriptServer;
import carpet.script.core.Expression;
import carpet.script.core.ScriptHost;
import carpet.script.core.ScriptServer;
import carpet.script.core.exception.ExitStatement;
import carpet.script.external.Carpet;
import carpet.script.external.Vanilla;
import carpet.script.core.value.Value;
import carpet.utils.LaunchOptions;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The controller app of a dedicated server, given with {@code -carpetControllerApp}, see {@link LaunchOptions}:
 * an app that controls how long the server runs. It loads when the world is ready, as a global app unless its config
 * makes it a player app, and the server runs until the app calls {@code exit()}, with the exit status from its value,
 * until the app is unloaded, with status 0, or until the server is stopped otherwise. If the app fails to load,
 * or the server crashes, the status is 1.
 */
public final class ControllerApp
{
    private static boolean running = false;
    private static @Nullable Integer exitStatus = null;

    private ControllerApp()
    {
    }

    /**
     * Loads the controller app, once the world is ready
     */
    public static void start(CarpetScriptServer scriptServer)
    {
        String app = LaunchOptions.controllerApp();
        if (app == null)
        {
            return;
        }
        MinecraftServer server = scriptServer.server;
        if (scriptServer.addScriptHost(server.createCommandSourceStack(), app, null, false, false, false, null, Expression.LoadOverride.DEFAULT) == 0)
        {
            ScriptServer.LOG.error("Controller app '{}' couldn't be loaded", app);
            stop(server, 1);
            return;
        }
        running = true;
    }

    /**
     * @return whether a host runs the controller app, as its global or a player instance
     */
    public static boolean isControllerApp(ScriptHost host)
    {
        ScriptHost appHost = host.parent != null ? host.parent : host;
        return isControllerApp(appHost.getName());
    }

    /**
     * @return whether an app, by its name, is the controller app
     */
    public static boolean isControllerApp(@Nullable String appName)
    {
        String app = LaunchOptions.controllerApp();
        return app != null && app.equalsIgnoreCase(appName);
    }

    /**
     * Code of the controller app can run with the server's full permissions, so running, changing or ending it takes
     * them too, the owner permission level, like stopping the server does
     *
     * @return whether the source may do that to an app, telling it if not
     */
    public static boolean mayControl(CommandSourceStack source, @Nullable String appName)
    {
        if (!isControllerApp(appName) || CommandPermissionLevels.LEVEL_OWNERS.check(source.permissions()))
        {
            return true;
        }
        Carpet.Messenger_message(source, "r Only the server owner can run, change or unload the controller app '" + LaunchOptions.controllerApp() + "'");
        return false;
    }

    /**
     * @see #mayControl(CommandSourceStack, String)
     */
    public static boolean mayControl(CommandSourceStack source, ScriptHost host)
    {
        return !isControllerApp(host) || mayControl(source, LaunchOptions.controllerApp());
    }

    /**
     * @return what commands an app runs with {@code run()} may do: what all apps' commands may, see the
     * {@code commandScriptACE} rule, and for the controller app, also what the code running them may, so that
     * code the server itself runs, like the app's top level code, gets the server's full permissions
     */
    public static PermissionSet runPermissions(ScriptHost host, CommandSourceStack source)
    {
        PermissionSet appPermissions = Vanilla.MinecraftServer_getRunPermissionLevel(source.getServer());
        return isControllerApp(host) ? higher(appPermissions, source.permissions()) : appPermissions;
    }

    // PermissionSet.union of two levels is the lower one
    private static PermissionSet higher(PermissionSet one, PermissionSet other)
    {
        if (one instanceof final LevelBasedPermissionSet oneLevel && other instanceof final LevelBasedPermissionSet otherLevel)
        {
            return oneLevel.level().isEqualOrHigherThan(otherLevel.level()) ? oneLevel : otherLevel;
        }
        return permission -> one.hasPermission(permission) || other.hasPermission(permission);
    }

    /**
     * Stops the server when the controller app calls {@code exit()}. Called in a task, it only ends that task, like elsewhere.
     */
    public static void exitCalled(ScriptHost host, MinecraftServer server, Value value)
    {
        if (!isControllerApp(host) || !server.isSameThread())
        {
            return;
        }
        if (ExitStatement.isErrorMessage(value))
        {
            ScriptServer.LOG.error("Controller app '{}' exited: {}", host.getName(), value.getString());
        }
        stop(server, ExitStatement.statusOf(value));
    }

    /**
     * Stops the server when the controller app is gone, however it got unloaded
     */
    public static void tick(CarpetScriptServer scriptServer)
    {
        String app = LaunchOptions.controllerApp();
        if (running && exitStatus == null && app != null && !scriptServer.modules.containsKey(app.toLowerCase(Locale.ROOT)))
        {
            ScriptServer.LOG.info("Controller app '{}' is no longer loaded", app);
            stop(scriptServer.server, 0);
        }
    }

    public static void serverCrashed()
    {
        if (LaunchOptions.controllerApp() != null && exitStatus == null)
        {
            exitStatus = 1;
        }
    }

    /**
     * @return whether the server never got to run the controller app
     */
    public static boolean neverStarted()
    {
        return !running && exitStatus == null;
    }

    /**
     * Ends the process with the exit status, once the server has stopped
     */
    public static void serverStopped()
    {
        if (LaunchOptions.controllerApp() == null)
        {
            return;
        }
        int status = exitStatus == null ? 0 : exitStatus;
        Thread serverThread = Thread.currentThread();
        // System.exit runs the game's shutdown hook, which waits for the server thread, so it can only be called after it
        Thread exit = new Thread(() -> {
            try
            {
                serverThread.join();
            }
            catch (InterruptedException ignored)
            {
            }
            System.exit(status);
        }, "Carpet controller app exit");
        exit.start();
    }

    private static void stop(MinecraftServer server, int status)
    {
        if (exitStatus == null)
        {
            exitStatus = status;
            ScriptServer.LOG.info("Stopping the server with exit status {}", status);
        }
        server.halt(false);
    }
}
