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
 * Kräuter zupfen (2.0): Sechs Bünde hängen an der Stange, unten steht auf dem Zettel, was der Reihe nach in den Kessel soll. Schnell den richtigen Bund anklicken – jeder
 * Fehlgriff kostet, und wenn die Zeit um ist, zieht der Trank ohne den Rest.
 */
final class HerbsGame extends CookingGame {
    private static final int BUNDLES = 6;
    private static final float POT_X = 142.0f;
    private static final float POT_Y = 68.0f;

    private final int[] order;
    private final int[] place = new int[BUNDLES];
    private final float limit;
    private final float[] shake = new float[BUNDLES];
    private final float[] pull = new float[BUNDLES];
    private final List<float[]> flying = new ArrayList<>();
    private final List<float[]> steam = new ArrayList<>();
    private int done;
    private int wrong;
    private float locked;
    private float after = -1.0f;
    private Component word = Component.empty();
    private int color;
    private float wordAge = 9.0f;
    private float wordX;

    HerbsGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int n = this.quick ? 5 : 9;
        this.order = new int[n];
        int last = -1;
        for (int i = 0; i < n; i++) {
            int next = this.random.nextInt(BUNDLES);
            while (next == last) {
                next = this.random.nextInt(BUNDLES);
            }
            this.order[i] = next;
            last = next;
        }
        for (int i = 0; i < BUNDLES; i++) {
            this.place[i] = i;
        }
        for (int i = BUNDLES - 1; i > 0; i--) {
            int k = this.random.nextInt(i + 1);
            int swap = this.place[i];
            this.place[i] = this.place[k];
            this.place[k] = swap;
        }
        this.limit = n * 1.12f * leeway + 0.8f;
    }

    @Override
    CookGame kind() {
        return CookGame.HERBS;
    }

    private static StageSprite bundle(int herb) {
        return switch (herb) {
            case 0 -> StageArt.HERB_TABLE_MINT;
            case 1 -> StageArt.HERB_TABLE_LAVENDER;
            case 2 -> StageArt.HERB_TABLE_SAGE;
            case 3 -> StageArt.HERB_TABLE_CHAMOMILE;
            case 4 -> StageArt.HERB_TABLE_ROSEMARY;
            default -> StageArt.HERB_TABLE_ROSEHIP;
        };
    }

    private static StageSprite sprig(int herb) {
        return switch (herb) {
            case 0 -> StageArt.HERB_TABLE_MINT_SPRIG;
            case 1 -> StageArt.HERB_TABLE_LAVENDER_SPRIG;
            case 2 -> StageArt.HERB_TABLE_SAGE_SPRIG;
            case 3 -> StageArt.HERB_TABLE_CHAMOMILE_SPRIG;
            case 4 -> StageArt.HERB_TABLE_ROSEMARY_SPRIG;
            default -> StageArt.HERB_TABLE_ROSEHIP_SPRIG;
        };
    }

    private static float at(int slot) {
        return 27.0f + slot * 46.0f;
    }

    @Override
    protected void step(float dt) {
        this.wordAge += dt;
        this.locked = Math.max(0.0f, this.locked - dt);
        for (int i = 0; i < BUNDLES; i++) {
            this.shake[i] = Math.max(0.0f, this.shake[i] - dt);
            this.pull[i] = Math.max(0.0f, this.pull[i] - dt * 4.0f);
        }
        for (int i = this.flying.size() - 1; i >= 0; i--) {
            float[] p = this.flying.get(i);
            p[2] += dt / 0.38f;
            if (p[2] >= 1.0f) {
                this.flying.remove(i);
                play(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.9f + this.random.nextFloat() * 0.3f, 0.5f);
                for (int k = 0; k < 3; k++) {
                    this.steam.add(new float[] {POT_X + (this.random.nextFloat() - 0.5f) * 36.0f, POT_Y - 2.0f, 0.0f});
                }
            }
        }
        if (this.random.nextFloat() < dt * 4.0f) {
            this.steam.add(new float[] {POT_X + (this.random.nextFloat() - 0.5f) * 40.0f, POT_Y - 2.0f, 0.0f});
        }
        for (int i = this.steam.size() - 1; i >= 0; i--) {
            float[] p = this.steam.get(i);
            p[2] += dt / 1.5f;
            if (p[2] >= 1.0f) {
                this.steam.remove(i);
            }
        }
        if (this.after >= 0.0f) {
            this.after += dt;
            return;
        }
        if (this.automatic() && this.time > (this.done + 1) * 0.62f + this.wrong * 0.3f && this.locked <= 0.0f) {
            for (int slot = 0; slot < BUNDLES; slot++) {
                if (this.place[slot] == this.order[this.done]) {
                    boolean slip = this.random.nextInt(100) >= this.auto && this.wrong < 4;
                    this.grab(slip ? (slot + 1) % BUNDLES : slot);
                    break;
                }
            }
        }
        if (this.after < 0.0f && this.time >= this.limit) {
            this.after = 0.0f;
        }
    }

    @Override
    void press() {
        super.press();
        if (this.automatic() || this.after >= 0.0f || this.locked > 0.0f) {
            return;
        }
        int slot = this.under();
        if (slot >= 0) {
            this.grab(slot);
        }
    }

    private int under() {
        if (this.mouseY < -4.0f || this.mouseY > 82.0f) {
            return -1;
        }
        int slot = Math.round((this.mouseX - at(0)) / 46.0f);
        return slot >= 0 && slot < BUNDLES && Math.abs(this.mouseX - at(slot)) < 23.0f ? slot : -1;
    }

    private void grab(int slot) {
        int herb = this.place[slot];
        this.wordX = at(slot);
        if (herb != this.order[this.done]) {
            this.wrong++;
            this.shake[slot] = 0.4f;
            this.locked = 0.35f;
            this.word = Component.translatable("kitchen.kingdomsatwar.herbs.wrong");
            this.color = 0xFFFF9A78;
            this.wordAge = 0.0f;
            play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.5f);
            return;
        }
        this.pull[slot] = 1.0f;
        this.flying.add(new float[] {at(slot), 52.0f, 0.0f, herb});
        this.done++;
        play(SoundEvents.GRASS_BREAK, 1.3f + this.random.nextFloat() * 0.2f, 0.6f);
        play(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7f + this.done * 0.08f, 0.35f);
        if (this.done >= this.order.length) {
            this.after = 0.0f;
        }
    }

    @Override
    boolean finished() {
        return this.after > 0.7f;
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.done * 100.0f / this.order.length - this.wrong * 9.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.done / (float) this.order.length, 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.HERB_TABLE_STAGE.at(g, x, y);
        for (float[] p : this.steam) {
            StageArt.UI_PUFF.at(g, x + p[0], y + p[1] - p[2] * 26.0f, 0.4f + p[2] * 0.7f, 0.0f, StageUi.white(0.4f * (1.0f - p[2])));
        }
        int hover = this.automatic() || this.after >= 0.0f ? -1 : this.under();
        for (int slot = 0; slot < BUNDLES; slot++) {
            float sway = 0.03f * Mth.sin(this.time * 1.6f + slot * 1.3f) + (this.shake[slot] > 0.0f ? 0.14f * Mth.sin(this.shake[slot] * 45.0f) : 0.0f);
            float stretch = 1.0f + 0.10f * Mth.sin(this.pull[slot] * Mth.PI);
            float lift = slot == hover ? 1.07f : 1.0f;
            bundle(this.place[slot]).draw(g, x + at(slot) + 2, y + 6, lift, lift * stretch, sway, 0x50000000);
            bundle(this.place[slot]).draw(g, x + at(slot), y + 4, lift, lift * stretch, sway, this.shake[slot] > 0.0f ? 0xFFFFB0A0 : 0xFFFFFFFF);
        }
        for (float[] p : this.flying) {
            float t = p[2];
            float fx = Mth.lerp(t, p[0], POT_X);
            float fy = Mth.lerp(t, p[1], POT_Y) - 30.0f * Mth.sin(t * Mth.PI);
            sprig((int) p[3]).at(g, x + fx, y + fy, 0.55f, t * 5.0f, StageUi.white(Math.min(1.0f, (1.0f - t) * 5.0f)));
        }
        // der Zettel: was als Nächstes hineinkommt
        int n = this.order.length;
        float w = 20.0f;
        float left = 142.0f - n * w / 2.0f;
        StageUi.line(g, x + left - 6, y + 121, x + left + n * w + 6, y + 141, 0xFF6A4A28);
        StageUi.line(g, x + left - 5, y + 122, x + left + n * w + 5, y + 140, 0xFFF0E0B8);
        StageUi.line(g, x + left - 5, y + 137, x + left + n * w + 5, y + 140, 0x30805020);
        for (int i = 0; i < n; i++) {
            float cx = x + left + (i + 0.5f) * w;
            boolean now = i == this.done && this.after < 0.0f;
            if (now) {
                float pulse = 0.6f + 0.4f * Mth.sin(this.time * 7.0f);
                StageUi.line(g, cx - 10, y + 120, cx + 10, y + 142, ARGB.color(Math.round(120 + 100 * pulse), 0xE0A030));
                StageUi.line(g, cx - 9, y + 121, cx + 9, y + 141, 0xFFFFF4D8);
            }
            sprig(this.order[i]).at(g, cx, y + 131, now ? 0.5f : 0.42f, 0.0f, i < this.done ? 0x40FFFFFF : 0xFFFFFFFF);
            if (i < this.done) {
                CookbookArt.mark(g, CookbookArt.Mark.CHECK, Math.round(cx) - 4, y + 127);
            }
        }
        StageUi.rise(g, font, this.word, x + this.wordX, y + 74, this.color, this.wordAge);
        StageUi.meter(g, font, x + 272, y + 62, Mth.clamp(1.0f - this.wrong * 0.09f, 0.0f, 1.0f));
        StageUi.time(g, x + 142, y + 146.5f, 1.0f - this.time / this.limit);
    }
}
