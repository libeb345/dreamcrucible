package com.dreamcrucible.item;

import com.dreamcrucible.run.RelicType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A relic: visible in the inventory, effective only while the dream lasts. */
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.dreamcrucible.relic_" + type.id() + ".lore")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.dreamcrucible.relic.footer").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
