package io.github.sirschrolli.kingdomsatwar.accessory;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Ein Zubehörteil (seit 2.0): Ring, Amulett, Armreif oder Gürtel. Rechtsklick legt es an (auf den ersten freien Platz seiner Art;
 * sind alle belegt, tauscht es mit dem ersten). Der Tooltip zeigt, wo es getragen wird und was es bewirkt.
 */
public class AccessoryItem extends Item {
    private final Accessory accessory;

    public AccessoryItem(Accessory accessory, Properties properties) {
        super(properties);
        this.accessory = accessory;
    }

    public Accessory accessory() {
        return this.accessory;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            WornAccessories.equipFromHand(player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        // erst ein Satz über das Teil, dann wo es getragen wird und was es bewirkt
        builder.accept(Component.translatable("lore.kingdomsatwar." + this.accessory.id() + ".1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (this.accessory.relic()) {
            builder.accept(Component.translatable("accessory.kingdomsatwar.relic").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (this.accessory.ability()) {
            // was es besonders macht (die Dungeonbeute, seit 1.0 Beta 11 auch Meteorring und Meteoramulett)
            builder.accept(Component.translatable("lore.kingdomsatwar." + this.accessory.id() + ".2").withStyle(ChatFormatting.AQUA));
        }
        if (this.accessory.dungeon()) {
            builder.accept(Component.translatable("accessory.kingdomsatwar.dungeon").withStyle(ChatFormatting.DARK_PURPLE));
        }
        // seit 1.0 Beta 11: wo es die Funde, die Beute der Bosse und die Ware des Händlers gibt
        switch (this.accessory.origin()) {
            case FOUND -> builder.accept(Component.translatable("accessory.kingdomsatwar.found",
                    Component.translatable("accessory.kingdomsatwar.world." + java.util.Objects.requireNonNull(this.accessory.world()).name()
                            .toLowerCase(java.util.Locale.ROOT))).withStyle(ChatFormatting.DARK_AQUA));
            case BOSS -> builder.accept(Component.translatable("accessory.kingdomsatwar.boss." + this.accessory.id()).withStyle(ChatFormatting.DARK_PURPLE));
            case MERCHANT -> builder.accept(Component.translatable("accessory.kingdomsatwar.merchant").withStyle(ChatFormatting.GOLD));
            default -> { }
        }
        builder.accept(Component.empty());
        builder.accept(Component.translatable("accessory.kingdomsatwar.worn_as." + this.accessory.slot().id()).withStyle(ChatFormatting.GRAY));
        for (Map.Entry<AccessoryStat, Double> entry : this.accessory.stats().entrySet()) {
            AccessoryStat stat = entry.getKey();
            double value = entry.getValue();
            builder.accept(Component.literal(" ").append(stat.describe(value))
                    .withStyle(stat.good(value) ? ChatFormatting.BLUE : ChatFormatting.RED));
        }
        builder.accept(Component.translatable("accessory.kingdomsatwar.hint", Component.keybind("key.kingdomsatwar.accessories"))
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
