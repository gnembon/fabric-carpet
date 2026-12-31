package carpet.script.argument;

import carpet.script.core.Module;
import carpet.script.core.ScriptServer;
import carpet.script.core.argument.FileArgument;
import carpet.script.core.exception.ThrowStatement;
import carpet.script.core.exception.Throwables;
import net.minecraft.ReportedException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagTypes;

import org.jspecify.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads and writes files holding NBT data, like {@code nbt} files of {@link FileArgument}s and app data.
 * NBT is Minecraft's format, so these only work in the game.
 */
public final class NbtFiles
{
    private NbtFiles()
    {
    }

    /**
     * @return the tag in the file, or {@code null} if there's no such file
     */
    public static @Nullable Tag read(ScriptServer scriptServer, FileArgument file, @Nullable Module module)
    {
        return file.readIfExists(module, path -> readTag(scriptServer, path));
    }

    /**
     * @return whether the file could be written
     */
    public static boolean write(ScriptServer scriptServer, FileArgument file, @Nullable Module module, Tag tag)
    {
        return file.findPathAndApply(module, path -> writeTagDisk(scriptServer, tag, path, file.zipContainer != null));
    }

    //copied private method from net.minecraft.nbt.NbtIo.read()
    // to read non-compound tags - these won't be compressed
    public static @Nullable Tag readTag(ScriptServer scriptServer, Path path)
    {
        try
        {
            return NbtIo.readCompressed(Files.newInputStream(path), NbtAccounter.unlimitedHeap());
        }
        catch (IOException e)
        {
            // Copy of NbtIo.read(File) because that's now client-side only
            if (!Files.exists(path))
            {
                return null;
            }
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path))))
            {
                return NbtIo.read(in);
            }
            catch (IOException ioException)
            {
                // not compressed compound tag neither uncompressed compound tag - trying any type of a tag
                try (DataInputStream dataInputStream = new DataInputStream(new BufferedInputStream(Files.newInputStream(path))))
                {
                    byte b = dataInputStream.readByte();
                    if (b == 0)
                    {
                        return null;
                    }
                    else
                    {
                        dataInputStream.readUTF();
                        return TagTypes.getType(b).load(dataInputStream, NbtAccounter.unlimitedHeap());
                    }
                }
                catch (IOException secondIO)
                {
                    ScriptServer.LOG.warn("IOException when trying to read nbt file, something may have gone wrong with the fs", e);
                    ScriptServer.LOG.warn("", ioException);
                    ScriptServer.LOG.warn("", secondIO);
                    throw new ThrowStatement(scriptServer, "Not a valid NBT tag in " + path, Throwables.NBT_ERROR);
                }
            }
        }
        catch (ReportedException e)
        {
            throw new ThrowStatement(scriptServer, "Error when reading NBT file " + path, Throwables.NBT_ERROR);
        }
    }

    //copied private method from net.minecraft.nbt.NbtIo.write() and client method safe_write
    public static boolean writeTagDisk(ScriptServer scriptServer, Tag tag, Path path, boolean zipped)
    {
        Path original = path;
        try
        {
            if (!zipped)
            {
                path = path.getParent().resolve(path.getFileName() + "_tmp");
                Files.deleteIfExists(path);
            }

            if (tag instanceof final CompoundTag cTag)
            {
                NbtIo.writeCompressed(cTag, Files.newOutputStream(path));
            }
            else
            {
                try (DataOutputStream dataOutputStream = new DataOutputStream(Files.newOutputStream(path)))
                {
                    dataOutputStream.writeByte(tag.getId());
                    if (tag.getId() != 0)
                    {
                        dataOutputStream.writeUTF("");
                        tag.write(dataOutputStream);
                    }
                }
            }
            if (!zipped)
            {
                Files.deleteIfExists(original);
                Files.move(path, original);
            }
            return true;
        }
        catch (IOException e)
        {
            ScriptServer.LOG.warn("IO Exception when writing nbt file", e);
            throw new ThrowStatement(scriptServer, "Unable to write tag to " + original, Throwables.IO_EXCEPTION);
        }
    }
}
