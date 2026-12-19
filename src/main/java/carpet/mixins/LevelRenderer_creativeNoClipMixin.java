package carpet.mixins;

import carpet.CarpetSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Camera.class)
public class LevelRenderer_creativeNoClipMixin
{
    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"))
    private boolean canSeeWorld(LocalPlayer clientPlayer)
    {
        // not using helper to prevent flashes when leaving fly mode inside blocks
        // TODO actually doesn't work
        return clientPlayer.isSpectator() || (CarpetSettings.creativeNoClip && clientPlayer.isCreative());
    }

}
