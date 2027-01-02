package io.github.sirschrolli.kingdomsatwar.client.rune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneEffects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Die Runenschmiede auf dem eigenen Bildschirm (seit 3.6.0): ihr Fenster und die kleine Rune in der Ecke jedes Stücks, das eine trägt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class RuneClient {
    /** Die kleinen Runen (7 × 9, schon gefärbt, mit dunklem Rand) liegen im Bild des Fensters. */
    private static final int MARK_U = 128;
    private static final int MARK_V = 166;
    private static final int MARK_W = 7;
    private static final int MARK_H = 9;

    private RuneClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Runes.RUNE_FORGE_MENU.get(), RuneForgeScreen::new);
    }

    /**
     * Jedes Stück, das eine Rune trägt, zeigt sie oben links im Fach. Angemeldet für alle Gegenstände – welche eine Rune aufnehmen,
     * ließe sich hier noch nicht fragen (ihre Datenkomponenten sind noch nicht gebunden); ohne Rune tut die Marke nichts.
     */
    @SubscribeEvent
    static void registerDecorations(RegisterItemDecorationsEvent event) {
        IItemDecorator mark = RuneClient::mark;
        for (Item item : BuiltInRegistries.ITEM) {
            event.register(item, mark);
        }
    }

    private static boolean mark(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        Rune rune = RuneEffects.of(stack);
        if (rune == null) {
            return false;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, RuneForgeScreen.TEXTURE, x, y, MARK_U + rune.ordinal() * (MARK_W + 1), MARK_V, MARK_W, MARK_H,
                256, 256);
        return false;
    }
}
