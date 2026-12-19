package io.github.sirschrolli.kingdomsatwar.client.glass;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowItem;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Tönt eine Schicht des Buntglasfensters als Gegenstand (seit 3.2.14): {@code figure = false} das Grundglas, {@code true} das Motiv –
 * in der Farbe aus dem {@code block_state} des Stapels.
 */
public record WindowDyeTint(boolean figure) implements ItemTintSource {
    public static final MapCodec<WindowDyeTint> MAP_CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(Codec.BOOL.optionalFieldOf("figure", false).forGetter(WindowDyeTint::figure)).apply(i, WindowDyeTint::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        return 0xFF000000 | (this.figure ? StainedWindowItem.figure(stack) : StainedWindowItem.ground(stack)).getTextureDiffuseColor();
    }

    @Override
    public MapCodec<WindowDyeTint> type() {
        return MAP_CODEC;
    }
}
