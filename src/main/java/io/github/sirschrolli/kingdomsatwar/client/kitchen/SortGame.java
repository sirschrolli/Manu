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
 * Auslesen (2.0): Über die Rutsche rollt das Obst zur Presse – und mit ihm Laub, Zweige, Steine und faule Äpfel mit Wurm. Was nicht hineingehört, klickt man weg, ehe es in
 * den Korb fällt; das gute Obst lässt man rollen. Am Ende senkt sich die Schraube, und der Saft fließt.
 */
final class SortGame extends CookingGame {
    private static final float Y = 62.0f;
    private static final float BASKET = 212.0f;
    private static final float PRESSING = 1.5f;

    private static final class Thing {
        final StageSprite image;
        final boolean bad;
        final float start;
        float x = -18.0f;
        /** Weggeklickt oder in den Korb gefallen: Zeit seither. */
        float gone = -1.0f;
        boolean picked;
        float spin;

        Thing(StageSprite image, boolean bad, float start) {
            this.image = image;
            this.bad = bad;
            this.start = start;
        }
    }

    private final List<Thing> things = new ArrayList<>();
    private final List<float[]> drops = new ArrayList<>();
    private final int bads;
    private final int juice;
    private int caught;
    private int spoiled;
    private int wasted;
    private float pressing = -1.0f;
    private Component word = Component.empty();
    private int color;
    private float wordAge = 9.0f;
    private float wordX;

    SortGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        String id = dish.id();
        StageSprite[] good;
        if (id.contains("pear")) {
            good = new StageSprite[] {StageArt.JUICE_PRESS_PEAR};
            this.juice = 0xFFE8D878;
        } else if (id.contains("grape") || id.contains("wine")) {
            good = new StageSprite[] {StageArt.JUICE_PRESS_GRAPES};
            this.juice = 0xFF8A3A88;
        } else if (id.contains("berry") || id.contains("strawberry") || id.contains("plum")) {
            good = new StageSprite[] {StageArt.JUICE_PRESS_BERRIES, StageArt.JUICE_PRESS_GRAPES};
            this.juice = 0xFFB02850;
        } else if (id.contains("apple") || id.contains("cider")) {
            good = new StageSprite[] {StageArt.JUICE_PRESS_APPLE};
            this.juice = 0xFFECB84C;
        } else {
            good = new StageSprite[] {StageArt.JUICE_PRESS_APPLE, StageArt.JUICE_PRESS_PEAR, StageArt.JUICE_PRESS_BERRIES};
            this.juice = 0xFFF0A860;
        }
        StageSprite[] bad = {StageArt.JUICE_PRESS_LEAF, StageArt.JUICE_PRESS_TWIG, StageArt.JUICE_PRESS_STONE, StageArt.JUICE_PRESS_ROTTEN};
        int n = this.quick ? 9 : 17;
        float t = 0.2f;
        int count = 0;
        int row = 0;
        for (int i = 0; i < n; i++) {
            // nie mehr als zwei gleiche Sorten hintereinander, und gleich am Anfang etwas Gutes
            boolean is = i > 0 && (row >= 2 || row > -2 && this.random.nextFloat() < 0.42f);
            row = is ? row < 0 ? row - 1 : -1 : row > 0 ? row + 1 : 1;
            count += is ? 1 : 0;
            this.things.add(new Thing(is ? bad[this.random.nextInt(bad.length)] : good[this.random.nextInt(good.length)], is, t));
            t += Mth.lerp(i / (float) n, 0.66f, 0.46f) * (0.85f + this.random.nextFloat() * 0.3f);
        }
        this.bads = count;
    }

    @Override
    CookGame kind() {
        return CookGame.SORT;
    }

    private float pace(Thing thing) {
        return (66.0f + 26.0f * thing.start / 9.0f) / Math.min(1.35f, this.leeway);
    }

    @Override
    protected void step(float dt) {
        this.wordAge += dt;
        for (int i = this.drops.size() - 1; i >= 0; i--) {
            float[] p = this.drops.get(i);
            p[2] += 260.0f * dt;
            p[1] += p[2] * dt;
            if (p[1] > 122.0f) {
                this.drops.remove(i);
            }
        }
        if (this.pressing >= 0.0f) {
            this.pressing += dt;
            if (this.pressing > 0.4f && this.random.nextFloat() < dt * 40.0f) {
                this.drops.add(new float[] {214.0f + this.random.nextFloat() * 44.0f, 100.0f, 10.0f});
            }
            return;
        }
        boolean all = true;
        for (Thing thing : this.things) {
            if (thing.gone >= 0.0f) {
                thing.gone += dt;
                continue;
            }
            all = false;
            if (this.time < thing.start) {
                continue;
            }
            thing.x += this.pace(thing) * dt;
            thing.spin += this.pace(thing) * dt / 17.0f;
            if (this.automatic() && thing.bad && thing.x > 96.0f && this.random.nextInt(1000) < 1000 * dt * 9.0f * this.auto / 100.0f) {
                this.pick(thing);
            } else if (thing.x > BASKET) {
                thing.gone = 0.0f;
                play(SoundEvents.WOOD_HIT, 1.1f + this.random.nextFloat() * 0.3f, 0.35f);
                if (thing.bad) {
                    this.spoiled++;
                    this.say("kitchen.kingdomsatwar.sort.spoiled", 0xFFFF9A78, BASKET + 18.0f);
                    play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8f, 0.4f);
                }
            }
        }
        if (all) {
            this.pressing = 0.0f;
            play(SoundEvents.PISTON_EXTEND, 0.6f, 0.5f);
            play(SoundEvents.HONEY_BLOCK_SLIDE, 0.8f, 0.7f);
        }
    }

    @Override
    void press() {
        super.press();
        if (this.automatic() || this.pressing >= 0.0f) {
            return;
        }
        Thing best = this.under();
        if (best != null) {
            this.pick(best);
        }
    }

    /** Was unter dem Zeiger liegt. */
    private Thing under() {
        Thing best = null;
        float near = 19.0f * 19.0f;
        for (Thing thing : this.things) {
            if (thing.gone >= 0.0f || this.time < thing.start) {
                continue;
            }
            float dx = thing.x - this.mouseX;
            float dy = (Y - this.mouseY) * 0.8f;
            // (Schlechtes geht vor, wenn zwei Dinge sich überlappen)
            float d = (dx * dx + dy * dy) * (thing.bad ? 0.6f : 1.0f);
            if (d < near) {
                near = d;
                best = thing;
            }
        }
        return best;
    }

    private void pick(Thing thing) {
        thing.gone = 0.0f;
        thing.picked = true;
        if (thing.bad) {
            this.caught++;
            this.say("kitchen.kingdomsatwar.sort.caught", 0xFFFFD24A, thing.x);
            play(SoundEvents.ITEM_PICKUP, 0.9f + this.caught * 0.06f, 0.5f);
        } else {
            this.wasted++;
            this.say("kitchen.kingdomsatwar.sort.good", 0xFFC8B890, thing.x);
            play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.4f);
        }
    }

    private void say(String key, int color, float at) {
        this.word = Component.translatable(key);
        this.color = color;
        this.wordAge = 0.0f;
        this.wordX = Mth.clamp(at, 40.0f, 240.0f);
    }

    @Override
    boolean finished() {
        return this.pressing > PRESSING;
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.caught * 100.0f / Math.max(1, this.bads) - this.wasted * 12.0f), 0, 100);
    }

    @Override
    float progress() {
        int gone = 0;
        for (Thing thing : this.things) {
            gone += thing.gone >= 0.0f ? 1 : 0;
        }
        return Mth.clamp(gone / (float) this.things.size(), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.JUICE_PRESS_STAGE.at(g, x, y);
        // die Schraube hängt über dem Korb und senkt sich am Ende
        float down = this.pressing < 0.0f ? 0.0f : StageUi.smooth(0.0f, 0.7f, this.pressing);
        g.enableScissor(x, y, x + KitchenArt.STAGE_W, y + 72);
        StageArt.JUICE_PRESS_SCREW.at(g, x + 237, y + 6 + down * 46.0f, 0.92f, 0.0f, 0xFFFFFFFF);
        g.disableScissor();
        Thing under = this.automatic() || this.pressing >= 0.0f ? null : this.under();
        for (Thing thing : this.things) {
            if (this.time < thing.start) {
                continue;
            }
            if (thing.gone < 0.0f) {
                float hop = Math.abs(Mth.sin(thing.spin * 1.2f)) * 1.6f;
                StageUi.line(g, x + thing.x - 11, y + Y + 13, x + thing.x + 11, y + Y + 15, 0x40000000);
                if (thing == under) {
                    StageArt.CONFECTIONERY_GLOW.at(g, x + thing.x, y + Y, 1.5f, 0.0f, 0xA0FFFFFF);
                }
                boolean round = !thing.bad || thing.image == StageArt.JUICE_PRESS_ROTTEN;
                thing.image.at(g, x + thing.x, y + Y - hop, 0.92f, round ? Mth.sin(thing.spin) * 0.35f : Mth.sin(thing.spin * 0.8f) * 0.16f, 0xFFFFFFFF);
            } else if (thing.gone < 0.5f) {
                float t = thing.gone / 0.5f;
                if (thing.picked) {
                    thing.image.at(g, x + thing.x + t * 26.0f, y + Y - 70.0f * t + 60.0f * t * t, 0.92f, t * 5.0f, StageUi.white(1.0f - t * t));
                } else if (t < 0.6f) {
                    thing.image.at(g, x + BASKET + t * 26.0f, y + Y - 12.0f * Mth.sin(t / 0.6f * Mth.PI) + t * 6.0f, 0.92f - t * 0.5f, t * 2.0f, StageUi.white(1.0f - t));
                }
            }
        }
        for (float[] p : this.drops) {
            StageArt.JUICE_PRESS_DROP.at(g, x + p[0], y + p[1], 1.0f, 0.0f, this.juice);
        }
        if (this.pressing > 0.5f) {
            float w = 30.0f * StageUi.smooth(0.5f, PRESSING, this.pressing);
            for (int i = 0; i < 4; i++) {
                StageUi.line(g, x + 236 - w + i * 1.5f, y + 118 + i, x + 236 + w - i * 1.5f, y + 119 + i, ARGB.opaque(this.juice));
            }
        }
        StageUi.rise(g, font, this.word, x + this.wordX, y + 34, this.color, this.wordAge);
        float judged = this.caught + this.spoiled;
        StageUi.meter(g, font, x + 14, y + 62 + 6, judged == 0 ? Math.max(0.0f, 1.0f - this.wasted * 0.12f) : Mth.clamp(this.caught / judged - this.wasted * 0.12f, 0.0f, 1.0f));
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }
}
