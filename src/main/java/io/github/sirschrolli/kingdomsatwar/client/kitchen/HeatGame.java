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
    private static final int MOUTH_Y = 96;
    private static final int THERMO_X = 226;
    private static final int THERMO_Y = 72;
    /** Wo im Thermometer die Säule beginnt und endet (von seiner Mitte aus gezählt). */
    private static final int TUBE_TOP = -56;
    private static final int TUBE_BOTTOM = 44;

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
        StageArt.HEAT_STAGE.at(g, x, y);
        // das Feuer hinten im Ofen, davor das Gericht, vorn noch ein paar Zungen
        int frame = (int) (this.time * 10.0f);
        for (int i = 0; i < 4; i++) {
            float size = 0.35f + this.heat * 0.62f + 0.07f * Mth.sin(this.time * 7.0f + i * 2.1f);
            flame((frame + i) % 4).draw(g, x + MOUTH_X - 39 + i * 26, y + 117, 0.62f + size * 0.25f, size, 0.0f, ARGB.color(Math.round(165 + 90 * this.heat), 255, 255, 255));
        }
        ItemStack food = this.dish.icon();
        io.github.sirschrolli.kingdomsatwar.kitchen.Served served = io.github.sirschrolli.kingdomsatwar.kitchen.Served.of(food);
        if (served != null) {
            float wide = Math.max(served.width(), served.height() * 1.4f) / 16.0f;
            DishView.show(g, food, x + MOUTH_X - 44, y + 66, x + MOUTH_X + 44, y + 128, Math.min(78.0f, 60.0f / Math.max(0.4f, wide)), 24.0f, 24.0f, served.height() / 32.0f + 0.12f);
        } else {
            g.pose().pushMatrix();
            g.pose().translate(x + MOUTH_X - 18, y + MOUTH_Y - 12);
            g.pose().scale(2.25f, 2.25f);
            g.item(food, 0, 0);
            g.pose().popMatrix();
        }
        for (int k = -1; k <= 1; k += 2) {
            float size = 0.16f + this.heat * 0.34f + 0.04f * Mth.sin(this.time * 9.0f + k);
            flame((frame + 2 + k) % 4).draw(g, x + MOUTH_X + k * 42, y + 126, 0.4f, size, 0.0f, 0xB0FFFFFF);
        }
        for (float[] s : this.sparks) {
            int color = s[4] < 0.4f ? 0xFFFFF0A0 : s[4] < 0.7f ? 0xFFFFA040 : 0xFFE05020;
            StageUi.line(g, x + s[0], y + s[1], x + s[0] + 1.0f, y + s[1] + 1.0f, ARGB.color(Math.round(255 * (1.0f - s[4])), color));
        }
        // der Blasebalg unten links, seine Düse zeigt zum Feuer
        (this.pressed ? StageArt.HEAT_BELLOWS_SHUT : StageArt.HEAT_BELLOWS_OPEN).draw(g, x + 34, y + 128, -0.62f, 0.62f, 0.0f, 0xFFFFFFFF);
        this.thermometer(g, x + THERMO_X, y + THERMO_Y);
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
        StageUi.plate(g, font, state, x + MOUTH_X, y + 5, color, 1.0f);
        float counted = Math.min(this.time, this.length()) - WARM_UP;
        StageUi.meter(g, font, x + 262, y + 62, counted <= 0.0f ? 1.0f : this.credit / counted);
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }

    private static StageSprite flame(int i) {
        return switch (i) {
            case 0 -> StageArt.HEAT_FLAME_0;
            case 1 -> StageArt.HEAT_FLAME_1;
            case 2 -> StageArt.HEAT_FLAME_2;
            default -> StageArt.HEAT_FLAME_3;
        };
    }

    /** Das Thermometer (Mitte bei {@code x}, {@code y}): die Säule, das grüne Feld und Pfeile daneben. */
    private void thermometer(GuiGraphicsExtractor g, int x, int y) {
        StageArt.HEAT_THERMO.at(g, x, y);
        float bottom = y + TUBE_BOTTOM;
        float span = TUBE_BOTTOM - TUBE_TOP;
        float z0 = bottom - span * Mth.clamp(this.zone() + this.halfWidth(), 0.0f, 1.0f);
        float z1 = bottom - span * Mth.clamp(this.zone() - this.halfWidth(), 0.0f, 1.0f);
        StageUi.line(g, x - 5.0f, z0, x + 5.0f, z1, ARGB.color(Math.round(150 + 90 * this.inZone), 96, 210, 96));
        float level = bottom - span * this.heat;
        StageUi.line(g, x - 2.5f, level, x + 2.5f, bottom + 8, 0xFFD8341C);
        StageUi.line(g, x - 2.5f, level, x - 1.0f, bottom + 8, 0xFFFF7A5A);
        StageUi.line(g, x - 7.0f, bottom + 5, x + 7.0f, bottom + 18, 0xFFD8341C);
        StageUi.line(g, x - 5.0f, bottom + 3, x + 5.0f, bottom + 20, 0xFFD8341C);
        StageUi.line(g, x - 5.0f, bottom + 6, x - 2.0f, bottom + 10, 0xFFFF9A7A);
        float middle = (z0 + z1) / 2.0f;
        StageArt.UI_POINTER.at(g, x - 16.0f, middle, 0.6f, -Mth.HALF_PI, 0xFF8CE87C);
        StageArt.UI_POINTER.at(g, x + 16.0f, middle, 0.6f, Mth.HALF_PI, 0xFF8CE87C);
    }
}
