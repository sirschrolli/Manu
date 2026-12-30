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
 * Eis und Salz schichten (2.0): Im Kühlfass steht die Zinnkanne; ringsum kommt eine Lage Eis, eine Lage Salz, wieder Eis … Gehalten rieselt es aus der Schaufel, an der
 * goldenen Linie lässt man los. Je genauer die Lagen, desto kälter wird es – die Kanne bereift.
 */
final class LayerGame extends CookingGame {
    private static final float CX = 142.0f;
    private static final float FLOOR = 122.0f;
    private static final float HALF = 40.5f;

    private final float[] goal;
    private final float[] made;
    private final float[] pace;
    private final int[] hits;
    private final List<float[]> bits = new ArrayList<>();
    private int layer;
    private float soundIn;
    private float wait;
    /** Es ist viel zu viel gerieselt: bis zum Loslassen kommt nichts mehr. */
    private boolean empty;
    private float after = -1.0f;
    private float tilt;
    private Component word = Component.empty();
    private int color;
    private float wordAge = 9.0f;

    LayerGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int n = this.quick ? 3 : 5;
        this.goal = new float[n];
        this.made = new float[n];
        this.pace = new float[n];
        this.hits = new int[n];
        for (int i = 0; i < n; i++) {
            boolean ice = i % 2 == 0;
            this.goal[i] = ice ? 17.0f + this.random.nextFloat() * 9.0f : 7.5f + this.random.nextFloat() * 4.5f;
            this.pace[i] = (ice ? 21.0f : 9.5f) * (0.85f + this.random.nextFloat() * 0.5f) * (1.0f + 0.08f * i);
            this.hits[i] = -1;
        }
    }

    @Override
    CookGame kind() {
        return CookGame.LAYER;
    }

    private boolean ice() {
        return this.layer % 2 == 0;
    }

    /** Die Oberkante bis hierher (Punkte über dem Boden). */
    private float level(int layers) {
        float sum = 0.0f;
        for (int i = 0; i < layers; i++) {
            sum += this.made[i];
        }
        return sum;
    }

    @Override
    protected void step(float dt) {
        this.wordAge += dt;
        this.wait = Math.max(0.0f, this.wait - dt);
        for (int i = this.bits.size() - 1; i >= 0; i--) {
            float[] p = this.bits.get(i);
            p[2] += 330.0f * dt;
            p[1] += p[2] * dt;
            if (p[1] > p[3]) {
                this.bits.remove(i);
            }
        }
        if (this.after >= 0.0f) {
            this.after += dt;
            this.tilt += (0.0f - this.tilt) * Math.min(1.0f, dt * 8.0f);
            return;
        }
        boolean pour = this.pressed && !this.empty && this.wait <= 0.0f;
        if (this.automatic()) {
            float miss = (100 - this.auto) * 0.10f;
            pour = this.wait <= 0.0f && this.made[this.layer] < this.goal[this.layer] + miss;
            if (this.wait <= 0.0f && !pour) {
                this.close();
                return;
            }
        }
        this.tilt += ((pour ? 1.0f : 0.0f) - this.tilt) * Math.min(1.0f, dt * 12.0f);
        if (!pour) {
            return;
        }
        this.made[this.layer] += this.pace[this.layer] * dt * (0.4f + 0.6f * this.tilt);
        float top = FLOOR - this.level(this.layer + 1);
        for (int k = 0; k < 2; k++) {
            if (this.random.nextFloat() < dt * (this.ice() ? 18.0f : 44.0f)) {
                float side = this.random.nextBoolean() ? 1.0f : -1.0f;
                this.bits.add(new float[] {CX + side * (22.0f + this.random.nextFloat() * 16.0f), 20.0f, 30.0f, top, this.ice() ? 1.0f : 0.0f});
            }
        }
        this.soundIn -= dt;
        if (this.soundIn <= 0.0f) {
            this.soundIn = this.ice() ? 0.11f : 0.08f;
            if (this.ice()) {
                play(SoundEvents.GLASS_HIT, 1.2f + this.random.nextFloat() * 0.5f, 0.35f);
            } else {
                play(SoundEvents.SAND_HIT, 1.5f + this.random.nextFloat() * 0.3f, 0.3f);
            }
        }
        if (this.made[this.layer] >= this.goal[this.layer] + 12.0f) {
            this.empty = !this.automatic();          // viel zu viel: Die Schaufel ist leer – erst loslassen, dann geht es weiter
            this.close();
        }
    }

    @Override
    void release() {
        boolean was = this.pressed && !this.empty;
        super.release();
        this.empty = false;
        if (was && !this.automatic() && this.after < 0.0f && this.wait <= 0.0f && this.made[this.layer] > 2.5f) {
            this.close();
        }
    }

    private void close() {
        float off = Math.abs(this.made[this.layer] - this.goal[this.layer]);
        float free = 1.5f * this.leeway;
        int points = off <= free ? 100 : Math.round(100.0f * Mth.clamp(1.0f - (off - free) / (8.5f * this.leeway), 0.0f, 1.0f));
        this.hits[this.layer] = points;
        this.word = Component.translatable("kitchen.kingdomsatwar.word." + (points >= 90 ? "perfect" : points >= 60 ? "good" : points > 0 ? "close" : "miss"));
        this.color = points >= 90 ? 0xFFFFD24A : points >= 60 ? 0xFFE6E6F0 : points > 0 ? 0xFFC8B890 : 0xFF9A8F86;
        this.wordAge = 0.0f;
        if (points >= 90) {
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f + this.layer * 0.12f, 0.4f);
        }
        this.layer++;
        this.wait = 0.22f;
        if (this.layer >= this.goal.length) {
            this.layer = this.goal.length;
            this.after = 0.0f;
            play(SoundEvents.PLAYER_HURT_FREEZE, 1.4f, 0.5f);
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.9f;
    }

    @Override
    int score() {
        int sum = 0;
        for (int hit : this.hits) {
            sum += Math.max(0, hit);
        }
        return Math.round(sum / (float) this.hits.length);
    }

    @Override
    float progress() {
        float part = this.layer < this.goal.length ? Math.min(0.95f, this.made[this.layer] / this.goal[this.layer]) : 0.0f;
        return Mth.clamp((this.layer + part) / this.goal.length, 0.0f, 1.0f);
    }

    @Override
    String hintKey() {
        return this.ice() ? "kitchen.kingdomsatwar.hint.layer.ice" : "kitchen.kingdomsatwar.hint.layer.salt";
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.COOLING_BARREL_STAGE.at(g, x, y);
        // die Lagen im Schnitt, von unten nach oben
        float bottom = 0.0f;
        for (int i = 0; i < this.goal.length; i++) {
            float h = this.made[i];
            if (h <= 0.0f) {
                break;
            }
            StageSprite image = i % 2 == 0 ? StageArt.COOLING_BARREL_ICE : StageArt.COOLING_BARREL_SALT;
            int px = Math.max(1, Math.round(h * 2.0f));
            int from = Mth.clamp(Math.round(image.h() - (bottom + h) * 2.0f), 0, image.h() - px);
            image.part(g, x + CX - HALF, y + FLOOR - bottom - h, (image.w() - Math.round(HALF * 4)) / 2, from, Math.round(HALF * 4), px, 0xFFFFFFFF);
            StageUi.line(g, x + CX - HALF, y + FLOOR - bottom - h, x + CX + HALF, y + FLOOR - bottom - h + 1.0f, i % 2 == 0 ? 0x90E8FAFF : 0xB0FFFFFF);
            StageUi.line(g, x + CX - HALF, y + FLOOR - bottom - 1.0f, x + CX + HALF, y + FLOOR - bottom, 0x40203040);
            bottom += h;
        }
        // Schatten der Fassränder auf den Lagen
        StageUi.line(g, x + CX - HALF, y + FLOOR - bottom, x + CX - HALF + 3.0f, y + FLOOR, 0x50101820);
        StageUi.line(g, x + CX + HALF - 3.0f, y + FLOOR - bottom, x + CX + HALF, y + FLOOR, 0x50101820);
        StageArt.COOLING_BARREL_CAN.at(g, x + CX, y + FLOOR, 1.0f, 0.0f, 0xFFFFFFFF);
        float cold = Math.min(this.layer, this.goal.length) / (float) this.goal.length;
        StageArt.COOLING_BARREL_FROST.at(g, x + CX, y + FLOOR, StageUi.white(cold * 0.8f));
        if (this.layer < this.goal.length) {
            float line = y + FLOOR - this.level(this.layer) - this.goal[this.layer];
            float pulse = 0.75f + 0.25f * Mth.sin(this.time * 6.0f);
            for (float dx = -HALF; dx < HALF; dx += 6.0f) {
                if (Math.abs(dx + 2.0f) < 17.0f) {
                    continue;
                }
                StageUi.line(g, x + CX + dx, line - 0.5f, x + CX + dx + 4.0f, line + 0.5f, StageUi.white(pulse) & 0xFFFFD860);
            }
            StageArt.UI_POINTER.at(g, x + CX - HALF - 5.0f, line, 0.7f, -Mth.HALF_PI, 0xFFFFD860);
            StageArt.UI_POINTER.at(g, x + CX + HALF + 5.0f, line, 0.7f, Mth.HALF_PI, 0xFFFFD860);
        }
        for (float[] p : this.bits) {
            (p[4] > 0.0f ? StageArt.COOLING_BARREL_BIT_ICE : StageArt.COOLING_BARREL_BIT_SALT).at(g, x + p[0], y + p[1], p[4] > 0.0f ? 0.8f : 1.0f, p[1] * 0.2f, 0xFFFFFFFF);
        }
        if (this.layer < this.goal.length) {
            StageSprite scoop = this.ice() ? StageArt.COOLING_BARREL_SCOOP_ICE : StageArt.COOLING_BARREL_SCOOP_SALT;
            scoop.at(g, x + CX + 24.0f, y + 21.0f + 1.5f * Mth.sin(this.time * 3.0f), 0.75f, -0.42f * this.tilt + (this.pressed ? 0.05f * Mth.sin(this.time * 40.0f) : 0.0f), 0xFFFFFFFF);
        }
        StageUi.rise(g, font, this.word, x + CX, y + FLOOR - bottom - 14, this.color, this.wordAge);
        float sum = 0.0f;
        int n = 0;
        for (int i = 0; i < this.hits.length; i++) {
            if (this.hits[i] >= 0) {
                sum += this.hits[i];
                n++;
            }
            StageUi.star(g, x + 142 + (i - (this.hits.length - 1) / 2.0f) * 14, y + 141, this.hits[i], i == this.layer, this.time);
        }
        StageUi.meter(g, font, x + 270, y + 62, n == 0 ? 1.0f : sum / n / 100.0f);
    }
}
