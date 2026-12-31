package carpet.script;

import carpet.script.annotation.AnnotationParser;
import carpet.script.api.Auxiliary;
import carpet.script.api.BlockIterators;
import carpet.script.api.Entities;
import carpet.script.api.Inventories;
import carpet.script.api.Scoreboards;
import carpet.script.api.Threading;
import carpet.script.api.WorldAccess;
import carpet.script.core.Expression;
import carpet.script.core.Module;
import carpet.script.core.ScriptServer;
import carpet.script.core.exception.ExpressionException;
import carpet.script.exception.LoadException;
import carpet.script.external.Carpet;
import carpet.script.external.Vanilla;
import carpet.script.utils.ControllerApp;
import carpet.script.utils.AppStoreManager;
import carpet.utils.LaunchOptions;
import carpet.script.core.value.FunctionValue;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static carpet.script.CarpetEventServer.Event.PLAYER_CONNECTS;
import static carpet.script.CarpetEventServer.Event.PLAYER_DISCONNECTS;

public class CarpetScriptServer extends ScriptServer
{
    public final MinecraftServer server;
    public CarpetScriptHost globalHost;
    public Map<String, CarpetScriptHost> modules;
    public Set<String> unloadableModules;
    public long tickStart;
    public boolean stopAll;
    public int tickDepth;
    private Set<String> holyMoly;
    public CarpetEventServer events;

    private static final List<Module> bundledModuleData = new ArrayList<>();
    private static final Set<Module> hiddenBundledModules = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<Module> ruleModuleData = new ArrayList<>();

    /**
     * Registers a Scarpet App to be always available under the {@code /script load} list.
     *
     * @param app The {@link Module} of the app
     * @see Module#fromJarPath(String, String, boolean)
     * @see #registerBuiltInApp(Module, boolean)
     */
    public static void registerBuiltInApp(Module app)
    {
        registerBuiltInApp(app, false);
    }

    /**
     * Registers a Scarpet App to be always available to {@code /script load} and imports.
     *
     * @param app    The {@link Module} of the app
     * @param hidden Whether the app is left out of the apps suggested to load, so it's only loaded or imported by its name,
     *               e.g. when other apps use it
     * @see Module#fromJarPath(String, String, boolean)
     */
    public static void registerBuiltInApp(Module app, boolean hidden)
    {
        if (app == null)
        {
            return;
        }
        bundledModuleData.add(app);
        if (hidden)
        {
            hiddenBundledModules.add(app);
        }
    }

    /**
     * Registers a Scarpet App to be used as a Rule App (to be controlled with the value of a Carpet rule).
     * Libraries should be registered with #registerBuiltInScript(BundledModule) instead
     *
     * @param app The {@link Module} of the app.
     * @see Module#fromJarPath(String, String, boolean)
     */
    public static void registerSettingsApp(Module app)
    {
        ruleModuleData.add(app);
    }

    static
    {
        registerBuiltInApp(Module.carpetNative("camera", false));
        registerBuiltInApp(Module.carpetNative("autoplay", false), true);
        registerBuiltInApp(Module.carpetNative("overlay", false));
        registerBuiltInApp(Module.carpetNative("event_test", false));
        registerBuiltInApp(Module.carpetNative("stats_test", false));
        registerBuiltInApp(Module.carpetNative("math", true));
        registerBuiltInApp(Module.carpetNative("chunk_display", false));
        registerBuiltInApp(Module.carpetNative("ai_tracker", false));
        registerBuiltInApp(Module.carpetNative("draw_beta", false));
        registerBuiltInApp(Module.carpetNative("shapes", true));
        registerBuiltInApp(Module.carpetNative("sctest", false));
        registerBuiltInApp(Module.carpetNative("distance_beta", false));
        registerBuiltInApp(Module.carpetNative("tests", false));
        // loaded by the argument tests for the commands they need
        registerBuiltInApp(Module.carpetNative("tests_arguments", false), true);
        registerBuiltInApp(Module.carpetNative("tests_language", true));
        registerBuiltInApp(Module.carpetNative("tests_world", true));
        registerBuiltInApp(Module.carpetNative("tests_entities", true));
        registerBuiltInApp(Module.carpetNative("tests_player", true));
        registerBuiltInApp(Module.carpetNative("tests_inventory", true));
        registerBuiltInApp(Module.carpetNative("tests_menus", true));
        registerBuiltInApp(Module.carpetNative("tests_auxiliary", true));
        registerBuiltInApp(Module.carpetNative("tests_shapes", true));
    }

    public CarpetScriptServer(MinecraftServer server)
    {
        // apps are looked up in the world's scripts folder, then getModule also checks the global folder and bundled apps
        super(scriptsFolder(server), modulePath(server), false);
        this.server = server;
        init();
    }

