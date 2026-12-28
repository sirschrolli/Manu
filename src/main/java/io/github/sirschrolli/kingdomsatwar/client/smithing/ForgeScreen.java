package io.github.sirschrolli.kingdomsatwar.client.smithing;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.ForgeStrikePayload;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeRhythm;
import java.util.ArrayList;
import java.util.List;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Das Schmieden im Takt (seit 2.2): Auf dem Amboss liegt das Stück, darüber hebt sich der Hammer. Unten wandert ein Zeiger über
 * die Leiste; mit der Leertaste (oder einem Klick) schlägt man zu, wenn er in der Zone steht – golden in ihrer Mitte. Fünf
 * Schläge, jeder schneller und enger; Funken stieben, der Amboss klingt. Danach steht die Güte über dem Amboss. Esc bricht ab, das
 * Material ist dann verloren (seit 1.1.2).
 */
public class ForgeScreen extends Screen {
    private static final Identifier ATLAS = KingdomsAtWar.id("textures/gui/smithing/forge.png");
    private static final int TEX = 256;
    private static final int PANEL_W = 208;
    private static final int PANEL_H = 176;
    private static final int BAR_X = 12;
    private static final int BAR_Y = 132;
    private static final int CHANNEL_X = 4;
    private static final int CHANNEL_W = 176;
    private static final float INTRO = 0.45f;
    private static final float PAUSE = 0.5f;
    private static final float RAISED = 0.85f;

    private final int session;
    private final InteractionHand hand;
    private final long seed;
    private final RandomSource random = RandomSource.create();
    private final int[] results = {-1, -1, -1, -1, -1};
    private final List<Spark> sparks = new ArrayList<>();

    private long lastFrame = Util.getMillis();
    private float age;
    private int strike;
    private float strikeTime;
    private float pause;
    private float lastMarker;
    private float swing = 1.0f;
    private float heat = 0.6f;
    private float shake;
    private float doneAge = -1.0f;
    private @Nullable ForgeQuality quality;
    private boolean sent;
    private @Nullable Component feedback;
    private int feedbackColor;
    private float feedbackAge = 9.0f;
    private float feedbackX;
    /** Nur für Vorführungen: wie die Schläge sitzen sollen (sonst {@code null}). */
    private int @Nullable [] auto;

    private static final class Spark {
        float x;
        float y;
        float vx;
        float vy;
        float life;
        final float max;
        final boolean big;

