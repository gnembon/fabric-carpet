package carpet.script.core.standalone;

import carpet.script.core.Context;
import carpet.script.core.ExplainLayout;
import carpet.script.core.Expression;
import carpet.script.core.LazyValue;
import carpet.script.core.Module;
import carpet.script.core.ScriptHost;
import carpet.script.core.ScriptServer;
import carpet.script.core.Token;
import carpet.script.core.exception.ExitStatement;
import carpet.script.core.exception.ExpressionException;
import carpet.script.core.exception.InternalExpressionException;
import carpet.script.core.value.FunctionValue;
import carpet.script.core.value.ListValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.StyledTextValue;
import carpet.script.core.value.Value;

import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs scarpet code outside of Minecraft, see {@link CommandLine#HELP} for usage
 */
public final class ScarpetMain
{
    private static final int SUCCESS = 0;
    private static final int SCRIPT_ERROR = 1;
    private static final int USAGE_ERROR = 2;

    private final InputStream in;
    private final PrintStream out;
    private final PrintStream err;

    private ScarpetMain(InputStream in, PrintStream out, PrintStream err)
    {
        this.in = in;
        this.out = out;
        this.err = err;
    }

    public static void main(String[] args)
    {
        // logs go to stderr through StderrLoggerProvider. It's named here, rather than in META-INF/services, which would make
        // it the provider in the game too, where these classes ship as well. WARN keeps SLF4J from announcing it on each run
        System.getProperties().putIfAbsent("slf4j.provider", StderrLoggerProvider.class.getName());
        System.getProperties().putIfAbsent("slf4j.internal.verbosity", "WARN");
        int status = new ScarpetMain(System.in, System.out, System.err).run(args);
        System.out.flush();
        System.err.flush();
        // also stops any task threads still left running by the script
        System.exit(status);
    }

    int run(String[] args)
    {
        CommandLine options;
        try
        {
            options = CommandLine.parse(args);
        }
        catch (CommandLine.UsageException e)
        {
            return usageError(e.getMessage());
        }
        if (options.help)
        {
            out.print(CommandLine.HELP);
            return SUCCESS;
        }
        if (options.version)
        {
            String version = new ScriptServer(Path.of(""), List.of(), false).scarpetVersion();
            out.println("scarpet " + (version == null ? "(development build)" : version));
            return SUCCESS;
        }

        Path base = Path.of("").toAbsolutePath();
        Module main = null;
        try
        {
            if (options.scriptFromStdin())
            {
                main = new Module("stdin", new String(in.readAllBytes(), StandardCharsets.UTF_8), false);
            }
            else if (options.script != null)
            {
                Path script = Path.of(options.script).toAbsolutePath();
                if (!Files.isRegularFile(script))
                {
                    return usageError("can't read " + options.script + ": no such file");
                }
                main = Module.fromPath(script);
                base = script.getParent();
            }
        }
        catch (IOException | IllegalArgumentException e)
        {
            return usageError("can't read " + (options.script == null ? "standard input" : options.script) + ": " + e.getMessage());
        }

        List<Path> modulePath = new ArrayList<>();
        modulePath.add(base);
        modulePath.addAll(options.libraries);
        ScriptHost host = new ScriptHost(main, new ScriptServer(base, modulePath, options.debug), false, null, options.loadMode);
        try
        {
            Value arguments = ListValue.wrap((options.invoke == null ? options.arguments : List.<String>of()).stream().<Value>map(StringValue::new)).bindTo("global_args");
            host.setGlobalVariable(main, "global_args", (c, t) -> arguments);
            return execute(options, host, main);
        }
        catch (CommandLine.UsageException e)
        {
            return usageError(e.getMessage());
        }
        catch (ExitStatement exit)
        {
            return exitStatus(exit.value());
        }
        catch (ExpressionException | ArithmeticException | StackOverflowError e)
        {
            reportError(options, e);
            return SCRIPT_ERROR;
        }
        finally
        {
            host.onClose();
        }
    }

    private int execute(CommandLine options, ScriptHost host, @Nullable Module main) throws CommandLine.UsageException
    {
        if (options.explain)
        {
            printTokens(explain(options, host, main));
            return SUCCESS;
        }
        try
        {
            if (main != null)
            {
                host.root = host.load(main);
            }
            if (options.execute != null)
            {
                Expression expression = new Expression(options.execute);
                expression.asAModule(main);
                printResult(options, host.execute(expression).getLeft());
            }
            else if (options.invoke != null)
            {
                printResult(options, invoke(host, options.invoke, options.arguments));
            }
            else if (options.globals)
            {
                printGlobals(host, main, options.all);
            }
        }
        catch (ExpressionException | ArithmeticException | StackOverflowError e)
        {
            if (!options.interactive)
            {
                throw e;
            }
            // like with python -i, the prompt still opens, e.g. to look into what went wrong
            reportError(options, e);
        }
        return options.interactive ? interact(options, host, main) : SUCCESS;
    }

    /**
     * Reads code from a prompt and runs it inside the app, entry by entry, until {@code exit()} or the end of the input
     */
    private int interact(CommandLine options, ScriptHost host, @Nullable Module main)
    {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, promptCharset()));
        // shared by all entries, so that their variables keep their values
        Context context = new Context(host);
        StringBuilder entry = new StringBuilder();
        while (true)
        {
            // like python, prompts go to stderr, so that stdout carries just what the code prints
            err.print(entry.isEmpty() ? "> " : "... ");
            err.flush();
            String line;
            try
            {
                line = reader.readLine();
            }
            catch (IOException e)
            {
                err.println("scarpet: can't read standard input: " + e.getMessage());
                return USAGE_ERROR;
            }
            if (line == null)
            {
                err.println();
                return SUCCESS;
            }
            entry.append(line).append('\n');
            if (isIncomplete(entry))
            {
                continue;
            }
            String code = entry.toString();
            entry.setLength(0);
            if (code.isBlank())
            {
                continue;
            }
            Expression expression = new Expression(code);
            expression.asAModule(main);
            expression.asATextSource();
            try
            {
                printResult(options, host.execute(expression, context).getLeft());
            }
            catch (ExitStatement exit)
            {
                return exitStatus(exit.value());
            }
            catch (ExpressionException | ArithmeticException | StackOverflowError e)
            {
                reportError(options, e);
            }
        }
    }

    /**
     * Typed at a terminal, input comes in its encoding, which isn't UTF-8 everywhere, e.g. on Windows.
     * Otherwise it's read as UTF-8, like scripts are.
     */
    private Charset promptCharset()
    {
        Console console = System.console();
        if (in == System.in && console != null && console.isTerminal())
        {
            return Charset.forName(System.getProperty("stdin.encoding", "UTF-8"), console.charset());
        }
        return StandardCharsets.UTF_8;
    }

    /**
     * @return whether code has unclosed brackets or strings, so that the entry continues on the next line
     */
    private static boolean isIncomplete(CharSequence code)
    {
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < code.length(); i++)
        {
            char ch = code.charAt(i);
            if (inString)
            {
                if (ch == '\\')
                {
                    i++;
                }
                else if (ch == '\'')
                {
                    inString = false;
                }
            }
            else if (ch == '\'')
            {
                inString = true;
            }
            else if (ch == '/' && i + 1 < code.length() && code.charAt(i + 1) == '/')
            {
                // comments last until the end of the line
                while (i < code.length() && code.charAt(i) != '\n')
                {
                    i++;
                }
            }
            else if ("([{".indexOf(ch) >= 0)
            {
                depth++;
            }
            else if (")]}".indexOf(ch) >= 0)
            {
                depth--;
            }
        }
        return inString || depth > 0;
    }

    private static List<Token> explain(CommandLine options, ScriptHost host, @Nullable Module main)
    {
        // like /script explain: the expression is only used for the built in functions and to report errors
        Expression expression = new Expression("");
        expression.asAModule(main);
        Context context = new Context(host);
        if (options.execute != null)
        {
            return expression.explain(context, options.execute, null, options.explainStyle);
        }
        if (options.invoke != null)
        {
            host.root = host.load(main);
            return expression.explain(context, null, options.invoke, null);
        }
        return expression.explain(context, main.code(), null, options.explainStyle);
    }

    private static Value invoke(ScriptHost host, String call, List<String> arguments) throws CommandLine.UsageException
    {
        if (call.startsWith("__"))
        {
            throw new CommandLine.UsageException("hidden functions are only callable in scripts");
        }
        try
        {
            return host.invoke(new Context(host), call, List.of(), String.join(" ", arguments));
        }
        catch (InternalExpressionException e)
        {
            // the function couldn't be called with these arguments, errors while it runs are reported differently
            throw new CommandLine.UsageException(e.getMessage());
        }
    }

    private void printResult(CommandLine options, Value result)
    {
        if (!options.quiet && !result.isNull())
        {
            out.println(StyledTextValue.displayed(result));
        }
    }

    private void printGlobals(ScriptHost host, @Nullable Module main, boolean all)
    {
        String app = host.getVisualName();
        out.println("Stored functions in " + app + ":");
        host.listedFunctionNames(main, all).forEach(name -> {
            FunctionValue function = host.getFunction(name);
            if (function == null)
            {
                out.println(name + " - unused import");
            }
            else
            {
                Token token = function.getToken();
                out.println(function.fullName() + "  defined at: line " + (token.lineno + 1) + " pos " + (token.linepos + 1));
                function.getExpression().getExpressionSnippet(token).forEach(out::println);
            }
            out.println("----------------");
        });
        out.println();
        out.println("Global variables in " + app + ":");
        host.listedGlobalVariableNames(main).forEach(name -> {
            LazyValue variable = host.getGlobalVariable(name);
            out.println(variable == null ? name + " - unused import" : name + ": " + variable.evalValue(null).getPrettyString());
        });
    }

    /**
     * Prints tokens the way /script explain does, with 1-based line numbers
     */
    private void printTokens(List<Token> tokens)
    {
        int numberWidth = String.valueOf(ExplainLayout.lastLine(tokens) + 1).length();
        StringBuilder line = new StringBuilder();
        ExplainLayout.print(tokens, new ExplainLayout.Printer()
        {
            @Override
            public void startLine(int lineno, int indent)
            {
                flush(line);
                String number = String.valueOf(lineno + 1);
                line.append(" ".repeat(numberWidth - number.length())).append(number).append(" | ").append(" ".repeat(indent));
            }

            @Override
            public void token(Token token)
            {
                // tokens carry their own spacing in how they are displayed
                line.append(token.displayed());
                if (!token.comment.isEmpty())
                {
                    if (!line.isEmpty() && line.charAt(line.length() - 1) != ' ')
                    {
                        line.append(' ');
                    }
                    line.append("/* ").append(token.comment).append(" */ ");
                }
            }
        });
        flush(line);
    }

    private void flush(StringBuilder line)
    {
        if (!line.isEmpty())
        {
            out.println(line);
            line.setLength(0);
        }
    }
    /**
     * exit() ends the run with a status, see {@link ExitStatement#statusOf(Value)}, reporting error messages
     */
    private int exitStatus(Value value)
    {
        if (ExitStatement.isErrorMessage(value))
        {
            err.println(value.getString());
        }
        return ExitStatement.statusOf(value);
    }

    private void reportError(CommandLine options, Throwable error)
    {
        if (error instanceof ExpressionException e)
        {
            err.println(e.getMessage());
            for (FunctionValue function : e.stack)
            {
                Token token = function.getToken();
                err.println("  ... in " + function.fullName() + " /" + (token.lineno + 1) + ":" + (token.linepos + 1));
            }
            printDebugTrace(options, e);
        }
        else if (error instanceof ArithmeticException e)
        {
            err.println("Math doesn't compute... " + e.getMessage());
            printDebugTrace(options, e);
        }
        else
        {
            // a StackOverflowError, its trace would be too long to show
            err.println("Your thoughts are too deep");
        }
    }

    private void printDebugTrace(CommandLine options, Throwable e)
    {
        if (options.debug)
        {
            e.printStackTrace(err);
        }
    }

    private int usageError(String message)
    {
        err.println("scarpet: " + message);
        err.println("Try 'scarpet --help' for more information.");
        return USAGE_ERROR;
    }

}
