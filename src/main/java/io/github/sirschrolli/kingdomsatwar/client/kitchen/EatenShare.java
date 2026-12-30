package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Wie viele Stücke von einer großen Platte schon gegessen sind (2.0): danach wählt der Gegenstand sein Modell. */
public record EatenShare() implements RangeSelectItemModelProperty {
    public static final Identifier ID = KingdomsAtWar.id("eaten");
    public static final MapCodec<EatenShare> MAP_CODEC = MapCodec.unit(new EatenShare());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return stack.getOrDefault(Kitchen.DISH_EATEN.get(), 0);
    }

    @Override
    public MapCodec<EatenShare> type() {
        return MAP_CODEC;
    }
}
