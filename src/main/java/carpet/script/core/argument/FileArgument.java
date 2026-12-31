package carpet.script.core.argument;

import carpet.script.core.Context;
import carpet.script.core.Module;
import carpet.script.core.ScriptHost;
import carpet.script.core.ScriptServer;
import carpet.script.core.exception.InternalExpressionException;
import carpet.script.core.exception.ThrowStatement;
import carpet.script.core.exception.Throwables;
import carpet.script.core.utils.Pair;
import carpet.script.core.value.MapValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.Value;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import org.jspecify.annotations.Nullable;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FileArgument
{
    public final String resource;
    public final Type type;
    public final String zipContainer;
    public final boolean isFolder;
    public final boolean isShared;
    public final Reason reason;
    private FileSystem zfs;
    private Path zipPath;
    private final ScriptHost host;

    public static final Object writeIOSync = new Object();

    public void close()
    {
        if (zfs != null && zfs.isOpen())
        {
            try
            {
                zfs.close();
            }
            catch (IOException e)
            {
                throw new InternalExpressionException("Unable to close zip container: " + zipContainer);
            }
            zfs = null;
        }
    }

    public enum Type
    {
        RAW("raw", ".txt"),
        TEXT("text", ".txt"),
        NBT("nbt", ".nbt"),
        JSON("json", ".json"),
        FOLDER("folder", ""),
        ANY("any", "");

        private final String id;
        private final String extension;

        private static final Map<String, Type> of = Arrays.stream(values()).collect(Collectors.toMap(t -> t.id, t -> t));

        Type(String id, String extension)
        {
            this.id = id;
            this.extension = extension;
        }
    }

    public enum Reason
    {
        READ, CREATE, DELETE
    }

    public FileArgument(@Nullable String resource, Type type, @Nullable String zipContainer, boolean isFolder, boolean isShared, Reason reason, ScriptHost host)
    {
        this.resource = resource;
        this.type = type;
        this.zipContainer = zipContainer;
        this.isFolder = isFolder;
        this.isShared = isShared;
        this.reason = reason;
        this.zfs = null;
        this.zipPath = null;
        this.host = host;
    }

    @Override
    public String toString()
    {
        return "path: " + resource + " zip: " + zipContainer + " type: " + type.id + " folder: " + isFolder + " shared: " + isShared + " reason: " + reason;
    }

    public static FileArgument from(Context context, List<Value> lv, boolean isFolder, Reason reason)
    {
        if (lv.size() < 2)
        {
            throw new InternalExpressionException("File functions require path and type as first two arguments");
        }
        String origtype = lv.get(1).getString().toLowerCase(Locale.ROOT);
        boolean shared = origtype.startsWith("shared_");
        String typeString = shared ? origtype.substring(7) : origtype; //len(shared_)
        Type type = Type.of.get(typeString);
        if (type == null)
        {
            throw new InternalExpressionException("Unsupported file type: " + origtype);
        }
        Pair<String, @Nullable String> resource = recognizeResource(lv.get(0).getString(), isFolder, type);
        if (type == Type.FOLDER && !isFolder)
        {
            throw new InternalExpressionException("Folder types are no supported for this IO function");
        }
        return new FileArgument(resource.getLeft(), type, resource.getRight(), isFolder, shared, reason, context.host);

    }

    public static FileArgument resourceFromPath(ScriptHost host, String path, Reason reason, boolean shared)
    {
        Pair<String, @Nullable String> resource = recognizeResource(path, false, Type.ANY);
        return new FileArgument(resource.getLeft(), Type.ANY, resource.getRight(), false, shared, reason, host);
    }

    public static Pair<String, @Nullable String> recognizeResource(String origfile, boolean isFolder, Type type)
    {
        String[] pathElements = origfile.split("[/\\\\]+");
        List<String> path = new ArrayList<>();
        String zipPath = null;
        for (int i = 0; i < pathElements.length; i++)
        {
            String token = pathElements[i];
            boolean isZip = token.endsWith(".zip") && (isFolder || (i < pathElements.length - 1));
            if (zipPath != null && isZip)
            {
                throw new InternalExpressionException(token + " indicates zip access in an already zipped location " + zipPath);
            }
            if (isZip)
            {
                token = token.substring(0, token.length() - 4);
            }
            token = (type == Type.ANY && i == pathElements.length - 1) ? // sloppy really, but should work
                    token.replaceAll("[^A-Za-z0-9\\-+_.]", "") :
                    token.replaceAll("[^A-Za-z0-9\\-+_]", "");
            if (token.isEmpty())
            {
                continue;
            }
            if (isZip)
            {
                token = token + ".zip";
            }
            path.add(token);
            if (isZip)
            {
                zipPath = String.join("/", path);
                path.clear();
            }
        }
        if (path.isEmpty() && !isFolder)
        {
            throw new InternalExpressionException(
                    "Cannot use " + origfile + " as resource name: indicated path is empty" + ((zipPath == null) ? "" : " in zip container " + zipPath)
            );
        }
        return Pair.of(String.join("/", path), zipPath);
    }

    private Path resolve(String suffix)
    {
        return host.resolveScriptFile(suffix);
    }

    private @Nullable Path toPath(@Nullable Module module)
    {
        if (!isShared && module == null)
        {
            return null;
        }
        if (zipContainer == null)
        {
            return resolve(getDescriptor(module, resource) + (isFolder ? "" : type.extension));
        }
        else
        {
            if (zfs == null)
            {
                Map<String, String> env = new HashMap<>();
                if (reason == Reason.CREATE)
                {
                    env.put("create", "true");
                }
                zipPath = resolve(getDescriptor(module, zipContainer));
                if (!Files.exists(zipPath) && reason != Reason.CREATE)
                {
                    return null; // no zip file
                }
                try
                {
                    if (!Files.exists(zipPath.getParent()))
                    {
                        Files.createDirectories(zipPath.getParent());
                    }
                    zfs = FileSystems.newFileSystem(URI.create("jar:" + zipPath.toUri()), env);
                }
                catch (FileSystemNotFoundException | IOException e)
                {
                    ScriptServer.LOG.warn("Exception when opening zip file", e);
                    throw new ThrowStatement(host.scriptServer(), "Unable to open zip file: " + zipContainer, Throwables.IO_EXCEPTION);
                }
            }
            return zfs.getPath(resource + (isFolder ? "/" : type.extension));
        }
    }

    private @Nullable Path moduleRootPath(@Nullable Module module)
    {
        return !isShared && module == null
                ? null
                : resolve(isShared ? "shared" : module.name() + ".data");
    }

    public String getDisplayPath()
    {
        return (isShared ? "shared/" : "") + (zipContainer != null ? zipContainer + "/" : "") + resource + type.extension;
    }

    private String getDescriptor(@Nullable Module module, @Nullable String res)
    {
        if (isShared)
        {
            return res.isEmpty() ? "shared" : "shared/" + res;
        }
        if (module != null) // appdata
        {
            return module.name() + ".data" + (res == null || res.isEmpty() ? "" : "/" + res);
        }
        throw new InternalExpressionException("Invalid file descriptor: " + res);
    }


    public boolean findPathAndApply(Module module, Consumer<Path> action)
    {
        try
        {
            synchronized (writeIOSync)
            {
                Path dataFile = toPath(module);//, resourceName, supportedTypes.get(type), isShared);
                if (dataFile == null)
                {
                    return false;
                }
                createPaths(dataFile);
                action.accept(dataFile);
            }
        }
        finally
        {
            close();
        }
        return true;
    }

    public @Nullable Stream<Path> listFiles(Module module)
    {
        Path dir = toPath(module);
        if (dir == null || !Files.exists(dir))
        {
            return null;
        }
        String ext = type.extension;
        try
        {
            return Files.list(dir).filter(path -> (type == Type.FOLDER)
                    ? Files.isDirectory(path)
                    : (Files.isRegularFile(path) && path.toString().endsWith(ext))
            );
        }
        catch (IOException ignored)
        {
            return null;
        }
    }

    public @Nullable Stream<String> listFolder(Module module)
    {
        Stream<String> strings;
        try (Stream<Path> result = listFiles(module))
        {
            synchronized (writeIOSync)
            {
                if (result == null)
                {
                    return null;
                }
                Path rootPath = moduleRootPath(module);
                if (rootPath == null)
                {
                    return null;
                }
                String zipComponent = (zipContainer != null) ? rootPath.relativize(zipPath).toString() : null;
                // need to evaluate the stream before exiting try-with-resources else there'll be no data to stream
                strings = (zipContainer == null)
                        ? result.map(p -> rootPath.relativize(p).toString().replaceAll("[\\\\/]+", "/")).toList().stream()
                        : result.map(p -> (zipComponent + '/' + p.toString()).replaceAll("[\\\\/]+", "/")).toList().stream();
            }
        }
        finally
        {
            close();
        }
        // java 8 paths are inconsistent. in java 16 they all should not have trailing slashes
        return type == Type.FOLDER
                ? strings.map(s -> s.endsWith("/") ? s.substring(0, s.length() - 1) : s)
                : strings.map(FileArgument::removeExtension);
    }

    /**
     * @param path a path with '/' separators
     */
    private static String removeExtension(String path)
    {
        int dot = path.lastIndexOf('.');
        return dot > path.lastIndexOf('/') ? path.substring(0, dot) : path;
    }

    private void createPaths(Path file)
    {
        try
        {
            if ((zipContainer == null || file.getParent() != null) &&
                    !Files.exists(file.getParent()) &&
                    Files.createDirectories(file.getParent()) == null
            )
            {
                throw new IOException();
            }
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IOException when creating paths", e);
            throw new ThrowStatement(host.scriptServer(), "Unable to create paths for " + file, Throwables.IO_EXCEPTION);
        }
    }

    public boolean appendToTextFile(Module module, List<String> message)
    {
        try
        {
            synchronized (writeIOSync)
            {
                Path dataFile = toPath(module);
                if (dataFile == null)
                {
                    return false;
                }
                createPaths(dataFile);
                OutputStream out = Files.newOutputStream(dataFile, StandardOpenOption.APPEND, StandardOpenOption.CREATE);
                try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8)))
                {
                    for (String line : message)
                    {
                        writer.append(line);
                        if (type == Type.TEXT)
                        {
                            writer.newLine();
                        }
                    }
                }
            }
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IOException when appending to text file", e);
            throw new ThrowStatement(host.scriptServer(), "Error when writing to the file: " + e, Throwables.IO_EXCEPTION);
        }
        finally
        {
            close();
        }
        return true;
    }

    public boolean dropExistingFile(Module module)
    {
        try
        {
            synchronized (writeIOSync)
            {
                Path dataFile = toPath(module);
                if (dataFile == null)
                {
                    return false;
                }
                return Files.deleteIfExists(dataFile);
            }
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IOException when removing file", e);
            throw new ThrowStatement(host.scriptServer(), "Error while removing file: " + getDisplayPath(), Throwables.IO_EXCEPTION);
        }
        finally
        {
            close();
        }
    }

    /**
     * Reads the file, if there is one, while no other file operation runs
     *
     * @return what {@code reader} read from the file, or {@code null} if there's no such file
     */
    public <T> @Nullable T readIfExists(@Nullable Module module, Function<Path, T> reader)
    {
        try
        {
            synchronized (writeIOSync)
            {
                Path dataFile = toPath(module);
                if (dataFile == null || !Files.exists(dataFile))
                {
                    return null;
                }
                return reader.apply(dataFile);
            }
        }
        finally
        {
            close();
        }
    }

    public @Nullable List<String> listFile(Module module)
    {
        return readIfExists(module, path -> listFileContent(host.scriptServer(), path));
    }

    public static List<String> listFileContent(ScriptServer scriptServer, Path filePath)
    {
        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8))
        {
            List<String> result = new ArrayList<>();
            for (; ; )
            {
                String line = reader.readLine();
                if (line == null)
                {
                    break;
                }
                result.add(line.replaceAll("[\n\r]+", ""));
            }
            return result;
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IOException when reading text file", e);
            throw new ThrowStatement(scriptServer, "Failed to read text file " + filePath, Throwables.IO_EXCEPTION);
        }
    }

    public @Nullable JsonElement readJsonFile(Module module)
    {
        return readIfExists(module, path -> readJsonContent(host, path));
    }

    public static JsonElement readJsonContent(ScriptHost host, Path filePath)
    {
        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8))
        {
            return JsonParser.parseReader(reader);
        }
        catch (JsonParseException e)
        {
            Throwable exc = e;
            if (e.getCause() != null)
            {
                exc = e.getCause();
            }
            throw new ThrowStatement(host.scriptServer(), MapValue.wrap(Map.of(
                    StringValue.of("error"), StringValue.of(exc.getMessage()),
                    StringValue.of("path"), StringValue.of(filePath.toString())
            )), Throwables.JSON_ERROR);
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IOException when reading JSON file", e);
            throw new ThrowStatement(host.scriptServer(), "Failed to read json file content " + filePath, Throwables.IO_EXCEPTION);
        }
    }

}
