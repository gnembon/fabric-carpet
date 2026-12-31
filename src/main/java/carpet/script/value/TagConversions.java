package carpet.script.value;

import carpet.script.core.value.BooleanValue;
import carpet.script.core.value.FrameworkValue;
import carpet.script.core.value.FunctionAnnotationValue;
import carpet.script.core.value.ListValue;
import carpet.script.core.value.MapValue;
import carpet.script.core.value.NullValue;
import carpet.script.core.value.NumericValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.ThreadValue;
import carpet.script.core.value.UndefValue;
import carpet.script.core.value.Value;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import static java.lang.Math.abs;

/**
 * Converts scarpet {@link Value}s to NBT {@link Tag}s.
 * Kept outside the {@link Value} hierarchy so the core language values don't depend on Minecraft classes.
 * Values implementing {@link TagSerializable} take precedence over the built-in conversions.
 */
public final class TagConversions
{
    private TagConversions()
    {
    }

    public static Tag toTag(Value value, boolean force, RegistryAccess regs)
    {
        if (value instanceof TagSerializable serializable)
        {
            return serializable.toTag(force, regs);
        }
        return switch (value)
        {
            case UndefValue undef -> throw undef.getError();
            case NullValue nullValue -> forcedString(nullValue, "null", force);
            case BooleanValue bool -> ByteTag.valueOf(bool.getBoolean());
            case NumericValue number -> numericToTag(number);
            case StringValue string -> StringTag.valueOf(string.getString());
            case ThreadValue thread -> {
                if (!force)
                {
                    throw new NBTSerializableValue.IncompatibleTypeException(thread);
                }
                yield toTag(thread.getValue(), true, regs);
            }
            case ListValue list -> listToTag(list, force, regs);
            case MapValue map -> mapToTag(map, force, regs);
            case FrameworkValue ignored -> throw new UnsupportedOperationException("Scarpet language component cannot be serialized to the tag");
            case FunctionAnnotationValue ignored -> throw new UnsupportedOperationException("Global value cannot be serialized to the tag");
            default -> forcedString(value, value.getString(), force);
        };
    }

    private static Tag forcedString(Value value, String string, boolean force)
    {
        if (!force)
        {
            throw new NBTSerializableValue.IncompatibleTypeException(value);
        }
        return StringTag.valueOf(string);
    }

    private static Tag numericToTag(NumericValue number)
    {
        Long longValue = number.getLongValue();
        if (longValue != null)
        {
            if (abs(longValue) < Integer.MAX_VALUE - 2)
            {
                return IntTag.valueOf((int) (long) longValue);
            }
            return LongTag.valueOf(longValue);
        }
        double value = number.getDouble();
        long lv = number.getLong();
        if (value == (double) lv)
        {
            if (abs(value) < Integer.MAX_VALUE - 2)
            {
                return IntTag.valueOf((int) lv);
            }
            return LongTag.valueOf(lv);
        }
        return DoubleTag.valueOf(value);
    }

    private static Tag mapToTag(MapValue mapValue, boolean force, RegistryAccess regs)
    {
        CompoundTag tag = new CompoundTag();
        mapValue.getMap().forEach((k, v) ->
        {
            if (!force && !(k instanceof StringValue))
            {
                throw new NBTSerializableValue.IncompatibleTypeException(k);
            }
            tag.put(k.getString(), toTag(v, force, regs));
        });
        return tag;
    }

    private enum TagTypeCompat
    {
        INT,
        LONG,
        DBL,
        LIST,
        MAP,
        STRING;

        private static TagTypeCompat getType(Tag tag)
        {
            if (tag instanceof IntTag)
            {
                return INT;
            }
            if (tag instanceof LongTag)
            {
                return LONG;
            }
            if (tag instanceof DoubleTag)
            {
                return DBL;
            }
            if (tag instanceof ListTag)
            {
                return LIST;
            }
            if (tag instanceof CompoundTag)
            {
                return MAP;
            }
            return STRING;
        }
    }

    private static Tag listToTag(ListValue list, boolean force, RegistryAccess regs)
    {
        List<Value> items = list.getItems();
        int argSize = items.size();
        if (argSize == 0)
        {
            return new ListTag();
        }
        ListTag tag = new ListTag();
        if (argSize == 1)
        {
            tag.add(toTag(items.get(0), force, regs));
            return tag;
        }
        // figuring out the types
        List<Tag> tags = new ArrayList<>();
        items.forEach(v -> tags.add(toTag(v, force, regs)));
        Set<TagTypeCompat> cases = EnumSet.noneOf(TagTypeCompat.class);
        tags.forEach(t -> cases.add(TagTypeCompat.getType(t)));
        if (cases.size() == 1) // well, one type of items
        {
            tag.addAll(tags);
            return tag;
        }
        if (cases.contains(TagTypeCompat.LIST)
                || cases.contains(TagTypeCompat.MAP)
                || cases.contains(TagTypeCompat.STRING)) // incompatible types
        {
            if (!force)
            {
                throw new NBTSerializableValue.IncompatibleTypeException(list);
            }
            // string tags keep their raw content, other tags use their SNBT form
            tags.forEach(t -> tag.add(StringTag.valueOf(t.asString().orElseGet(t::toString))));
            return tag;
        }
        // only numbers / mixed types
        tags.forEach(cases.contains(TagTypeCompat.DBL)
                ? t -> tag.add(DoubleTag.valueOf(((NumericTag) t).doubleValue()))
                : t -> tag.add(LongTag.valueOf(((NumericTag) t).longValue())));
        return tag;
    }
}
