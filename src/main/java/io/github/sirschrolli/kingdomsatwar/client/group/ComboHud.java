package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.group.Combos;
import io.github.sirschrolli.kingdomsatwar.network.ComboPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Die Kombo unter dem Fadenkreuz (seit 1.0 Beta 18): Mit jedem Wechsel springt die Zahl größer und heißer hervor, darunter läuft die Zeit
 * ab, in der der andere zuschlagen muss. Beim achten Hieb entlädt sie sich mit Strahlen.
 */
public final class ComboHud {
    public static final Identifier LAYER = KingdomsAtWar.id("combo");
    private static final long BURST_TIME = 1100L;

    private static int count;
    private static int highest;
    private static boolean burst;
    private static long hitAt = -100_000L;

    private ComboHud() {}

    /** Die höchste Kombo, seit man im Spiel ist (für die Probe zu zweit). */
    public static int highest() {
        return highest;
    }

    static void hit(ComboPayload payload) {
        highest = Math.max(highest, payload.count());
        count = payload.count();
        burst = payload.burst();
        hitAt = Util.getMillis();
    }

    static void forget() {
        hitAt = -100_000L;
    }

    /** Für die Vorführung. */
    public static void show(int hits, boolean unleashed) {
        hit(new ComboPayload(0, hits, unleashed));
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long age = Util.getMillis() - hitAt;
        long time = burst ? BURST_TIME : Combos.WINDOW * 50L;
        if (mc.player == null || age > time || mc.gui.hud.isHidden()) {
            return;
        }
        float cx = g.guiWidth() / 2.0f;
        float cy = g.guiHeight() / 2.0f + 26.0f;
        float jump = 1.0f + 0.7f * (1.0f - HeroGui.easeOutCubic(Mth.clamp(age / 220.0f, 0.0f, 1.0f)));
        float alpha = Mth.clamp((time - age) / 300.0f, 0.0f, 1.0f);
        // von Gold über Orange nach Rot, je höher die Kombo
        float heat = Mth.clamp((count - 2) / (float) (Combos.BURST - 2), 0.0f, 1.0f);
        int color = heat < 0.5f ? ARGB.srgbLerp(heat * 2.0f, 0xFFFFE08A, 0xFFFFA030) : ARGB.srgbLerp(heat * 2.0f - 1.0f, 0xFFFFA030, 0xFFFF5030);
        if (burst) {
            float t = Mth.clamp(age / 500.0f, 0.0f, 1.0f);
            HeroGui.light(g, HeroGui.RAYS, cx, cy + 4.0f, 60.0f + 90.0f * t, HeroGui.seconds() * 0.8f, 0xFFFFB040, 0.8f * alpha * (1.0f - 0.5f * t));
            HeroGui.light(g, HeroGui.RING, cx, cy + 4.0f, 20.0f + 130.0f * HeroGui.easeOutCubic(t), 0.0f, 0xFFFFD070, 0.9f * (1.0f - t));
            HeroGui.centered(g, mc.font, Component.translatable("hud.kingdomsatwar.combo.burst"), cx, cy, ARGB.multiplyAlpha(0xFFFFE6A0, alpha), 1.3f * jump);
            return;
        }
        HeroGui.light(g, HeroGui.GLOW, cx, cy + 4.0f, 40.0f + 30.0f * heat, 0.0f, color, (0.25f + 0.35f * heat) * alpha);
        HeroGui.centered(g, mc.font, Component.translatable("hud.kingdomsatwar.combo", count), cx, cy, ARGB.multiplyAlpha(color, alpha), jump);
        int half = Math.round(22.0f * (1.0f - age / (float) time));
        int y = Math.round(cy) + 11;
        g.fill(Math.round(cx) - half, y, Math.round(cx) + half, y + 1, ARGB.multiplyAlpha(color, alpha * 0.8f));
    }
}
