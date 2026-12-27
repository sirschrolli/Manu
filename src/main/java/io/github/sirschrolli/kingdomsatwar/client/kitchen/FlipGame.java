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
    private static final int PAN_X = 62;
    private static final int PAN_Y = 96;
    /** Die Mitte dessen, was in der Pfanne liegt, und wo es aufliegt (der Rand verdeckt seinen Fuß). */
    private static final int FOOD_CX = PAN_X + 60;
    private static final int FOOD_BOTTOM = PAN_Y + 5;
    private static final int BAR_X = 60;
    private static final int BAR_Y = 12;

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
        KitchenArt.stove(g, x, y, 0, KitchenArt.FLIP_STAGE_V, KitchenArt.STAGE_W, KitchenArt.STAGE_H);
        // die Flammen unter der Pfanne
        int frame = (int) (this.time * 12.0f) % 4;
        for (int i = 0; i < 4; i++) {
            KitchenArt.stove(g, x + 88 + i * 22, y + PAN_Y + 18, KitchenArt.FLAME_U + ((frame + i) % 4) * KitchenArt.FLAME_W, KitchenArt.FLAME_V,
                    KitchenArt.FLAME_W, KitchenArt.FLAME_H);
        }
        // was in der Pfanne liegt (der Pfannenrand verdeckt seinen Fuß) – im Flug vor allem anderen
        boolean airborne = this.flying >= 0.0f && this.flying < FLIGHT;
        if (!airborne) {
            this.food(g, x, y);
        }
        KitchenArt.stove(g, x + PAN_X, y + PAN_Y - 8, KitchenArt.PAN_U, KitchenArt.PAN_V, KitchenArt.PAN_W, KitchenArt.PAN_H);
        if (airborne) {
            this.food(g, x, y);
        }
        for (float[] d : this.drops) {
            int dx = x + Math.round(d[0]);
            int dy = y + Math.round(d[1]);
            g.fill(dx, dy, dx + 1, dy + 1, ARGB.color(Math.round(230 * (1.0f - d[4])), 255, 236, 170));
        }
        for (float[] s : this.smoke) {
            int f = Math.min(1, (int) (s[4] * 2.0f));
            KitchenArt.stove(g, x + Math.round(s[0]) - 8, y + Math.round(s[1]) - 8, KitchenArt.SMOKE_U + f * 16, KitchenArt.FLAME_V, 16, 16,
                    ARGB.color(Math.round(200 * (1.0f - s[4])), 255, 255, 255));
        }
        this.bar(g, x + BAR_X, y + BAR_Y);
        // die Runden als Sterne unter der Leiste: golden (perfekt), silbern (gut), bronzen (knapp), leer (daneben, noch offen)
        for (int i = 0; i < this.rounds; i++) {
            ChopGame.star(g, x + BAR_X + KitchenArt.BAR_W / 2 - 16 + i * 12, y + BAR_Y + KitchenArt.BAR_H + 3, this.results[i],
                    i == this.round && !this.finished(), this.time);
        }
        if (this.feedbackAge < 0.9f) {
            int alpha = Math.round(255 * Mth.clamp(1.0f - this.feedbackAge / 0.9f, 0.0f, 1.0f));
            g.centeredText(font, this.feedback, x + FOOD_CX, y + FOOD_BOTTOM - 40 - Math.round(this.feedbackAge * 12.0f), ARGB.color(alpha, this.feedbackColor));
        }
    }

    /** Was in der Pfanne liegt, je nach Bräune: roh – golden – verbrannt (überblendet); im Flug hoch und herum. */
    private void food(GuiGraphicsExtractor g, int x, int y) {
        float lift = 0.0f;
        float spin = 0.0f;
        if (this.flying >= 0.0f && this.flying < FLIGHT) {
            float t = this.flying / FLIGHT;
            lift = 4.0f * t * (1.0f - t) * 56.0f;
            spin = t * Mth.TWO_PI;
        }
        float shown = Mth.clamp(this.flying >= 0.0f ? this.lastDoneness : this.doneness, 0.0f, 1.0f);
        float zone = this.zones[Math.min(this.round, ROUNDS - 1)];
        float golden = Mth.clamp(shown / zone, 0.0f, 1.0f);
        float burnt = Mth.clamp((shown - zone) / (1.0f - zone), 0.0f, 1.0f);
        int v = KitchenArt.PAN_FOOD_V + this.shape * KitchenArt.PAN_FOOD_STEP;
        int w = KitchenArt.PAN_FOOD_W;
        int h = KitchenArt.PAN_FOOD_H;
        g.pose().pushMatrix();
        g.pose().translate(x + FOOD_CX, y + FOOD_BOTTOM - h / 2.0f - lift);
        g.pose().rotate(spin);
        KitchenArt.stove(g, -w / 2, -h / 2, 0, v, w, h);
        if (golden > 0.0f) {
            KitchenArt.stove(g, -w / 2, -h / 2, w, v, w, h, ARGB.color(Math.round(255 * golden), 255, 255, 255));
        }
        if (burnt > 0.0f) {
            KitchenArt.stove(g, -w / 2, -h / 2, 2 * w, v, w, h, ARGB.color(Math.round(255 * burnt), 255, 255, 255));
        }
        g.pose().popMatrix();
    }

    /** Die Bräune: blass – golden – verbrannt, das goldene Feld und wo es gerade steht. */
    private void bar(GuiGraphicsExtractor g, int x, int y) {
        KitchenArt.stove(g, x, y, KitchenArt.BAR_U, KitchenArt.BAR_V, KitchenArt.BAR_W, KitchenArt.BAR_H);
        int inner = KitchenArt.BAR_W - 4;
        int left = x + 2;
        int top = y + 3;
        int bottom = y + KitchenArt.BAR_H - 3;
        if (this.finished()) {
            return;
        }
        float zone = this.zones[this.round];
        float w = this.halfWidth();
        int g0 = left + Math.round((zone - w) * inner);
        int g1 = left + Math.round((zone + w) * inner);
        int p0 = left + Math.round((zone - w * 0.5f) * inner);
        int p1 = left + Math.round((zone + w * 0.5f) * inner);
        float pulse = 0.75f + 0.25f * Mth.sin(this.time * 6.0f);
        g.fill(g0, top, g1, bottom, ARGB.color(Math.round(120 * pulse), 255, 214, 96));
        g.fill(p0, top, p1, bottom, ARGB.color(Math.round(200 * pulse), 255, 236, 140));
        float shown = this.flying >= 0.0f ? this.lastDoneness : this.doneness;
        int mx = left + Math.round(Mth.clamp(shown, 0.0f, 1.0f) * inner);
        g.fill(mx - 1, y, mx + 1, y + KitchenArt.BAR_H, 0xFFFFFFFF);
        g.fill(mx - 2, y - 2, mx + 2, y, 0xFFFFFFFF);
    }
}
