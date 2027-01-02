package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenParts;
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
 * Den Spieß drehen (2.0): Der Braten hängt über dem Feuer, und nur was unten ist, gart. Gehalten dreht sich der Spieß, losgelassen bleibt er stehen. Das Rad links zeigt den
 * Braten im Querschnitt: Blasse Seiten soll man über dem Feuer verweilen lassen, dunkle schnell vorbeidrehen – bis alles ringsum goldbraun ist.
 */
final class TurnGame extends CookingGame {
    private static final float DURATION = 10.0f;
    private static final int FIELDS = 16;
    private static final int DIAL_X = 36;
    private static final int DIAL_Y = 58;

    private final float[] done = new float[FIELDS];
    private final List<float[]> drops = new ArrayList<>();
    /** Der Braten: erst roh, dann (wenn er rundum Farbe hat) gebraten. */
    private final ItemStack raw;
    private final ItemStack roast;
    private final float phase;
    /** Wie weit der Spieß gedreht ist (Grad) und wie schnell er sich dreht (Grad je Sekunde). */
    private float angle;
    private float speed;
    private float creakIn;
    private float after = -1.0f;

    private float length() {
        return this.quick ? DURATION * 0.55f : DURATION;
    }

    TurnGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.phase = this.random.nextFloat() * 6.28f;
        this.roast = KitchenParts.roast(dish);
        this.raw = KitchenParts.raw(dish);
        float a = this.random.nextFloat() * 6.28f;
        float b = this.random.nextFloat() * 6.28f;
        for (int i = 0; i < FIELDS; i++) {
            float w = i * Mth.TWO_PI / FIELDS;
            float wave = 0.5f + 0.3f * Mth.sin(w + a) + 0.2f * Mth.sin(2.0f * w + b);
            this.done[i] = this.quick ? 0.36f + 0.3f * wave : 0.02f + 0.5f * wave;
        }
    }

    @Override
    CookGame kind() {
        return CookGame.TURN;
    }

    /** So hoch lodert das Feuer gerade (0,55 bis 1,45). */
    private float fire() {
        return wave(this.time, this.phase, 0.55f, 1.45f);
    }

    /** Wo das Feld {@code i} gerade steht (Grad, 0 oben, 180 unten über dem Feuer). */
    private float where(int i) {
        return Mth.wrapDegrees(i * 360.0f / FIELDS + this.angle);
    }

    private float worth(float d) {
        float lo = 0.72f - 0.10f * (this.leeway - 1.0f);
        float hi = 1.02f + 0.10f * (this.leeway - 1.0f);
        return d < lo ? Mth.clamp(1.0f - (lo - d) / 0.40f, 0.0f, 1.0f) : d > hi ? Mth.clamp(1.0f - (d - hi) / 0.34f, 0.0f, 1.0f) : 1.0f;
    }

    @Override
    protected void step(float dt) {
        for (int i = this.drops.size() - 1; i >= 0; i--) {
            float[] p = this.drops.get(i);
            p[2] += 180.0f * dt;
            p[1] += p[2] * dt;
            if (p[1] > 122.0f) {
                this.drops.remove(i);
            }
        }
        if (this.time >= this.length()) {
            if (this.after < 0.0f) {
                this.after = 0.0f;
                play(SoundEvents.FURNACE_FIRE_CRACKLE, 1.0f, 0.8f);
            }
            this.after += dt;
            return;
        }
        boolean turn = this.pressed;
        if (this.automatic()) {
            // unten noch blass: warten; sonst weiter
            float below = 0.0f;
            for (int i = 0; i < FIELDS; i++) {
                if (Math.abs(this.where(i)) > 150.0f) {
                    below = Math.max(below, this.done[i]);
                }
            }
            turn = below > 0.30f + 0.55f * this.progress() + (100 - this.auto) * 0.004f || this.auto < 60;
        }
        this.speed += ((turn ? 190.0f : 0.0f) - this.speed) * Math.min(1.0f, dt * 9.0f);
        this.angle += this.speed * dt;
        float heat = (this.quick ? 0.24f : 0.255f) * this.fire();
        for (int i = 0; i < FIELDS; i++) {
            float off = 180.0f - Math.abs(this.where(i));
            if (off < 62.0f) {
                this.done[i] = Math.min(1.5f, this.done[i] + heat * Mth.cos(off * 1.3f * Mth.DEG_TO_RAD) * dt);
            }
        }
        this.creakIn -= Math.abs(this.speed) * dt / 170.0f;
        if (this.creakIn <= 0.0f) {
            this.creakIn = 1.0f;
            play(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 0.7f + this.random.nextFloat() * 0.1f, 0.35f);
        }
        if (this.random.nextFloat() < dt * 3.5f) {
            this.drops.add(new float[] {112.0f + this.random.nextFloat() * 60.0f, 78.0f, 0.0f});
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.4f;
    }

    private float quality() {
        float sum = 0.0f;
        for (float d : this.done) {
            sum += this.worth(d);
        }
        return sum / FIELDS;
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.quality() * 100.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    /** Die Farbe einer Seite: rosa – golden – braun – schwarz. */
    static int color(float d) {
        if (d < 0.45f) {
            return ARGB.srgbLerp(d / 0.45f, 0xFFF0A8A0, 0xFFF2CE96);
        }
        if (d < 0.86f) {
            return ARGB.srgbLerp((d - 0.45f) / 0.41f, 0xFFF2CE96, 0xFFE09A34);
        }
        return d < 1.04f ? ARGB.srgbLerp((d - 0.86f) / 0.18f, 0xFFE09A34, 0xFFB0621E) : ARGB.srgbLerp(Math.min(1.0f, (d - 1.04f) / 0.3f), 0xFFB0621E, 0xFF2A1A14);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.SPIT_STAGE.at(g, x, y);
        float fire = this.fire();
        int frame = (int) (this.time * 11.0f);
        for (int i = 0; i < 4; i++) {
            flame((frame + i) % 4).draw(g, x + 100 + i * 28, y + 126, 0.62f, (0.42f + 0.38f * fire) * (0.9f + 0.1f * Mth.sin(this.time * 9.0f + i * 1.6f)), 0.0f, 0xE8FFFFFF);
        }
        for (float[] p : this.drops) {
            StageUi.line(g, x + p[0], y + p[1], x + p[0] + 1.0f, y + p[1] + 2.0f, 0xD0F8D890);
        }
        // der Braten in 3D am Spieß (Mitte zwischen den Gabeln)
        float cooked = 0.0f;
        for (float d : this.done) {
            cooked += d / FIELDS;
        }
        DishView.spit(g, cooked < 0.55f ? this.raw : this.roast, x + 52, y + 4, x + 232, y + 104, 88.0f, this.angle);
        flame(frame % 4).draw(g, x + 142, y + 134, 0.7f, 0.36f + 0.26f * fire, 0.0f, 0xA8FFFFFF);
        StageArt.SPIT_CRANK.at(g, x + 234, y + 54, 0.9f, this.angle * Mth.DEG_TO_RAD, 0xFFFFFFFF);
        // das Rad: der Querschnitt, unten brennt es
        flame((frame + 2) % 4).draw(g, x + DIAL_X, y + DIAL_Y + 47, 0.24f, 0.13f + 0.1f * fire, 0.0f, 0xFFFFFFFF);
        for (int i = 0; i < FIELDS; i++) {
            StageArt.SPIT_WEDGE.at(g, x + DIAL_X, y + DIAL_Y, 1.0f, this.where(i) * Mth.DEG_TO_RAD, color(this.done[i]));
        }
        StageArt.SPIT_DIAL.at(g, x + DIAL_X, y + DIAL_Y);
        StageUi.meter(g, font, x + 268, y + 60, this.quality());
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
        if (this.after >= 0.0f) {
            StageUi.plate(g, font, Component.translatable("kitchen.kingdomsatwar.turn.done"), x + 142, y + 8, 0xFFFFD870, 1.0f);
        }
    }

    private static StageSprite flame(int i) {
        return switch (i) {
            case 0 -> StageArt.SPIT_FLAME_0;
            case 1 -> StageArt.SPIT_FLAME_1;
            case 2 -> StageArt.SPIT_FLAME_2;
            default -> StageArt.SPIT_FLAME_3;
        };
    }
}
