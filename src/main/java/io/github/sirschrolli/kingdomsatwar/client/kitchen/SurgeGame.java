package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Den Kessel hüten (2.0): Im großen Kessel wallt es auf – hier, dann dort. Wo eine Blase wächst, muss das Paddel hin, ehe sie platzt und überkocht. Es wird immer
 * lebhafter. Wer in der Welt mitrührt, hilft: Jeder Schlag eines Freundes glättet die größte Blase ({@link #help}).
 */
final class SurgeGame extends CookingGame {
    private static final float DURATION = 10.0f;
    private static final float CX = 142.0f;
    private static final float CY = 74.0f;
    /** So weit reicht die Suppe (Halbmesser der Ellipse). */
    private static final float RX = 82.0f;
    private static final float RY = 54.0f;

    private static final class Bubble {
        final float u;
        final float v;
        final float life;
        float age;

        Bubble(float u, float v, float life) {
            this.u = u;
            this.v = v;
            this.life = life;
        }

        float size() {
            return this.age / this.life;
        }
    }

    private final List<Bubble> bubbles = new ArrayList<>();
    /** Zerplatztes: Ort, Alter, übergekocht? */
    private final List<float[]> pops = new ArrayList<>();
    private final List<float[]> steam = new ArrayList<>();
    private final List<ItemStack> floating = new ArrayList<>();
    private final int count;
    private int spawned;
    private int judged;
    private float points;
    private float nextIn = 0.6f;
    private float paddleX = CX;
    private float paddleY = CY;
    private float swirl;
    private float swirlSpeed;
    private float foam;
    private Component helper = Component.empty();
    private float helperAge = 9.0f;
    private float helperX;
    private float helperY;

    private float length() {
        return this.quick ? DURATION * 0.55f : DURATION;
    }

    SurgeGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.count = this.quick ? 7 : 15;
        this.mouseX = CX;
        this.mouseY = CY;
        for (Dish.Need need : dish.needs()) {
            List<Item> examples = need.examples();
            if (!examples.isEmpty() && this.floating.size() < 5 && !examples.get(0).equals(net.minecraft.world.item.Items.BOWL)) {
                this.floating.add(new ItemStack(examples.get(0)));
            }
        }
    }

    @Override
    CookGame kind() {
        return CookGame.SURGE;
    }

    /** Ein Freund rührt mit: Die größte Blase ist gebändigt. */
    void help(Component name) {
        this.helper = name;
        this.helperAge = 0.0f;
        Bubble big = null;
        for (Bubble bubble : this.bubbles) {
            if (big == null || bubble.size() > big.size()) {
                big = bubble;
            }
        }
        this.helperX = big == null ? CX + 40.0f : CX + big.u * RX;
        this.helperY = big == null ? CY - 10.0f : CY + big.v * RY;
        if (big != null) {
            this.bubbles.remove(big);
            this.settle(big, 100);
        }
    }

    private void settle(Bubble bubble, int worth) {
        this.points += worth;
        this.judged++;
        this.pops.add(new float[] {CX + bubble.u * RX, CY + bubble.v * RY, 0.0f, worth > 0 ? 0.0f : 1.0f});
        if (worth > 0) {
            play(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.7f + this.random.nextFloat() * 0.4f, 0.6f);
        } else {
            this.foam = 1.0f;
            play(SoundEvents.LAVA_EXTINGUISH, 1.3f, 0.4f);
        }
    }

    @Override
    protected void step(float dt) {
        this.helperAge += dt;
        this.foam = Math.max(0.0f, this.foam - dt * 1.6f);
        age(this.pops, dt, 0.45f);
        age(this.steam, dt, 1.6f);
        if (this.finished()) {
            return;
        }
        // wo es als Nächstes wallt: immer schneller hintereinander
        this.nextIn -= dt;
        float t = this.progress();
        if (this.nextIn <= 0.0f && this.spawned < this.count) {
            this.nextIn = (this.length() - 2.4f) / this.count * Mth.lerp(t, 1.25f, 0.7f);
            this.spawned++;
            float w = this.random.nextFloat() * Mth.TWO_PI;
            float r = 0.24f + this.random.nextFloat() * 0.52f;
            this.bubbles.add(new Bubble(Mth.cos(w) * r, Mth.sin(w) * r, Mth.lerp(t, 2.1f, 1.45f) * this.leeway));
        }
        // das Paddel folgt der Maus (oder spielt selbst)
        float tx = this.mouseX;
        float ty = this.mouseY;
        if (this.automatic()) {
            Bubble big = null;
            for (Bubble bubble : this.bubbles) {
                if ((big == null || bubble.size() > big.size()) && bubble.size() > 0.25f + (100 - this.auto) / 100.0f) {
                    big = bubble;
                }
            }
            tx = big == null ? CX + Mth.cos(this.time * 2.0f) * 34.0f : CX + big.u * RX;
            ty = big == null ? CY + Mth.sin(this.time * 2.0f) * 20.0f : CY + big.v * RY;
        }
        float nx = (tx - CX) / RX;
        float ny = (ty - CY) / RY;
        float len = Mth.sqrt(nx * nx + ny * ny);
        if (len > 0.86f) {
            tx = CX + nx / len * 0.86f * RX;
            ty = CY + ny / len * 0.86f * RY;
        }
        float follow = Math.min(1.0f, dt * (this.automatic() ? 9.0f : 16.0f));
        float ox = this.paddleX - CX;
        float oy = (this.paddleY - CY) * RX / RY;
        this.paddleX += (tx - this.paddleX) * follow;
        this.paddleY += (ty - this.paddleY) * follow;
        float px = this.paddleX - CX;
        float py = (this.paddleY - CY) * RX / RY;
        float turn = (float) Math.atan2(ox * py - oy * px, ox * px + oy * py);
        float reach = Mth.clamp(Mth.sqrt(px * px + py * py) / RX, 0.0f, 1.0f);
        this.swirlSpeed = this.swirlSpeed * (float) Math.pow(0.35, dt) + (dt > 0 ? turn / dt : 0.0f) * reach * 0.6f * Math.min(1.0f, dt * 6.0f);
        this.swirl += (this.swirlSpeed + 0.15f) * dt;
        for (int i = this.bubbles.size() - 1; i >= 0; i--) {
            Bubble bubble = this.bubbles.get(i);
            bubble.age += dt;
            float dx = (this.paddleX - CX) / RX - bubble.u;
            float dy = (this.paddleY - CY) / RY - bubble.v;
            if (bubble.size() > 0.12f && dx * dx + dy * dy < 0.055f * this.leeway) {
                this.bubbles.remove(i);
                this.settle(bubble, bubble.size() < 0.8f ? 100 : 65);
            } else if (bubble.size() >= 1.0f) {
                this.bubbles.remove(i);
                this.settle(bubble, 0);
            }
        }
        if (this.random.nextFloat() < dt * 5.0f) {
            float w = this.random.nextFloat() * Mth.TWO_PI;
            this.steam.add(new float[] {CX + Mth.cos(w) * RX * 0.7f, CY + Mth.sin(w) * RY * 0.7f, 0.0f, this.random.nextFloat()});
        }
        if (this.finished()) {
            play(SoundEvents.BREWING_STAND_BREW, 1.0f, 0.6f);
        }
    }

    private static void age(List<float[]> list, float dt, float life) {
        for (int i = list.size() - 1; i >= 0; i--) {
            float[] p = list.get(i);
            p[2] += dt / life;
            if (p[2] >= 1.0f) {
                list.remove(i);
            }
        }
    }

    @Override
    boolean finished() {
        return this.time >= this.length() || this.judged >= this.count && this.spawned >= this.count && this.time > this.length() - 1.5f;
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.points / this.count), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.CAULDRON_STAGE.at(g, x, y);
        // das Feuer leckt links und rechts am Kessel hoch
        int frame = (int) (this.time * 10.0f);
        for (int i = 0; i < 4; i++) {
            float fx = i < 2 ? 34.0f + i * 22.0f : 206.0f + i * 14.0f + (i - 2) * 8.0f;
            flame((frame + i) % 3).draw(g, x + fx, y + 151, 0.9f, 0.8f + 0.15f * Mth.sin(this.time * 9.0f + i * 1.7f), 0.0f, 0xD0FFFFFF);
        }
        int soup = KitchenArt.soup(this.dish);
        StageArt.CAULDRON_SOUP.at(g, x + CX, y + CY, ARGB.opaque(soup));
        // Strudel: die Kreise der Suppe, in die Ellipse gelegt
        g.pose().pushMatrix();
        g.pose().translate(x + CX, y + CY);
        g.pose().scale(1.0f, RY / RX);
        g.pose().rotate(this.swirl);
        StageArt.STIR_SWIRL.at(g, 0, 0, 1.5f, 0.0f, 0xB0FFFFFF);
        g.pose().popMatrix();
        // was darin schwimmt
        for (int i = 0; i < this.floating.size(); i++) {
            float w = this.swirl * (0.7f + i * 0.06f) + i * Mth.TWO_PI / this.floating.size();
            float r = 0.36f + 0.22f * (i % 2);
            g.pose().pushMatrix();
            g.pose().translate(x + CX + Mth.cos(w) * r * RX, y + CY + Mth.sin(w) * r * RY + Mth.sin(this.time * 2.4f + i) * 1.2f);
            g.pose().rotate(Mth.sin(this.time * 0.9f + i * 2.0f) * 0.3f);
            g.pose().scale(1.15f, 1.0f);
            g.item(this.floating.get(i), -8, -8);
            g.pose().popMatrix();
        }
        for (Bubble bubble : this.bubbles) {
            float s = bubble.size();
            StageSprite image = s < 0.35f ? StageArt.CAULDRON_BUBBLE_0 : s < 0.7f ? StageArt.CAULDRON_BUBBLE_1 : StageArt.CAULDRON_BUBBLE_2;
            float wobble = 1.0f + (s > 0.7f ? 0.10f : 0.04f) * Mth.sin(this.time * (s > 0.7f ? 26.0f : 9.0f));
            float grow = 0.85f + 0.5f * s;
            int tint = ARGB.srgbLerp(0.45f, 0xFFFFFFFF, ARGB.opaque(soup));
            image.draw(g, x + CX + bubble.u * RX, y + CY + bubble.v * RY, grow * wobble, grow * (2.0f - wobble), 0.0f, s > 0.75f ? ARGB.srgbLerp((s - 0.75f) * 2.4f, tint, 0xFFFF9A70) : tint);
        }
        for (float[] p : this.pops) {
            StageArt.CAULDRON_POP.at(g, x + p[0], y + p[1], 0.7f + p[2] * 0.7f, 0.0f, StageUi.white(1.0f - p[2]));
        }
        if (this.foam > 0.0f) {
            for (int i = 0; i < 7; i++) {
                float w = 0.35f + i * 0.41f;
                StageArt.UI_PUFF.at(g, x + CX + Mth.cos(w) * RX * 1.03f, y + CY + Mth.sin(w) * RY * 1.05f, 0.9f, i, StageUi.white(this.foam * 0.75f));
            }
        }
        if (this.helperAge < 0.8f) {
            float t = this.helperAge / 0.8f;
            StageArt.CAULDRON_PADDLE.draw(g, x + this.helperX, y + this.helperY + 6 - Mth.sin(t * Mth.PI) * 10.0f, -0.85f, 0.85f, 0.0f, StageUi.white(Math.min(1.0f, (1.0f - t) * 3.0f)));
        }
        StageArt.CAULDRON_PADDLE.at(g, x + this.paddleX, y + this.paddleY + 6);
        StageArt.CAULDRON_RIM.at(g, x + CX, y + CY);
        for (float[] s : this.steam) {
            (s[3] < 0.5f ? StageArt.CAULDRON_STEAM_0 : StageArt.CAULDRON_STEAM_1).at(g, x + s[0], y + s[1] - s[2] * 34.0f, 0.7f + s[2] * 0.8f, 0.0f, StageUi.white(0.45f * (1.0f - s[2])));
        }
        if (this.helperAge < 1.6f) {
            g.centeredText(font, Component.translatable("kitchen.kingdomsatwar.surge.help", this.helper), x + 142, y + 8,
                    ARGB.color(Math.round(255 * Mth.clamp((1.6f - this.helperAge) * 2.0f, 0.0f, 1.0f)), 0xFFE8B4));
        }
        StageUi.meter(g, font, x + 270, y + 62, this.judged == 0 ? 1.0f : this.points / this.judged / 100.0f);
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }

    private static StageSprite flame(int i) {
        return i == 0 ? StageArt.CAULDRON_FLAME_0 : i == 1 ? StageArt.CAULDRON_FLAME_1 : StageArt.CAULDRON_FLAME_2;
    }
}
