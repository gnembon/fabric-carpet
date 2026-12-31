package carpet.script.argument;

import carpet.script.CarpetContext;
import carpet.script.core.argument.Argument;
import carpet.script.core.exception.InternalExpressionException;
import carpet.script.value.BlockValue;
import carpet.script.core.value.ListValue;
import carpet.script.core.value.NumericValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.Value;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import net.minecraft.core.BlockPos;

import org.jspecify.annotations.Nullable;

public class BlockArgument extends Argument
{
    public final BlockValue block;
    public final @Nullable String replacement;

    private BlockArgument(BlockValue b, int o)
    {
        super(o);
        block = b;
        replacement = null;
    }

    private BlockArgument(BlockValue b, int o, @Nullable String replacement)
    {
        super(o);
        block = b;
        this.replacement = replacement;
    }

    public static BlockArgument findIn(CarpetContext c, List<Value> params, int offset)
    {
        return findIn(c, params, offset, false, false, false);
    }

    public static BlockArgument findIn(CarpetContext c, List<Value> params, int offset, boolean acceptString)
    {
        return findIn(c, params, offset, acceptString, false, false);
    }

    public static BlockArgument findIn(CarpetContext c, List<Value> params, int offset, boolean acceptString, boolean optional, boolean anyString)
    {
        return findIn(c, params.listIterator(offset), offset, acceptString, optional, anyString);
    }

    public static BlockArgument findIn(CarpetContext c, Iterator<Value> params, int offset, boolean acceptString, boolean optional, boolean anyString)
    {
        try
        {
            Value v1 = params.next();
            //add conditional from string name
            if (optional && v1.isNull())
            {
                return new MissingBlockArgument(1 + offset, null);
            }
            if (anyString && v1 instanceof StringValue)
            {
                return new MissingBlockArgument(1 + offset, v1.getString());
            }
            if (acceptString && v1 instanceof StringValue)
            {
                return new BlockArgument(BlockValue.fromString(v1.getString(), c.level()), 1 + offset);
            }
            if (v1 instanceof final BlockValue blockValue)
            {
                return new BlockArgument(blockValue, 1 + offset);
            }
            BlockPos pos = c.origin();
            if (v1 instanceof final ListValue listValue)
            {
                List<Value> args = listValue.getItems();
                int xpos = (int) NumericValue.asNumber(args.get(0)).getLong();
                int ypos = (int) NumericValue.asNumber(args.get(1)).getLong();
                int zpos = (int) NumericValue.asNumber(args.get(2)).getLong();

                return new BlockArgument(
                        new BlockValue(
                                c.level(),
                                new BlockPos(pos.getX() + xpos, pos.getY() + ypos, pos.getZ() + zpos)
                        ),
                        1 + offset);
            }
            int xpos = (int) NumericValue.asNumber(v1).getLong();
            int ypos = (int) NumericValue.asNumber(params.next()).getLong();
            int zpos = (int) NumericValue.asNumber(params.next()).getLong();
            return new BlockArgument(
                    new BlockValue(
                            c.level(),
                            new BlockPos(pos.getX() + xpos, pos.getY() + ypos, pos.getZ() + zpos)
                    ),
                    3 + offset
            );
        }
        catch (IndexOutOfBoundsException | NoSuchElementException e)
        {
            throw handleError(optional, acceptString);
        }
    }

    public static class MissingBlockArgument extends BlockArgument
    {
        public MissingBlockArgument(int o, @Nullable String replacement)
        {
            super(BlockValue.NONE, o, replacement);
        }
    }

    private static InternalExpressionException handleError(boolean optional, boolean acceptString)
    {
        String message = "Block-type argument should be defined either by three coordinates (a triple or by three arguments), or a block value";
        if (acceptString)
        {
            message += ", or a string with block description";
        }
        if (optional)
        {
            message += ", or null";
        }
        return new InternalExpressionException(message);
    }

}
