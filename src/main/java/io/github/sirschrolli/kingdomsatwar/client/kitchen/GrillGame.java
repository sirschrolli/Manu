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
 * Grillen (2.0): Fünf Stücke liegen auf dem Rost, und jedes gart nach seiner eigenen Uhr – wo gerade eine Stichflamme hochschlägt, viel schneller. Der Kreis darum zeigt,
 * wie weit es ist: Im goldenen Feld fasst man es mit der Zange – erst zum Wenden, dann herunter vom Feuer.
 */
final class GrillGame extends CookingGame {
    private static final float[][] SPOTS = {{46, 46}, {122, 42}, {198, 46}, {84, 102}, {160, 102}};
    private static final float ZONE = 0.84f;
    private static final float TURN = 0.32f;

    private static final class Piece {
        final float x;
        final float y;
        final float rate;
        float done;
        /** Was von der ersten Seite zu sehen ist, sobald sie oben liegt. */
        float top;
        int side;
        /** Sekunden seit dem Zufassen (Wenden oder Wegnehmen), sonst unter 0. */
        float moving = -1.0f;
        boolean gone;
        float flare;
        final int[] hits = {-1, -1};
        Component word = Component.empty();
        int color;
        float wordAge = 9.0f;

        Piece(float x, float y, float rate, float done) {
            this.x = x;
            this.y = y;
            this.rate = rate;
            this.done = done;
        }
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final List<float[]> smoke = new ArrayList<>();
    private final StageSprite raw;
    private final StageSprite golden;
    private final StageSprite burnt;
    private float flareIn = 1.4f;
    private float sizzleIn;
    private float after = -1.0f;
    private float grip;

    GrillGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        int count = this.quick ? 3 : SPOTS.length;
        for (int i = 0; i < count; i++) {
            float[] spot = this.quick ? new float[] {62.0f + i * 80.0f, i == 1 ? 64.0f : 84.0f} : SPOTS[i];
            this.pieces.add(new Piece(spot[0], spot[1], (this.quick ? 0.36f : 0.23f) + this.random.nextFloat() * 0.09f, this.random.nextFloat() * 0.22f));
        }
        String id = dish.id();
        boolean fish = dish.needs().stream().anyMatch(need -> need.fish() != null) || id.contains("fish") || id.contains("cod") || id.contains("salmon");
        if (id.contains("skewer")) {
            this.raw = StageArt.GRILL_SKEWER_RAW;
            this.golden = StageArt.GRILL_SKEWER_DONE;
            this.burnt = StageArt.GRILL_SKEWER_BURNT;
        } else if (fish) {
            this.raw = StageArt.GRILL_FISH_RAW;
            this.golden = StageArt.GRILL_FISH_DONE;
            this.burnt = StageArt.GRILL_FISH_BURNT;
        } else if (id.contains("sausage") || id.contains("wurst")) {
            this.raw = StageArt.GRILL_SAUSAGE_RAW;
            this.golden = StageArt.GRILL_SAUSAGE_DONE;
            this.burnt = StageArt.GRILL_SAUSAGE_BURNT;
        } else if (id.contains("rib")) {
            this.raw = StageArt.GRILL_RIBS_RAW;
            this.golden = StageArt.GRILL_RIBS_DONE;
            this.burnt = StageArt.GRILL_RIBS_BURNT;
        } else {
            this.raw = StageArt.GRILL_STEAK_RAW;
            this.golden = StageArt.GRILL_STEAK_DONE;
            this.burnt = StageArt.GRILL_STEAK_BURNT;
        }
    }

    @Override
    CookGame kind() {
        return CookGame.GRILL;
    }

    private float half() {
        return 0.095f * this.leeway;
    }

