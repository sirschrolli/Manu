package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Hitze halten (1.0 Beta 9): Man schaut in das Feuermaul des Backofens. Hält man die Taste, pumpt der Blasebalg und das Feuer lodert
 * auf; lässt man los, sinkt die Glut. Das Thermometer daneben zeigt die Hitze – sie soll im grünen Feld bleiben, das langsam
 * wandert, während Windstöße das Feuer anfachen oder dämpfen. Zehn Sekunden lang; voll zählt es im Feld, ein wenig daneben noch
 * etwas.
 */
final class HeatGame extends CookingGame {
    static final float DURATION = 10.0f;
    /** So lange zählt es noch nicht (Sekunden, seit 1.1): Das Feuer kommt erst hoch – bis dahin kostete das jeden bis zu zehn Punkte. */
    private static final float WARM_UP = 1.0f;
    /** Die Mitte des Feuermauls und das Thermometer (auf der Bühne). */
    private static final int MOUTH_X = 118;
    private static final int MOUTH_Y = 98;
    private static final int THERMO_X = 214;
    private static final int THERMO_Y = 9;
    /** Wo im Thermometer die Säule beginnt und endet (von oben gezählt). */
    private static final int TUBE_TOP = 8;
    private static final int TUBE_BOTTOM = 112;

    private final float phase;
    private final List<Float> gusts = new ArrayList<>();
    private final List<float[]> sparks = new ArrayList<>();
    private float heat = 0.25f;
    private float velocity;
    private float credit;
    private float inZone;
    private float whooshIn;
    private boolean wasPressed;

    /** So lange dauert es (Sekunden; in der einfachen Küche halb so lang). */
    private float length() {
        return this.quick ? DURATION * 0.5f : DURATION;
    }

    HeatGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.phase = this.random.nextFloat() * 6.28f;
        float t = 1.0f + this.random.nextFloat();
        while (t < DURATION) {
            this.gusts.add(t);
            t += 1.2f + this.random.nextFloat() * 1.2f;
        }
    }

    @Override
    CookGame kind() {
        return CookGame.HEAT;
    }

    float zone() {
        return wave(this.time, this.phase, 0.36f, 0.72f);
    }

    float halfWidth() {
        return 0.11f * this.leeway;
    }

    float heat() {
        return this.heat;
    }

    @Override
    protected void step(float dt) {
        if (this.finished()) {
            return;
        }
        if (this.automatic()) {
            float miss = (1.0f - this.auto / 100.0f) * 0.32f * Mth.sin(this.time * 1.7f);
            this.pressed = this.heat + this.velocity * 0.35f < this.zone() + miss;
        }
        while (!this.gusts.isEmpty() && this.time >= this.gusts.get(0)) {
            this.gusts.remove(0);
            this.velocity += (this.random.nextBoolean() ? 1.0f : -1.0f) * (0.1f + this.random.nextFloat() * 0.1f);
        }
        // (seit 1.1 ein trägeres Feuer: Mit 1,9 und 1,3 schoss es beim kleinsten Druck durch das Feld, meisterhaft backte fast niemand)
        this.velocity += (this.pressed ? 0.9f : -0.65f) * dt;
        this.velocity *= (float) Math.pow(0.15, dt);
        this.heat += this.velocity * dt;
        if (this.heat <= 0.0f || this.heat >= 1.0f) {
            this.heat = Mth.clamp(this.heat, 0.0f, 1.0f);
            this.velocity = 0.0f;
        }
        float off = Math.abs(this.heat - this.zone());
        float hit = off <= this.halfWidth() ? 1.0f : off <= this.halfWidth() * 2.0f ? 0.4f : 0.0f;
        if (this.time > WARM_UP) {
            this.credit += hit * dt;
        }
        this.inZone = this.inZone + (hit - this.inZone) * Math.min(1.0f, dt * 8.0f);
        // Funken aus der Glut, mehr, je heißer
        if (this.random.nextFloat() < dt * (2.0f + this.heat * 14.0f)) {
            this.sparks.add(new float[] {MOUTH_X - 30 + this.random.nextFloat() * 60.0f, MOUTH_Y + 16, (this.random.nextFloat() - 0.5f) * 14.0f,
                    -20.0f - this.random.nextFloat() * 30.0f * (0.5f + this.heat), 0.0f});
        }
        for (int i = this.sparks.size() - 1; i >= 0; i--) {
            float[] s = this.sparks.get(i);
            s[0] += s[2] * dt;
            s[1] += s[3] * dt;
            s[4] += dt / 0.9f;
            if (s[4] >= 1.0f) {
                this.sparks.remove(i);
            }
        }
        this.whooshIn -= dt;
        if (this.pressed && (!this.wasPressed || this.whooshIn <= 0.0f)) {
            this.whooshIn = 0.45f;
            play(SoundEvents.FIRE_AMBIENT, 1.4f + this.random.nextFloat() * 0.3f, 0.5f);
        }
        this.wasPressed = this.pressed;
        if (this.finished()) {
            play(SoundEvents.FURNACE_FIRE_CRACKLE, 1.0f, 0.8f);
        }
    }

    @Override
    boolean finished() {
        return this.time >= this.length();
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.credit / (this.length() - WARM_UP) * 100.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        KitchenArt.oven(g, x, y, 0, 0, KitchenArt.STAGE_W, KitchenArt.STAGE_H);
        // die Glut im Ofen, das Feuer hinten, davor das Gericht
        int glow = Math.round(80 + 175 * this.heat);
        KitchenArt.oven(g, x + MOUTH_X - KitchenArt.GLOW_W / 2, y + MOUTH_Y - 14, KitchenArt.GLOW_U, KitchenArt.GLOW_V, KitchenArt.GLOW_W,
                KitchenArt.GLOW_H, ARGB.color(glow, 255, 255, 255));
        int frame = (int) (this.time * 10.0f) % 4;
        for (int i = 0; i < 3; i++) {
            float size = 0.45f + this.heat * 0.75f + 0.08f * Mth.sin(this.time * 7.0f + i * 2.1f);
            int h = Math.round(KitchenArt.BIG_FLAME_H * size);
            int w = Math.round(KitchenArt.BIG_FLAME_W * (0.7f + size * 0.3f));
            int fx = x + MOUTH_X - 34 + i * 34 - w / 2;
            int fy = y + MOUTH_Y + 18 - h;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, KitchenArt.OVEN, fx, fy, KitchenArt.BIG_FLAME_U
                    + ((frame + i) % 4) * KitchenArt.BIG_FLAME_W, 0, w, h, KitchenArt.BIG_FLAME_W, KitchenArt.BIG_FLAME_H, KitchenArt.OVEN_W,
                    KitchenArt.OVEN_H, ARGB.color(Math.round(150 + 105 * this.heat), 255, 255, 255));
        }
        ItemStack food = this.dish.icon();
        g.pose().pushMatrix();
        g.pose().translate(x + MOUTH_X - 16, y + MOUTH_Y - 8);
        g.pose().scale(2.0f, 2.0f);
        g.item(food, 0, 0);
        g.pose().popMatrix();
        for (float[] s : this.sparks) {
            int color = s[4] < 0.4f ? 0xFFFFF0A0 : s[4] < 0.7f ? 0xFFFFA040 : 0xFFE05020;
            int sx = x + Math.round(s[0]);
            int sy = y + Math.round(s[1]);
            g.fill(sx, sy, sx + 1, sy + 1, ARGB.color(Math.round(255 * (1.0f - s[4])), color));
        }
        // der Blasebalg unten links
        KitchenArt.oven(g, x + 10, y + KitchenArt.STAGE_H - KitchenArt.BELLOWS_H - 6, KitchenArt.BELLOWS_U,
                KitchenArt.BELLOWS_V + (this.pressed ? KitchenArt.BELLOWS_H : 0), KitchenArt.BELLOWS_W, KitchenArt.BELLOWS_H);
        this.thermometer(g, x + THERMO_X, y + THERMO_Y);
        int barW = 150;
        int bx = x + MOUTH_X - barW / 2;
        int by = y + 6;
        g.fill(bx - 1, by - 1, bx + barW + 1, by + 4, 0xC0201810);
        g.fill(bx, by, bx + Math.round(barW * (1.0f - this.progress())), by + 3, 0xFFE8C070);
        float off = this.heat - this.zone();
        Component state;
        int color;
        if (Math.abs(off) <= this.halfWidth()) {
            state = Component.translatable("kitchen.kingdomsatwar.heat.right");
            color = 0xFF8CE88C;
        } else if (off < 0) {
            state = Component.translatable("kitchen.kingdomsatwar.heat.cold");
            color = 0xFF8CC8FF;
        } else {
            state = Component.translatable("kitchen.kingdomsatwar.heat.hot");
            color = 0xFFFF8C6C;
        }
        g.centeredText(font, state, x + MOUTH_X, y + 14, color);
    }

    private void thermometer(GuiGraphicsExtractor g, int x, int y) {
        int top = y + TUBE_TOP;
        int bottom = y + TUBE_BOTTOM;
        int span = bottom - top;
        // das grüne Feld und die Säule
        int z0 = bottom - Math.round(span * (this.zone() + this.halfWidth()));
        int z1 = bottom - Math.round(span * (this.zone() - this.halfWidth()));
        g.fill(x + 6, z0, x + 16, z1, ARGB.color(Math.round(130 + 80 * this.inZone), 96, 200, 96));
        int level = bottom - Math.round(span * this.heat);
        g.fill(x + 9, level, x + 13, bottom + 6, 0xFFD8341C);
        g.fill(x + 9, level, x + 10, bottom + 6, 0xFFFF7A5A);
        KitchenArt.oven(g, x, y, KitchenArt.THERMO_U, KitchenArt.THERMO_V, KitchenArt.THERMO_W, KitchenArt.THERMO_H);
        // die Zone als Pfeile links und rechts
        g.fill(x - 3, (z0 + z1) / 2 - 1, x, (z0 + z1) / 2 + 2, 0xFF7CDC6C);
        g.fill(x + KitchenArt.THERMO_W, (z0 + z1) / 2 - 1, x + KitchenArt.THERMO_W + 3, (z0 + z1) / 2 + 2, 0xFF7CDC6C);
    }
}