    private static Path scriptsFolder(MinecraftServer server)
    {
        return server.getWorldPath(LevelResource.ROOT).resolve("scripts");
    }

    private static List<Path> modulePath(MinecraftServer server)
    {
        // a controller app file, outside of the world, is found in its own folder, with what it imports from there
        Path controllerAppFolder = LaunchOptions.controllerAppFolder();
        return controllerAppFolder == null ? List.of(scriptsFolder(server)) : List.of(controllerAppFolder, scriptsFolder(server));
    }

    private void init()
    {
        events = new CarpetEventServer(this);
        modules = new HashMap<>();
        unloadableModules = new HashSet<>();
        tickStart = 0L;
        stopAll = false;
        holyMoly = Vanilla.Commands_getDispatcher(server.getCommands()).getRoot().getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet());
        globalHost = CarpetScriptHost.create(this, null, false, null, p -> true, false, null, Expression.LoadOverride.DEFAULT);
    }

    public void initializeForWorld()
    {
        if (Vanilla.MinecraftServer_doScriptsAutoload(server))
        {
            for (String moduleName : listAvailableModules(false))
            {
                addScriptHost(server.createCommandSourceStack(), moduleName, null, true, true, false, null, Expression.LoadOverride.DEFAULT);
            }
        }
        CarpetEventServer.Event.START.onTick(server);
        ControllerApp.start(this);
    }

    @Override
    public Module getModule(String name, boolean allowLibraries)
    {
        try
        {
            Path folder = scriptsFolder(server);
            if (!Files.exists(folder))
            {
                Files.createDirectories(folder);
            }
            Module worldModule = super.getModule(name, allowLibraries);
            if (worldModule != null)
            {
                return worldModule;
            }

            Module globalModule = fetchGlobalModule(server, name, allowLibraries);
            if (globalModule != null)
            {
                return globalModule;
            }
        }
        catch (IOException e)
        {
            LOG.error("Exception while loading the app: ", e);
        }
        for (Module moduleData : bundledModuleData)
        {
            if (moduleData.name().equalsIgnoreCase(name) && (allowLibraries || !moduleData.library()))
            {
                return moduleData;
            }
        }
        return null;
    }

    public static @Nullable Module fetchGlobalModule(MinecraftServer server, String name, boolean allowLibraries) throws IOException
    {
        Path globalFolder = Carpet.fetchGlobalPath(server);
        if (globalFolder == null)
        {
            return null;
        }
        if (!Files.exists(globalFolder))
        {
            Files.createDirectories(globalFolder);
        }
        try (Stream<Path> folderWalker = Files.walk(globalFolder))
        {
            Optional<Path> scriptPath = folderWalker.filter(script -> isModuleFile(script, name, allowLibraries)).findFirst();
            if (scriptPath.isPresent())
            {
                return Module.fromPath(scriptPath.get());
            }
        }
        return null;
    }

    public static void addGlobalModules(final MinecraftServer server, final List<String> moduleNames, boolean includeBuiltIns) throws IOException
    {
        if (!includeBuiltIns)
        {
            return;
        }
        final Path globalScripts = Carpet.fetchGlobalPath(server);
        if (globalScripts == null) {
            return;
        }
        if (!Files.exists(globalScripts))
        {
            Files.createDirectories(globalScripts);
        }
        try (Stream<Path> folderWalker = Files.walk(globalScripts, FileVisitOption.FOLLOW_LINKS))
        {
            folderWalker
                    .filter(f -> f.toString().endsWith(".sc"))
                    .forEach(f -> moduleNames.add(f.getFileName().toString().replaceFirst("\\.sc$", "").toLowerCase(Locale.ROOT)));
        }
    }

    public Module getRuleModule(String name)
    {
        for (Module moduleData : ruleModuleData)
        {
            if (moduleData.name().equalsIgnoreCase(name))
            {
                return moduleData;
            }
        }
        return null;
    }

    public List<String> listAvailableModules(boolean includeBuiltIns)
    {
        List<String> moduleNames = new ArrayList<>();
        if (includeBuiltIns)
        {
            for (Module mi : bundledModuleData)
            {
                if (!mi.library() && !mi.name().endsWith("_beta") && !hiddenBundledModules.contains(mi))
                {
                    moduleNames.add(mi.name());
                }
            }
        }
        try
        {
            Path worldScripts = scriptsFolder(server);
            if (!Files.exists(worldScripts))
            {
                Files.createDirectories(worldScripts);
            }
            try (Stream<Path> folderLister = Files.list(worldScripts))
            {
                folderLister
                        .filter(f -> f.toString().endsWith(".sc"))
                        .forEach(f -> moduleNames.add(f.getFileName().toString().replaceFirst("\\.sc$", "").toLowerCase(Locale.ROOT)));
            }

            addGlobalModules(server, moduleNames, includeBuiltIns);

        }
        catch (IOException e)
        {
            LOG.error("Exception while searching for apps: ", e);
        }
        return moduleNames;
    }

    public CarpetScriptHost getAppHostByName(String name)
    {
        return name == null ? globalHost : modules.get(name);
    }

    public int addScriptHost(CommandSourceStack source, String name, @Nullable Predicate<CommandSourceStack> commandValidator,
                                 boolean perPlayer, boolean autoload, boolean isRuleApp, AppStoreManager.StoreNode installer, Expression.LoadOverride override)
    {
        Runnable token = Carpet.startProfilerSection("Scarpet load");
        if (commandValidator == null)
        {
            commandValidator = Commands.hasPermission(CommandPermissionLevels.LEVEL_ALL);
        }
        long start = System.nanoTime();
        name = name.toLowerCase(Locale.ROOT);
        if (!ControllerApp.mayControl(source, name))
        {
            return 0;
        }
        boolean reload = false;
        if (modules.containsKey(name))
        {
            if (isRuleApp)
            {
                return 0;
            }
            removeScriptHost(source, name, false, isRuleApp);
            reload = true;
        }
        Module module = isRuleApp ? getRuleModule(name) : getModule(name, false);
        if (module == null)
        {
            Carpet.Messenger_message(source, "r Failed to add " + name + " app: App not found");
            return 0;
        }
        CarpetScriptHost newHost;
        try
        {
            newHost = CarpetScriptHost.create(this, module, perPlayer, source, commandValidator, isRuleApp, installer, override);
        }
        catch (LoadException e)
        {
            Carpet.Messenger_message(source, "r Failed to add " + name + " app" + (e.getMessage() == null ? "" : ": " + e.getMessage()));
            return 0;
        }

        modules.put(name, newHost);
        if (!isRuleApp)
        {
            unloadableModules.add(name);
        }

        if (autoload && !newHost.persistenceRequired)
        {
            removeScriptHost(source, name, false, false);
            return 0;
        }
        String action = (installer != null) ? (reload ? "reinstalled" : "installed") : (reload ? "reloaded" : "loaded");

        String finalName = name;
        Boolean isCommandAdded = newHost.addAppCommands(s -> {
            if (!isRuleApp)
            {
                Carpet.Messenger_message(source, "r Failed to add app '" + finalName + "': ", s);
            }
        });
        if (isCommandAdded == null) // error should be dispatched
        {
            removeScriptHost(source, name, false, isRuleApp);
            return 0;
        }
        else if (isCommandAdded)
        {
            Vanilla.MinecraftServer_notifyPlayersCommandsChanged(server);
            if (!isRuleApp)
            {
                Carpet.Messenger_message(source, "gi " + name + " app " + action + " with /" + name + " command");
            }
        }
        else
        {
            if (!isRuleApp)
            {
                Carpet.Messenger_message(source, "gi " + name + " app " + action);
            }
        }

        if (newHost.isPerUser())
        {
            // that will provide player hosts right at the startup
            for (ServerPlayer player : source.getServer().getPlayerList().getPlayers())
            {
                newHost.retrieveForExecution(player.createCommandSourceStack(), player);
            }
        }
        else
        {
            // global app - calling start now.
            FunctionValue onStart = newHost.getFunction("__on_start");
            if (onStart != null)
            {
                newHost.callNow(onStart, Collections.emptyList());
            }
        }
        token.run();
        long end = System.nanoTime();
        LOG.info("App {} loaded in {} ms", name, (end - start) / 1000000);
        return 1;
    }

    public boolean isInvalidCommandRoot(String appName)
    {
        return holyMoly.contains(appName);
    }


    public boolean removeScriptHost(CommandSourceStack source, String name, boolean notifySource, boolean isRuleApp)
    {
        name = name.toLowerCase(Locale.ROOT);
        if (!ControllerApp.mayControl(source, name))
        {
            return false;
        }
        if (!modules.containsKey(name) || (!isRuleApp && !unloadableModules.contains(name)))
        {
            if (notifySource)
            {
                Carpet.Messenger_message(source, "r No such app found: ", "wb  " + name);
            }
            return false;
        }
        // stop all events associated with name
        CarpetScriptHost host = modules.remove(name);
        events.removeAllHostEvents(host);
        host.onClose();
        if (host.hasCommand)
        {
            Vanilla.Commands_unregisterCommand(server.getCommands(), name);
        }
        if (!isRuleApp)
        {
            unloadableModules.remove(name);
        }
        Vanilla.MinecraftServer_notifyPlayersCommandsChanged(server);
        if (notifySource)
        {
            Carpet.Messenger_message(source, "gi Removed " + name + " app");
        }
        return true;
    }

    public boolean uninstallApp(CommandSourceStack source, String name)
    {
        try
        {
            name = name.toLowerCase(Locale.ROOT);
            if (!ControllerApp.mayControl(source, name))
            {
                return false;
            }
            Path folder = server.getWorldPath(LevelResource.ROOT).resolve("scripts/trash");
            if (!Files.exists(folder))
            {
                Files.createDirectories(folder);
            }
            if (!Files.exists(folder.getParent().resolve(name + ".sc")))
            {
                Carpet.Messenger_message(source, "App doesn't exist in the world scripts folder, so can only be unloaded");
                return false;
            }
            removeScriptHost(source, name, false, false);
            Files.move(folder.getParent().resolve(name + ".sc"), folder.resolve(name + ".sc"), StandardCopyOption.REPLACE_EXISTING);
            Carpet.Messenger_message(source, "gi Removed " + name + " app");
            return true;
        }
        catch (IOException exc)
        {
            Carpet.Messenger_message(source, "rb Failed to uninstall the app");
        }
        return false;
    }

    public void tick()
    {
        Runnable token;
        token = Carpet.startProfilerSection("Scarpet schedule");
        events.handleEvents.getWhileDisabled(() -> {
            events.tick();
            return null;
        });
        token.run();
        token = Carpet.startProfilerSection("Scarpet app data");
        for (CarpetScriptHost host : modules.values())
        {
            host.tick();
        }
        token.run();
        ControllerApp.tick(this);
    }

    public void onClose()
    {
        CarpetEventServer.Event.SHUTDOWN.onTick(server);
        for (CarpetScriptHost host : modules.values())
        {
            host.onClose();
            events.removeAllHostEvents(host);
        }
        stopAll = true;
    }

    public void onPlayerJoin(ServerPlayer player)
    {
        PLAYER_CONNECTS.onPlayerEvent(player);
        modules.values().forEach(h ->
        {
            if (h.isPerUser())
            {
                try
                {
                    h.retrieveOwnForExecution(player.createCommandSourceStack());
                }
                catch (CommandSyntaxException ignored)
                {
                }
            }
        });
    }

    @Override
    public boolean debugStackTraces()
    {
        return Carpet.isDebugEnabled();
    }

    @Override
    public String scarpetVersion()
    {
        return Carpet.getCarpetVersion();
    }

    public void onPlayerLoggedOut(ServerPlayer player, Component reason)
    {
        if (PLAYER_DISCONNECTS.isNeeded())
        {
            PLAYER_DISCONNECTS.onPlayerMessage(player, reason.getContents().toString());
        }
    }

    private record TransferData(boolean perUser, Predicate<CommandSourceStack> commandValidator,
                                boolean isRuleApp, Expression.LoadOverride override)
    {
        private TransferData(CarpetScriptHost host)
        {
            this(host.isPerUser(), host.commandValidator, host.isRuleApp, host.loadOverrides);
        }
    }

    public void reload(MinecraftServer server)
    {
        Map<String, TransferData> apps = new HashMap<>();
        modules.forEach((s, h) -> apps.put(s, new TransferData(h)));
        apps.keySet().forEach(s -> removeScriptHost(server.createCommandSourceStack(), s, false, false));
        CarpetEventServer.Event.clearAllBuiltinEvents();
        init();
        apps.forEach((s, data) -> addScriptHost(server.createCommandSourceStack(), s, data.commandValidator, data.perUser, false, data.isRuleApp, null, data.override));
    }

    public void reAddCommands()
    {
        modules.values().forEach(host -> host.addAppCommands(s -> {
        }));
    }

    private static boolean bootstrapDone = false;
    public static void parseFunctionClasses()
    {
        if (bootstrapDone) return;
        bootstrapDone = true;
        ExpressionException.prepareForDoom(); // see fc-#1172
        Carpet.Messenger_compose("foo bar"); // same for the chat formatting used to report errors

        // only API part for now. once Pure scarpet needs / wants annotations, we will take care of splitting deps so it can be applied independently from Minecraft
        AnnotationParser.parseFunctionClass(Auxiliary.class);
        AnnotationParser.parseFunctionClass(BlockIterators.class);
        AnnotationParser.parseFunctionClass(Entities.class);
        AnnotationParser.parseFunctionClass(Inventories.class);
        AnnotationParser.parseFunctionClass(Scoreboards.class);
        AnnotationParser.parseFunctionClass(Threading.class);
        AnnotationParser.parseFunctionClass(WorldAccess.class);
    }
}
