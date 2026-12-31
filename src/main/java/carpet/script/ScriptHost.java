package carpet.script;

import carpet.script.argument.FileArgument;
import carpet.script.exception.ExitStatement;
import carpet.script.exception.ExpressionException;
import carpet.script.exception.IntegrityException;
import carpet.script.exception.InternalExpressionException;
import carpet.script.value.FunctionValue;
import carpet.script.value.NumericValue;
import carpet.script.value.StringValue;
import carpet.script.value.Value;
import com.google.gson.JsonElement;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Hosts a scarpet app, running it the way it works outside of Minecraft.
 * Implementations running in a game override the parts that work differently there.
 */
public class ScriptHost
{
    private static final Map<Long, Random> randomizers = new Long2ObjectOpenHashMap<>();

    public static Thread mainThread = null;
    private final Map<Value, ThreadPoolExecutor> executorServices = new HashMap<>();
    private final Map<Value, Object> locks = new ConcurrentHashMap<>();
    private final ScriptServer scriptServer;
    protected boolean inTermination = false;
    public boolean strict;
    public Expression.LoadOverride loadOverrides;
    public Expression.@Nullable ExpressionNode root;

    private final Set<String> deprecations = new HashSet<>();

    public Random getRandom(long aLong)
    {
        if (randomizers.size() > 65536)
        {
            randomizers.clear();
        }
        return randomizers.computeIfAbsent(aLong, seed -> new Random(seed));
    }

    public boolean resetRandom(long aLong)
    {
        return randomizers.remove(aLong) != null;
    }

    public Path resolveScriptFile(String suffix)
    {
        return scriptServer.resolveResource(suffix);
    }

    // Files of the file functions, see FileArgument. The default app, without a module, can only use shared ones.

    public boolean removeResourceFile(FileArgument fdesc)
    {
        return (!isDefaultApp() || fdesc.isShared) && fdesc.dropExistingFile(main);
    }

    public boolean appendLogFile(FileArgument fdesc, List<String> data)
    {
        return (!isDefaultApp() || fdesc.isShared) && fdesc.appendToTextFile(main, data);
    }

    public @Nullable List<String> readTextResource(FileArgument fdesc)
    {
        return isDefaultApp() && !fdesc.isShared ? null : fdesc.listFile(main);
    }

    public @Nullable JsonElement readJsonFile(FileArgument fdesc)
    {
        return isDefaultApp() && !fdesc.isShared ? null : fdesc.readJsonFile(main);
    }

    public @Nullable Stream<String> listFolder(FileArgument fdesc)
    {
        return isDefaultApp() && !fdesc.isShared ? null : fdesc.listFolder(main);
    }

    /**
     * Called when code of this app calls {@code exit()}, right before it ends the call it's in.
     * Outside of the game, the one running the program handles it, see {@link carpet.script.exception.ExitStatement}.
     */
    public void exitCalled(Value value)
    {
    }

    /**
     * Reads an {@code nbt} file. NBT is Minecraft's format, so outside of the game this fails.
     *
     * @return the tag in the file, or {@code null} if there's no such file
     */
    public Value readNbtFile(FileArgument fdesc)
    {
        throw new InternalExpressionException("'nbt' files can only be used in Minecraft");
    }

    /**
     * Writes a value to an {@code nbt} file. NBT is Minecraft's format, so outside of the game this fails.
     *
     * @return whether the file could be written
     */
    public boolean writeNbtFile(FileArgument fdesc, Value value)
    {
        throw new InternalExpressionException("'nbt' files can only be used in Minecraft");
    }

    public boolean canSynchronouslyExecute()
    {
        return true;
    }

    public static class ModuleData
    {
        private Module parent;
        public final Map<String, FunctionValue> globalFunctions = new Object2ObjectOpenHashMap<>();
        public final Map<String, LazyValue> globalVariables = new Object2ObjectOpenHashMap<>();
        public final Map<String, ModuleData> functionImports = new Object2ObjectOpenHashMap<>(); // imported functions string to module
        public final Map<String, ModuleData> globalsImports = new Object2ObjectOpenHashMap<>(); // imported global variables string to module
        public final Map<String, ModuleData> futureImports = new Object2ObjectOpenHashMap<>(); // imports not known before used

