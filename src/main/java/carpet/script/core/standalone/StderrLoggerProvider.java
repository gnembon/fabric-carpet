package carpet.script.core.standalone;

import org.jspecify.annotations.Nullable;
import org.slf4j.ILoggerFactory;
import org.slf4j.IMarkerFactory;
import org.slf4j.Logger;
import org.slf4j.Marker;
import org.slf4j.event.Level;
import org.slf4j.helpers.BasicMarkerFactory;
import org.slf4j.helpers.LegacyAbstractLogger;
import org.slf4j.helpers.MessageFormatter;
import org.slf4j.helpers.NOPMDCAdapter;
import org.slf4j.spi.MDCAdapter;
import org.slf4j.spi.SLF4JServiceProvider;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logging of the standalone interpreter, which {@link ScarpetMain} sets up as SLF4J's provider: on stderr, so that stdout
 * carries just the script output. Like in game, logger() messages show from the info level up, and debug ones are hidden.
 */
public final class StderrLoggerProvider implements SLF4JServiceProvider
{
    private final IMarkerFactory markerFactory = new BasicMarkerFactory();
    private final MDCAdapter mdcAdapter = new NOPMDCAdapter();
    private final Map<String, Logger> loggers = new ConcurrentHashMap<>();
    private final ILoggerFactory loggerFactory = name -> loggers.computeIfAbsent(name, StderrLogger::new);

    @Override
    public ILoggerFactory getLoggerFactory()
    {
        return loggerFactory;
    }

    @Override
    public IMarkerFactory getMarkerFactory()
    {
        return markerFactory;
    }

    @Override
    public MDCAdapter getMDCAdapter()
    {
        return mdcAdapter;
    }

    @Override
    public String getRequestedApiVersion()
    {
        return "2.0.99";
    }

    @Override
    public void initialize()
    {
    }

    private static final class StderrLogger extends LegacyAbstractLogger
    {
        StderrLogger(String name)
        {
            this.name = name;
        }

        @Override
        public boolean isTraceEnabled()
        {
            return false;
        }

        @Override
        public boolean isDebugEnabled()
        {
            return false;
        }

        @Override
        public boolean isInfoEnabled()
        {
            return true;
        }

        @Override
        public boolean isWarnEnabled()
        {
            return true;
        }

        @Override
        public boolean isErrorEnabled()
        {
            return true;
        }

        @Override
        protected @Nullable String getFullyQualifiedCallerName()
        {
            return null;
        }

        @Override
        protected void handleNormalizedLoggingCall(Level level, @Nullable Marker marker, String messagePattern, Object @Nullable [] arguments, @Nullable Throwable throwable)
        {
            StringWriter text = new StringWriter();
            PrintWriter writer = new PrintWriter(text);
            writer.println("[" + level + "] " + MessageFormatter.basicArrayFormat(messagePattern, arguments));
            if (throwable != null)
            {
                throwable.printStackTrace(writer);
            }
            writer.flush();
            // in one piece, so that messages logged by different threads don't interleave
            System.err.print(text);
            System.err.flush();
        }
    }
}
