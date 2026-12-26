package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.group.Downed;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Das Aufhelfen auf dem Bildschirm (seit 1.0 Beta 17): Wer am Boden liegt, sieht den Rand rot pochen, die Sekunden und wie weit ihm schon
 * aufgeholfen ist; wer neben einem Gefallenen steht, sieht, welche Taste er halten muss, und dieselbe Leiste.
 */
public final class DownedOverlay {
    public static final Identifier LAYER = KingdomsAtWar.id("downed");
    /** Der rote Rand liegt unter allem anderen, damit Leisten und Chat lesbar bleiben. */
    public static final Identifier EDGE_LAYER = KingdomsAtWar.id("downed_edge");
    private static final Identifier EDGE = GroupClient.sprite("edge");
    private static final Identifier HELP_BAR = GroupClient.sprite("help_bar");
    private static final Identifier HELP_FILL = GroupClient.sprite("help_fill");
    /** Weiches Ein- und Ausblenden des Rands. */
    private static float shown;

    private DownedOverlay() {}

    static void renderEdge(GuiGraphicsExtractor g, DeltaTracker delta) {
        Player self = Minecraft.getInstance().player;
        GroupClient.Down own = self == null ? null : GroupClient.down(self.getUUID());
        shown = Mth.clamp(shown + (own != null ? 0.08f : -0.05f), 0.0f, 1.0f);
        if (shown <= 0.01f) {
            return;
        }
        // je weniger Zeit bleibt, desto schneller pocht es
        float hurry = own == null ? 0.0f : 1.0f - Mth.clamp(own.seconds() * 20.0f / own.state().time(), 0.0f, 1.0f);
        float beat = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * (3.0f + 5.0f * hurry));
        g.blitSprite(RenderPipelines.GUI_TEXTURED, EDGE, 0, 0, g.guiWidth(), g.guiHeight(), ARGB.white(shown * (0.7f + 0.3f * beat)));
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player self = mc.player;
        if (self == null || mc.gui.hud.isHidden()) {
            return;
        }
        GroupClient.Down own = GroupClient.down(self.getUUID());
        if (own != null) {
            own(g, mc, own);
            return;
        }
        Player fallen = nearest(mc, self);
        GroupClient.Down down = fallen == null ? null : GroupClient.down(fallen.getUUID());
        if (down != null) {
            float cx = g.guiWidth() / 2.0f;
            float cy = g.guiHeight() / 2.0f + 18.0f;
            boolean helping = down.state().help() > 0.0f;
            Component text = helping ? Component.translatable("hud.kingdomsatwar.downed.helping", fallen.getName())
                    : Component.translatable("hud.kingdomsatwar.downed.help", mc.options.keyUse.getTranslatedKeyMessage(), fallen.getName(),
                            Mth.ceil(down.seconds()));
            HeroGui.shade(g, cx, cy + 6.0f, mc.font.width(text) + 60.0f, 44.0f, 0.55f);
            HeroGui.centered(g, mc.font, text, cx, cy, helping ? HeroGui.GOOD : 0xFFFFC0B4, 1.0f);
            if (helping) {
                bar(g, cx, cy + 12.0f, down.state().help());
            }
        }
    }

    private static void own(GuiGraphicsExtractor g, Minecraft mc, GroupClient.Down own) {
        Font font = mc.font;
        float cx = g.guiWidth() / 2.0f;
        float cy = g.guiHeight() * 0.32f;
        float beat = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 5.0f);
        boolean helped = own.state().help() > 0.0f;
        HeroGui.shade(g, cx, cy + 26.0f, 250.0f, 110.0f, 0.6f);
        HeroGui.centered(g, font, Component.translatable("hud.kingdomsatwar.downed.title"), cx, cy, ARGB.srgbLerp(beat, 0xFFFF6A5A, 0xFFFFB8A8), 1.6f);
        if (helped) {
            HeroGui.centered(g, font, Component.translatable("hud.kingdomsatwar.downed.being_helped"), cx, cy + 22.0f, HeroGui.GOOD, 1.0f);
            bar(g, cx, cy + 36.0f, own.state().help());
        } else {
            HeroGui.centered(g, font, Component.literal(String.valueOf(Mth.ceil(own.seconds()))), cx, cy + 19.0f, HeroGui.TEXT, 2.2f);
            HeroGui.centered(g, font, Component.translatable("hud.kingdomsatwar.downed.wait"), cx, cy + 41.0f, HeroGui.TEXT, 0.85f);
        }
        Component giveUp = Component.translatable("hud.kingdomsatwar.downed.give_up", mc.options.keyShift.getTranslatedKeyMessage());
        HeroGui.centered(g, font, giveUp, cx, cy + 54.0f, HeroGui.MUTED, 0.75f);
        if (own.state().giveUp() > 0.0f) {
            int w = Math.round(font.width(giveUp) * 0.75f);
            int x = Math.round(cx - w / 2.0f);
            int y = Math.round(cy + 63.0f);
            g.fill(x, y, x + w, y + 2, 0x90201418);
            g.fill(x, y, x + Math.round(w * own.state().giveUp()), y + 2, 0xFFFF5A46);
        }
    }

    /** Die Leiste des Aufhelfens, mittig bei x. */
    private static void bar(GuiGraphicsExtractor g, float cx, float y, float progress) {
        int x = Math.round(cx) - 52;
        int top = Math.round(y);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HELP_BAR, x, top, 104, 11);
        int width = Mth.ceil(Mth.clamp(progress, 0.0f, 1.0f) * 100.0f);
        if (width > 0) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HELP_FILL, 100, 7, 0, 0, x + 2, top + 2, width, 7);
            HeroGui.light(g, HeroGui.GLOW, x + 2 + width, top + 5.5f, 18.0f, 0.0f, 0xFFB8FF9A, 0.7f);
        }
    }

    /** Der Gefallene, dem man gerade aufhelfen könnte: auf den man blickt – sonst der nächste in Reichweite. */
    private static @Nullable Player nearest(Minecraft mc, Player self) {
        if (mc.crosshairPickEntity instanceof Player target && GroupClient.down(target.getUUID()) != null) {
            return target;
        }
        Player best = null;
        double distance = Downed.REACH * Downed.REACH;
        for (Player other : mc.level.players()) {
            if (other != self && GroupClient.down(other.getUUID()) != null && other.distanceToSqr(self) < distance) {
                best = other;
                distance = other.distanceToSqr(self);
            }
        }
        return best;
    }
}