    @Override
    protected void step(float dt) {
        this.grip = Math.max(0.0f, this.grip - dt * 5.0f);
        for (int i = this.smoke.size() - 1; i >= 0; i--) {
            float[] s = this.smoke.get(i);
            s[1] -= dt * 16.0f;
            s[2] += dt / 1.3f;
            if (s[2] >= 1.0f) {
                this.smoke.remove(i);
            }
        }
        boolean left = false;
        for (Piece piece : this.pieces) {
            piece.wordAge += dt;
            piece.flare = Math.max(0.0f, piece.flare - dt);
            if (piece.moving >= 0.0f) {
                piece.moving += dt;
                if (piece.moving >= TURN) {
                    piece.moving = -1.0f;
                    if (piece.side >= 2) {
                        piece.gone = true;
                    }
                }
            } else if (!piece.gone) {
                piece.done += piece.rate * dt * (piece.flare > 0.0f ? 2.3f : 1.0f);
                if (this.random.nextFloat() < dt * (0.6f + piece.done * 1.6f + (piece.done > 1.0f ? 5.0f : 0.0f))) {
                    this.smoke.add(new float[] {piece.x + (this.random.nextFloat() - 0.5f) * 34.0f, piece.y - 6.0f, 0.0f, piece.done > 1.0f ? 1.0f : 0.0f});
                }
                if (piece.done >= 1.2f) {
                    piece.done = 1.2f;
                    this.take(piece, 0, "kitchen.kingdomsatwar.flip.burnt", 0xFF9A8F86);
                    play(SoundEvents.FIRE_EXTINGUISH, 0.7f, 0.5f);
                } else if (this.automatic() && piece.done >= ZONE + (this.auto >= 95 ? 0.0f : this.auto >= 70 ? 0.13f : 0.24f)) {
                    this.touch(piece);
                }
            }
            left |= !piece.gone;
        }
        if (!left) {
            this.after = Math.max(0.0f, this.after) + dt;
            return;
        }
        this.flareIn -= dt;
        if (this.flareIn <= 0.0f) {
            this.flareIn = 1.1f + this.random.nextFloat() * 1.1f;
            Piece piece = this.pieces.get(this.random.nextInt(this.pieces.size()));
            if (!piece.gone) {
                piece.flare = 1.0f;
                play(SoundEvents.FIRECHARGE_USE, 1.5f, 0.25f);
            }
        }
        this.sizzleIn -= dt;
        if (this.sizzleIn <= 0.0f) {
            this.sizzleIn = 0.45f;
            play(SoundEvents.FIRE_EXTINGUISH, 1.8f + this.random.nextFloat() * 0.2f, 0.10f);
        }
    }

    @Override
    void press() {
        super.press();
        if (this.automatic()) {
            return;
        }
        this.grip = 1.0f;
        Piece best = null;
        float near = 34.0f;
        for (Piece piece : this.pieces) {
            float d = Mth.sqrt((piece.x - this.mouseX) * (piece.x - this.mouseX) + (piece.y - this.mouseY) * (piece.y - this.mouseY));
            if (!piece.gone && piece.moving < 0.0f && d < near) {
                near = d;
                best = piece;
            }
        }
        if (best == null) {
            return;
        }
        if (best.done < 0.36f) {
            // noch ganz roh: Das war ein Versehen, es bleibt liegen
            best.word = Component.translatable("kitchen.kingdomsatwar.flip.raw");
            best.color = 0xFFC8B8A8;
            best.wordAge = 0.0f;
            return;
        }
        this.touch(best);
    }

