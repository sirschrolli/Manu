package io.github.sirschrolli.kingdomsatwar.entity.mind;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wie gut Monster einen Spieler sehen (seit 2.0): Im Dunkeln und im hohen Gras kommt man näher an sie heran, geduckt noch näher. Eine Fackel in der Hand, ein
 * Feuer in der Nähe, brennende Kleider und Blut verraten einen.
 */
public final class Stealth {
    /** Bis zu dieser Helligkeit ist es finster, bis zu dieser dämmrig. */
    static final int GLOOM = 4;
    static final int DUSK = 7;
    /** Ab dieser Leuchtkraft verrät ein Licht in der Hand oder ein Feuer daneben. */
    static final int BRIGHT = 7;
    static final int FIRELIGHT = 9;

    private Stealth() {}

    /** Trägt er ein Licht in der Hand (Fackel, Laterne, Lava …)? */
    public static boolean carriesLight(Player player) {
        return shining(player.getMainHandItem()) || shining(player.getOffhandItem());
    }

    static boolean shining(ItemStack stack) {
        return stack.getItem() instanceof BlockItem block && block.getBlock().defaultBlockState().getLightEmission() >= BRIGHT || stack.is(Items.LAVA_BUCKET);
    }

    /** Der Anteil der Sichtweite, aus dem Monster ihn bemerken (höchstens 1: weiter als sonst sieht ihn keines). */
    static float visibility(ServerLevel level, ServerPlayer player, boolean torch, boolean bleeding) {
        boolean glows = torch || player.isOnFire() || player.hasEffect(MobEffects.GLOWING);
        return visibility(level.getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())), player.isCrouching() || player.isVisuallyCrawling(),
                covered(level, player), glows, bleeding);
    }

    /** Dasselbe für sich: Helligkeit, geduckt, im hohen Gras, leuchtend, blutend. */
    public static float visibility(int light, boolean low, boolean covered, boolean glows, boolean bleeding) {
        float seen = 1.0f;
        if (!glows && light <= GLOOM) {
            seen *= low ? 0.5f : 0.7f;
        } else if (!glows && light <= DUSK) {
            seen *= low ? 0.75f : 0.85f;
        }
        if (covered) {
            seen *= low ? 0.35f : 0.75f;
        }
        return bleeding ? Math.min(1.0f, seen * 1.25f) : seen;
    }

    /** Steht er in hohem Gras, im Schilf, in Büschen oder im reifen Korn? */
    static boolean covered(ServerLevel level, Player player) {
        BlockState state = level.getBlockState(player.blockPosition());
        return state.getBlock() instanceof DoublePlantBlock || state.getBlock() instanceof SugarCaneBlock || state.getBlock() instanceof SweetBerryBushBlock
                || state.getBlock() instanceof CropBlock crop && crop.getAge(state) * 2 > crop.getMaxAge();
    }

    /** Leuchtet er in die Nacht hinaus: mit einem Licht in der Hand oder an einem Feuer? */
    static boolean shines(ServerLevel level, ServerPlayer player, boolean torch) {
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        int sky = level.getBrightness(LightLayer.SKY, eye) - level.getSkyDarken();
        return sky <= GLOOM && (torch || player.isOnFire() || level.getBrightness(LightLayer.BLOCK, eye) >= FIRELIGHT);
    }
}
