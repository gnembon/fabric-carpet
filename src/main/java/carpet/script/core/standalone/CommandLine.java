package carpet.script.core.standalone;

import carpet.script.core.Expression;

import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Options of the standalone scarpet interpreter, see {@link #HELP}
 */
final class CommandLine
{
    static final String HELP = """
            Usage: scarpet [OPTIONS] [SCRIPT | -] [ARGS...]
                   scarpet [OPTIONS] -e EXPR
                   scarpet [OPTIONS] -i [SCRIPT] [ARGS...]

            Runs scarpet code outside of Minecraft, with the core language only: there are
            no worlds, players, blocks, events or other in-game functions.

            SCRIPT is a .sc app or a .scl library. Its top-level code runs first, as
            /script load does in game. Use - or leave SCRIPT out (when there's no -e or -i)
            to read it from standard input, so `scarpet app.sc` and `scarpet < app.sc` are the same.
            The first argument that isn't an option is always SCRIPT, so with ARGS use -
            to read the script from standard input.

            Actions (at most one of -e, --invoke and --globals, then -i if given;
            default: run SCRIPT):
              -e, --execute EXPR      Evaluate EXPR and print its result. With SCRIPT, EXPR
                                      runs inside the loaded app, like /script in <app> run.
                                      Without SCRIPT it runs on its own, like /script run.
                  --invoke FN         Load SCRIPT, call its function FN with ARGS and print
                                      the result, like /script invoke. __hidden functions
                                      can't be invoked.
                  --globals           Load SCRIPT and list its functions, with where they are
                                      defined, and its global_ variables, like /script globals.
                  --all               With --globals, also list __hidden functions.
              -i, --interactive       Then, read code from a prompt and run it inside the app
                                      entry by entry, printing results, like /script run.
                                      Variables keep their values between entries, and an
                                      entry continues on the next line while it has unclosed
                                      brackets or strings. Errors are reported, without
                                      ending the session; exit() or the end of input
                                      (Ctrl+D, or Ctrl+Z then Enter on Windows) leaves.
                                      Prompts go to stderr.

            Inspection:
              -x, --explain[=STYLE]   Show how the code compiles instead of running it, like
                                      /script explain. Explains EXPR with -e, the function FN
                                      with --invoke (SCRIPT is still loaded to define it),
                                      and the SCRIPT source otherwise.
                                      STYLE: raw, clean, functional, canonical, optimized or
                                      functional_optimized (default: the --load-mode).

            Options:
                  --load-mode MODE    How code is compiled: default, canonical, optimized,
                                      functional or functional_optimized (default: default),
                                      as with /script load <app> <mode>.
              -L, --lib DIR           Also look for imported modules in DIR (repeatable).
                                      Imports are looked up next to SCRIPT first, or in the
                                      current directory when SCRIPT comes from stdin.
                  --debug             Capture Java stack traces of scarpet errors and print
                                      them when the run fails.
              -q, --quiet             Don't print results of -e, --invoke or prompt entries.
              -h, --help              Show this help and exit.
                  --version           Show the version and exit.
                  --                  Stop reading options; the rest are ARGS (use this
                                      when an ARG starts with -).

            Arguments:
              ARGS after SCRIPT are available to it as global_args, a list of strings.
              With --invoke they are the arguments of FN instead, read like /script invoke
              reads them: numbers, 'quoted strings' or names of the app's global_ variables.

            Output and exit status:
              print() writes to stdout; errors, with the code snippet where they happened,
              go to stderr.
              0  success
              1  scarpet error while compiling or running
              2  invalid usage, or SCRIPT can't be read
              exit() ends the run early, like in Python: exit() or exit(null) with status 0,
              exit(n) with status n, and exit(value) prints any other value to stderr, with
              status 1. Called in a task(), exit() only ends that task.

            Examples:
              scarpet -e "reduce(range(10), _a + _, 0)"
              scarpet build.sc release
              scarpet < build.sc
              scarpet mylib.scl --invoke add 2 3
              scarpet - --invoke add 2 3 < mylib.scl
              scarpet mylib.scl --invoke sub -- 5 -3
              scarpet mylib.scl -e "add(2, 3) * 10"
              scarpet mylib.scl --globals
              scarpet -x=optimized -e "x = 2 + 3; x * 4"
              scarpet app.sc -x --invoke main
              scarpet -i
              scarpet -i mylib.scl
            """;

    @Nullable String execute;
    @Nullable String invoke;
    boolean globals;
    boolean all;
    boolean explain;
    @Nullable String explainStyle;
    boolean interactive;
    Expression.LoadOverride loadMode = Expression.LoadOverride.DEFAULT;
    final List<Path> libraries = new ArrayList<>();
    boolean debug;
    boolean quiet;
    boolean help;
    boolean version;
    /**
     * Path of the script, {@code -} for standard input, or {@code null} if not given
     */
    @Nullable String script;
    final List<String> arguments = new ArrayList<>();

    static final class UsageException extends Exception
    {
        UsageException(String message)
        {
            super(message);
        }
    }

    private CommandLine()
    {
    }

    /**
     * @return whether the script, if any, is read from standard input
     */
    boolean scriptFromStdin()
    {
        return "-".equals(script) || (script == null && execute == null && !interactive);
    }

    static CommandLine parse(String[] args) throws UsageException
    {
        CommandLine options = new CommandLine();
        boolean optionsEnded = false;
        for (int i = 0; i < args.length; i++)
        {
            String arg = args[i];
            if (optionsEnded || arg.equals("-") || !arg.startsWith("-"))
            {
                if (options.script == null)
                {
                    options.script = arg;
                }
                else
                {
                    options.arguments.add(arg);
                }
                continue;
            }
            if (arg.equals("--"))
            {
                optionsEnded = true;
                continue;
            }
            int equals = arg.indexOf('=');
            String name = equals < 0 ? arg : arg.substring(0, equals);
            String inlineValue = equals < 0 ? null : arg.substring(equals + 1);
            switch (name)
            {
                case "-e", "--execute" -> {
                    options.execute = inlineValue != null ? inlineValue : nextValue(args, i++, name);
                }
                case "--invoke" -> {
                    options.invoke = inlineValue != null ? inlineValue : nextValue(args, i++, name);
                }
                case "--load-mode" -> {
                    String mode = inlineValue != null ? inlineValue : nextValue(args, i++, name);
                    options.loadMode = parseLoadMode(mode);
                }
                case "-L", "--lib" -> {
                    String directory = inlineValue != null ? inlineValue : nextValue(args, i++, name);
                    Path path = Path.of(directory).toAbsolutePath();
                    if (!Files.isDirectory(path))
                    {
                        throw new UsageException("not a directory: " + directory);
                    }
                    options.libraries.add(path);
                }
                case "-x", "--explain" -> {
                    options.explain = true;
                    options.explainStyle = inlineValue;
                }
                case "-i", "--interactive" -> options.interactive = flag(name, inlineValue);
                case "--globals" -> options.globals = flag(name, inlineValue);
                case "--all" -> options.all = flag(name, inlineValue);
                case "--debug" -> options.debug = flag(name, inlineValue);
                case "-q", "--quiet" -> options.quiet = flag(name, inlineValue);
                case "-h", "--help" -> options.help = flag(name, inlineValue);
                case "--version" -> options.version = flag(name, inlineValue);
                default -> throw new UsageException("unknown option: " + arg);
            }
        }
        if (!options.help && !options.version)
        {
            options.validate();
        }
        return options;
    }

    private void validate() throws UsageException
    {
        int actions = (execute != null ? 1 : 0) + (invoke != null ? 1 : 0) + (globals ? 1 : 0);
        if (actions > 1)
        {
            throw new UsageException("only one of -e, --invoke and --globals can be used");
        }
        if (all && !globals)
        {
            throw new UsageException("--all can only be used with --globals");
        }
        if (explain && globals)
        {
            throw new UsageException("--explain can't be used with --globals");
        }
        if (interactive)
        {
            if (explain)
            {
                throw new UsageException("--interactive can't be used with --explain");
            }
            // standard input is read for the prompt
            if ("-".equals(script))
            {
                throw new UsageException("with --interactive, SCRIPT can't be read from standard input");
            }
            if (script == null && (invoke != null || globals))
            {
                throw new UsageException("with --interactive, --invoke and --globals need a SCRIPT file");
            }
        }
        if (explainStyle != null)
        {
            if (invoke != null)
            {
                throw new UsageException("--explain with --invoke shows the function as it was compiled, without a STYLE");
            }
            if (!Expression.EXPLAIN_STYLES.contains(explainStyle.toLowerCase(Locale.ROOT)))
            {
                throw new UsageException("unknown explain style: " + explainStyle + " (expected one of " + String.join(", ", Expression.EXPLAIN_STYLES) + ")");
            }
        }
    }

    private static String nextValue(String[] args, int index, String option) throws UsageException
    {
        if (index + 1 >= args.length)
        {
            throw new UsageException("option " + option + " requires a value");
        }
        return args[index + 1];
    }

    private static boolean flag(String option, @Nullable String inlineValue) throws UsageException
    {
        if (inlineValue != null)
        {
            throw new UsageException("option " + option + " doesn't take a value");
        }
        return true;
    }

    private static Expression.LoadOverride parseLoadMode(String mode) throws UsageException
    {
        for (Expression.LoadOverride override : Expression.LoadOverride.values())
        {
            if (override.name().equalsIgnoreCase(mode))
            {
                return override;
            }
        }
        throw new UsageException("unknown load mode: " + mode + " (expected one of " + Arrays.stream(Expression.LoadOverride.values()).map(override -> override.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", ")) + ")");
    }
}
