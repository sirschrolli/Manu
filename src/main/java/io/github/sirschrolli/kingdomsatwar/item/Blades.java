package io.github.sirschrolli.kingdomsatwar.item;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/**
 * Klingen gegen Spinnweben (seit 1.0 Beta 5, beim Testen gewünscht): Alles mit Klinge ({@link ModTags.Items#BLADES} – die Schwerter von
 * Minecraft, dazu Schwerter, Klingen, Säbel, Dolche, Sicheln und Sensen der Mod) zerschneidet Spinnweben und Sternenspinnweben
 * ({@link ModTags.Blocks#WEBS}) so schnell, wie ein Schwert eine Spinnwebe zerschneidet, und bekommt den Faden – auch dort, wo man
 * sonst nichts abbauen darf (Dungeons, Kampfdimensionen, Spiegelreich, Sandgrab, Labyrinth; dort fragen die Verbote
 * {@link #cutsWeb}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Blades {
    /** So schnell zerschneidet ein Schwert von Minecraft eine Spinnwebe. */
    public static final float WEB_SPEED = 15.0f;

    private Blades() {}

    /** Zerschneidet dieses Wesen mit dem, was es in der Hand hält, diesen Block – eine Spinnwebe mit einer Klinge? */
    public static boolean cutsWeb(@Nullable Entity entity, @Nullable BlockState state) {
        return entity instanceof Player player && state != null && state.is(ModTags.Blocks.WEBS) && player.getMainHandItem().is(ModTags.Items.BLADES);
    }

    /** So schnell wie ein Schwert – Eile, Wasser und Sprung zählen wie sonst auch. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!cutsWeb(event.getEntity(), event.getState())) {
            return;
        }
        ItemStack blade = event.getEntity().getMainHandItem();
        float own = blade.getDestroySpeed(event.getState());
        if (own < WEB_SPEED) {
            event.setNewSpeed(event.getNewSpeed() * WEB_SPEED / Math.max(own, 0.001f));
        }
    }

    /** Mit einer Klinge fällt der Faden (Spinnweben geben sonst nur dem richtigen Werkzeug etwas). */
    @SubscribeEvent
    static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (cutsWeb(event.getEntity(), event.getTargetBlock())) {
            event.setCanHarvest(true);
        }
    }
}