    private void touch(Piece piece) {
        float off = Math.abs(piece.done - ZONE);
        float half = this.half();
        if (off <= half * 0.6f) {
            this.take(piece, 100, "kitchen.kingdomsatwar.flip.perfect", 0xFFFFD24A);
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.4f + piece.side * 0.2f, 0.4f);
        } else if (off <= half) {
            this.take(piece, 85, "kitchen.kingdomsatwar.flip.good", 0xFFE6E6F0);
        } else {
            int points = Math.round(70.0f * Mth.clamp(1.0f - (off - half) / (0.32f * this.leeway), 0.0f, 1.0f));
            this.take(piece, points, piece.done < ZONE ? "kitchen.kingdomsatwar.flip.raw" : "kitchen.kingdomsatwar.flip.dark", 0xFFC8B890);
        }
    }

    private void take(Piece piece, int points, String word, int color) {
        piece.hits[Math.min(1, piece.side)] = points;
        piece.word = Component.translatable(word);
        piece.color = color;
        piece.wordAge = 0.0f;
        piece.moving = 0.0f;
        piece.top = piece.done;
        piece.done = 0.0f;
        piece.side++;
        play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.3f, 0.5f);
    }

    @Override
    boolean finished() {
        return this.after > 0.35f;
    }

    @Override
    int score() {
        int sum = 0;
        for (Piece piece : this.pieces) {
            sum += Math.max(0, piece.hits[0]) + Math.max(0, piece.hits[1]);
        }
        return Math.round(sum / (this.pieces.size() * 2.0f));
    }

    @Override
    float progress() {
        float sum = 0.0f;
        for (Piece piece : this.pieces) {
            sum += piece.gone ? 2.0f : Math.min(1, piece.side) + Mth.clamp(piece.done, 0.0f, 1.0f) * 0.9f;
        }
        return Mth.clamp(sum / (this.pieces.size() * 2.0f), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.GRILL_STAGE.at(g, x, y);
        int frame = (int) (this.time * 11.0f) % 3;
        for (Piece piece : this.pieces) {
            if (piece.flare > 0.0f && !piece.gone) {
                float size = 0.75f + 0.25f * Mth.sin(this.time * 17.0f);
                flare(frame).draw(g, x + piece.x - 13, y + piece.y + 16, 0.85f, size * Math.min(1.0f, piece.flare * 4.0f), 0.0f, 0xE0FFFFFF);
            }
        }
        for (Piece piece : this.pieces) {
            if (!piece.gone) {
                this.piece(g, x, y, piece);
            }
        }
        for (Piece piece : this.pieces) {
            if (piece.flare > 0.0f && !piece.gone) {
                float size = 0.7f + 0.25f * Mth.sin(this.time * 15.0f + 1.0f);
                flare((frame + 1) % 3).draw(g, x + piece.x + 14, y + piece.y + 22, 0.7f, size * Math.min(1.0f, piece.flare * 4.0f), 0.0f, 0xC0FFFFFF);
            }
        }
        for (float[] s : this.smoke) {
            int grey = s[3] > 0.0f ? 0x605850 : 0xFFFFFF;
            (s[0] % 2.0f < 1.0f ? StageArt.GRILL_SMOKE_0 : StageArt.GRILL_SMOKE_1).at(g, x + s[0], y + s[1], 0.6f + s[2] * 0.7f, 0.0f,
                    Math.round(120 * (1.0f - s[2])) << 24 | grey);
        }
        for (Piece piece : this.pieces) {
            if (!piece.gone && piece.moving < 0.0f) {
                StageUi.ring(g, x + piece.x, y + piece.y, 0.62f, piece.done, ZONE, this.half());
            }
            StageUi.rise(g, font, piece.word, x + piece.x, y + piece.y - 18, piece.color, piece.wordAge);
        }
        float sum = 0.0f;
        int n = 0;
        for (Piece piece : this.pieces) {
            for (int hit : piece.hits) {
                if (hit >= 0) {
                    sum += hit;
                    n++;
                }
            }
        }
        StageUi.meter(g, font, x + 266, y + 62, n == 0 ? 1.0f : sum / n / 100.0f);
        if (!this.automatic() && this.mouseX > -4 && this.mouseY > -4 && this.mouseX < KitchenArt.STAGE_W + 4 && this.mouseY < KitchenArt.STAGE_H + 4) {
            StageArt.GRILL_TONGS.draw(g, x + this.mouseX, y + this.mouseY, 0.55f, 0.55f - this.grip * 0.1f, 0.0f, 0xFFFFFFFF);
        }
    }

    private static StageSprite flare(int i) {
        return i == 0 ? StageArt.GRILL_FLARE_0 : i == 1 ? StageArt.GRILL_FLARE_1 : StageArt.GRILL_FLARE_2;
    }

    /** Ein Stück: Oben liegt erst die rohe Seite, nach dem Wenden die gegrillte; beim Zufassen springt es hoch und herum. */
    private void piece(GuiGraphicsExtractor g, int x, int y, Piece piece) {
        float lift = 0.0f;
        float squash = 1.0f;
        float alpha = 1.0f;
        float px = piece.x;
        boolean before = false;
        if (piece.moving >= 0.0f) {
            float t = piece.moving / TURN;
            lift = Mth.sin(t * Mth.PI) * 16.0f;
            if (piece.side >= 2) {
                lift = t * 46.0f;
                px += t * 20.0f;
                alpha = 1.0f - t * t;
            } else {
                squash = Math.max(0.12f, Math.abs(Mth.cos(t * Mth.PI)));
                before = t < 0.5f;
            }
        }
        float shown = piece.side == 0 || before ? piece.done * 0.35f : piece.top;
        if (piece.moving < 0.0f || piece.side >= 2) {
            StageUi.line(g, x + px - 22, y + piece.y + 13, x + px + 22, y + piece.y + 16, 0x38000000);
        }
        float cy = y + piece.y - lift;
        this.raw.draw(g, x + px, cy, 1.0f, squash, 0.0f, StageUi.white(alpha));
        this.golden.draw(g, x + px, cy, 1.0f, squash, 0.0f, StageUi.white(alpha * StageUi.smooth(0.25f, 0.85f, shown)));
        this.burnt.draw(g, x + px, cy, 1.0f, squash, 0.0f, StageUi.white(alpha * StageUi.smooth(0.98f, 1.2f, shown)));
    }
}
