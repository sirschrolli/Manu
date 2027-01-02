package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Mahlen (2.0): Mit der Maus kreist man um den Mühlstein und dreht so die Kurbel. Das Rohr links zeigt das Tempo – im grünen Feld wird das Mehl fein, zu langsam bleibt
 * das Korn liegen, zu schnell springt es heraus. Das Feld wandert, denn mal ist das Korn härter, mal weicher.
 */
final class GrindGame extends CookingGame {
    private static final float DURATION = 9.0f;
    private static final float WARM_UP = 1.0f;
    private static final float CX = 132.0f;
    private static final float CY = 65.0f;
    /** Bei diesem Tempo (Bogenmaß je Sekunde) ist das Rohr voll. */
    private static final float FULL = 13.0f;

    private final float phase;
    private final List<float[]> grains = new ArrayList<>();
    private final List<float[]> puffs = new ArrayList<>();
    private float lastAngle;
    private float handle;
    private float speed;
    private float credit;
    private float good;
    private float turned;
    private float after = -1.0f;

    private float length() {
        return this.quick ? DURATION * 0.55f : DURATION;
    }

    GrindGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.phase = this.random.nextFloat() * 6.28f;
        this.mouseX = CX + 36.0f;
        this.mouseY = CY;
    }

    @Override
    CookGame kind() {
        return CookGame.GRIND;
    }

    private float zone() {
        return wave(this.time, this.phase, 0.38f, 0.66f);
    }

    private float half() {
        return 0.125f * this.leeway;
    }

    @Override
    protected void step(float dt) {
        for (int i = this.grains.size() - 1; i >= 0; i--) {
            float[] p = this.grains.get(i);
            p[0] += p[2] * dt;
            p[1] += p[3] * dt;
            p[3] += 240.0f * dt;
            p[4] += dt / 0.6f;
            if (p[4] >= 1.0f) {
                this.grains.remove(i);
            }
        }
        for (int i = this.puffs.size() - 1; i >= 0; i--) {
            float[] p = this.puffs.get(i);
            p[2] += dt / 0.8f;
            if (p[2] >= 1.0f) {
                this.puffs.remove(i);
            }
        }
        if (this.time >= this.length()) {
            this.after = Math.max(0.0f, this.after) + dt;
            this.speed *= (float) Math.pow(0.02, dt);
            this.handle += this.speed * dt;
            return;
        }
        float inst;
        if (this.automatic()) {
            inst = (this.zone() + (100 - this.auto) / 100.0f * 0.34f * Mth.sin(this.time * 1.9f)) * FULL;
            this.handle += inst * dt;
        } else {
            float dx = this.mouseX - CX;
            float dy = this.mouseY - CY;
            float far = Mth.sqrt(dx * dx + dy * dy);
            float angle = (float) Math.atan2(dy, dx);
            float turn = Mth.wrapDegrees((angle - this.lastAngle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            this.lastAngle = angle;
            // ganz nah an der Achse hat man keinen Hebel
            inst = far < 9.0f || dt <= 0.0f ? 0.0f : Math.abs(turn) / dt;
            if (far >= 9.0f) {
                this.handle += turn;
            }
        }
        this.speed += (Math.min(inst, FULL * 1.3f) - this.speed) * Math.min(1.0f, dt * 5.5f);
        float off = Math.abs(this.speed / FULL - this.zone());
        float hit = off <= this.half() ? 1.0f : off <= this.half() * 1.9f ? 0.45f : 0.0f;
        if (this.time > WARM_UP) {
            this.credit += hit * dt;
        }
        this.good += (hit - this.good) * Math.min(1.0f, dt * 8.0f);
        this.turned += this.speed * dt;
        if (this.turned > Mth.PI) {
            this.turned -= Mth.PI;
            play(SoundEvents.GRINDSTONE_USE, 0.55f + this.speed / FULL * 0.5f, 0.16f);
            if (hit > 0.0f) {
                this.puffs.add(new float[] {CX + (this.random.nextFloat() - 0.5f) * 30.0f, 128.0f, 0.0f});
            }
        }
        if (this.speed / FULL > this.zone() + this.half() * 1.5f && this.random.nextFloat() < dt * 26.0f) {
            float w = this.random.nextFloat() * Mth.TWO_PI;
            this.grains.add(new float[] {CX, CY, Mth.cos(w) * 90.0f, Mth.sin(w) * 90.0f - 40.0f, 0.0f});
        }
        if (this.time >= this.length()) {
            play(SoundEvents.SAND_FALL, 1.0f, 0.6f);
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.4f;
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
        StageArt.MILL_STAGE.at(g, x, y);
        float made = this.credit / (this.length() - WARM_UP);
        if (made > 0.03f) {
            StageSprite pile = made < 0.25f ? StageArt.MILL_FLOUR_0 : made < 0.5f ? StageArt.MILL_FLOUR_1 : made < 0.75f ? StageArt.MILL_FLOUR_2 : StageArt.MILL_FLOUR_3;
            pile.at(g, x + CX, y + 138, 0.85f + (made * 4.0f % 1.0f) * 0.15f, 0.0f, 0xFFFFFFFF);
        }
        StageArt.MILL_RUNNER.draw(g, x + CX + 1.5f, y + CY + 3.0f, 1.0f, 0.985f, this.handle, 0x50000000);
        StageArt.MILL_RUNNER.draw(g, x + CX, y + CY, 1.0f, 0.985f, this.handle, 0xFFFFFFFF);
        float hx = CX + Mth.cos(this.handle) * 36.0f;
        float hy = CY + Mth.sin(this.handle) * 35.0f;
        StageArt.MILL_HANDLE.at(g, x + hx, y + hy);
        for (float[] p : this.grains) {
            StageArt.MILL_GRAIN.at(g, x + p[0], y + p[1], 1.0f, p[4] * 9.0f, StageUi.white(1.0f - p[4] * p[4]));
        }
        for (float[] p : this.puffs) {
            StageArt.DOUGH_TABLE_PUFF.at(g, x + p[0], y + p[1] - p[2] * 10.0f, 0.5f + p[2] * 0.7f, 0.0f, StageUi.white(0.6f * (1.0f - p[2])));
        }
        float value = this.speed / FULL;
        float off = value - this.zone();
        boolean right = Math.abs(off) <= this.half();
        StageUi.gauge(g, x + 18, y + 74, value, this.zone(), this.half(), right);
        Component state = Component.translatable(right ? "kitchen.kingdomsatwar.grind.right" : off < 0 ? "kitchen.kingdomsatwar.grind.slow" : "kitchen.kingdomsatwar.grind.fast");
        StageUi.plate(g, font, state, x + Math.max(34.0f, font.width(state) / 2.0f + 8.0f), y + 5, right ? 0xFF8CE88C : off < 0 ? 0xFF8CC8FF : 0xFFFF8C6C, 1.0f);
        float sofar = this.time <= WARM_UP ? 1.0f : this.credit / (Math.min(this.time, this.length()) - WARM_UP);
        StageUi.meter(g, font, x + 270, y + 62, sofar);
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }
}