        public ModuleData(Module parent, ModuleData other)
        {
            super();
            // imports are just pointers, but they still point to the wrong modules (point to the parent)
            this.parent = parent;
            globalFunctions.putAll(other.globalFunctions);
            other.globalVariables.forEach((key, value) ->
            {
                Value var = value.evalValue(null);
                Value copy = var.deepcopy();
                copy.boundVariable = var.boundVariable;
                globalVariables.put(key, (c, t) -> copy);
            });
        }

        public void setImportsBasedOn(ScriptHost host, ModuleData other)
        {
            // fixing imports
            other.functionImports.forEach((name, targetData) -> {
                functionImports.put(name, host.moduleData.get(targetData.parent));
            });
            other.globalsImports.forEach((name, targetData) -> {
                globalsImports.put(name, host.moduleData.get(targetData.parent));
            });
            other.futureImports.forEach((name, targetData) -> {
                futureImports.put(name, host.moduleData.get(targetData.parent));
            });

        }

        public ModuleData(Module parent)
        {
            this.parent = parent;
        }
    }

    protected final Map<String, ScriptHost> userHosts = new Object2ObjectOpenHashMap<>();
    private final Map<Module, ModuleData> moduleData = new HashMap<>(); // marking imports
    private final Map<String, Module> modules = new HashMap<>();

    public ScriptHost parent;
    protected boolean perUser;
    public String user;

    public String getName()
    {
        return main == null ? null : main.name();
    }

    public String getVisualName()
    {
        return main == null ? "built-in default app" : main.name();
    }

    public boolean isDefaultApp()
    {
        return main == null;
    }


    public final @Nullable Module main;

    @FunctionalInterface
    public interface ErrorSnooper
    {
        List<String> apply(Expression expression, Token token, Context context, String message);
    }

    public ErrorSnooper errorSnooper = null;

    public ScriptHost(@Nullable Module code, ScriptServer scriptServer, boolean perUser, @Nullable ScriptHost parent, Expression.LoadOverride loadOverrides)
    {
        this.parent = parent;
        this.main = code;
        this.perUser = perUser;
        this.user = null;
        this.strict = false;
        this.loadOverrides = loadOverrides;
        this.scriptServer = scriptServer;
        ModuleData moduleData = new ModuleData(code);
        initializeModuleGlobals(moduleData);
        this.moduleData.put(code, moduleData);
        this.modules.put(code == null ? null : code.name(), code);
        mainThread = Thread.currentThread();
    }

    private void initializeModuleGlobals(ModuleData md)
    {
    }

    public void importModule(Context c, String moduleName)
    {
        if (modules.containsKey(moduleName.toLowerCase(Locale.ROOT)))
        {
            return;  // aready imported
        }
        Module module = getModuleOrLibraryByName(moduleName);
        if (modules.containsKey(module.name()))
        {
            return;  // aready imported, once again, in case some discrepancies in names?
        }
        modules.put(module.name(), module);
        ModuleData data = new ModuleData(module);
        initializeModuleGlobals(data);
        moduleData.put(module, data);
        runModuleCode(c, module);
        //moduleData.remove(module); // we are pooped already, but doesn't hurt to clean that up.
        //modules.remove(module.getName());
        //throw new InternalExpressionException("Failed to import a module "+moduleName);
    }

    public void importNames(Context c, Module targetModule, String sourceModuleName, List<String> identifiers)
    {
        if (!moduleData.containsKey(targetModule))
        {
            throw new InternalExpressionException("Cannot import to module that doesn't exist");
        }
        Module source = modules.get(sourceModuleName);
        ModuleData sourceData = moduleData.get(source);
        ModuleData targetData = moduleData.get(targetModule);
        if (sourceData == null || targetData == null)
        {
            throw new InternalExpressionException("Cannot import from module that is not imported");
        }
        for (String identifier : identifiers)
        {
            if (sourceData.globalFunctions.containsKey(identifier))
            {
                targetData.functionImports.put(identifier, sourceData);
            }
            else if (sourceData.globalVariables.containsKey(identifier))
            {
                targetData.globalsImports.put(identifier, sourceData);
            }
            else
            {
                targetData.futureImports.put(identifier, sourceData);
            }
        }
    }

