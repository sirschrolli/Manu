package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.FishGroup;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Filetieren (2.0): Auf der Steinplatte liegt der Fisch, darauf eine gestrichelte Linie. Am leuchtenden Anfang setzt man das Messer an und zieht es mit gehaltener Taste
 * die Linie entlang – hinter den Kiemen, den Rücken und den Bauch. Je näher an der Linie, desto schöner das Filet.
 */
final class FilletGame extends CookingGame {
    private static final float DURATION = 13.0f;
    private static final float CX = 142.0f;
    private static final float CY = 78.0f;
    /** Punkte der Bühne je Einheit des gemalten Fischs. */
    private static final float UNIT = 12.5f;
    private static final int STEPS = 60;

    private final float[][][] lines;
    private final int[] hits;
    private final List<List<float[]>> cuts = new ArrayList<>();
    private final int tint;
    private int line;
    private float at;
    private float error;
    private float weight;
    private float knifeX = CX - 60.0f;
    private float knifeY = 24.0f;
    private boolean cutting;
    private float soundIn;
    private float between;
    private float after = -1.0f;
    private Component word = Component.empty();
    private int color;
    private float wordAge = 9.0f;

    private float length() {
        return this.quick ? 7.0f : DURATION;
    }

    FilletGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        float a = (this.random.nextFloat() - 0.5f) * 0.8f;
        float b = (this.random.nextFloat() - 0.5f) * 1.0f;
        float[][][] all = {
                bezier(-2.7f, -1.75f, -5.0f - a, 0.1f, -2.9f, 1.75f),
                bezier(-2.6f, -1.0f, 2.4f + b, -2.7f, 6.6f, -0.25f),
                bezier(6.4f, 0.4f, 2.4f - b, 2.7f, -2.5f, 1.05f)};
        this.lines = this.quick ? new float[][][] {all[1]} : all;
        this.hits = new int[this.lines.length];
        for (int i = 0; i < this.hits.length; i++) {
            this.hits[i] = -1;
            this.cuts.add(new ArrayList<>());
        }
        int c = 0xFFD8E4EC;
        for (Dish.Need need : dish.needs()) {
            if (need.fish() != null) {
                c = tint(need.fish());
                break;
            }
        }
        this.tint = c;
        this.mouseX = this.knifeX;
        this.mouseY = this.knifeY;
    }

    private static int tint(FishGroup group) {
        return switch (group) {
            case FRESHWATER -> 0xFFD6DCA8;
            case SHELLFISH -> 0xFFF0B8A0;
            case DEEP, ABYSS -> 0xFFA890D8;
            case CAVE -> 0xFFE8DCC8;
            case LAVA -> 0xFFFF9A60;
            case END -> 0xFFD8B8F0;
            case SHADOW -> 0xFF9A98D0;
            case FAE -> 0xFFF8B8DC;
            case PRIMAL -> 0xFF98DCD0;
            case LEGENDARY -> 0xFFFFD878;
            default -> 0xFFC4DCEC;
        };
    }

    private static float[][] bezier(float x0, float y0, float x1, float y1, float x2, float y2) {
        float[][] out = new float[STEPS + 1][];
        for (int i = 0; i <= STEPS; i++) {
            float t = i / (float) STEPS;
            float u = 1.0f - t;
            out[i] = new float[] {CX + (u * u * x0 + 2 * u * t * x1 + t * t * x2) * UNIT, CY + (u * u * y0 + 2 * u * t * y1 + t * t * y2) * UNIT};
        }
        return out;
    }

    @Override
    CookGame kind() {
        return CookGame.FILLET;
    }

    private float[] point(float t) {
        float[][] curve = this.lines[Math.min(this.line, this.lines.length - 1)];
        float s = Mth.clamp(t, 0.0f, 1.0f) * STEPS;
        int i = Math.min(STEPS - 1, (int) s);
        return new float[] {Mth.lerp(s - i, curve[i][0], curve[i + 1][0]), Mth.lerp(s - i, curve[i][1], curve[i + 1][1])};
    }

    @Override
    protected void step(float dt) {
        this.wordAge += dt;
        if (this.after >= 0.0f) {
            this.after += dt;
            return;
        }
        if (this.between > 0.0f) {
            this.between -= dt;
            return;
        }
        float tx = this.mouseX;
        float ty = this.mouseY;
        boolean down = this.pressed;
        if (this.automatic()) {
            float[] p = this.point(this.at + 0.03f);
            float miss = (100 - this.auto) * 0.13f;
            tx = p[0];
            ty = p[1] + miss * Mth.sin(this.at * 14.0f);
            down = true;
        }
        float follow = Math.min(1.0f, dt * 22.0f);
        float mx = (tx - this.knifeX) * follow;
        float my = (ty - this.knifeY) * follow;
        float most = (this.cutting ? 230.0f : 700.0f) * dt;
        float move = Mth.sqrt(mx * mx + my * my);
        if (move > most) {
            mx *= most / move;
            my *= most / move;
        }
        this.knifeX += mx;
        this.knifeY += my;
        float[] start = this.point(this.at);
        float gap = Mth.sqrt((this.knifeX - start[0]) * (this.knifeX - start[0]) + (this.knifeY - start[1]) * (this.knifeY - start[1]));
        if (!down) {
            this.cutting = false;
        } else if (!this.cutting && gap < (this.at == 0.0f ? 15.0f : 20.0f)) {
            this.cutting = true;
            play(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.7f, 0.25f);
        }
        if (this.cutting) {
            // der nächste Punkt der Linie, ein Stück voraus
            float best = this.at;
            float near = 1.0e6f;
            for (float t = this.at; t <= Math.min(1.0f, this.at + 0.16f) + 1.0e-4f; t += 0.01f) {
                float[] p = this.point(t);
                float d = (p[0] - this.knifeX) * (p[0] - this.knifeX) + (p[1] - this.knifeY) * (p[1] - this.knifeY);
                if (d < near) {
                    near = d;
                    best = t;
                }
            }
            float d = Mth.sqrt(near);
            float gain = best - this.at;
            if (gain > 0.0f) {
                this.error += d * gain;
                this.weight += gain;
                this.at = best;
                List<float[]> cut = this.cuts.get(this.line);
                if (cut.isEmpty() || Math.abs(cut.get(cut.size() - 1)[0] - this.knifeX) + Math.abs(cut.get(cut.size() - 1)[1] - this.knifeY) > 1.6f) {
                    cut.add(new float[] {this.knifeX, this.knifeY});
                }
                this.soundIn -= gain;
                if (this.soundIn <= 0.0f) {
                    this.soundIn = 0.14f;
                    play(SoundEvents.SHEEP_SHEAR, 1.5f + this.random.nextFloat() * 0.3f, 0.25f);
                }
            }
            if (this.at >= 0.975f) {
                this.endLine();
                return;
            }
        }
        if (this.time >= this.length()) {
            this.endLine();
            for (int i = this.line; i < this.hits.length; i++) {
                this.hits[i] = 0;
            }
            this.line = this.lines.length;
            this.after = 0.0f;
        }
    }

    private void endLine() {
        if (this.line >= this.lines.length) {
            return;
        }
        float mean = this.weight > 0.0f ? this.error / this.weight : 99.0f;
        float free = 2.4f * this.leeway;
        float worth = mean <= free ? 1.0f : Mth.clamp(1.0f - (mean - free) / (11.0f * this.leeway), 0.0f, 1.0f);
        int points = Math.round(100.0f * worth * Mth.clamp(this.at / 0.97f, 0.0f, 1.0f));
        this.hits[this.line] = points;
        this.word = Component.translatable("kitchen.kingdomsatwar.word." + (points >= 90 ? "perfect" : points >= 60 ? "good" : points > 0 ? "close" : "miss"));
        this.color = points >= 90 ? 0xFFFFD24A : points >= 60 ? 0xFFE6E6F0 : points > 0 ? 0xFFC8B890 : 0xFF9A8F86;
        this.wordAge = 0.0f;
        if (points >= 90) {
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.3f + this.line * 0.15f, 0.4f);
        }
        this.line++;
        this.at = 0.0f;
        this.error = 0.0f;
        this.weight = 0.0f;
        this.cutting = false;
        this.between = 0.35f;
        if (this.line >= this.lines.length) {
            this.after = 0.0f;
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.6f;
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
        return Mth.clamp((this.line + this.at) / this.lines.length, 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.FISH_TABLE_STAGE.at(g, x, y);
        StageArt.FISH_TABLE_FISH.at(g, x + CX + 2, y + CY + 4, 0x60000000);
        StageArt.FISH_TABLE_FISH.at(g, x + CX, y + CY, this.tint);
        StageArt.FISH_TABLE_EYE.at(g, x + CX, y + CY);
        for (List<float[]> cut : this.cuts) {
            for (int i = 0; i + 1 < cut.size(); i++) {
                float[] a = cut.get(i);
                float[] b = cut.get(i + 1);
                for (int k = 0; k < 3; k++) {
                    StageArt.FISH_TABLE_CUT.at(g, x + Mth.lerp(k / 3.0f, a[0], b[0]), y + Mth.lerp(k / 3.0f, a[1], b[1]), 0.62f, 0.0f, 0xFFFFFFFF);
                }
            }
        }
        if (this.line < this.lines.length && this.after < 0.0f) {
            for (float t = this.at + 0.02f; t <= 1.0f; t += 0.055f) {
                float[] p = this.point(t);
                float blink = 0.75f + 0.25f * Mth.sin(this.time * 5.0f - t * 12.0f);
                StageArt.FISH_TABLE_DOT.at(g, x + p[0] + 0.5f, y + p[1] + 0.8f, 0.9f, 0.0f, 0x70000000);
                StageArt.FISH_TABLE_DOT.at(g, x + p[0], y + p[1], 0.85f, 0.0f, StageUi.white(blink));
            }
            float[] p = this.point(this.at);
            if (!this.cutting) {
                StageArt.CONFECTIONERY_GLOW.at(g, x + p[0], y + p[1], 1.0f + 0.15f * Mth.sin(this.time * 7.0f), 0.0f, 0xFFFFFFFF);
            }
        }
        StageArt.FISH_TABLE_KNIFE.at(g, x + this.knifeX + (this.cutting ? 0 : 1), y + this.knifeY - (this.cutting ? 0 : 3), 0.7f, 0.0f, 0xFFFFFFFF);
        StageUi.rise(g, font, this.word, x + CX, y + 34, this.color, this.wordAge);
        float sum = 0.0f;
        int n = 0;
        for (int i = 0; i < this.hits.length; i++) {
            if (this.hits[i] >= 0) {
                sum += this.hits[i];
                n++;
            }
            StageUi.star(g, x + 142 + (i - (this.hits.length - 1) / 2.0f) * 15, y + 9, this.hits[i], i == this.line, this.time);
        }
        StageUi.meter(g, font, x + 272, y + 62, n == 0 ? 1.0f : sum / n / 100.0f);
        StageUi.time(g, x + 142, y + 145, 1.0f - this.time / this.length());
    }
}
