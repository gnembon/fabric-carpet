package carpet.mixins;

import carpet.helpers.CommandSourceRequirement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

/// Saves the command source for commands in some contexts where the game doesn't, such as command being sent by server console.
/// Designed to stack with
/// https://github.com/FabricMC/fabric-api/blob/26.4/fabric-permission-api-v1/src/main/java/net/fabricmc/fabric/mixin/permission/ParseContextMixin.java
@Mixin(value = ParseContext.class, priority = 950)
public interface ParseContext_commandSourceMixin
{
    @ModifyReturnValue(method = "of(Lnet/minecraft/commands/CommandSourceStack;)Lnet/minecraft/commands/ParseContext;", at = @At("RETURN"))
    private static ParseContext retainCommandSource(ParseContext original, @Local(argsOnly = true) CommandSourceStack source)
    {
        return CommandSourceRequirement.withSource(original, source);
    }
    @ModifyReturnValue(method = "of(Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/commands/ParseContext;", at = @At("RETURN"))
    private static ParseContext retainPlayerSource(ParseContext original, @Local(argsOnly = true) ServerPlayer player)
    {
        return CommandSourceRequirement.withSource(original, player.createCommandSourceStack());
    }
}
