package carpet.mixins;

import carpet.utils.LaunchOptions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RegionFileStorage.class)
public class RegionFileStorage_noSaveMixin
{
    // the game's own switch for not saving chunks, entities and points of interest, turned on by -carpetNoSave
    @ModifyExpressionValue(method = "write", at = @At(value = "FIELD", target = "Lnet/minecraft/SharedConstants;DEBUG_DONT_SAVE_WORLD:Z"))
    private boolean noSave(boolean original)
    {
        return original || LaunchOptions.noSave();
    }
}
