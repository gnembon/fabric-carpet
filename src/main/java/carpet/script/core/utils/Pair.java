package carpet.script.core.utils;

import org.jspecify.annotations.Nullable;

/**
 * Two values kept together, e.g. to return both from a method
 */
public record Pair<L extends @Nullable Object, R extends @Nullable Object>(L left, R right)
{
    public static <L extends @Nullable Object, R extends @Nullable Object> Pair<L, R> of(L left, R right)
    {
        return new Pair<>(left, right);
    }

    public L getLeft()
    {
        return left;
    }

    public R getRight()
    {
        return right;
    }
}
