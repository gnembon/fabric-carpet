package carpet.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import carpet.CarpetSettings;
import net.minecraft.world.entity.LivingEntity;

@Mixin(LivingEntity.class)
public abstract class LivingEntity_creativeNoClipMixin {
    @ModifyExpressionValue(method = "isPushable", at = @At(value = "INVOKE", target = "net/minecraft/world/entity/LivingEntity.isSpectator()Z"))
    private boolean isPushable(boolean original) {
        return original || CarpetSettings.isNoClipFlying((LivingEntity)(Object)this);
    }
}
