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

    /** Der Fluch oder Segen, unter dem der Spieler gerade steht – oder {@code null}. */
    public static @Nullable DungeonBane bane() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null ? DungeonBane.byId(minecraft.player.getData(ModAttachments.DUNGEON_BANE)) : null;
    }

    @SubscribeEvent
    static void onNameTag(RenderNameTagEvent.CanRender event) {
        if (event.getEntity() instanceof Player && bane() == DungeonBane.STRANGE_FACES) {
            event.setCanRender(TriState.FALSE);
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
