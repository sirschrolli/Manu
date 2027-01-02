package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;

/**
 * Bekommt der Held Heldenerfahrung, erscheint oben links (seit 2.0; vorher über den Herzen) sein Abzeichen mit der Stufe,
 * daneben die Stufe und die freien Talentpunkte (bis 3.7 der Rang), eine goldene Leiste, die sich fließend füllt (das Neue
 * leuchtet kurz auf), darunter wie viel bis zur
 * nächsten Stufe fehlt und eine Zahl "+40", die hereinspringt – dann verblasst alles. Was schnell hintereinander kommt (im
 * Kampf), wird zusammengezählt.
 */
public final class HeroHud {
    public static final Identifier LAYER = KingdomsAtWar.id("hero_experience");
    private static final long SHOW = 3000L;
    private static final long FADE = 650L;

    private static int lastExperience = -1;
    private static int lastLevel = -1;
    private static int gained;
    private static long shownAt = -100_000L;
    private static long gainAt = -100_000L;
    private static long levelAt = -100_000L;
    /** So viele Stufen vor einem neuen Rang, einer Fähigkeit oder einem Titel meldet die Leiste das Ziel. */
    private static final int NEAR = 3;
    /** Breite der Leiste (so bleibt die Anzeige links neben den Bossleisten in der Mitte). */
    private static final int BAR_W = 88;
    private static float shown;
    private static float fresh;
    private static long lastFrame;

    private HeroHud() {}

