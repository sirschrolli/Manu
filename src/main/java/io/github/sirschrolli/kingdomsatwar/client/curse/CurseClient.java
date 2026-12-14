package io.github.sirschrolli.kingdomsatwar.client.curse;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.curse.Curses;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Die verfluchten Gegenstände im Client (seit 3.6.3): der Priester und das Fluchmal – eine kleine violette Flamme oben rechts im Fach
 * jedes Stücks, auf dem ein Fluch liegt (sie flackert leise). Ein gelöster Fluch trägt kein Mal.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CurseClient {
    private static final Identifier MARK = KingdomsAtWar.id("curse/mark");

    private CurseClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Cursed.PRIEST.get(), PriestRenderer::new);
    }

    /** Für alle Gegenstände angemeldet (welche einen Fluch tragen können, ließe sich hier noch nicht fragen); ohne Fluch tut es nichts. */
    @SubscribeEvent
    static void registerDecorations(RegisterItemDecorationsEvent event) {
        IItemDecorator mark = CurseClient::mark;
        for (Item item : BuiltInRegistries.ITEM) {
            event.register(item, mark);
        }
    }

    private static boolean mark(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        if (!Curses.cursed(stack)) {
            return false;
        }
        float flicker = 0.78f + 0.22f * Mth.sin((Util.getMillis() % 100000L) / 170.0f + x * 0.7f + y * 0.3f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, MARK, x + 10, y, 6, 8, ARGB.white(flicker));
        return false;
    }
}