    public Stream<String> availableImports(String moduleName)
    {
        Module source = modules.get(moduleName);
        ModuleData sourceData = moduleData.get(source);
        if (sourceData == null)
        {
            throw new InternalExpressionException("Cannot import from module that is not imported");
        }
        return Stream.concat(
                globalVariableNames(source, s -> s.startsWith("global_")),
                globalFunctionNames(source, s -> true)
        ).distinct().sorted();
    }

    /**
     * Finds a module to import, see {@link ScriptServer#getModule(String, boolean)}
     */
    protected Module getModuleOrLibraryByName(String name)
    {
        Module module = scriptServer.getModule(name, true);
        if (module == null)
        {
            throw new InternalExpressionException("Unable to locate package: " + name);
        }
        return module;
    }

    /**
     * Runs the top level code of an imported module
     */
    protected void runModuleCode(Context c, Module module)
    {
        load(module);
    }

    /**
     * Runs the top level code of a module in this host, defining its functions and global variables
     *
     * @return the root of the parse tree of the module
     * @throws ExitStatement if the code calls {@code exit()}, see {@link #execute(Expression)}
     */
    public Expression.ExpressionNode load(Module module)
    {
        Expression expression = new Expression(module.code());
        expression.asAModule(module);
        expression.asATextSource();
        return execute(expression).getRight();
    }

    /**
     * Runs code in this host, compiled in the mode the host was loaded with
     *
     * @return the result of the code and the root of its parse tree
     * @throws ExitStatement if the code calls {@code exit()}, which ends the whole program, with the value passed to it
     */
    public Pair<Value, Expression.ExpressionNode> execute(Expression expression)
    {
        return execute(expression, new Context(this));
    }

    /**
     * Runs code in this host like {@link #execute(Expression)}, in a given context, e.g. one shared by several pieces
     * of code, so that variables set by one keep their values for the next ones
     */
    public Pair<Value, Expression.ExpressionNode> execute(Expression expression, Context context)
    {
        return expression.executeUntilExit(context, loadOverrides);
    }

    public @Nullable FunctionValue getFunction(String name)
    {
        return getFunction(main, name);
    }

    /**
     * Calls a function of this app by name from outside of scarpet code, like {@code /script invoke} does, with arguments
     * given as text: numbers, 'quoted strings' or names of the app's global variables
     *
     * @param leading values passed before the ones read from {@code arguments}
     * @throws InternalExpressionException if there's no such function, or the arguments don't fit it, before it runs
     * @throws ExitStatement if the function calls {@code exit()}, see {@link #execute(Expression)}
     */
    public Value invoke(Context context, String call, List<LazyValue> leading, String arguments)
    {
        FunctionValue function = getFunction(call);
        if (function == null)
        {
            throw new InternalExpressionException("Couldn't find function '" + call + "' in app '" + getVisualName() + "'");
        }
        List<LazyValue> argv = new ArrayList<>(leading);
        argv.addAll(parseCallArguments(arguments));
        checkCallArguments(call, function, argv);
        assertAppIntegrity(function.getModule());
        return function.getExpression().evaluateUntilExit(
                () -> function.lazyEval(context, Context.VOID, function.getExpression(), function.getToken(), argv),
                context,
                Context.VOID
        );
    }

