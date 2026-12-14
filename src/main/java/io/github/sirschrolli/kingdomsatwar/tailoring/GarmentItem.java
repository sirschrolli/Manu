package io.github.sirschrolli.kingdomsatwar.tailoring;

import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Ein Kleidungsstück der Schneiderei (seit 2.2): Kapuze, Wappenrock oder Umhang. Mit Rechtsklick legt man es an (auf seinen
 * Zubehörplatz), im Zubehörfenster ab. Färben wie Leder; das Wappen kommt vom Schneidertisch.
 */
public class GarmentItem extends Item {
    private final Garment garment;

    public GarmentItem(Garment garment, Item.Properties properties) {
        super(properties);
        this.garment = garment;
    }

    public Garment garment() {
        return this.garment;
    }

    /** Die Farbe des Stücks (gefärbt oder ungefärbt). */
    public static int color(ItemStack stack) {
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        if (dyed != null) {
            return dyed.rgb();
        }
        return stack.getItem() instanceof GarmentItem item ? item.garment.defaultColor() : 0xFFFFFF;
    }

    /** Das Wappen (leer: keins). */
    public static BannerPatternLayers patterns(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
    }

    /** Die Farbe eines Banners als Stofffarbe. */
    public static int rgb(DyeColor color) {
        return color.getTextureDiffuseColor() & 0xFFFFFF;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int slot = this.garment.slot().first();
        Worn worn = WornAccessories.of(player);
        if (!worn.get(slot).isEmpty()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("item.kingdomsatwar.garment.occupied").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer server) {
            WornAccessories.set(server, worn.with(slot, stack.copyWithCount(1)));
            stack.consume(1, player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8f, 1.0f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        BannerPatternLayers patterns = patterns(stack);
        if (patterns.layers().isEmpty()) {
            lines.accept(Component.translatable("item.kingdomsatwar.garment.plain").withStyle(ChatFormatting.GRAY));
        } else {
            lines.accept(Component.translatable("item.kingdomsatwar.garment.arms", patterns.layers().size()).withStyle(ChatFormatting.GOLD));
            if (this.garment != Garment.HOOD) {
                // seit 3.7.7: in den Farben eines Reichs halten einen dessen Krieger für einen der Ihren (siehe war.Disguise)
                lines.accept(Component.translatable("item.kingdomsatwar.garment.disguise").withStyle(ChatFormatting.GRAY));
            }
        }
        lines.accept(Component.translatable("item.kingdomsatwar.garment.wear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
