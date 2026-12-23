package carpet.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import carpet.CarpetSettings;
import net.minecraft.world.entity.Entity;

@Mixin(Entity.class)
public class Entity_creativeNoClipMixin {
    @ModifyReturnValue(method = "canBeHitByProjectile", at = @At("RETURN"))
    boolean dontClipProjectiles(boolean original)
    {
        return original && !CarpetSettings.isNoClipFlying((Entity)(Object)this);
    }
    
    /*
     * Without this, at a glance it seems like they don't activate, but if they're already
     * active (eg gold pressure plate with a stack or tripwire with something inside) and
     * the player flies in, it'll stay active or the pressure plate go 1->2 signal strength,
     * and it'll update when the player flies off.
     * At some point I'll port the gametest setup from extra for things like this...
     */
    @ModifyReturnValue(method = "isIgnoringBlockTriggers", at = @At("RETURN"))
    boolean ignorePressurePlatesAndTripwire(boolean original)
    {
        return original || CarpetSettings.isNoClipFlying((Entity)(Object)this);
    }
}
