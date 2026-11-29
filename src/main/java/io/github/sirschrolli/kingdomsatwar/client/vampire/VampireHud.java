package io.github.sirschrolli.kingdomsatwar.client.vampire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.ArrayList;
import java.util.List;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Die Anzeige des Vampirs (seit 2.0) oben links, wo sonst die Heldenstufe erscheint – ein Vampir steigt nicht mehr auf, er
 * lebt vom Blut: die rote Fledermaus, „VAMPIR“, daneben Sonne oder Mond (geschwächt oder gestärkt), darunter zwanzig Tropfen –
 * so viele leuchten rot, wie er Blutpunkte hat; der Tropfen, der als nächster verfliegt, flackert in seinen letzten
 * Sekunden. Was das Blut gerade bringt, steht klein darunter. Steht er in der Sonne, glüht alles rot, die Ränder des
 * Bildschirms brennen, und „DIE SONNE BRENNT!“ blinkt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class VampireHud {
    public static final Identifier LAYER = KingdomsAtWar.id("vampire");
    private static final Identifier DROP_FULL = KingdomsAtWar.id("vampire/drop_full");
    private static final Identifier DROP_EMPTY = KingdomsAtWar.id("vampire/drop_empty");
    private static final Identifier SUN = KingdomsAtWar.id("vampire/sun");
    private static final Identifier MOON = KingdomsAtWar.id("vampire/moon");
    private static final Identifier EMBLEM = KingdomsAtWar.id("vampire/emblem");
    private static final int BLOOD_RED = 0xFFC0182A;
    /** Wie hell die Anzeige leuchtet, wenn ein Tropfen dazukommt (weich ausklingend). */
    private static int lastPoints = -1;
    private static long gainAt = -100_000L;
    private static float burn;
    private static long lastFrame;

    private VampireHud() {}

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, LAYER, VampireHud::render);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.gui.hud.isHidden() || player.isSpectator() || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        Vampirism.State state = player.getData(ModAttachments.VAMPIRE);
        if (!state.vampire()) {
            lastPoints = -1;
            return;
        }
        long now = Util.getMillis();
        float dt = Mth.clamp((now - lastFrame) / 1000.0f, 0.0f, 0.1f);
        lastFrame = now;
        long time = player.level().getGameTime();
        int points = state.points(time);
        if (lastPoints >= 0 && points > lastPoints) {
            gainAt = now;
        }
        lastPoints = points;
        Vampirism.Phase phase = Vampirism.phase(player.level());
        boolean sun = phase == Vampirism.Phase.DAY && !player.isCreative() && !player.isSleeping() && Vampirism.inSun(player);
        burn = Mth.clamp(burn + (sun ? dt * 2.5f : -dt * 1.5f), 0.0f, 1.0f);
        float seconds = now / 1000.0f;
        Font font = mc.font;

        // die Ränder brennen in der Sonne
        if (burn > 0.01f) {
            float flicker = 0.75f + 0.25f * Mth.sin(seconds * 9.0f);
            vignette(g, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), burn * flicker);
        }

        int x = 6;
        int y = 6;
        // ein weicher dunkler Grund (wie bei der Heldenstufe), in der Sonne rötlich
        HeroGui.shade(g, x + 62.0f, y + 15.0f, 150.0f, 44.0f, 0.55f);
        if (burn > 0.01f) {
            HeroGui.light(g, HeroGui.GLOW, x + 8.0f, y + 8.0f, 44.0f, 0.0f, 0xFFFF3020, 0.5f * burn);
        }
        // die Fledermaus: beim Trinken hüpft sie und glüht auf
        float gain = 1.0f - Mth.clamp((now - gainAt) / 700.0f, 0.0f, 1.0f);
        float bump = 1.0f + 0.25f * HeroGui.easeOutCubic(gain);
        HeroGui.light(g, HeroGui.GLOW, x + 8.0f, y + 7.0f, 26.0f * bump, 0.0f, BLOOD_RED, 0.25f + 0.5f * gain);
        g.pose().pushMatrix();
        g.pose().translate(x + 8.0f, y + 6.5f);
        g.pose().scale(bump, bump);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, EMBLEM, -8, -6, 16, 13);
        g.pose().popMatrix();

        // „VAMPIR“ und die Tageszeit
        int tx = x + 20;
        Component title = Component.translatable("hud.kingdomsatwar.vampire.title");
        HeroGui.text(g, font, title, tx, y + 1, sun ? ARGB.srgbLerp(0.5f + 0.5f * Mth.sin(seconds * 10.0f), 0xFFFF4A3A, 0xFFFFD0A0) : 0xFFE0303E);
        int px = tx + font.width(title) + 6;
        Identifier icon = phase == Vampirism.Phase.NIGHT ? MOON : SUN;
        if (phase != Vampirism.Phase.NONE) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, icon, px, y, 9, 9);
            px += 11;
        }
        Component phaseText = Component.translatable(switch (phase) {
            case DAY -> "hud.kingdomsatwar.vampire.day";
            case NIGHT -> "hud.kingdomsatwar.vampire.night";
            case NONE -> "hud.kingdomsatwar.vampire.timeless";
        });
        g.pose().pushMatrix();
        g.pose().translate(px, y + 2.0f);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, phaseText, 0, 0, phase == Vampirism.Phase.DAY ? 0xFFE8B070 : phase == Vampirism.Phase.NIGHT ? 0xFFB8C4E8 : 0xFFB0A8B8, true);
        g.pose().popMatrix();

        // zwanzig Tropfen in zwei Reihen zu zehn
        List<Long> fading = new ArrayList<>();
        for (long until : state.blood()) {
            if (until > time) {
                fading.add(until);
            }
        }
        long next = state.nextExpiry(time);
        boolean flicker = next > 0 && next < 15 * 20 && (now / 180) % 2 == 0;
        int dy = y + 11;
        for (int i = 0; i < Vampirism.MAX_BLOOD; i++) {
            int col = i % 10;
            int row = i / 10;
            int dx = tx + col * 8;
            int ry = dy + row * 10;
            boolean full = i < points;
            // der Tropfen, der als nächster verfliegt, ist der letzte gefüllte
            boolean last = full && i == points - 1;
            if (full && !(last && flicker)) {
                float pop = last && gain > 0.0f ? 1.0f + 0.35f * gain : 1.0f;
                g.pose().pushMatrix();
                g.pose().translate(dx + 3.5f, ry + 5.0f);
                g.pose().scale(pop, pop);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, DROP_FULL, -4, -5, 7, 10);
                g.pose().popMatrix();
            } else {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, DROP_EMPTY, dx, ry, 7, 10, ARGB.white(full ? 0.55f : 0.8f));
            }
        }
        // was das Blut gerade bringt – oder, ohne Blut, was zu tun ist
        Component info;
        if (points > 0) {
            String damage = String.format(java.util.Locale.ROOT, "%.1f", Vampirism.bloodDamage(points)).replace('.', ',');
            int speed = Math.round((float) Vampirism.bloodSpeed(points) * 100.0f);
            int steal = Math.round(Vampirism.bloodSteal(points) * 100.0f);
            info = Component.translatable("hud.kingdomsatwar.vampire.bonus", damage, speed, steal);
        } else {
            info = Component.translatable("hud.kingdomsatwar.vampire.hungry");
        }
        g.pose().pushMatrix();
        g.pose().translate(tx, dy + 21.0f);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, info, 0, 0, points > 0 ? 0xFFE8A0A6 : 0xFFB0A8B8, true);
        if (next > 0) {
            int s = (int) (next / 20);
            Component fades = Component.translatable("hud.kingdomsatwar.vampire.fades", String.format("%d:%02d", s / 60, s % 60));
            g.text(font, fades, 0, 11, next < 15 * 20 ? 0xFFFF6A6A : 0xFF9A90A4, true);
        }
        g.pose().popMatrix();

        // in der Sonne: die Warnung
        if (burn > 0.01f) {
            Component warn = Component.translatable("hud.kingdomsatwar.vampire.sun");
            float blink = 0.6f + 0.4f * Mth.sin(seconds * 12.0f);
            int ww = font.width(warn);
            int sx = mc.getWindow().getGuiScaledWidth() / 2 - ww / 2;
            int sy = mc.getWindow().getGuiScaledHeight() / 2 + 18;
            HeroGui.text(g, font, warn, sx, sy, ARGB.color(Math.round(255 * burn * blink), 255, 70, 50));
        }
    }

    /** Ein roter Rand, der zur Mitte hin ausläuft. */
    private static void vignette(GuiGraphicsExtractor g, int w, int h, float strength) {
        int a = Math.round(150 * Mth.clamp(strength, 0.0f, 1.0f));
        int band = Math.max(18, Math.min(w, h) / 7);
        int edge = ARGB.color(a, 200, 30, 10);
        int clear = ARGB.color(0, 200, 30, 10);
        g.fillGradient(0, 0, w, band, edge, clear);
        g.fillGradient(0, h - band, w, h, clear, edge);
        // links und rechts in schmalen Streifen (fillGradient läuft nur senkrecht)
        int steps = 12;
        for (int i = 0; i < steps; i++) {
            int alpha = Math.round(a * (1.0f - i / (float) steps));
            int col = ARGB.color(alpha, 200, 30, 10);
            int bw = Math.max(1, band / steps);
            g.fill(i * bw, 0, (i + 1) * bw, h, col);
            g.fill(w - (i + 1) * bw, 0, w - i * bw, h, col);
        }
    }
}
