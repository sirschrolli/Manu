package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.network.GroupPayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Die Freunde am linken Bildrand (seit 1.0 Beta 17): je Mitglied sein Gesicht im goldenen Rahmen, Heldenstufe und Name, eine Lebensleiste
 * und daneben, wie weit es weg ist und in welche Richtung. Ist es in einer anderen Welt, steht dort deren Name; liegt es am Boden, pocht
 * die Zeile rot und zählt die Sekunden.
 */
public final class GroupHud {
    public static final Identifier LAYER = KingdomsAtWar.id("group");
    static final Identifier FRAME = GroupClient.sprite("frame");
    static final Identifier FRAME_LEADER = GroupClient.sprite("frame_leader");
    static final Identifier BAR = GroupClient.sprite("bar");
    static final Identifier BAR_HEALTH = GroupClient.sprite("bar_health");
    static final Identifier BAR_GOLD = GroupClient.sprite("bar_gold");
    static final Identifier BAR_DOWN = GroupClient.sprite("bar_down");
    static final Identifier ARROW = GroupClient.sprite("arrow");
    static final Identifier BROKEN_HEART = GroupClient.sprite("broken_heart");
    private static final int TOP = 48;
    private static final int ROW = 24;

    /** Die Leisten laufen den Werten weich hinterher; {@code pain}: wie frisch der letzte Treffer ist. */
    private static final class Shown {
        float health = -1.0f;
        float pain;
    }

    private static final Map<UUID, Shown> SHOWN = new HashMap<>();
    private static long lastFrame;

    private GroupHud() {}

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player self = mc.player;
        List<GroupPayload.Entry> mates = GroupClient.mates();
        if (self == null || mates.isEmpty() || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        long now = Util.getMillis();
        float dt = Mth.clamp((now - lastFrame) / 1000.0f, 0.0f, 0.1f);
        lastFrame = now;
        int y = TOP;
        for (GroupPayload.Entry mate : mates) {
            row(g, mc, self, mate, 5, y, dt, delta.getGameTimeDeltaPartialTick(true));
            y += ROW;
        }
    }

