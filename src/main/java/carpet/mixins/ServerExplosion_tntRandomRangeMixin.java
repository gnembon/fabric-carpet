package carpet.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import carpet.CarpetSettings;
import net.minecraft.world.level.ServerExplosion;

@Mixin(value = ServerExplosion.class, priority = 1050)
public class ServerExplosion_tntRandomRangeMixin {
    @ModifyExpressionValue(method = {"calculateExplodedPositions",
            "performRayCast"}, require = 1, // second mixes into lithium
            at = @At(value = "INVOKE", target = "net/minecraft/util/RandomSource.nextFloat()F"))
    float replaceRange(float original)
    {
        return CarpetSettings.tntRandomRange >= 0 ? (float)CarpetSettings.tntRandomRange : original;
    }
}
