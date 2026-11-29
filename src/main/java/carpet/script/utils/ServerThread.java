package carpet.script.utils;

import net.minecraft.server.MinecraftServer;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public final class ServerThread
{
    private ServerThread() {}

    public static <T> T call(MinecraftServer server, Supplier<T> action)
    {
        if (server.isSameThread()) return action.get();
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        server.executeBlocking(() -> {
            try
            {
                result.set(action.get());
            }
            catch (RuntimeException error)
            {
                // Preserve Scarpet exception types instead of wrapping them in CompletionException.
                failure.set(error);
            }
        });
        RuntimeException error = failure.get();
        if (error != null) throw error;
        return result.get();
    }
}
