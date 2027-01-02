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
 * Stampfen im Takt (2.0): Von rechts gleiten Rahmtropfen durch die Rinne; liegt einer genau im Kupferring, stößt man den Stampfer hinunter. Erst gemächlich, dann schneller –
 * und manchmal kommen zwei kurz hintereinander. Je besser der Takt, desto eher wird der Rahm zu Butter.
 */
final class ChurnGame extends CookingGame {
    private static final float RING_X = 58.0f;
    private static final float TRACK_Y = 126.0f;
    private static final float PACE = 105.0f;
    private static final float KNOB_X = 135.5f;
    private static final float KNOB_Y = 14.0f;
    private static final float LID_Y = 47.0f;

    private final float[] beats;
    private final int[] hits;
    private final boolean[] accent;
    private final List<float[]> splashes = new ArrayList<>();
    private float push = 9.0f;
    private int wasted;
    private float flash = 9.0f;
    private int flashColor;
    private Component word = Component.empty();
    private float wordAge = 9.0f;

    ChurnGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int n = this.quick ? 7 : 14;
        this.beats = new float[n];
        this.hits = new int[n];
        this.accent = new boolean[n];
        float t = 1.7f;
        for (int i = 0; i < n; i++) {
            this.beats[i] = t;
            this.hits[i] = -1;
            boolean twin = i > 2 && i < n - 1 && !this.accent[i - 1] && this.random.nextFloat() < 0.28f;
            this.accent[i] = twin;
            t += twin ? 0.31f : Mth.lerp(i / (float) n, 0.70f, 0.50f);
        }
    }

    private float length() {
        return this.beats[this.beats.length - 1] + 0.7f;
    }

    @Override
    CookGame kind() {
        return CookGame.CHURN;
    }

    @Override
    protected void step(float dt) {
        this.push += dt;
        this.flash += dt;
        this.wordAge += dt;
        for (int i = this.splashes.size() - 1; i >= 0; i--) {
            float[] p = this.splashes.get(i);
            p[2] += dt / 0.4f;
            if (p[2] >= 1.0f) {
                this.splashes.remove(i);
            }
        }
        for (int i = 0; i < this.beats.length; i++) {
            if (this.hits[i] >= 0) {
                continue;
            }
            if (this.automatic() && this.time >= this.beats[i] + (100 - this.auto) * 0.0016f) {
                this.hit(i);
            } else if (this.time > this.beats[i] + 0.2f * this.leeway) {
                this.hits[i] = 0;
                this.say(0);
            }
        }
        if (this.finished()) {
            play(SoundEvents.HONEY_BLOCK_PLACE, 0.9f, 0.7f);
        }
    }

    @Override
    void press() {
        super.press();
        if (this.automatic() || this.finished()) {
            return;
        }
        int best = -1;
        float near = 0.30f;
        for (int i = 0; i < this.beats.length; i++) {
            float off = Math.abs(this.time - this.beats[i]);
            if (this.hits[i] < 0 && off < near) {
                near = off;
                best = i;
            }
        }
        if (best < 0) {
            // daneben gestoßen: Es spritzt nur
            this.wasted++;
            this.push = 0.0f;
            play(SoundEvents.WOOD_HIT, 0.8f, 0.4f);
            return;
        }
        this.hit(best);
    }

    private void hit(int i) {
        float off = Math.abs(this.time - this.beats[i]) / this.leeway;
        int points = off <= 0.060f ? 100 : off <= 0.105f ? 78 : off <= 0.17f ? 42 : 12;
        this.hits[i] = points;
        this.push = 0.0f;
        this.say(points);
        play(SoundEvents.HONEY_BLOCK_STEP, 1.0f + i * 0.02f, 0.8f);
        play(SoundEvents.WOOD_HIT, points >= 78 ? 1.2f : 0.9f, 0.5f);
        if (points >= 100) {
            play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4f, 0.5f);
        }
        this.splashes.add(new float[] {this.random.nextFloat(), 0, 0.0f});
    }

    private void say(int points) {
        this.word = Component.translatable("kitchen.kingdomsatwar.word." + (points >= 100 ? "perfect" : points >= 78 ? "good" : points > 0 ? "close" : "miss"));
        this.flashColor = points >= 100 ? 0xFFFFD24A : points >= 78 ? 0xFFE6E6F0 : points > 0 ? 0xFFC8B890 : 0xFF9A8F86;
        this.flash = 0.0f;
        this.wordAge = 0.0f;
    }

    @Override
    boolean finished() {
        return this.time >= this.length();
    }

    private float sofar() {
        int sum = 0;
        int n = 0;
        for (int hit : this.hits) {
            if (hit >= 0) {
                sum += hit;
                n++;
            }
        }
        return n == 0 ? 1.0f : Math.max(0.0f, (sum / (float) n - this.wasted * 3.0f) / 100.0f);
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.sofar() * 100.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.CHURN_STAGE.at(g, x, y);
        // der Stampfer: Stoß hinunter, federnd wieder hoch (was im Fass steckt, sieht man nicht)
        float down = this.push < 0.09f ? this.push / 0.09f : Mth.clamp(1.0f - (this.push - 0.09f) / 0.26f, 0.0f, 1.0f);
        float knob = KNOB_Y + down * 15.0f;
        g.enableScissor(x, y, x + KitchenArt.STAGE_W, y + Math.round(LID_Y));
        StageArt.CHURN_DASHER.at(g, x + KNOB_X, y + knob);
        g.disableScissor();
        StageArt.CHURN_LID.at(g, x + KNOB_X, y + LID_Y);
        for (float[] p : this.splashes) {
            (p[0] < 0.5f ? StageArt.CHURN_SPLASH_0 : StageArt.CHURN_SPLASH_1).at(g, x + KNOB_X, y + LID_Y - 2 - p[2] * 9.0f, 0.7f + p[2] * 0.6f, 0.0f, StageUi.white(1.0f - p[2]));
        }
        // die Rinne mit den Tropfen und dem Ring
        StageArt.CHURN_TRACK.at(g, x + 142, y + TRACK_Y);
        for (int i = 0; i < this.beats.length; i++) {
            float bx = RING_X + (this.beats[i] - this.time) * PACE;
            if (this.hits[i] > 0 || bx < 32.0f || bx > 254.0f) {
                continue;
            }
            float alpha = Math.min(1.0f, Math.min((bx - 32.0f) / 10.0f, (254.0f - bx) / 18.0f));
            (this.accent[i] || i > 0 && this.accent[i - 1] ? StageArt.CHURN_BEAT_GOLD : StageArt.CHURN_BEAT).at(g, x + bx, y + TRACK_Y, 0.62f, Mth.HALF_PI,
                    StageUi.white(this.hits[i] == 0 ? alpha * 0.4f : alpha));
        }
        float pulse = 0.72f + (this.flash < 0.2f ? 0.14f * (1.0f - this.flash / 0.2f) : 0.0f);
        StageArt.CHURN_TARGET.at(g, x + RING_X, y + TRACK_Y, pulse, 0.0f, this.flash < 0.2f ? this.flashColor : 0xFFFFFFFF);
        StageUi.rise(g, font, this.word, x + RING_X, y + TRACK_Y - 24, this.flashColor, this.wordAge);
        StageUi.meter(g, font, x + 266, y + 58, this.sofar());
    }
}
