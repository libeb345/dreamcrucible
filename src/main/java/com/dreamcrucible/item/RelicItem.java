package com.dreamcrucible.item;

import com.dreamcrucible.run.RelicType;
import com.dreamcrucible.run.Skills;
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
import java.util.Optional;

/**
 * A relic: visible in the inventory, effective only while the dream lasts.
 *
 * <p>Three of them also have an active half — right-click spends lucidity on a "dream logic" move
 * instead of only on going deeper. Outside a run the click does nothing, so carrying one around the
 * overworld is harmless.
 */
public class RelicItem extends Item {

    private final RelicType type;

    public RelicItem(RelicType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    public RelicType type() {
        return type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Optional<Skills.Skill> skill = Skills.Skill.of(type);
        if (skill.isEmpty()) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }
        return Skills.use(serverPlayer, skill.get())
                ? InteractionResultHolder.consume(stack)
                : InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.dreamcrucible.relic_" + type.id() + ".lore")
                .withStyle(ChatFormatting.GRAY));
        Skills.Skill.of(type).ifPresent(skill -> tooltip.add(Skills.hint(type)));
        tooltip.add(Component.translatable("item.dreamcrucible.relic.footer").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
