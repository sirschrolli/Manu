package io.github.sirschrolli.kingdomsatwar.client.waystone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.waystone.WaystoneCompass;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.NeedleDirectionHelper;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Die Nadel des Wegkompasses ohne Ziel (seit 1.1): Sie zeigt nach Norden, wie man es von einem Kompass erwartet. Vorher zeigte sie zum
 * Weltspawn – und damit für jeden, der nach Norden suchte, immer in die falsche Richtung.
 */
public final class NorthAngle extends NeedleDirectionHelper implements RangeSelectItemModelProperty {
    public static final Identifier ID = KingdomsAtWar.id("north_angle");
    public static final MapCodec<NorthAngle> MAP_CODEC = Codec.BOOL.optionalFieldOf("wobble", true).xmap(NorthAngle::new, NorthAngle::wobbles);

    private final Wobbler wobbler;

    public NorthAngle(boolean wobble) {
        super(wobble);
        this.wobbler = this.newWobbler(0.8f);
    }

    private boolean wobbles() {
        return this.wobble();
    }

    @Override
    protected float calculate(ItemStack stack, ClientLevel level, int seed, ItemOwner owner) {
        float north = WaystoneCompass.north(owner.getVisualRotationYInDegrees());
        if (owner.asLivingEntity() instanceof Player player && player.isLocalPlayer() && level.tickRateManager().runsNormally()) {
            if (this.wobbler.shouldUpdate(level.getGameTime())) {
                this.wobbler.update(level.getGameTime(), north);
            }
            north = this.wobbler.rotation();
        }
        return Mth.positiveModulo(north, 1.0f);
    }

    @Override
    public MapCodec<NorthAngle> type() {
        return MAP_CODEC;
    }
}
