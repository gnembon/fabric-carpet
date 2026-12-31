package carpet.mixins;

import carpet.utils.LaunchOptions;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DedicatedServer.class)
public class DedicatedServer_controllerAppMixin
{
    // a server with a controller app keeps ticking without players, for the app's events and scheduled calls
    @ModifyReturnValue(method = "pauseWhenEmptySeconds", at = @At("RETURN"))
    private int noPauseWithControllerApp(int seconds)
    {
        return LaunchOptions.controllerApp() != null ? 0 : seconds;
    }
}