    private List<LazyValue> parseCallArguments(String arguments)
    {
        List<LazyValue> argv = new ArrayList<>();
        String sign = "";
        for (Token tok : Tokenizer.simple(arguments).parseTokens())
        {
            switch (tok.type) {
                case VARIABLE -> {
                    LazyValue variable = getGlobalVariable(tok.surface);
                    if (variable != null) {
                        argv.add(variable);
                    }
                }
                case STRINGPARAM -> {
                    argv.add((c, t) -> new StringValue(tok.surface));
                    sign = "";
                }
                case LITERAL -> {
                    try {
                        String finalSign = sign;
                        argv.add((c, t) -> new NumericValue(finalSign + tok.surface));
                        sign = "";
                    } catch (NumberFormatException exception) {
                        throw new InternalExpressionException("Fail: " + sign + tok.surface + " seems like a number but it is" +
                                " not a number. Use quotes to ensure its a string");
                    }
                }
                case HEX_LITERAL -> {
                    try {
                        String finalSign = sign;
                        argv.add((c, t) -> new NumericValue(new BigInteger(finalSign + tok.surface.substring(2), 16).doubleValue()));
                        sign = "";
                    } catch (NumberFormatException exception) {
                        throw new InternalExpressionException("Fail: " + sign + tok.surface + " seems like a number but it is" +
                                " not a number. Use quotes to ensure its a string");
                    }
                }
                case OPERATOR, UNARY_OPERATOR -> {
                    if ((tok.surface.equals("-") || tok.surface.equals("-u")) && sign.isEmpty()) {
                        sign = "-";
                    } else {
                        throw new InternalExpressionException("Fail: operators, like " + tok.surface + " are not " +
                                "allowed in invoke");
                    }
                }
                case FUNCTION ->
                        throw new InternalExpressionException("Fail: passing functions like " + tok.surface + "() to invoke is " +
                                "not allowed");
                case OPEN_PAREN, COMMA, CLOSE_PAREN, MARKER ->
                        throw new InternalExpressionException("Fail: " + tok.surface + " is not allowed in invoke");
            }
        }
        return argv;
    }

    private static void checkCallArguments(String call, FunctionValue function, List<LazyValue> argv)
    {
        List<String> args = function.getArguments();
        if (argv.size() != args.size())
        {
            String error = "Fail: stored function " + call + " takes " + args.size() + " arguments, not " + argv.size() + ":\n";
            for (int i = 0; i < Math.max(argv.size(), args.size()); i++)
            {
                error += (i < args.size() ? args.get(i) : "??") + " => " + (i < argv.size() ? argv.get(i).evalValue(null).getString() : "??") + "\n";
            }
            throw new InternalExpressionException(error);
        }
    }

    public FunctionValue getAssertFunction(Module module, String name)
    {
        FunctionValue ret = getFunction(module, name);
        if (ret == null)
        {
            if (module == main)
            {
                throw new InternalExpressionException("Function '" + name + "' is not defined yet");
            }
            else
            {
                throw new InternalExpressionException("Function '" + name + "' is not defined nor visible by its name in the imported module '" + module.name() + "'");
            }
        }
        return ret;
    }

    private @Nullable FunctionValue getFunction(Module module, String name)
    {
        ModuleData local = getModuleData(module);
        FunctionValue ret = local.globalFunctions.get(name); // most uses would be from local scope anyways
        if (ret != null)
        {
            return ret;
        }
        ModuleData target = local.functionImports.get(name);
        if (target != null)
        {
            ret = target.globalFunctions.get(name);
            if (ret != null)
            {
                return ret;
            }
        }
        // not in local scope - will need to travel over import links
        target = local.futureImports.get(name);
        if (target == null)
        {
            return null;
        }
        target = findModuleDataFromFunctionImports(name, target, 0);
        if (target == null)
        {
            return null;
        }
        local.futureImports.remove(name);
        local.functionImports.put(name, target);
        return target.globalFunctions.get(name);
    }

    private @Nullable ModuleData findModuleDataFromFunctionImports(String name, ModuleData source, int ttl)
    {
        if (ttl > 64)
        {
            throw new InternalExpressionException("Cannot import " + name + ", either your imports are too deep or too loopy");
        }
        if (source.globalFunctions.containsKey(name))
        {
            return source;
        }
        if (source.functionImports.containsKey(name))
        {
            return findModuleDataFromFunctionImports(name, source.functionImports.get(name), ttl + 1);
        }
        if (source.futureImports.containsKey(name))
        {
            return findModuleDataFromFunctionImports(name, source.futureImports.get(name), ttl + 1);
        }
        return null;
    }

    public LazyValue getGlobalVariable(String name)
    {
        return getGlobalVariable(main, name);
    }

