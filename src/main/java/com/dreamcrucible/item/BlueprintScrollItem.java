package com.dreamcrucible.item;

import com.dreamcrucible.content.Blueprints;
import com.dreamcrucible.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;

/**
 * A blueprint a deep dream handed over. Right-clicking it next to a bed spends real material and
 * residue to make what the dream described, and the scroll is used up doing it.
 */
public class BlueprintScrollItem extends Item {

    public BlueprintScrollItem(Properties properties) {
        super(properties);
    }

    private static String pairKey(ItemStack stack) {
        return stack.get(ModComponents.BLUEPRINT.get());
    }

    @Override
    public Component getName(ItemStack stack) {
        String key = pairKey(stack);
        if (key == null) {
            return super.getName(stack);
        }
        return Blueprints.find(key)
                .<Component>map(blueprint -> Component.translatable("item.dreamcrucible.blueprint_scroll.named",
                        blueprint.productName()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }
        boolean forged = Blueprints.forge(serverPlayer, pairKey(stack));
        if (forged && !serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return forged ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = pairKey(stack);
        Blueprints.Blueprint blueprint = key == null ? null : Blueprints.find(key).orElse(null);
        if (blueprint == null) {
            tooltip.add(Component.translatable("item.dreamcrucible.blueprint_scroll.blank")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        for (Map.Entry<String, Integer> need : blueprint.cost().entrySet()) {
            tooltip.add(Component.translatable("item.dreamcrucible.blueprint_scroll.cost",
                            new ItemStack(Blueprints.resolveItem(need.getKey())).getHoverName(),
                            need.getValue())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (blueprint.residue() > 0) {
            tooltip.add(Component.translatable("item.dreamcrucible.blueprint_scroll.residue", blueprint.residue())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("item.dreamcrucible.blueprint_scroll.hint")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }
}
