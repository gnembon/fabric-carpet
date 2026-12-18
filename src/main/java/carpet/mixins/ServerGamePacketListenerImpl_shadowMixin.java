package carpet.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import carpet.fakes.ServerPlayerInterface;
import carpet.patches.EntityPlayerMPFake;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImpl_shadowMixin {
    @Shadow public ServerPlayer player;
    
    @Inject(method = "onDisconnect", at = @At("TAIL"))
    private void createShadow(DisconnectionDetails details, CallbackInfo ci)
    {
        if (((ServerPlayerInterface) player).isPendingShadow()) {
            EntityPlayerMPFake.spawnShadowNow(this.player);
        }
    }
}