    public LazyValue getGlobalVariable(Module module, String name)
    {
        ModuleData local = getModuleData(module);
        LazyValue ret = local.globalVariables.get(name); // most uses would be from local scope anyways
        if (ret != null)
        {
            return ret;
        }
        ModuleData target = local.globalsImports.get(name);
        if (target != null)
        {
            ret = target.globalVariables.get(name);
            if (ret != null)
            {
                return ret;
            }
        }
        // not in local scope - will need to travel over import links
        target = local.futureImports.get(name);
        if (target == null)
        {
            return null;
        }
        target = findModuleDataFromGlobalImports(name, target, 0);
        if (target == null)
        {
            return null;
        }
        local.futureImports.remove(name);
        local.globalsImports.put(name, target);
        return target.globalVariables.get(name);
    }

    private ModuleData findModuleDataFromGlobalImports(String name, ModuleData source, int ttl)
    {
        if (ttl > 64)
        {
            throw new InternalExpressionException("Cannot import " + name + ", either your imports are too deep or too loopy");
        }
        if (source.globalVariables.containsKey(name))
        {
            return source;
        }
        if (source.globalsImports.containsKey(name))
        {
            return findModuleDataFromGlobalImports(name, source.globalsImports.get(name), ttl + 1);
        }
        if (source.futureImports.containsKey(name))
        {
            return findModuleDataFromGlobalImports(name, source.futureImports.get(name), ttl + 1);
        }
        return null;
    }

    public void delFunctionWithPrefix(Module module, String prefix)
    {
        ModuleData data = getModuleData(module);
        data.globalFunctions.entrySet().removeIf(e -> e.getKey().startsWith(prefix));
        data.functionImports.entrySet().removeIf(e -> e.getKey().startsWith(prefix));
    }

    public void delFunction(Module module, String funName)
    {
        ModuleData data = getModuleData(module);
        data.globalFunctions.remove(funName);
        data.functionImports.remove(funName);
    }

    public void delGlobalVariableWithPrefix(Module module, String prefix)
    {
        ModuleData data = getModuleData(module);
        data.globalVariables.entrySet().removeIf(e -> e.getKey().startsWith(prefix));
        data.globalsImports.entrySet().removeIf(e -> e.getKey().startsWith(prefix));
    }

    public void delGlobalVariable(Module module, String varName)
    {
        ModuleData data = getModuleData(module);
        data.globalVariables.remove(varName);
        data.globalsImports.remove(varName);
    }

    private ModuleData getModuleData(Module module)
    {
        ModuleData data = moduleData.get(module);
        if (data == null)
        {
            throw new IntegrityException("Module structure changed for the app. Did you reload the app with tasks running?");
        }
        return data;
    }

    protected void assertAppIntegrity(Module module)
    {
        getModuleData(module);
    }

    public void addUserDefinedFunction(Context ctx, Module module, String name, FunctionValue fun)
    {
        getModuleData(module).globalFunctions.put(name, fun);
    }

    public void setGlobalVariable(Module module, String name, LazyValue lv)
    {
        getModuleData(module).globalVariables.put(name, lv);
    }

    public Stream<String> globalVariableNames(Module module, Predicate<String> predicate)
    {
        return Stream.concat(Stream.concat(
                getModuleData(module).globalVariables.keySet().stream(),
                getModuleData(module).globalsImports.keySet().stream()
        ), getModuleData(module).futureImports.keySet().stream().filter(s -> s.startsWith("global_"))).filter(predicate);
    }

    public Stream<String> globalFunctionNames(Module module, Predicate<String> predicate)
    {
        return Stream.concat(Stream.concat(
                getModuleData(module).globalFunctions.keySet().stream(),
                getModuleData(module).functionImports.keySet().stream()
        ), getModuleData(module).futureImports.keySet().stream().filter(s -> !s.startsWith("global_"))).filter(predicate);
    }

    /**
     * @return names of functions of a module that {@code /script globals} lists, in order: hidden ones, starting
     * with {@code __}, only if {@code all}. Unused imports are listed too, but don't have a function.
     */
    public Stream<String> listedFunctionNames(Module module, boolean all)
    {
        return globalFunctionNames(module, name -> all || !name.startsWith("__")).sorted();
    }