        Spark(float x, float y, float vx, float vy, float life, boolean big) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.max = life;
            this.big = big;
        }
    }

    public ForgeScreen(int session, InteractionHand hand, long seed) {
        super(Component.translatable("gui.kingdomsatwar.forge.title"));
        this.session = session;
        this.hand = hand;
        this.seed = seed;
        // Schmiedekunst aus dem Talentbaum (seit 3.6.2): breitere Zonen
        net.minecraft.world.entity.player.Player player = net.minecraft.client.Minecraft.getInstance().player;
        this.widen = player == null ? 1.0f : ForgeRhythm.widen(player);
    }

    /** Um welchen Faktor die Zonen breiter sind (Schmiedekunst). */
    private final float widen;

    /** Für Vorführungen: schlägt von selbst, jeweils so gut wie {@code plan} (0 daneben, 1 gut, 2 meisterhaft). */
    public ForgeScreen auto(int... plan) {
        this.auto = plan;
        return this;
    }

    /** Für Vorführungen: Der dritte Schlag steht bevor, der Zeiger läuft schon. */
    public boolean midway() {
        return this.strike == 2 && this.pause <= 0.0f && this.strikeTime * ForgeRhythm.speed(this.strike) > this.zone() * 0.6f;
    }

    /** Für Vorführungen: Das Ergebnis steht schon eine Weile da. */
    public boolean shown() {
        return this.doneAge > 1.2f;
    }

    private ItemStack stack() {
        return this.minecraft.player == null ? ItemStack.EMPTY : this.minecraft.player.getItemInHand(this.hand);
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    private float zone() {
        return ForgeRhythm.zone(this.seed, this.strike);
    }

    private float marker() {
        return this.pause > 0.0f || this.strike >= ForgeRhythm.STRIKES ? this.lastMarker : ForgeRhythm.marker(this.strikeTime, this.strike);
    }

    private boolean ready() {
        return this.age >= INTRO && this.pause <= 0.0f && this.strike < ForgeRhythm.STRIKES;
    }

    private void advance(float dt) {
        this.age += dt;
        this.shake = Math.max(0.0f, this.shake - dt * 5.0f);
        this.heat = Math.max(0.35f, this.heat - dt * 0.8f);
        this.feedbackAge += dt;
        this.swing = Math.min(1.0f, this.swing + dt * 3.2f);
        for (int i = this.sparks.size() - 1; i >= 0; i--) {
            Spark s = this.sparks.get(i);
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += 260.0f * dt;
            s.life -= dt;
            if (s.life <= 0.0f) {
                this.sparks.remove(i);
            }
        }
        if (this.doneAge >= 0.0f) {
            this.doneAge += dt;
            if (this.doneAge > 4.0f && this.auto == null) {
                this.onClose();
            }
            return;
        }
        if (this.age < INTRO) {
            return;
        }
        if (this.pause > 0.0f) {
            this.pause -= dt;
            if (this.pause <= 0.0f) {
                this.strikeTime = 0.0f;
            }
            return;
        }
        this.strikeTime += dt;
        if (this.auto != null && this.strike < this.auto.length && this.strike < ForgeRhythm.STRIKES) {
            // Vorführung: genau dort zuschlagen, wo der Schlag so sitzt wie geplant (unabhängig von der Bildrate)
            int want = this.auto[this.strike];
            float speed = ForgeRhythm.speed(this.strike);
            if (want == ForgeRhythm.MISS) {
                if (this.strikeTime > 0.3f && ForgeRhythm.rating(this.marker(), this.zone(), this.strike, this.widen) == ForgeRhythm.MISS) {
                    this.hit();
                }
            } else {
                float target = want == ForgeRhythm.PERFECT ? this.zone() : this.zone() + ForgeRhythm.goodHalf(this.strike) * this.widen * 0.75f;
                if (this.strikeTime * speed >= target) {
                    this.strikeTime = target / speed;
                    this.hit();
                }
            }
        }
    }

    private void hit() {
        if (!this.ready() || this.doneAge >= 0.0f) {
            return;
        }
        float marker = ForgeRhythm.marker(this.strikeTime, this.strike);
        int rating = ForgeRhythm.rating(marker, this.zone(), this.strike, this.widen);
        this.lastMarker = marker;
        this.results[this.strike] = rating;
        if (this.session > 0) {
            ClientPacketDistributor.sendToServer(new ForgeStrikePayload(this.session, this.strike, rating));
        }
        this.swing = 0.0f;
        this.pause = PAUSE;
        this.feedbackAge = 0.0f;
        this.feedbackX = marker;
        switch (rating) {
            case ForgeRhythm.PERFECT -> {
                this.feedback = Component.translatable("gui.kingdomsatwar.forge.perfect");
                this.feedbackColor = 0xFFFFD24A;
                this.play(SoundEvents.ANVIL_USE, 1.35f, 0.55f);
                this.play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f + this.strike * 0.1f, 0.35f);
                this.sparks(26, true);
                this.shake = 1.0f;
                this.heat = 1.0f;
            }
            case ForgeRhythm.GOOD -> {
                this.feedback = Component.translatable("gui.kingdomsatwar.forge.good");
                this.feedbackColor = 0xFFE6E6F0;
                this.play(SoundEvents.ANVIL_USE, 1.05f, 0.45f);
                this.sparks(12, false);
                this.heat = Math.max(this.heat, 0.8f);
            }
            default -> {
                this.feedback = Component.translatable("gui.kingdomsatwar.forge.miss");
                this.feedbackColor = 0xFF9A8F86;
                this.play(SoundEvents.ANVIL_LAND, 0.55f, 0.2f);
                this.play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.35f);
                this.sparks(3, false);
            }
        }
        this.strike++;
        if (this.strike >= ForgeRhythm.STRIKES) {
            this.finish();
        }
    }

    private void sparks(int count, boolean big) {
        for (int i = 0; i < count; i++) {
            float angle = (float) (-Math.PI * (0.1 + 0.8 * this.random.nextFloat()));
            float speed = 60.0f + this.random.nextFloat() * (big ? 150.0f : 90.0f);
            this.sparks.add(new Spark(PANEL_W / 2.0f + this.random.nextFloat() * 10.0f - 5.0f, 66.0f, Mth.cos(angle) * speed,
                    Mth.sin(angle) * speed, 0.35f + this.random.nextFloat() * 0.45f, big && this.random.nextInt(3) == 0));
        }
    }

    private void finish() {
        this.sent = true;
        int points = 0;
        for (int r : this.results) {
            points += Math.max(0, r);
        }
        this.quality = ForgeRhythm.tier(points);
        this.doneAge = 0.0f;
        switch (this.quality) {
            case LEGENDARY -> this.play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.5f);
            case MASTER -> this.play(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.45f);
            case FINE, SOLID -> this.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9f, 0.45f);
            case NONE -> this.play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5f, 0.5f);
        }
    }

    @Override
    public void removed() {
        // geschlossen, ehe der fünfte Schlag saß: abgebrochen (das Material bleibt im Feuer)
        if (!this.sent && this.session > 0) {
            this.sent = true;
            ClientPacketDistributor.sendToServer(new ForgeStrikePayload(this.session, this.strike, -1));
        }
        super.removed();
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    /**
     * Ist die Taste noch unten? Eine gehaltene meldet das Spiel immer wieder – das sind keine neuen Schläge (seit 1.1; vorher ging der
     * nächste sofort daneben, wenn man sie einen Augenblick zu lang hielt).
     */
    private boolean keyDown;

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN) {
            this.keyDown = false;
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN) {
            if (this.keyDown) {
                return true;
            }
            this.keyDown = true;
            if (this.doneAge > 0.6f) {
                this.onClose();
            } else {
                this.hit();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.doneAge > 0.6f) {
            this.onClose();
        } else {
            this.hit();
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        float open = Mth.clamp(this.age / 0.3f, 0.0f, 1.0f);
        g.fillGradient(0, 0, this.width, this.height, ARGB.color(Math.round(open * 70), 10, 6, 4), ARGB.color(Math.round(open * 130), 24, 10, 4));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - this.lastFrame) / 1000.0f);
        this.lastFrame = now;
        this.advance(dt);

        float open = 1.0f - (float) Math.pow(1.0f - Mth.clamp(this.age / 0.35f, 0.0f, 1.0f), 3.0);
        int left = (this.width - PANEL_W) / 2 + (this.shake > 0.0f ? Math.round(Mth.sin(this.age * 90.0f) * this.shake * 1.5f) : 0);
        int top = (this.height - PANEL_H) / 2 - 8 + Math.round((1.0f - open) * 12.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, left, top, 0.0f, 0.0f, PANEL_W, PANEL_H, TEX, TEX);
        // Titel
        ItemStack stack = this.stack();
        Component title = Component.translatable("gui.kingdomsatwar.forge.title_item", stack.getHoverName());
        g.centeredText(this.font, title, left + PANEL_W / 2, top + 7, 0xFFF0DCB4);
        // Glut hinter dem Stück, das Stück auf dem Amboss
        int glow = Math.round(Mth.clamp(this.heat, 0.0f, 1.0f) * 255.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, left + PANEL_W / 2 - 24, top + 32, 112.0f, 204.0f, 48, 48, TEX, TEX, ARGB.color(glow, 255, 255, 255));
        g.pose().pushMatrix();
        g.pose().translate(left + PANEL_W / 2.0f - 16.0f, top + 40.0f);
        g.pose().scale(2.0f, 2.0f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
        // der Hammer: gehoben, schlägt nieder, hebt sich wieder
        float angle = this.swing < 0.18f ? RAISED * (1.0f - this.swing / 0.18f) : RAISED * Mth.clamp((this.swing - 0.18f) / 0.6f, 0.0f, 1.0f);
        if (this.swing >= 1.0f) {
            angle = RAISED + Mth.sin(this.age * 2.4f) * 0.04f;
        }
        g.pose().pushMatrix();
        g.pose().translate(left + 141.5f, top + 56.0f);
        g.pose().rotate(angle);
        g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, -44, -9, 60.0f, 204.0f, 44, 18, TEX, TEX);
        g.pose().popMatrix();
        // Funken
        for (Spark s : this.sparks) {
            float t = s.life / s.max;
            int color = t > 0.6f ? 0xFFFFF0A0 : t > 0.3f ? 0xFFFFB040 : 0xFFE05020;
            int x = left + Math.round(s.x);
            int y = top + Math.round(s.y);
            int size = s.big ? 2 : 1;
            g.fill(x, y, x + size, y + size, ARGB.color(Math.round(255 * Mth.clamp(t * 1.6f, 0.0f, 1.0f)), color));
        }
        this.drawBar(g, left + BAR_X, top + BAR_Y);
        this.drawStrikes(g, left, top + 156);
        if (this.doneAge >= 0.0f && this.quality != null) {
            this.drawResult(g, left, top);
        } else {
            g.centeredText(this.font, Component.translatable("gui.kingdomsatwar.forge.hint"), left + PANEL_W / 2, top + PANEL_H + 6, 0xFFB8AEA4);
            g.centeredText(this.font, Component.translatable("gui.kingdomsatwar.forge.warning"), left + PANEL_W / 2, top + PANEL_H + 17, 0xFFD08A5C);
        }
    }

    private void drawBar(GuiGraphicsExtractor g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, 0.0f, 180.0f, 184, 18, TEX, TEX);
        int cx = x + CHANNEL_X;
        if (this.strike < ForgeRhythm.STRIKES && this.age >= INTRO) {
            float zone = this.zone();
            int s = this.strike;
            int g0 = cx + Math.round((zone - ForgeRhythm.goodHalf(s) * this.widen) * CHANNEL_W);
            int g1 = cx + Math.round((zone + ForgeRhythm.goodHalf(s) * this.widen) * CHANNEL_W);
            int p0 = cx + Math.round((zone - ForgeRhythm.perfectHalf(s) * this.widen) * CHANNEL_W);
            int p1 = cx + Math.round((zone + ForgeRhythm.perfectHalf(s) * this.widen) * CHANNEL_W);
            float pulse = 0.75f + 0.25f * Mth.sin(this.age * 6.0f);
            g.fill(g0, y + 4, g1, y + 14, ARGB.color(Math.round(150 * pulse), 90, 180, 96));
            g.fill(p0, y + 4, p1, y + 14, ARGB.color(Math.round(235 * pulse), 255, 204, 64));
            g.fill(p0, y + 4, p1, y + 5, 0xFFFFF4C0);
        }
        // der Zeiger (nach dem letzten Schlag bleibt er stehen)
        if (this.age >= INTRO) {
            int mx = cx + Math.round(this.marker() * CHANNEL_W);
            g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, mx - 4, y - 3, 188.0f, 180.0f, 9, 24, TEX, TEX);
        }
        // was der letzte Schlag war
        if (this.feedback != null && this.feedbackAge < 0.9f) {
            int alpha = Math.round(255 * Mth.clamp(1.0f - this.feedbackAge / 0.9f, 0.0f, 1.0f));
            int fx = cx + Math.round(this.feedbackX * CHANNEL_W);
            int fy = y - 12 - Math.round(this.feedbackAge * 10.0f);
            int w = this.font.width(this.feedback);
            fx = Mth.clamp(fx, x + w / 2, x + 184 - w / 2);
            g.centeredText(this.font, this.feedback, fx, fy, ARGB.color(alpha, this.feedbackColor));
        }
    }

    private void drawStrikes(GuiGraphicsExtractor g, int left, int y) {
        int total = ForgeRhythm.STRIKES * 13 + (ForgeRhythm.STRIKES - 1) * 5;
        int x = left + (PANEL_W - total) / 2;
        for (int i = 0; i < ForgeRhythm.STRIKES; i++) {
            int r = this.results[i];
            int icon = r < 0 ? 0 : r + 1;
            g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x + i * 18, y, icon * 14.0f, 204.0f, 13, 13, TEX, TEX);
            if (r < 0 && i == this.strike && this.doneAge < 0.0f) {
                // der nächste Schlag
                g.fill(x + i * 18 + 5, y + 14, x + i * 18 + 8, y + 15, 0xFFE8C070);
            }
        }
    }

    private void drawResult(GuiGraphicsExtractor g, int left, int top) {
        ForgeQuality quality = this.quality;
        float t = Mth.clamp(this.doneAge / 0.4f, 0.0f, 1.0f);
        int band = Math.round(160 * t);
        g.fill(left + 4, top + 76, left + PANEL_W - 4, top + 114, ARGB.color(band, 12, 8, 6));
        int color = quality.rgb();
        Component name = Component.translatable("forge_quality.kingdomsatwar." + quality.key());
        float scale = 1.0f + t;
        g.pose().pushMatrix();
        g.pose().translate(left + PANEL_W / 2.0f, top + 84.0f);
        g.pose().scale(scale, scale);
        g.centeredText(this.font, name, 0, 0, ARGB.color(Math.round(255 * t), color));
        g.pose().popMatrix();
        String stars = quality.stars() == 0 ? "–" : "★".repeat(quality.stars());
        g.centeredText(this.font, Component.literal(stars), left + PANEL_W / 2, top + 103, ARGB.color(Math.round(255 * t), 0xFFD24A));
        g.centeredText(this.font, Component.translatable(quality == ForgeQuality.NONE ? "gui.kingdomsatwar.forge.plain" : "gui.kingdomsatwar.forge.done"),
                left + PANEL_W / 2, top + PANEL_H + 6, 0xFFB8AEA4);
    }
}
