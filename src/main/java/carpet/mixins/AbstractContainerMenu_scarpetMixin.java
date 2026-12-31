package carpet.mixins;

import carpet.fakes.AbstractContainerMenuInterface;
import carpet.script.utils.ScreenActions;
import carpet.script.value.ScreenValue;
import carpet.script.core.value.Value;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import org.jspecify.annotations.Nullable;

@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenu_scarpetMixin implements AbstractContainerMenuInterface
{
    @Shadow @Final @Mutable private List<ContainerListener> containerListeners;
    @Shadow public abstract void sendAllDataToRemote();
    @Shadow @Final private List<DataSlot> dataSlots;
    @Shadow @Final private @Nullable MenuType<?> menuType;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void allowListenerChanges(MenuType<?> type, int id, CallbackInfo ci)
    {
        // A callback can detach or replace listeners during vanilla's notification loop.
        containerListeners = new CopyOnWriteArrayList<>(containerListeners);
    }

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void callSlotClickListener(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
        if(!(player instanceof ServerPlayer serverPlayerEntity)) return;
        for(ContainerListener screenHandlerListener : this.containerListeners) {
            if(screenHandlerListener instanceof ScreenValue.ScarpetScreenHandlerListener scarpetScreenHandlerListener) {
                if(scarpetScreenHandlerListener.onSlotClick(serverPlayerEntity, actionType, slotIndex, button)) {
                    ScreenActions.cancel((AbstractContainerMenu) (Object) this);
                    ci.cancel();
                    sendAllDataToRemote();
                    return;
                }
            }
        }
        if (serverPlayerEntity.containerMenu != (Object) this)
        {
            ScreenActions.cancel((AbstractContainerMenu) (Object) this);
            ci.cancel();
        }
    }

    @Inject(method = "removed", at = @At("HEAD"), cancellable = true)
    private void callCloseListener(Player player, CallbackInfo ci) {
        if(!(player instanceof ServerPlayer serverPlayerEntity)) return;
        for(ContainerListener screenHandlerListener : this.containerListeners) {
            if(screenHandlerListener instanceof ScreenValue.ScarpetScreenHandlerListener scarpetScreenHandlerListener) {
                scarpetScreenHandlerListener.onClose(serverPlayerEntity);
            }
        }
    }

    @Override
    public boolean callButtonClickListener(int button, Player player) {
        if(!(player instanceof ServerPlayer serverPlayerEntity)) return false;
        for(ContainerListener screenHandlerListener : containerListeners) {
            if(screenHandlerListener instanceof ScreenValue.ScarpetScreenHandlerListener scarpetScreenHandlerListener) {
                if(scarpetScreenHandlerListener.onButtonClick(serverPlayerEntity, button))
                {
                    ScreenActions.cancel((AbstractContainerMenu) (Object) this);
                    return true;
                }
            }
        }
        if (serverPlayerEntity.containerMenu == (Object) this) return false;
        ScreenActions.cancel((AbstractContainerMenu) (Object) this);
        return true;
    }

    @Override
    public boolean callSelectRecipeListener(ServerPlayer player, RecipeHolder<?> recipe, boolean craftAll) {
        for(ContainerListener screenHandlerListener : containerListeners) {
            if(screenHandlerListener instanceof ScreenValue.ScarpetScreenHandlerListener scarpetScreenHandlerListener) {
                if(scarpetScreenHandlerListener.onSelectRecipe(player, recipe, craftAll))
                {
                    ScreenActions.cancel((AbstractContainerMenu) (Object) this);
                    return true;
                }
            }
        }
        if (player.containerMenu == (Object) this) return false;
        ScreenActions.cancel((AbstractContainerMenu) (Object) this);
        return true;
    }

    @Override
    public DataSlot getDataSlot(int index) {
        return this.dataSlots.get(index);
    }

    @Override
    public @Nullable MenuType<?> getMenuType()
    {
        return menuType;
    }

    @Override
    public boolean callScreenActionListener(ServerPlayer player, String action, Map<Value, Value> data)
    {
        for (ContainerListener listener : containerListeners)
        {
            if (listener instanceof ScreenValue.ScarpetScreenHandlerListener screenListener &&
                    screenListener.onAction(player, action, data))
            {
                ScreenActions.cancel((AbstractContainerMenu) (Object) this);
                return true;
            }
        }
        if (player.containerMenu == (Object) this) return false;
        ScreenActions.cancel((AbstractContainerMenu) (Object) this);
        return true;
    }
}