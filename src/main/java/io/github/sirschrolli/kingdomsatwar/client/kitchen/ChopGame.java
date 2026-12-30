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

/**
 * Schneiden und Würzen (1.0 Beta 9): Auf dem Brett liegt, was geschnitten wird – ein Fisch, eine Wurzel oder Grünzeug –, darauf fünf
 * Markierungen. Das Messer gleitet hin und her; man drückt, wenn es über der nächsten Markierung steht, und es fällt nieder. Danach
 * der Salzstreuer: halten, bis das Gewürz die Marke erreicht, dann loslassen – zu viel ist versalzen. Die Schnitte zählen sieben
 * Zehntel, das Würzen drei.
 */
final class ChopGame extends CookingGame {
    static final int CUTS = 5;
    private static final int FOOD_X = 78;
    private static final int FOOD_Y = 82;
    private static final float CHOP = 0.18f;
    private static final int BAR_X = 238;
    private static final int BAR_Y = 76;

    private final int[] markers = new int[CUTS];
    private final int[] cuts = new int[CUTS];
    private final int[] ratings = {-1, -1, -1, -1, -1};
    private final float target;
    private final StageSprite food;
    private final int foodH;
    private final List<float[]> grains = new ArrayList<>();
    private int cut;
    private float knifeX = FOOD_X - 8;
    private float knifeDir = 1.0f;
    private float chopping = -1.0f;
    private boolean seasoning;
    private float salt;
    private int seasonRating = -1;
    private float doneFor = -1.0f;
    private Component feedback = Component.empty();
    private int feedbackColor;
    private float feedbackAge = 9.0f;
    private float feedbackX;

    /** So viele Schnitte sind es (in der einfachen Küche drei, und gewürzt wird dort nicht). */
    private final int count;

    ChopGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.count = this.quick ? 3 : CUTS;
        for (int i = 0; i < CUTS; i++) {
            this.markers[i] = (this.quick ? 20 + Math.min(i, 2) * 44 : 14 + i * 25) + this.random.nextInt(11) - 5;
        }
        this.target = 0.5f + this.random.nextFloat() * 0.3f;
        boolean fish = dish.needs().stream().anyMatch(need -> need.fish() != null) || dish.id().contains("fish") || dish.id().contains("sushi");
        boolean green = dish.id().contains("salad") || dish.id().contains("wraps") || dish.id().contains("cold_soup");
        this.food = fish ? StageArt.CHOP_FISH : green ? StageArt.CHOP_GREEN : StageArt.CHOP_ROOT;
        this.foodH = Math.round(this.food.height());
    }

    @Override
    CookGame kind() {
        return CookGame.CHOP;
    }

    private float speed() {
        // (bis 1.0: 110 und ein Zehntel mehr je Schnitt – mit den engeren Feldern unten gelang Meisterhaftes einem mittleren Spieler in 3 %)
        return 95.0f * (1.0f + 0.08f * this.cut);
    }

    int cut() {
        return this.cut;
    }

    boolean seasoning() {
        return this.seasoning;
    }

    @Override
    String hintKey() {
        return this.seasoning ? "kitchen.kingdomsatwar.hint.season" : "kitchen.kingdomsatwar.hint.chop";
    }

    float salt() {
        return this.salt;
    }

    @Override
    protected void step(float dt) {
        this.feedbackAge += dt;
        for (int i = this.grains.size() - 1; i >= 0; i--) {
            float[] p = this.grains.get(i);
            p[1] += p[3] * dt;
            p[0] += p[2] * dt;
            p[3] += 260.0f * dt;
            p[4] += dt / 0.5f;
            if (p[4] >= 1.0f || p[1] > FOOD_Y + 12) {
                this.grains.remove(i);
            }
        }
        if (this.doneFor >= 0.0f) {
            this.doneFor += dt;
            return;
        }
        if (!this.seasoning) {
            if (this.chopping >= 0.0f) {
                this.chopping += dt;
                if (this.chopping >= CHOP) {
                    this.chopping = -1.0f;
                    if (this.cut >= this.count) {
                        if (this.quick) {
                            this.doneFor = 0.0f;
                        } else {
                            this.seasoning = true;
                        }
                    }
                }
                return;
            }
            this.knifeX += this.knifeDir * this.speed() * dt;
            if (this.knifeX > FOOD_X + KitchenArt.FOOD_W + 8) {
                this.knifeX = FOOD_X + KitchenArt.FOOD_W + 8;
                this.knifeDir = -1.0f;
            } else if (this.knifeX < FOOD_X - 8) {
                this.knifeX = FOOD_X - 8;
                this.knifeDir = 1.0f;
            }
            if (this.automatic()) {
                float miss = this.auto >= 95 ? 0.0f : this.auto >= 70 ? 7.0f : this.auto >= 35 ? 11.0f : 17.0f;
                float aim = FOOD_X + this.markers[this.cut] + miss * this.knifeDir;
                if (Math.abs(this.knifeX - aim) < this.speed() * dt) {
                    this.knifeX = aim;
                    this.chop();
                }
            }
            return;
        }
        // Würzen
        if (this.automatic()) {
            float miss = this.auto >= 95 ? 0.0f : this.auto >= 70 ? 0.07f : this.auto >= 35 ? 0.13f : 0.25f;
            this.pressed = this.salt < this.target + miss;
            if (!this.pressed && this.salt > 0.0f) {
                this.season();
                return;
            }
        }
        if (this.pressed) {
            this.salt += 0.42f * dt;
            if (this.random.nextFloat() < dt * 40.0f) {
                this.grains.add(new float[] {KitchenArt.STAGE_W / 2.0f + 6 + this.random.nextFloat() * 4.0f, 34.0f, (this.random.nextFloat() - 0.5f) * 16.0f,
                        20.0f, 0.0f});
            }
            if (this.salt >= 1.0f) {
                this.salt = 1.0f;
                this.season();
            }
        }
    }

    @Override
    void press() {
        super.press();
        if (!this.automatic() && !this.seasoning && this.chopping < 0.0f && this.doneFor < 0.0f) {
            this.chop();
        }
    }

    @Override
    void release() {
        boolean was = this.pressed;
        super.release();
        if (!this.automatic() && was && this.seasoning && this.salt > 0.0f && this.doneFor < 0.0f) {
            if (this.salt < 0.2f) {
                // nur angetippt oder noch vom letzten Schnitt gedrückt (seit 1.1): Das Ziel liegt nie unter der Hälfte, so wollte es niemand –
                // es geht von vorn los, statt fade zu enden
                this.salt = 0.0f;
                return;
            }
            this.season();
        }
    }

    private void chop() {
        if (this.cut >= this.count) {
            return;
        }
        float marker = FOOD_X + this.markers[this.cut];
        float off = Math.abs(this.knifeX - marker);
        int points;
        if (off <= 5.0f * this.leeway) {
            points = 100;
            this.say("kitchen.kingdomsatwar.chop.perfect", 0xFFFFD24A);
            play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6f, 0.5f);
        } else if (off <= 9.0f * this.leeway) {
            points = 70;
            this.say("kitchen.kingdomsatwar.chop.good", 0xFFE6E6F0);
        } else if (off <= 14.0f * this.leeway) {
            points = 35;
            this.say("kitchen.kingdomsatwar.chop.close", 0xFFC8B890);
        } else {
            points = 0;
            this.say("kitchen.kingdomsatwar.chop.miss", 0xFF9A8F86);
        }
        this.feedbackX = this.knifeX;
        this.ratings[this.cut] = points;
        this.cuts[this.cut] = Math.round(Mth.clamp(this.knifeX - FOOD_X, 2.0f, KitchenArt.FOOD_W - 2.0f));
        this.cut++;
        this.chopping = 0.0f;
        play(SoundEvents.WOOD_HIT, 1.4f + this.random.nextFloat() * 0.2f, 0.7f);
    }

    private void season() {
        float off = Math.abs(this.salt - this.target);
        if (this.salt >= 1.0f) {
            this.seasonRating = 0;
            this.say("kitchen.kingdomsatwar.season.over", 0xFF9A8F86);
        } else if (off <= 0.045f * this.leeway) {
            this.seasonRating = 100;
            this.say("kitchen.kingdomsatwar.season.perfect", 0xFFFFD24A);
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.7f, 0.4f);
        } else if (off <= 0.09f * this.leeway) {
            this.seasonRating = 70;
            this.say("kitchen.kingdomsatwar.season.good", 0xFFE6E6F0);
        } else if (off <= 0.16f * this.leeway) {
            this.seasonRating = 35;
            this.say(this.salt < this.target ? "kitchen.kingdomsatwar.season.little" : "kitchen.kingdomsatwar.season.much", 0xFFC8B890);
        } else {
            this.seasonRating = 0;
            this.say(this.salt < this.target ? "kitchen.kingdomsatwar.season.bland" : "kitchen.kingdomsatwar.season.over", 0xFF9A8F86);
        }
        this.feedbackX = KitchenArt.STAGE_W / 2.0f;
        this.doneFor = 0.0f;
        this.pressed = false;
    }

    private void say(String key, int color) {
        this.feedback = Component.translatable(key);
        this.feedbackColor = color;
        this.feedbackAge = 0.0f;
    }

    @Override
    boolean finished() {
        return this.doneFor >= 0.6f;
    }

    @Override
    int score() {
        int sum = 0;
        for (int r : this.ratings) {
            sum += Math.max(0, r);
        }
        if (this.quick) {
            return Math.round(sum / (float) this.count);
        }
        return Math.round(0.7f * sum / CUTS + 0.3f * Math.max(0, this.seasonRating));
    }

    @Override
    float progress() {
        if (this.doneFor >= 0.0f) {
            return 1.0f;
        }
        if (this.quick) {
            return this.cut / (float) this.count;
        }
        return this.seasoning ? 0.75f + 0.25f * Mth.clamp(this.salt / Math.max(0.01f, this.target), 0.0f, 1.0f) : 0.75f * this.cut / CUTS;
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.CHOP_STAGE.at(g, x, y);
        // was geschnitten wird: in Stücken, jedes ein wenig von den anderen weg
        int[] sorted = java.util.Arrays.copyOf(this.cuts, this.cut);
        java.util.Arrays.sort(sorted);
        float start = FOOD_X + KitchenArt.FOOD_W / 2.0f - this.food.ax() * StageSprite.D;
        float top = y + FOOD_Y - this.food.ay() * StageSprite.D;
        int from = 0;
        for (int i = 0; i <= sorted.length; i++) {
            int to = i < sorted.length ? Mth.clamp(Math.round((FOOD_X + sorted[i] - start) * 2.0f), 0, this.food.w()) : this.food.w();
            if (to > from) {
                float px = x + start + from * 0.5f + i * 3.0f - sorted.length * 1.5f;
                this.food.part(g, px + 1.5f, top + 3.0f, from, 0, to - from, this.food.h(), 0x50000000);
                this.food.part(g, px, top, from, 0, to - from, this.food.h(), 0xFFFFFFFF);
                if (i < sorted.length) {
                    StageUi.line(g, px + (to - from) * 0.5f - 1.0f, y + FOOD_Y - this.foodH * 0.22f, px + (to - from) * 0.5f, y + FOOD_Y + this.foodH * 0.22f, 0x70FFF0D8);
                }
            }
            from = Math.max(from, to);
        }
        if (this.quick || !this.seasoning && this.doneFor < 0.0f) {
            // die Markierungen, die nächste leuchtet
            for (int i = this.cut; i < this.count; i++) {
                float mx = x + FOOD_X + this.markers[i];
                int color = i == this.cut ? ARGB.color(Math.round(200 + 55 * Mth.sin(this.time * 8.0f)), 255, 226, 120) : 0xA0FFFFFF;
                for (float dy = -this.foodH / 2.0f - 5; dy < this.foodH / 2.0f + 5; dy += 4) {
                    StageUi.line(g, mx - 0.5f, y + FOOD_Y + dy + 0.5f, mx + 1.0f, y + FOOD_Y + dy + 2.5f, 0x60000000);
                    StageUi.line(g, mx - 0.5f, y + FOOD_Y + dy, mx + 0.5f, y + FOOD_Y + dy + 2.0f, color);
                }
            }
            // das Messer gleitet darüber und fällt beim Schnitt herab
            float drop = this.chopping >= 0.0f ? Mth.sin(Mth.clamp(this.chopping / CHOP, 0.0f, 1.0f) * Mth.PI) : 0.0f;
            float ky = y + FOOD_Y + 6.0f + drop * 5.0f;
            float size = 0.86f - drop * 0.08f;
            StageArt.CHOP_KNIFE.at(g, x + this.knifeX + 5.0f * (1.0f - drop), ky + 7.0f * (1.0f - drop), size, 0.0f, 0x48000000);
            StageArt.CHOP_KNIFE.at(g, x + this.knifeX, ky, size, 0.0f, 0xFFFFFFFF);
        } else {
            // der Salzstreuer, geneigt, solange gestreut wird
            float shake = this.pressed ? 0.12f * Mth.sin(this.time * 38.0f) : -0.35f;
            StageArt.CHOP_SHAKER.at(g, x + KitchenArt.STAGE_W / 2.0f + 14.0f, y + 25.0f, 1.0f, shake, 0xFFFFFFFF);
            for (float[] p : this.grains) {
                StageUi.line(g, x + p[0], y + p[1], x + p[0] + 1.0f, y + p[1] + 1.0f, ARGB.color(Math.round(255 * (1.0f - p[4] * 0.5f)), 250, 250, 255));
            }
            this.saltBar(g, x + BAR_X, y + BAR_Y);
        }
        // die Schnitte bisher und das Würzen als Sterne: golden (perfekt), silbern (gut), bronzen (knapp), leer (daneben, noch offen)
        int stars = this.quick ? this.count : CUTS + 1;
        float sum = 0.0f;
        int n = 0;
        for (int i = 0; i < stars; i++) {
            int r = i < CUTS ? this.ratings[i] : this.seasonRating;
            boolean current = i < CUTS ? i == this.cut && !this.seasoning : this.seasoning && this.doneFor < 0.0f;
            StageUi.star(g, x + 142 + (i - (stars - 1) / 2.0f) * 14 + (i == CUTS ? 6 : 0), y + KitchenArt.STAGE_H - 10, r, current, this.time);
            if (r >= 0) {
                sum += r;
                n++;
            }
        }
        StageUi.meter(g, font, x + 268, y + 62, n == 0 ? 1.0f : sum / n / 100.0f);
        // unter dem, was geschnitten wird – über ihm hängt das Messer
        StageUi.rise(g, font, this.feedback, x + Mth.clamp(this.feedbackX, 40, KitchenArt.STAGE_W - 40), y + FOOD_Y + this.foodH / 2 + 12, this.feedbackColor, this.feedbackAge);
    }

    /** Das Rohr des Gewürzes: wie viel schon darauf ist, und die Marke, bis zu der es soll. */
    private void saltBar(GuiGraphicsExtractor g, int x, int y) {
        StageArt.CHOP_GAUGE.at(g, x, y);
        float bottom = y + 45.0f;
        float span = 90.0f;
        float half = 0.045f * this.leeway;
        StageUi.line(g, x - 5.0f, bottom - span * (this.target + half), x + 5.0f, bottom - span * (this.target - half), 0xE0FFD24A);
        StageUi.line(g, x - 4.0f, bottom - span * Mth.clamp(this.salt, 0.0f, 1.0f), x + 4.0f, bottom, 0xF0F8F8FC);
        StageArt.UI_POINTER.at(g, x - 13.0f, bottom - span * this.target, 0.7f, -Mth.HALF_PI, 0xFFFFD860);
        StageArt.UI_POINTER.at(g, x + 13.0f, bottom - span * this.target, 0.7f, Mth.HALF_PI, 0xFFFFD860);
    }
}
