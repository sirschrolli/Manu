package io.github.sirschrolli.kingdomsatwar.client.season;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Die Jahreszeiten auf dem Client (seit 2.4.1): In Welten anderer Server rechnet er die Jahreszeit selbst aus der Uhr aus (im
 * Einzelspieler tut es der eingebaute Server); färben sich Gras und Laub um, zeichnet er die Welt neu. Birken und Fichten, deren
 * Laub sonst eine feste Farbe hat, färben sich mit (Birken im Herbst golden).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SeasonClient {
    /** Wie Minecraft die Birken und Fichten färbt. */
    private static final int BIRCH = -8345771;
    private static final int SPRUCE = -10380959;

    private static int drawn = -1;

    private SeasonClient() {}

    @SubscribeEvent
    static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        Seasons.register(event.getPlayer().level().registryAccess());
        if (Minecraft.getInstance().getSingleplayerServer() == null) {
            Seasons.calendar(Seasons.usual());
        }
        drawn = -1;
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Seasons.reset();
        drawn = -1;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        if (minecraft.getSingleplayerServer() == null) {
            // wie lang die Jahreszeiten dort sind, steht an der Oberwelt (anderswo gilt, was zuletzt bekannt war)
            SeasonCalendar calendar = minecraft.level.dimension() == Level.OVERWORLD ? minecraft.level.getData(ModAttachments.SEASON_CALENDAR)
                    : SeasonCalendar.NONE;
            if (calendar.known()) {
                Seasons.calendar(calendar);
            }
            Seasons.climate(Math.floorDiv(minecraft.level.getOverworldClockTime(), 24000L));
        }
        int key = Seasons.colorKey();
        if (key != drawn) {
            if (drawn >= 0) {
                // Gras und Laub haben neue Farben: alles neu zeichnen
                minecraft.levelExtractor.allChanged();
            }
            drawn = key;
        }
    }

    @SubscribeEvent
    static void registerTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(seasonal(BIRCH, true)), Blocks.BIRCH_LEAVES);
        event.register(List.of(seasonal(SPRUCE, false)), Blocks.SPRUCE_LEAVES);
    }

    /** Eine feste Laubfarbe, die sich in der Welt mit der Jahreszeit ändert (in der Hand nicht). */
    private static BlockTintSource seasonal(int color, boolean birch) {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return color;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return birch ? Seasons.birch(color) : Seasons.spruce(color);
            }
        };
    }
}
