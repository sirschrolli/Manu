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
 * Verzieren (2.0): Auf dem großen Lebkuchenherz leuchten Kirschen, Mandeln und Honigsterne nacheinander auf und verschwinden wieder. Merkt man sich die Reihenfolge, setzt
 * man sie danach genauso – ein Klick auf die richtige Stelle. Beim zweiten Versuch zählt es noch ein wenig.
 */
final class DecorateGame extends CookingGame {
    private static final float[][] SPOTS = {{112, 55}, {172, 55}, {142, 62}, {123, 78}, {161, 78}, {142, 94}, {131, 44}, {153, 44}};
    private static final float SHOW = 0.62f;

    private final int[] order;
    private final int[] candy;
    private final int[] hits;
    private final float limit;
    private int placed;
    private boolean missed;
    private float turn = -1.0f;
    private float wrong = 9.0f;
    private int wrongSpot;
    private float after = -1.0f;
    private int shown;
    private final List<float[]> sparks = new ArrayList<>();

    DecorateGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int n = this.quick ? 4 : 6;
        this.order = new int[n];
        this.candy = new int[n];
        this.hits = new int[n];
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < SPOTS.length; i++) {
            free.add(i);
        }
        for (int i = 0; i < n; i++) {
            this.order[i] = free.remove(this.random.nextInt(free.size()));
            this.candy[i] = this.random.nextInt(5);
            this.hits[i] = -1;
        }
        this.limit = n * 1.9f * leeway;
    }

    @Override
    CookGame kind() {
        return CookGame.DECORATE;
    }

    /** So lange wird vorgemacht. */
    private float lesson() {
        return this.order.length * SHOW + 0.7f;
    }

    private static StageSprite candy(int i) {
        return switch (i) {
            case 0 -> StageArt.CONFECTIONERY_CHERRY;
            case 1 -> StageArt.CONFECTIONERY_PISTACHIO;
            case 2 -> StageArt.CONFECTIONERY_ALMOND;
            case 3 -> StageArt.CONFECTIONERY_HONEY;
            default -> StageArt.CONFECTIONERY_PLUM;
        };
    }

    @Override
    protected void step(float dt) {
        this.wrong += dt;
        for (int i = this.sparks.size() - 1; i >= 0; i--) {
            float[] p = this.sparks.get(i);
            p[0] += p[2] * dt;
            p[1] += p[3] * dt;
            p[4] += dt / 0.6f;
            if (p[4] >= 1.0f) {
                this.sparks.remove(i);
            }
        }
        if (this.after >= 0.0f) {
            this.after += dt;
            return;
        }
        if (this.time < this.lesson()) {
            int now = Math.min(this.order.length, (int) (this.time / SHOW) + 1);
            if (now > this.shown) {
                this.shown = now;
                play(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f + now * 0.1f, 0.45f);
            }
            return;
        }
        if (this.turn < 0.0f) {
            this.turn = 0.0f;
            play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f, 0.4f);
        }
        this.turn += dt;
        if (this.automatic() && this.turn > (this.placed + 1) * 0.55f) {
            if (!this.missed && this.random.nextInt(100) >= this.auto) {
                this.choose((this.order[this.placed] + 1) % SPOTS.length);
            }
            this.choose(this.order[this.placed]);
        }
        if (this.turn > this.limit) {
            for (int i = this.placed; i < this.hits.length; i++) {
                this.hits[i] = 0;
            }
            this.after = 0.0f;
        }
    }

    @Override
    void press() {
        super.press();
        if (this.automatic() || this.turn < 0.0f || this.after >= 0.0f) {
            return;
        }
        int spot = this.under();
        if (spot >= 0) {
            this.choose(spot);
        }
    }

    /** Die Stelle unter dem Zeiger, die noch leer ist – oder -1. */
    private int under() {
        int best = -1;
        float near = 13.0f * 13.0f;
        for (int i = 0; i < SPOTS.length; i++) {
            float dx = SPOTS[i][0] - this.mouseX;
            float dy = SPOTS[i][1] - this.mouseY;
            if (dx * dx + dy * dy < near && !this.filled(i)) {
                near = dx * dx + dy * dy;
                best = i;
            }
        }
        return best;
    }

    private boolean filled(int spot) {
        for (int i = 0; i < this.placed; i++) {
            if (this.order[i] == spot) {
                return true;
            }
        }
        return false;
    }

    private void choose(int spot) {
        if (this.placed >= this.order.length) {
            return;
        }
        if (spot != this.order[this.placed]) {
            this.wrong = 0.0f;
            this.wrongSpot = spot;
            play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.6f);
            if (this.missed) {
                // zweimal daneben: Der Zuckerbäcker setzt es selbst
                this.set(0);
            } else {
                this.missed = true;
            }
            return;
        }
        this.set(this.missed ? 40 : 100);
    }

    private void set(int points) {
        this.hits[this.placed] = points;
        float[] spot = SPOTS[this.order[this.placed]];
        for (int i = 0; i < (points == 100 ? 8 : 3); i++) {
            float w = this.random.nextFloat() * Mth.TWO_PI;
            this.sparks.add(new float[] {spot[0], spot[1], Mth.cos(w) * 34.0f, Mth.sin(w) * 34.0f, 0.0f});
        }
        this.placed++;
        this.missed = false;
        play(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f + this.placed * 0.1f, 0.5f);
        play(SoundEvents.HONEY_BLOCK_PLACE, 1.4f, 0.4f);
        if (this.placed >= this.order.length) {
            this.after = 0.0f;
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.7f;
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
        return this.turn < 0.0f ? 0.4f * this.time / this.lesson() : 0.4f + 0.6f * this.placed / this.order.length;
    }

    @Override
    String hintKey() {
        return this.turn < 0.0f ? "kitchen.kingdomsatwar.hint.decorate.watch" : "kitchen.kingdomsatwar.hint.decorate";
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.CONFECTIONERY_STAGE.at(g, x, y);
        boolean lesson = this.turn < 0.0f;
        int hover = lesson || this.automatic() ? -1 : this.under();
        for (int i = 0; i < SPOTS.length; i++) {
            if (!this.filled(i)) {
                float shake = i == this.wrongSpot && this.wrong < 0.35f ? Mth.sin(this.wrong * 60.0f) * 2.0f : 0.0f;
                if (i == hover) {
                    StageArt.CONFECTIONERY_GLOW.at(g, x + SPOTS[i][0], y + SPOTS[i][1], 0.8f, 0.0f, 0xC0FFFFFF);
                }
                StageArt.CONFECTIONERY_SPOT.at(g, x + SPOTS[i][0] + shake, y + SPOTS[i][1], 0.62f, 0.0f, i == this.wrongSpot && this.wrong < 0.35f ? 0xFFFF6048 : 0xD0FFFFFF);
            }
        }
        if (lesson) {
            for (int i = 0; i < this.order.length; i++) {
                float t = this.time - i * SHOW;
                float out = this.lesson() - this.time;
                if (t < 0.0f) {
                    continue;
                }
                float[] spot = SPOTS[this.order[i]];
                float drop = Mth.clamp(1.0f - t / 0.18f, 0.0f, 1.0f);
                if (t < SHOW) {
                    StageArt.CONFECTIONERY_GLOW.at(g, x + spot[0], y + spot[1], 1.2f, 0.0f, StageUi.white(1.0f - t / SHOW));
                }
                // das gerade Gesetzte ist voll da, die früheren verblassen schon
                float alpha = t < SHOW ? 1.0f : Mth.clamp(1.0f - (t - SHOW) / 0.9f, 0.25f, 1.0f);
                candy(this.candy[i]).at(g, x + spot[0], y + spot[1] - drop * 16.0f, 0.86f + drop * 0.3f, 0.0f, StageUi.white(alpha * Math.min(1.0f, out / 0.35f)));
                g.pose().pushMatrix();
                g.pose().translate(x + spot[0] + 5, y + spot[1] - 12);
                g.pose().scale(0.8f, 0.8f);
                g.text(font, Component.literal(Integer.toString(i + 1)), 0, 0, net.minecraft.util.ARGB.color(Math.round(255 * Math.min(alpha, Math.min(1.0f, out / 0.35f))), 0xFFF4D0), true);
                g.pose().popMatrix();
            }
            StageUi.plate(g, font, Component.translatable("kitchen.kingdomsatwar.decorate.watch"), x + 142, y + 5, 0xFFFFD870, 1.0f);
        }
        for (int i = 0; i < this.placed; i++) {
            float[] spot = SPOTS[this.order[i]];
            candy(this.candy[i]).at(g, x + spot[0], y + spot[1], 0.86f, 0.0f, 0xFFFFFFFF);
        }
        for (float[] p : this.sparks) {
            StageArt.UI_SPARK.at(g, x + p[0], y + p[1], 1.1f, p[4] * 3.0f, StageUi.white(1.0f - p[4]));
        }
        for (int i = 0; i < this.order.length; i++) {
            StageUi.star(g, x + 142 + (i - (this.order.length - 1) / 2.0f) * 14, y + 134, this.hits[i], !lesson && i == this.placed, this.time);
        }
        if (!lesson) {
            if (this.after < 0.0f) {
                StageUi.time(g, x + 142, y + 145, 1.0f - this.turn / this.limit);
            }
            if (!this.automatic() && this.after < 0.0f && this.mouseX > -2 && this.mouseX < KitchenArt.STAGE_W && this.mouseY > -2 && this.mouseY < KitchenArt.STAGE_H) {
                candy(this.candy[Math.min(this.placed, this.candy.length - 1)]).at(g, x + this.mouseX - 7, y + this.mouseY - 7, 0.6f, 0.0f, 0xE0FFFFFF);
                StageArt.CONFECTIONERY_BAG.at(g, x + this.mouseX, y + this.mouseY, 0.42f, 0.0f, 0xFFFFFFFF);
            }
        }
    }
}