    /**
     * Zeigt die Anzeige (z. B. beim Aufstieg) auch ohne neue Erfahrung. War sie schon verblasst, beginnt die Zählung des Gewinns von
     * vorn (sonst käme die Erfahrung des Aufstiegs, die gleich danach eintrifft, zu einem längst vergangenen Gewinn hinzu).
     */
    static void ping() {
        long now = Util.getMillis();
        if (now - shownAt >= SHOW) {
            gained = 0;
        }
        shownAt = now;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            lastExperience = -1;
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        long now = Util.getMillis();
        float dt = Mth.clamp((now - lastFrame) / 1000.0f, 0.0f, 0.1f);
        lastFrame = now;
        float progress = HeroLevel.progress(hero.experience());
        if (lastExperience < 0 || hero.experience() < lastExperience) {
            lastExperience = hero.experience();
            lastLevel = hero.level();
            shown = progress;
            fresh = progress;
        } else if (hero.experience() > lastExperience) {
            gained = now - shownAt < SHOW ? gained + hero.experience() - lastExperience : hero.experience() - lastExperience;
            if (hero.level() > lastLevel) {
                shown = 0.0f;   // neue Stufe: die Leiste beginnt von vorn
                fresh = 0.0f;
                levelAt = now;
            } else {
                fresh = Math.min(fresh, shown);
            }
            shownAt = now;
            gainAt = now;
            lastExperience = hero.experience();
            lastLevel = hero.level();
        }
        // die Leiste läuft dem Wert weich hinterher
        shown += (progress - shown) * Math.min(1.0f, dt * 5.0f);
        long age = now - shownAt;
        if (age > SHOW || mc.gui.hud.isHidden() || player.isSpectator() || mc.getDebugOverlay().showDebugScreen()) {
            fresh = progress;
            return;
        }
        float alpha = age < SHOW - FADE ? 1.0f : 1.0f - (age - (SHOW - FADE)) / (float) FADE;
        float appear = HeroGui.easeOutCubic(Math.min(1.0f, age / 180.0f));
        alpha *= appear;
        if (alpha <= 0.02f) {
            return;
        }
        Font font = mc.font;
        int color = HeroGui.levelColor();
        HeroGoals.Goal goal = HeroGoals.next(hero);
        int remaining = goal == null ? 0 : goal.level() - hero.level();
        boolean near = goal != null && remaining <= NEAR;
        // seit 2.0 oben links (dort ist sonst nichts): über den Herzen stieß sie an die Statuszeile und an die Aufstiegs-Szene
        int x = 6;
        int y = 6 - Math.round(4 * (1.0f - appear));
        int bx = x + 22;
        int bw = BAR_W;

        // ein weicher dunkler Grund: so bleibt alles auch vor hellem Himmel und Schnee lesbar
        HeroGui.shade(g, x + 60.0f, y + 12.0f + (near ? 4.0f : 0.0f), 150.0f, near ? 50.0f : 40.0f, 0.55f * alpha);

        // das Abzeichen mit der Stufe – bei einer neuen Stufe hüpft es und glüht auf
        float bump = 1.0f + 0.3f * (1.0f - HeroGui.easeOutCubic(Mth.clamp((now - levelAt) / 500.0f, 0.0f, 1.0f)));
        float pulse = 0.8f + 0.2f * Mth.sin(now / 1000.0f * 3.0f);
        float bs = 18.0f / HeroGui.BADGE;
        float bcx = x + 9.0f;
        float bcy = y + 9.0f;
        HeroGui.light(g, HeroGui.GLOW, bcx, bcy, 30.0f * bump, 0.0f, color, (0.3f * pulse + 0.4f * (bump - 1.0f) / 0.3f) * alpha);
        g.pose().pushMatrix();
        g.pose().translate(bcx, bcy);
        g.pose().scale(bump * bs, bump * bs);
        g.pose().translate(-7.5f, -7.5f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.badge(), 0, 0, HeroGui.BADGE, HeroGui.BADGE, ARGB.white(alpha));
        String level = String.valueOf(hero.level());
        g.pose().translate(7.5f, 4.5f);
        float s = level.length() >= 4 ? 0.45f : level.length() >= 3 ? 0.55f : 0.75f;
        g.pose().scale(s, s);
        int lw = font.width(level);
        g.text(font, level, -lw / 2, 0, ARGB.color(Math.round(255 * alpha), color & 0xFFFFFF), false);
        g.pose().popMatrix();

        // oben die Stufe (seit 3.8.0 ohne Rang), rechts daneben klein die freien Talentpunkte
        Component name = Component.translatable("hud.kingdomsatwar.hero.level", hero.level());
        HeroGui.text(g, font, name, bx, y + 1, ARGB.color(Math.round(240 * alpha), color & 0xFFFFFF));
        if (hero.unspent() > 0) {
            Component free = Component.translatable("hud.kingdomsatwar.hero.points", hero.unspent());
            g.pose().pushMatrix();
            g.pose().translate(bx + font.width(name) + 4, y + 2.5f);
            g.pose().scale(0.75f, 0.75f);
            g.text(font, free, 0, 0, ARGB.color(Math.round(200 * alpha), 0xC9BFA3), false);
            g.pose().popMatrix();
        }

        // die Leiste
        float flash = 1.0f - Mth.clamp((now - gainAt) / 900.0f, 0.0f, 1.0f);
        drawBar(g, bx, y + 11, bw, alpha, shown, fresh, flash, color, now);
        if (flash <= 0.0f) {
            fresh = shown;
        }
        // darunter: die neue Erfahrung springt herein und glüht kurz (rechts), links wie viel bis zur nächsten Stufe fehlt (das
        // weicht, wenn beides nicht nebeneinander passt)
        float plusLeft = bx + bw;
        if (gained > 0 && now - gainAt < SHOW) {
            float pop = HeroGui.easeOutBack(Mth.clamp((now - gainAt) / 280.0f, 0.0f, 1.0f));
            float rise = HeroGui.easeOutCubic(Mth.clamp((now - gainAt) / 600.0f, 0.0f, 1.0f));
            Component plus = Component.translatable("hud.kingdomsatwar.hero.plus", HeroGui.number(gained));
            float pw = font.width(plus);
            float px = bx + bw - pw;
            plusLeft = px;
            float py = y + 19.0f + 3.0f * (1.0f - rise);
            float glow = 1.0f - Mth.clamp((now - gainAt) / 700.0f, 0.0f, 1.0f);
            HeroGui.light(g, HeroGui.GLOW, px + pw / 2.0f, py + 4.0f, 22.0f + pw, 0.0f, 0xFFF2C14E, 0.45f * glow * alpha);
            g.pose().pushMatrix();
            g.pose().translate(px + pw / 2.0f, py + 4.0f);
            float ps = 0.75f + 0.25f * pop;
            g.pose().scale(ps, ps);
            HeroGui.text(g, font, plus, -Math.round(pw / 2.0f), -4, ARGB.color(Math.round(255 * alpha), 0xFFE7A0));
            g.pose().popMatrix();
        }
        if (hero.level() < HeroLevel.MAX_LEVEL) {
            Component rest = Component.translatable("hud.kingdomsatwar.hero.to_next", HeroGui.number(HeroLevel.total(hero.level() + 1) - hero.experience()));
            if (bx + font.width(rest) * 0.75f + 4.0f <= plusLeft) {
                g.pose().pushMatrix();
                g.pose().translate(bx, y + 20.0f);
                g.pose().scale(0.75f, 0.75f);
                g.text(font, rest, 0, 0, ARGB.color(Math.round(200 * alpha), 0xC9BFA3), false);
                g.pose().popMatrix();
            }
        }
        // ein Ziel ist nah: „Noch 2 Stufen: Rang Held“
        if (near) {
            float in = HeroGui.easeOutCubic(Math.min(1.0f, age / 400.0f));
            int a = Math.round(255 * alpha * in);
            net.minecraft.world.item.ItemStack icon = goal.icon();
            if (icon != null) {
                g.pose().pushMatrix();
                g.pose().translate(bx, y + 28);
                g.pose().scale(0.5f, 0.5f);
                g.item(icon, 0, 0);
                g.pose().popMatrix();
            } else {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.LOCK, bx, y + 28, 8, 8, ARGB.white(alpha * in));
            }
            Component hint = Component.translatable(remaining == 1 ? "hud.kingdomsatwar.hero.goal.one" : "hud.kingdomsatwar.hero.goal", remaining,
                    goal.label());
            g.pose().pushMatrix();
            g.pose().translate(bx + 10, y + 29.5f);
            g.pose().scale(0.75f, 0.75f);
            HeroGui.text(g, font, hint, 0, 0, ARGB.color(a, goal.color() & 0xFFFFFF));
            g.pose().popMatrix();
        }
    }

    private static void drawBar(GuiGraphicsExtractor g, int x, int y, int w, float alpha, float progress, float fresh, float flash, int color, long now) {
        int a = Math.round(255 * alpha);
        g.fill(x, y, x + w, y + 6, ARGB.color(Math.round(a * 0.8f), 11, 9, 16));
        g.fill(x + 1, y + 1, x + w - 1, y + 5, ARGB.color(Math.round(a * 0.85f), 36, 31, 52));
        int fill = Math.round((w - 2) * Mth.clamp(progress, 0.0f, 1.0f));
        if (fill > 0) {
            int top = ARGB.srgbLerp(0.45f, color, 0xFFFFFFFF);
            g.fillGradient(x + 1, y + 1, x + 1 + fill, y + 5, ARGB.color(a, top & 0xFFFFFF), ARGB.color(a, color & 0xFFFFFF));
            // ein Schimmer wandert durch die Füllung
            float t = (now / 1000.0f * 0.6f) % 1.0f;
            int sx = x + 1 + Math.round((w + 10) * t) - 8;
            for (int i = 0; i < 6; i++) {
                int px = sx + i;
                if (px >= x + 1 && px < x + 1 + fill) {
                    float k = 1.0f - Math.abs(i - 2.5f) / 3.0f;
                    g.fill(px, y + 1, px + 1, y + 5, ARGB.color(Math.round(a * 0.35f * k), 255, 255, 255));
                }
            }
            if (flash > 0.0f && fresh < progress) {
                int from = x + 1 + Math.round((w - 2) * Mth.clamp(fresh, 0.0f, 1.0f));
                g.fill(from, y + 1, x + 1 + fill, y + 5, ARGB.color(Math.round(a * 0.75f * flash), 255, 250, 225));
            }
            g.fill(x + fill, y + 1, x + 1 + fill, y + 5, ARGB.color(a, 255, 255, 235));
        }
    }
}
