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
 * Einschießen (2.0): Der Bäcker schiebt die Laibe mit dem Brotschieber in den Steinofen. Mit der Maus zielt man nach links und rechts, gehalten holt man Schwung – der
 * Schatten zeigt, wie tief der Laib rutscht –, und beim Loslassen fährt er hinein: möglichst genau auf den Kreidekreis. Zum Schluss backt alles goldbraun.
 */
final class ShoveGame extends CookingGame {
    private static final float NEAR = 108.0f;
    private static final float FAR = 34.0f;
    private static final float SLIDE = 0.3f;
    private static final float BAKE = 1.3f;

    private final float[][] targets;
    private final int[] hits;
    private final List<float[]> loaves = new ArrayList<>();
    private final StageSprite raw;
    private final StageSprite done;
    private int next;
    private float charge;
    private boolean charging;
    /** Der Laib fährt gerade: Zeit, von wo, wohin. */
    private float sliding = -1.0f;
    private float slideX;
    private float slideY;
    private float peelX = 142.0f;
    private float back;
    private float baking = -1.0f;
    private float wait;
    private Component word = Component.empty();
    private int color;
    private float wordAge = 9.0f;
    private float wordX;
    private float wordY;

    ShoveGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int n = this.quick ? 2 : 4;
        this.targets = new float[n][];
        this.hits = new int[n];
        float side = this.random.nextBoolean() ? 1.0f : -1.0f;
        for (int i = 0; i < n; i++) {
            float depth = this.quick ? 48.0f + i * 30.0f : 40.0f + i * 18.0f;
            float x = 142.0f + side * (i % 2 == 0 ? 1 : -1) * (16.0f + this.random.nextFloat() * 36.0f);
            this.targets[i] = new float[] {x, depth};
            this.hits[i] = -1;
        }
        String id = dish.id();
        if (id.contains("flamb") || id.contains("flatbread") || id.contains("pretzel")) {
            this.raw = StageArt.STONE_OVEN_FLAT_RAW;
            this.done = StageArt.STONE_OVEN_FLAT_DONE;
        } else if (id.contains("pie") || id.contains("tart") || id.contains("cake")) {
            this.raw = StageArt.STONE_OVEN_PIE_RAW;
            this.done = StageArt.STONE_OVEN_PIE_DONE;
        } else if (id.contains("braided") || id.contains("root_bread")) {
            this.raw = StageArt.STONE_OVEN_LONG_RAW;
            this.done = StageArt.STONE_OVEN_LONG_DONE;
        } else {
            this.raw = StageArt.STONE_OVEN_ROUND_RAW;
            this.done = StageArt.STONE_OVEN_ROUND_DONE;
        }
    }

    @Override
    CookGame kind() {
        return CookGame.SHOVE;
    }

    /** Hin und her: 0 bis 1 und wieder zurück. */
    private float power() {
        float c = this.charge % 2.0f;
        return c <= 1.0f ? c : 2.0f - c;
    }

    private float reach() {
        return Mth.lerp(this.power(), NEAR, FAR);
    }

    @Override
    protected void step(float dt) {
        this.wordAge += dt;
        this.wait = Math.max(0.0f, this.wait - dt);
        this.back = Math.max(0.0f, this.back - dt * 4.0f);
        if (this.baking >= 0.0f) {
            this.baking += dt;
            return;
        }
        if (this.sliding >= 0.0f) {
            this.sliding += dt;
            if (this.sliding >= SLIDE) {
                this.sliding = -1.0f;
                this.back = 1.0f;
                this.loaves.add(new float[] {this.slideX, this.slideY});
                this.judge();
                this.next++;
                this.wait = 0.25f;
                if (this.next >= this.targets.length) {
                    this.baking = 0.0f;
                    play(SoundEvents.FURNACE_FIRE_CRACKLE, 1.0f, 0.8f);
                }
            }
            return;
        }
        float tx = Mth.clamp(this.mouseX, 58.0f, 226.0f);
        if (this.automatic()) {
            float[] target = this.targets[this.next];
            float miss = (100 - this.auto) * 0.24f;
            tx = target[0] + miss;
            if (Math.abs(this.peelX - tx) < 1.0f && this.wait <= 0.0f) {
                this.charging = true;
                if (this.reach() <= target[1] + 1.0f) {
                    this.shove();
                    return;
                }
            }
        }
        this.peelX += (tx - this.peelX) * Math.min(1.0f, dt * 14.0f);
        if (this.charging) {
            this.charge += dt / 1.05f;
        }
    }

    @Override
    void press() {
        super.press();
        if (!this.automatic() && this.sliding < 0.0f && this.baking < 0.0f && this.wait <= 0.0f && this.next < this.targets.length) {
            this.charging = true;
            this.charge = 0.0f;
        }
    }

    @Override
    void release() {
        super.release();
        if (!this.automatic() && this.charging) {
            if (this.charge < 0.09f) {
                this.charging = false;      // nur angetippt
                this.charge = 0.0f;
                return;
            }
            this.shove();
        }
    }

    private void shove() {
        this.slideX = this.peelX;
        this.slideY = this.reach();
        this.charging = false;
        this.charge = 0.0f;
        this.sliding = 0.0f;
        play(SoundEvents.WOOD_STEP, 0.8f, 0.8f);
        play(SoundEvents.SAND_STEP, 1.3f, 0.6f);
    }

    private void judge() {
        float[] target = this.targets[this.next];
        float dx = this.slideX - target[0];
        float dy = (this.slideY - target[1]) * 1.25f;
        float d = Mth.sqrt(dx * dx + dy * dy);
        float good = 6.5f * this.leeway;
        int points = d <= good ? 100 : Math.round(100.0f * Mth.clamp(1.0f - (d - good) / (30.0f * this.leeway), 0.0f, 1.0f));
        this.hits[this.next] = points;
        this.say(points);
        if (points >= 90) {
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.3f + this.next * 0.12f, 0.4f);
        }
    }

    private void say(int points) {
        this.word = Component.translatable("kitchen.kingdomsatwar.word." + (points >= 90 ? "perfect" : points >= 60 ? "good" : points > 0 ? "close" : "miss"));
        this.color = points >= 90 ? 0xFFFFD24A : points >= 60 ? 0xFFE6E6F0 : points > 0 ? 0xFFC8B890 : 0xFF9A8F86;
        this.wordAge = 0.0f;
        this.wordX = this.slideX;
        this.wordY = this.slideY - 18.0f;
    }

    @Override
    boolean finished() {
        return this.baking >= BAKE;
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
        return Mth.clamp((this.next + (this.charging ? 0.5f : 0.0f)) / (this.targets.length + 0.01f), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.STONE_OVEN_STAGE.at(g, x, y);
        int frame = (int) (this.time * 10.0f);
        for (int i = 0; i < 4; i++) {
            float fx = i < 2 ? 14.0f + i * 22.0f : 246.0f + (i - 2) * 22.0f;
            flame((frame + i) % 3).draw(g, x + fx, y + 58 + (i % 2) * 12, 0.9f, 0.75f + 0.2f * Mth.sin(this.time * 8.0f + i * 1.9f), 0.0f, 0xD8FFFFFF);
        }
        for (int i = this.next; i < this.targets.length; i++) {
            float[] target = this.targets[i];
            boolean now = i == this.next && this.baking < 0.0f;
            (now ? StageArt.STONE_OVEN_MARK_1 : StageArt.STONE_OVEN_MARK_0).at(g, x + target[0], y + target[1], 0.72f + (now ? 0.03f * Mth.sin(this.time * 6.0f) : 0.0f), 0.0f,
                    StageUi.white(now ? 0.95f : 0.35f));
        }
        float bake = this.baking < 0.0f ? 0.0f : StageUi.smooth(0.0f, BAKE * 0.8f, this.baking);
        // die hinteren zuerst
        List<float[]> sorted = new ArrayList<>(this.loaves);
        sorted.sort((a, b) -> Float.compare(a[1], b[1]));
        for (float[] loaf : sorted) {
            this.loaf(g, x + loaf[0], y + loaf[1], bake);
        }
        if (this.baking < 0.0f) {
            float py = 132.0f;
            float lx = this.peelX;
            if (this.sliding >= 0.0f) {
                float t = this.sliding / SLIDE;
                float ease = 1.0f - (1.0f - t) * (1.0f - t);
                py = Mth.lerp(ease, 132.0f, this.slideY + 6.0f);
            } else if (this.back > 0.0f) {
                py = Mth.lerp(this.back * this.back, 132.0f, this.loaves.get(this.loaves.size() - 1)[1] + 6.0f);
                lx = Mth.lerp(this.back, this.peelX, this.slideX);
            } else if (this.charging) {
                py += this.power() * 7.0f;
            }
            if (this.charging) {
                // so weit rutscht er: der Schatten auf dem Ofenboden
                StageArt.STONE_OVEN_MARK_0.at(g, x + this.peelX, y + this.reach(), 0.5f, 0.0f, 0xFFFFFFFF);
                StageUi.line(g, x + this.peelX - 0.5f, y + this.reach() + 14, x + this.peelX + 0.5f, y + 108, 0x60FFF2D0);
            }
            StageArt.STONE_OVEN_PEEL.at(g, x + lx, y + py, 0.92f, 0.0f, 0xFFFFFFFF);
            if (this.next < this.targets.length && this.back <= 0.0f) {
                this.loaf(g, x + lx, y + py - 6, 0.0f);
            }
        }
        StageUi.rise(g, font, this.word, x + this.wordX, y + this.wordY, this.color, this.wordAge);
        float sum = 0.0f;
        int n = 0;
        for (int hit : this.hits) {
            if (hit >= 0) {
                sum += hit;
                n++;
            }
        }
        for (int i = 0; i < this.hits.length; i++) {
            StageUi.star(g, x + 142 + (i - (this.hits.length - 1) / 2.0f) * 15, y + 9, this.hits[i], i == this.next, this.time);
        }
        StageUi.meter(g, font, x + 270, y + 76, n == 0 ? 1.0f : sum / n / 100.0f);
    }

    private void loaf(GuiGraphicsExtractor g, float x, float y, float bake) {
        this.raw.at(g, x, y);
        if (bake > 0.0f) {
            this.done.at(g, x, y, StageUi.white(bake));
        }
    }

    private static StageSprite flame(int i) {
        return i == 0 ? StageArt.STONE_OVEN_FLAME_0 : i == 1 ? StageArt.STONE_OVEN_FLAME_1 : StageArt.STONE_OVEN_FLAME_2;
    }
}
