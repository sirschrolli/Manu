package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Das Lagerfeuer in den Fenstern beim Start der Welt (seit 1.0 Beta 18): acht Bilder Flammen, ihr Schein und aufsteigende Funken. */
final class LobbyFire {
    private static final Identifier FLAMES = KingdomsAtWar.id("textures/gui/start/fire.png");
    private static final int W = 26;
    private static final int H = 30;
    private static final int FRAMES = 8;

    private LobbyFire() {}

    /** Zeichnet das Feuer: unten in der Mitte bei (cx, ground), in {@code scale}-facher Größe. */
    static void draw(GuiGraphicsExtractor g, float cx, float ground, float scale, float time) {
        float flicker = 0.82f + 0.10f * Mth.sin(time * 9.0f) + 0.08f * Mth.sin(time * 17.3f + 1.0f);
        HeroGui.lightRect(g, HeroGui.GLOW, cx, ground - 6.0f * scale, 150.0f * scale, 84.0f * scale, 0xFFFF8A30, 0.42f * flicker);
        HeroGui.light(g, HeroGui.GLOW, cx, ground - 11.0f * scale, 62.0f * scale, 0.0f, 0xFFFFB84A, 0.55f * flicker);
        int frame = Math.floorMod((int) (time * 11.0f), FRAMES);
        g.pose().pushMatrix();
        g.pose().translate(cx - W * scale / 2.0f, ground - H * scale);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, FLAMES, 0, 0, frame * W, 0.0f, W, H, W * FRAMES, H);
        g.pose().popMatrix();
        for (int i = 0; i < 9; i++) {
            float speed = 9.0f + (i * 37 % 8);
            float life = ((time * speed + i * 23.7f) % 46.0f) / 46.0f;
            float x = cx + (((i * 53) % 13) - 6) * 0.8f * scale + Mth.sin(time * 1.6f + i * 2.1f) * 5.0f * life * scale;
            float y = ground - (14.0f + 46.0f * life) * scale;
            HeroGui.light(g, HeroGui.GLOW, x, y, (4.5f - 2.0f * life) * scale, 0.0f, i % 3 == 0 ? 0xFFFFE08A : 0xFFFF8A30, 0.9f * (1.0f - life) * flicker);
        }
    }
}
