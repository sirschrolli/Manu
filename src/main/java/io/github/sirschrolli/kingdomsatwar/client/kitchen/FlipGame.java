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
 * Wenden (1.0 Beta 9): Die Pfanne steht über den Flammen, darin brutzelt es. Oben wächst die Bräune – blass, golden, verbrannt; im
 * goldenen Feld drückt man, und es fliegt in hohem Bogen herum. Dreimal, jedes Mal ein wenig schneller und enger. Wer zu lange
 * wartet, dem brennt es an.
 */
final class FlipGame extends CookingGame {
    static final int ROUNDS = 3;
    private static final float FLIGHT = 0.6f;
    private static final float PAUSE = 0.35f;
    /** Die Mitte der Pfanne und dessen, was darin liegt. */
    private static final int FOOD_CX = 122;
    private static final int PAN_Y = 102;
    private static final int FOOD_BOTTOM = PAN_Y + 6;
    private static final int BAR_X = 58;
    private static final int BAR_Y = 8;

    private final float[] speeds = new float[ROUNDS];
    private final float[] zones = new float[ROUNDS];
    private final int[] results = {-1, -1, -1};
    private final List<float[]> drops = new ArrayList<>();
    private final List<float[]> smoke = new ArrayList<>();
    private int round;
    private float doneness;
    /** Sekunden seit dem Wenden (Flug und Pause), sonst unter 0. */
    private float flying = -1.0f;
    private float lastDoneness;
    private float sizzleIn;
    private Component feedback = Component.empty();
    private int feedbackColor;
    private float feedbackAge = 9.0f;

    /** Was in der Pfanne liegt: 0 Fladen (Pfannkuchen, Frikadellen), 1 Fischfilet, 2 Schnitzel und Gebratenes. */
    private final int shape;

    /** So oft wird gewendet (in der einfachen Küche zweimal: jede Seite einmal). */
    private final int rounds;

    FlipGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.rounds = this.quick ? 2 : ROUNDS;
        for (int i = 0; i < ROUNDS; i++) {
            this.speeds[i] = (0.30f + this.random.nextFloat() * 0.1f) * (1.0f + 0.15f * i);
            this.zones[i] = 0.56f + this.random.nextFloat() * 0.2f;
        }
        String id = dish.id();
        boolean fish = dish.needs().stream().anyMatch(need -> need.fish() != null) || id.contains("fish") || id.contains("cod") || id.contains("salmon");
        this.shape = id.contains("pancake") || id.endsWith("_cakes") ? 0 : fish ? 1 : 2;
    }

    @Override
    CookGame kind() {
        return CookGame.FLIP;
    }

    float halfWidth() {
        return 0.075f * this.leeway * (1.0f - 0.12f * Math.min(this.round, ROUNDS - 1));
    }

    int round() {
        return this.round;
    }

    float doneness() {
        return this.doneness;
    }

    @Override
    protected void step(float dt) {
        this.feedbackAge += dt;
        tick(this.drops, dt, 0.5f, 220.0f);
        tick(this.smoke, dt, 1.1f, -18.0f);
        if (this.finished()) {
            return;
        }
        if (this.flying >= 0.0f) {
            this.flying += dt;
            if (this.flying >= FLIGHT + PAUSE) {
                this.flying = -1.0f;
                this.round++;
                this.doneness = 0.0f;
                if (this.finished()) {
                    play(SoundEvents.ITEM_PICKUP, 0.8f, 0.6f);
                }
            }
            return;
        }
        this.doneness += this.speeds[this.round] * dt * (1.0f + this.doneness * 0.4f);
        // es brutzelt (und spritzt), je weiter, desto mehr
        if (this.random.nextFloat() < dt * (4.0f + this.doneness * 10.0f)) {
            this.drops.add(new float[] {FOOD_CX + (this.random.nextFloat() - 0.5f) * 60.0f, PAN_Y - 2, (this.random.nextFloat() - 0.5f) * 40.0f,
                    -60.0f - this.random.nextFloat() * 50.0f, 0.0f});
        }
        this.sizzleIn -= dt;
        if (this.sizzleIn <= 0.0f) {
            this.sizzleIn = 0.5f;
            play(SoundEvents.FIRE_EXTINGUISH, 1.8f + this.random.nextFloat() * 0.2f, 0.12f);
        }
        if (this.automatic()) {
            float aim = this.zones[this.round] + this.autoOffset();
            if (this.doneness >= aim) {
                this.doneness = aim;
                this.flip();
                return;
            }
        }
        if (this.doneness >= 1.0f) {
            // angebrannt
            this.doneness = 1.0f;
            this.rate(0, "kitchen.kingdomsatwar.flip.burnt", 0xFF8A7A70);
            for (int i = 0; i < 6; i++) {
                this.smoke.add(new float[] {FOOD_CX - 14 + this.random.nextFloat() * 28.0f, FOOD_BOTTOM - 12, (this.random.nextFloat() - 0.5f) * 10.0f,
                        -12.0f, 0.0f});
            }
            play(SoundEvents.FIRE_EXTINGUISH, 0.7f, 0.5f);
            this.lastDoneness = this.doneness;
            this.flying = 0.0f;
        }
    }

    private float autoOffset() {
        float w = this.halfWidth();
        return this.auto >= 95 ? 0.0f : this.auto >= 70 ? w * 0.75f : this.auto >= 35 ? w * 1.6f : w * 2.6f;
    }

    private static void tick(List<float[]> list, float dt, float life, float gravity) {
        for (int i = list.size() - 1; i >= 0; i--) {
            float[] p = list.get(i);
            p[0] += p[2] * dt;
            p[1] += p[3] * dt;
            p[3] += gravity * dt;
            p[4] += dt / life;
            if (p[4] >= 1.0f) {
                list.remove(i);
            }
        }
    }

    @Override
    void press() {
        super.press();
        if (!this.automatic()) {
            this.flip();
        }
    }

    private void flip() {
        if (this.finished() || this.flying >= 0.0f) {
            return;
        }
        float off = Math.abs(this.doneness - this.zones[this.round]);
        float w = this.halfWidth();
        if (off <= w * 0.5f) {
            this.rate(100, "kitchen.kingdomsatwar.flip.perfect", 0xFFFFD24A);
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f + this.round * 0.1f, 0.4f);
        } else if (off <= w) {
            this.rate(75, "kitchen.kingdomsatwar.flip.good", 0xFFE6E6F0);
        } else if (off <= w * 2.0f) {
            this.rate(35, "kitchen.kingdomsatwar.flip.close", 0xFFC8B890);
        } else {
            this.rate(0, this.doneness < this.zones[this.round] ? "kitchen.kingdomsatwar.flip.raw" : "kitchen.kingdomsatwar.flip.dark", 0xFF9A8F86);
        }
        play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.3f, 0.6f);
        this.lastDoneness = this.doneness;
        this.flying = 0.0f;
    }

    private void rate(int points, String key, int color) {
        this.results[this.round] = points;
        this.feedback = Component.translatable(key);
        this.feedbackColor = color;
        this.feedbackAge = 0.0f;
    }

    @Override
    boolean finished() {
        return this.round >= this.rounds;
    }

    @Override
    int score() {
        int sum = 0;
        for (int r : this.results) {
            sum += Math.max(0, r);
        }
        return Math.round(sum / (float) this.rounds);
    }

    @Override
    float progress() {
        return Mth.clamp((this.round + Mth.clamp(this.doneness, 0.0f, 1.0f) * 0.9f) / this.rounds, 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.FLIP_STAGE.at(g, x, y);
        // die Flammen unter der Pfanne
        int frame = (int) (this.time * 12.0f);
        for (int i = 0; i < 4; i++) {
            flame((frame + i) % 4).draw(g, x + FOOD_CX - 36 + i * 24, y + 126, 0.44f, 0.26f + 0.05f * Mth.sin(this.time * 9.0f + i * 1.7f), 0.0f, 0xF0FFFFFF);
        }
        // der hintere Teil der Pfanne, darin das Essen, davor der vordere Rand – im Flug fliegt es vor allem anderen
        boolean airborne = this.flying >= 0.0f && this.flying < FLIGHT;
        float kick = airborne ? Mth.sin(Mth.clamp(this.flying / 0.22f, 0.0f, 1.0f) * Mth.PI) * 4.0f : 0.0f;
        StageArt.FLIP_PAN_BACK.at(g, x + FOOD_CX, y + PAN_Y - kick);
        if (!airborne) {
            this.food(g, x, y);
        }
        StageArt.FLIP_PAN_FRONT.at(g, x + FOOD_CX, y + PAN_Y - kick);
        if (airborne) {
            this.food(g, x, y);
        }
        for (float[] d : this.drops) {
            StageUi.line(g, x + d[0], y + d[1], x + d[0] + 1.0f, y + d[1] + 1.0f, ARGB.color(Math.round(230 * (1.0f - d[4])), 255, 236, 170));
        }
        for (float[] s : this.smoke) {
            StageArt.UI_PUFF.at(g, x + s[0], y + s[1], 0.5f + s[4] * 0.6f, 0.0f, ARGB.color(Math.round(200 * (1.0f - s[4])), 110, 102, 98));
        }
        this.bar(g, x + BAR_X, y + BAR_Y);
        // die Runden als Sterne unter der Leiste: golden (perfekt), silbern (gut), bronzen (knapp), leer (daneben, noch offen)
        for (int i = 0; i < this.rounds; i++) {
            StageUi.star(g, x + 142 + (i - (this.rounds - 1) / 2.0f) * 14, y + BAR_Y + 27, this.results[i], i == this.round && !this.finished(), this.time);
        }
        int sum = 0;
        int n = 0;
        for (int r : this.results) {
            if (r >= 0) {
                sum += r;
                n++;
            }
        }
        StageUi.meter(g, font, x + 262, y + 64, n == 0 ? 1.0f : sum / n / 100.0f);
        StageUi.rise(g, font, this.feedback, x + FOOD_CX, y + FOOD_BOTTOM - 34, this.feedbackColor, this.feedbackAge);
    }

    private static StageSprite flame(int i) {
        return switch (i) {
            case 0 -> StageArt.HEAT_FLAME_0;
            case 1 -> StageArt.HEAT_FLAME_1;
            case 2 -> StageArt.HEAT_FLAME_2;
            default -> StageArt.HEAT_FLAME_3;
        };
    }

    private StageSprite look(int state) {
        return switch (this.shape * 3 + state) {
            case 0 -> StageArt.FLIP_PANCAKE_RAW;
            case 1 -> StageArt.FLIP_PANCAKE_DONE;
            case 2 -> StageArt.FLIP_PANCAKE_BURNT;
            case 3 -> StageArt.FLIP_FILLET_RAW;
            case 4 -> StageArt.FLIP_FILLET_DONE;
            case 5 -> StageArt.FLIP_FILLET_BURNT;
            case 6 -> StageArt.FLIP_CUTLET_RAW;
            case 7 -> StageArt.FLIP_CUTLET_DONE;
            default -> StageArt.FLIP_CUTLET_BURNT;
        };
    }

    /** Was in der Pfanne liegt, je nach Bräune: roh – golden – verbrannt (überblendet); im Flug hoch und herum. */
    private void food(GuiGraphicsExtractor g, int x, int y) {
        float lift = 0.0f;
        float spin = 0.0f;
        if (this.flying >= 0.0f && this.flying < FLIGHT) {
            float t = this.flying / FLIGHT;
            lift = 4.0f * t * (1.0f - t) * 58.0f;
            spin = t * Mth.TWO_PI;
        }
        float shown = Mth.clamp(this.flying >= 0.0f ? this.lastDoneness : this.doneness, 0.0f, 1.0f);
        float zone = this.zones[Math.min(this.round, ROUNDS - 1)];
        float golden = Mth.clamp(shown / zone, 0.0f, 1.0f);
        float burnt = Mth.clamp((shown - zone) / (1.0f - zone), 0.0f, 1.0f);
        float cx = x + FOOD_CX;
        float cy = y + FOOD_BOTTOM - 6.0f - lift;
        this.look(0).at(g, cx, cy, 1.0f, spin, 0xFFFFFFFF);
        this.look(1).at(g, cx, cy, 1.0f, spin, StageUi.white(golden));
        this.look(2).at(g, cx, cy, 1.0f, spin, StageUi.white(burnt));
    }

    /** Die Bräune: blass – golden – verbrannt, das goldene Feld und wo es gerade steht. */
    private void bar(GuiGraphicsExtractor g, int x, int y) {
        StageArt.FLIP_BAR.at(g, x, y);
        float inner = StageArt.FLIP_BAR.width() - 9.0f;
        float left = x + 4.5f;
        float top = y + 4.5f;
        float bottom = y + StageArt.FLIP_BAR.height() - 4.5f;
        if (this.finished()) {
            return;
        }
        float zone = this.zones[this.round];
        float w = this.halfWidth();
        float pulse = 0.75f + 0.25f * Mth.sin(this.time * 6.0f);
        StageUi.line(g, left + (zone - w) * inner, top, left + (zone + w) * inner, bottom, ARGB.color(Math.round(130 * pulse), 255, 224, 110));
        StageUi.line(g, left + (zone - w * 0.5f) * inner, top, left + (zone + w * 0.5f) * inner, bottom, ARGB.color(Math.round(215 * pulse), 255, 242, 160));
        float shown = this.flying >= 0.0f ? this.lastDoneness : this.doneness;
        float mx = left + Mth.clamp(shown, 0.0f, 1.0f) * inner;
        StageUi.line(g, mx - 1.0f, y + 1, mx + 1.0f, y + StageArt.FLIP_BAR.height() - 1, 0xFF20140C);
        StageUi.line(g, mx - 0.5f, y + 1, mx + 0.5f, y + StageArt.FLIP_BAR.height() - 1, 0xFFFFFFFF);
        StageArt.UI_POINTER.at(g, mx, y + 1, 0.7f, 0.0f, 0xFFFFFFFF);
    }
}
