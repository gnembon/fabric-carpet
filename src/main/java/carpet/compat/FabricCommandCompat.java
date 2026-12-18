package carpet.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.commands.ParseContext;

/**
 * Provides compat with Fabric's command permissions API, that
 * also wraps the ParseContext we wrap.
 * 
 * We try to extract our wrapper from theirs.
 * Felt like the best solution at the time to prevent a dep.
 * 
 * See https://github.com/FabricMC/fabric-api/blob/26.4/fabric-permission-api-v1/src/main/java/net/fabricmc/fabric/impl/permission/ExtendedParseContext.java
 * and the mixin.
 */
public class FabricCommandCompat {
    private static final boolean ACTIVE;
    private static final Class<?> extendedParseContextClass;
    private static final MethodHandle ACCESSOR;
    
    public static ParseContext unwrapContextFromFabric(ParseContext ctx) {
        if (ACTIVE && extendedParseContextClass.isInstance(ctx)) {
            try {
                return (ParseContext) ACCESSOR.invokeExact(ctx);
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
        return ctx;
    }

    static {
        boolean errored = false;
        Class<?> cls;
        MethodHandle mh;
        try {
            cls = Class.forName("net.fabricmc.fabric.impl.permission.ExtendedParseContext");
            mh = MethodHandles.lookup().findVirtual(cls, "context", MethodType.methodType(ParseContext.class))
                    .asType(MethodType.methodType(ParseContext.class, ParseContext.class)); // cast to use invokeExact
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException e) {
            errored = true; // technically impl detail, let's let it fail
            cls = null;
            mh = null;
        }
        ACTIVE = !errored;
        extendedParseContextClass = cls;
        ACCESSOR = mh;
    }
}
