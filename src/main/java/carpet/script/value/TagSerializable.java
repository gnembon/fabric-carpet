package carpet.script.value;

import carpet.script.core.value.Value;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.Tag;

/**
 * Implemented by {@link Value}s that provide their own conversion to NBT.
 * {@link TagConversions#toTag(Value, boolean, RegistryAccess)} consults this before its built-in conversions,
 * so extensions defining custom values should implement it to control how their values are encoded.
 */
public interface TagSerializable
{
    /**
     * @param force when {@code false}, values that cannot be reliably encoded should throw
     *              {@link NBTSerializableValue.IncompatibleTypeException}; when {@code true}, a best-effort encoding is expected
     */
    Tag toTag(boolean force, RegistryAccess regs);
}
