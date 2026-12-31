package carpet.fakes;

import carpet.script.core.value.Value;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

public interface AbstractContainerMenuInterface
{
    DataSlot getDataSlot(int index);
    @Nullable MenuType<?> getMenuType();
    boolean callButtonClickListener(int button, Player player);
    boolean callSelectRecipeListener(ServerPlayer player, RecipeHolder<?> recipe, boolean craftAll);
    boolean callScreenActionListener(ServerPlayer player, String action, Map<Value, Value> data);
}