    private static void row(GuiGraphicsExtractor g, Minecraft mc, Player self, GroupPayload.Entry mate, int x, int y, float dt, float partial) {
        Font font = mc.font;
        boolean here = mate.online() && mate.dimension().equals(mc.level.dimension().identifier());
        boolean down = mate.downed() > 0;
        // ist er im Blickfeld geladen, ist sein eigenes Leben genauer als die Meldung vom Server
        Player live = here ? mc.level.getPlayerByUUID(mate.id()) : null;
        float health = live != null ? live.getHealth() : mate.health();
        Shown shown = SHOWN.computeIfAbsent(mate.id(), id -> new Shown());
        if (shown.health < 0.0f) {
            shown.health = health;
        }
        if (health < shown.health - 0.5f) {
            shown.pain = 1.0f;
        }
        shown.pain = Math.max(0.0f, shown.pain - dt * 2.5f);
        shown.health += (health - shown.health) * Math.min(1.0f, dt * 8.0f);

        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 7.0f);
        HeroGui.shade(g, x + 52.0f, y + 10.0f, 132.0f, 34.0f, 0.5f);
        if (down) {
            HeroGui.light(g, HeroGui.GLOW, x + 10.0f, y + 10.0f, 46.0f, 0.0f, 0xFFFF2A1E, 0.35f + 0.4f * pulse);
        }
        // das Gesicht im Rahmen (fort: grau; frisch getroffen: rötlich)
        int tint = !mate.online() ? 0xFF6A6670 : down ? ARGB.srgbLerp(pulse, 0xFFB05050, 0xFFFFFFFF) : ARGB.srgbLerp(shown.pain, 0xFFFFFFFF, 0xFFFF8070);
        PlayerFaceExtractor.extractRenderState(g, GroupClient.skin(mate.id()), x + 2, y + 2, 16, tint);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, mate.id().equals(GroupClient.group().leader()) ? FRAME_LEADER : FRAME, x, y, 20, 20,
                mate.online() ? 0xFFFFFFFF : 0xFF807A8A);

        // die Stufe klein in Gold, dahinter der Name
        int tx = x + 24;
        int nameColor = !mate.online() ? HeroGui.MUTED : down ? 0xFFFF9A8C : HeroGui.TEXT;
        if (mate.online()) {
            String level = String.valueOf(mate.level());
            small(g, font, Component.literal(level), tx, y + 1.5f, 0.75f, HeroGui.GOLD);
            tx += Math.round(font.width(level) * 0.75f) + 3;
        }
        small(g, font, Component.literal(mate.name()), tx, y + 1.5f, 0.75f, nameColor);

        // die Lebensleiste
        int bx = x + 23;
        int by = y + 9;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR, bx, by, 66, 7);
        if (mate.online()) {
            float max = Math.max(1.0f, mate.maxHealth());
            int width = Mth.ceil(Mth.clamp(shown.health / max, 0.0f, 1.0f) * 64.0f);
            if (down) {
                // am Boden zeigt die Leiste, wie viel Zeit noch bleibt
                GroupClient.Down state = GroupClient.down(mate.id());
                float left = state == null ? mate.downed() / 30.0f : state.seconds() * 20.0f / state.state().time();
                width = Mth.ceil(Mth.clamp(left, 0.0f, 1.0f) * 64.0f);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_DOWN, 64, 5, 0, 0, bx + 1, by + 1, width, 5);
            } else if (width > 0) {
                boolean low = shown.health / max < 0.3f;
                g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_HEALTH, 64, 5, 0, 0, bx + 1, by + 1, width, 5);
                if (low) {
                    g.fill(bx + 1, by + 1, bx + 1 + width, by + 6, ARGB.color(Math.round(90 * pulse), 255, 255, 255));
                }
            }
            float absorption = live != null ? live.getAbsorptionAmount() : mate.absorption();
            if (absorption > 0.0f && !down) {
                int gold = Mth.ceil(Mth.clamp(absorption / max, 0.0f, 1.0f) * 64.0f);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_GOLD, 64, 5, 0, 0, bx + 1, by + 1, gold, 2);
            }
        }

        // rechts: die Richtung und wie weit – oder wo er sonst ist
        int rx = bx + 70;
        if (down) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, BROKEN_HEART, rx, by - 1, 9, 9, ARGB.white(0.6f + 0.4f * pulse));
            small(g, font, Component.literal(Math.max(1, mate.downed()) + " s"), rx + 12, by + 0.5f, 0.75f, 0xFFFF6A5A);
            rx += 28;
        }
        if (here) {
            Vec3 at = live != null ? live.getPosition(partial) : new Vec3(mate.x(), mate.y(), mate.z());
            Vec3 to = at.subtract(self.getPosition(partial));
            double distance = Math.sqrt(to.x * to.x + to.z * to.z);
            if (distance > 6.0) {
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                float turn = Mth.wrapDegrees(yaw - self.getViewYRot(partial));
                g.pose().pushMatrix();
                g.pose().translate(rx + 5.5f, by + 3.5f);
                g.pose().rotate((float) Math.toRadians(turn));
                g.pose().scale(0.8f, 0.8f);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, ARROW, -5, -6, 11, 11, down ? 0xFFFF9A8C : 0xFFFFFFFF);
                g.pose().popMatrix();
                small(g, font, Component.translatable("hud.kingdomsatwar.group.blocks", HeroGui.number(Math.round(to.length()))), rx + 13, by + 0.5f, 0.75f,
                        HeroGui.MUTED);
            }
        } else {
            small(g, font, mate.online() ? dimension(mate.dimension()) : Component.translatable("hud.kingdomsatwar.group.offline"), rx, by + 0.5f, 0.75f,
                    HeroGui.MUTED);
        }
    }

    /** Der Name einer Welt (Welten der Mod haben einen eigenen, die übrigen heißen wie in ihrer Kennung). */
    static Component dimension(Identifier id) {
        String key = "dimension." + id.getNamespace() + "." + id.getPath();
        String plain = id.getPath().replace('_', ' ');
        return Component.translatableWithFallback(key, Character.toUpperCase(plain.charAt(0)) + plain.substring(1));
    }

    static void small(GuiGraphicsExtractor g, Font font, Component text, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        HeroGui.text(g, font, text, 0, 0, color);
        g.pose().popMatrix();
    }
}
