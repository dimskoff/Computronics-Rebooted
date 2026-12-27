package pl.asie.computronics.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import pl.asie.computronics.block.BlockControlPanel;

import java.util.List;

/**
 * Control panel tool. All panel interaction lives in BlockControlPanel:
 * right-click = settings screen, sneak + right-click = resize, left-click = remove component.
 */
public class ItemScrewdriver extends Item {
    public ItemScrewdriver(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // Sneaking bypasses the block's useItemOn, but still invokes this item hook.
        Player player = context.getPlayer();
        return player == null ? InteractionResult.PASS
                : BlockControlPanel.useScrewdriver(context.getLevel(), context.getClickedPos(), player);
    }

    public static boolean canConfigure(Player player, BlockPos pos) {
        return player.mayBuild() && player.level().isLoaded(pos) && player.level().mayInteract(player, pos)
                && player.canInteractWithBlock(pos, 1)
                && player.isHolding(stack -> stack.getItem() instanceof ItemScrewdriver);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.computronics.screwdriver.desc1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.computronics.screwdriver.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.computronics.screwdriver.desc3").withStyle(ChatFormatting.GRAY));
    }
}