    /**
     * @return names of global variables of a module that {@code /script globals} lists, in order.
     * Unused imports are listed too, but don't have a variable.
     */
    public Stream<String> listedGlobalVariableNames(Module module)
    {
        return globalVariableNames(module, name -> name.startsWith("global_")).sorted();
    }

    public ScriptHost retrieveForExecution(String /*Nullable*/ user)
    {
        if (!perUser)
        {
            return this;
        }
        ScriptHost oldUserHost = userHosts.get(user);
        if (oldUserHost != null)
        {
            return oldUserHost;
        }
        ScriptHost userHost = this.duplicate();
        userHost.user = user;
        this.setupUserHost(userHost);
        userHosts.put(user, userHost);
        return userHost;
    }

    protected void setupUserHost(ScriptHost host)
    {
        // adding imports
        host.modules.putAll(this.modules);
        this.moduleData.forEach((key, value) -> host.moduleData.put(key, new ModuleData(key, value)));
        // fixing imports
        host.moduleData.forEach((module, data) -> data.setImportsBasedOn(host, this.moduleData.get(data.parent)));
        host.root = this.root;
    }

    public static final Logger LOGGER = LoggerFactory.getLogger(ScriptHost.class);

    public synchronized void handleExpressionException(String msg, ExpressionException exc)
    {
        LOGGER.error("{}", msg, exc);
    }

    /**
     * Creates the host of one user of a per user app
     */
    protected ScriptHost duplicate()
    {
        return new ScriptHost(main, scriptServer, false, this, loadOverrides);
    }

    public Object getLock(Value name)
    {
        return locks.computeIfAbsent(name, n -> new Object());
    }

    public ThreadPoolExecutor getExecutor(Value pool)
    {
        if (inTermination)
        {
            return null;
        }
        return executorServices.computeIfAbsent(pool, v -> (ThreadPoolExecutor) Executors.newCachedThreadPool());
    }

    public int taskCount()
    {
        return executorServices.values().stream().map(ThreadPoolExecutor::getActiveCount).reduce(0, Integer::sum);
    }

    public int taskCount(Value pool)
    {
        return executorServices.containsKey(pool) ? executorServices.get(pool).getActiveCount() : 0;
    }

    public void onClose()
    {
        inTermination = true;
        executorServices.values().forEach(ThreadPoolExecutor::shutdown);
        for (ScriptHost uh : userHosts.values())
        {
            uh.onClose();
        }
        if (taskCount() > 0)
        {
            executorServices.values().forEach(e -> {
                ExecutorService stopper = Executors.newSingleThreadExecutor();
                stopper.submit(() -> {
                    try
                    {
                        // Wait a while for existing tasks to terminate
                        if (!e.awaitTermination(1500, TimeUnit.MILLISECONDS))
                        {
                            e.shutdownNow(); // Cancel currently executing tasks
                            // Wait a while for tasks to respond to being cancelled
                            if (!e.awaitTermination(1500, TimeUnit.MILLISECONDS))
                            {
                                ScriptServer.LOG.error("Failed to stop app's thread");
                            }
                        }
                    }
                    catch (InterruptedException ie)
                    {
                        // (Re-)Cancel if current thread also interrupted
                        e.shutdownNow();
                        // Preserve interrupt status
                        Thread.currentThread().interrupt();
                    }
                    stopper.shutdown();
                    stopper.shutdownNow();
                });
            });
        }
    }

    public void setPerPlayer(boolean isPerUser)
    {
        perUser = isPerUser;
    }

    public boolean isPerUser()
    {
        return perUser;
    }

    public Set<String> getUserList()
    {
        return userHosts.keySet();
    }


    public void resetErrorSnooper()
    {
        errorSnooper = null;
    }

    public static final Logger DEPRECATION_LOG = LoggerFactory.getLogger("Scarpet Deprecation Warnings");

    public boolean issueDeprecation(String feature)
    {
        if (deprecations.contains(feature))
        {
            return false;
        }
        deprecations.add(feature);
        DEPRECATION_LOG.warn("App '{}' uses '{}', which is deprecated for removal. Check the docs for a replacement", getVisualName(), feature);
        return true;
    }

    public ScriptServer scriptServer()
    {
        return scriptServer;
    }
}
