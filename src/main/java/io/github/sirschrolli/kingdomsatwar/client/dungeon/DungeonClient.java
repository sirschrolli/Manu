package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was vom Fluch eines Dungeons (seit 3.2.5) nur im Spiel des Spielers zu sehen ist: Unter „Fremde Gesichter“ trägt niemand einen Namen
 * über dem Kopf. Welcher Fluch gilt, schickt der Server mit ({@code DUNGEON_BANE}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DungeonClient {
    private DungeonClient() {}

    /** Die Flüche und Segen, unter denen der Spieler gerade steht (seit 3.2.8 auch mehrere: Manuel würfelt dazu). */
    public static java.util.List<DungeonBane> banes() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null ? DungeonBane.parse(minecraft.player.getData(ModAttachments.DUNGEON_BANE)) : java.util.List.of();
    }

    /** Steht der Spieler gerade unter diesem Fluch oder Segen? */
    public static boolean has(DungeonBane bane) {
        return banes().contains(bane);
    }

    /** Der erste Fluch oder Segen, unter dem der Spieler gerade steht – oder {@code null}. */
    public static @Nullable DungeonBane bane() {
        java.util.List<DungeonBane> banes = banes();
        return banes.isEmpty() ? null : banes.getFirst();
    }

    @SubscribeEvent
    static void onNameTag(RenderNameTagEvent.CanRender event) {
        if (event.getEntity() instanceof Player && has(DungeonBane.STRANGE_FACES)) {
            event.setCanRender(TriState.FALSE);
        }
    }

    // =====================================================================================
    // Dichter Nebel
    // =====================================================================================

    /**
     * Dichter Nebel: Die Sicht endet nach neun Blöcken (mit dem Talisman der Wahrheit nach doppelt so vielen). Flackernde Lichter: Wenn
     * sie erlöschen, rückt die Finsternis bis auf ein paar Schritte heran (als schwarzer Nebel – auch ohne Anzeige, F1, bleibt es dunkel).
     */
    @SubscribeEvent
    static void onFog(net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean talisman = io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(minecraft.player);
        float far;
        if (has(DungeonBane.THICK_FOG)) {
            far = talisman ? 18.0f : 9.0f;
        } else if (has(DungeonBane.FLICKERING_LIGHTS) && minecraft.level != null) {
            float dark = blackout(minecraft.level.getGameTime(), talisman);
            if (dark <= 0.01f) {
                return;
            }
            far = 2.5f + (1.0f - dark) * 25.0f;
        } else {
            return;
        }
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * 0.15f));
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), far));
        net.minecraft.client.renderer.fog.FogData data = event.getFogData();
        data.skyEnd = Math.min(data.skyEnd, far);
        data.cloudEnd = Math.min(data.cloudEnd, far);
    }

    @SubscribeEvent
    static void onFogColor(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (has(DungeonBane.THICK_FOG)) {
            event.setRed(0.30f);
            event.setGreen(0.31f);
            event.setBlue(0.34f);
        } else if (has(DungeonBane.FLICKERING_LIGHTS) && minecraft.level != null) {
            float light = 1.0f - blackout(minecraft.level.getGameTime(), io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(minecraft.player));
            event.setRed(event.getRed() * light);
            event.setGreen(event.getGreen() * light);
            event.setBlue(event.getBlue() * light);
        }
    }

    // =====================================================================================
    // Flackernde Lichter
    // =====================================================================================

    /** Alle halbe Minute (mit dem Talisman alle Minute) erlöschen die Lichter: erst ein Flackern, dann Finsternis, dann kommen sie wieder. */
    static final int FLICKER_CYCLE = 600;
    static final int FLICKER_LENGTH = 100;

    /** Wie finster es gerade ist (0 hell, 1 schwarz) – aus der Spielzeit, für alle gleich. */
    public static float blackout(long time, boolean talisman) {
        int cycle = talisman ? FLICKER_CYCLE * 2 : FLICKER_CYCLE;
        long n = Math.floorDiv(time, cycle);
        long start = n * cycle + Math.floorMod((n * 0x9E3779B97F4A7C15L) >>> 33, cycle - FLICKER_LENGTH - 20);
        long t = time - start;
        if (t < 0 || t >= FLICKER_LENGTH) {
            return 0.0f;
        }
        if (t < 24) {
            // das Flackern: kurz aus, kurz an, unregelmäßig
            return (0b101101001101L >> (t / 2) & 1) == 1 ? 0.8f : 0.05f;
        }
        if (t < 78) {
            return 0.94f;
        }
        return 0.94f * (1.0f - (t - 78) / 22.0f);
    }

    /** Wenn die Lichter erlöschen, zischt es. */
    @SubscribeEvent
    static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.isPaused() || !has(DungeonBane.FLICKERING_LIGHTS)) {
            return;
        }
        boolean talisman = io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(minecraft.player);
        long time = minecraft.level.getGameTime();
        if (blackout(time, talisman) > 0.5f && blackout(time - 1, talisman) < 0.5f) {
            minecraft.level.playLocalSound(minecraft.player.getX(), minecraft.player.getEyeY(), minecraft.player.getZ(),
                    net.minecraft.sounds.SoundEvents.CANDLE_EXTINGUISH, net.minecraft.sounds.SoundSource.AMBIENT, 0.6f, 0.7f, false);
        }
    }

    /** Beute aus einer Truhe des Dungeons trägt einen Hinweis: Sie ist verloren, wenn man im Dungeon stirbt. */
    @SubscribeEvent
    static void onTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot.marked(event.getItemStack())) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.kingdomsatwar.dungeon_loot")
                    .withStyle(net.minecraft.ChatFormatting.DARK_RED));
        }
        // der Talisman der Wahrheit nennt im Dungeon den Fluch oder Segen (nur seinem Träger – die anderen sehen ihn so nicht)
        if (event.getItemStack().getItem() instanceof io.github.sirschrolli.kingdomsatwar.accessory.AccessoryItem item
                && item.accessory() == io.github.sirschrolli.kingdomsatwar.accessory.Accessory.TRUTH_TALISMAN && bane() != null) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.kingdomsatwar.truth_talisman.here", bane().title()));
        }
    }
}
