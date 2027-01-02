package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Rühren (1.0 Beta 9): Man schaut von oben in den Topf. Ein leuchtender Punkt zieht seine Bahn durch die Suppe – mal schneller, mal
 * langsamer, mal kehrt er um –, und der Löffel (er folgt der Maus) soll ihm folgen. Solange er nah dran ist, zählt es voll, etwas
 * weiter weg halb. Die Suppe dreht sich mit dem Löffel, es blubbert und dampft; acht Sekunden lang.
 */
final class StirGame extends CookingGame {
    static final float DURATION = 8.0f;
    private static final float CX = 142.0f;
    private static final float CY = 76.0f;
    private static final float POT_RADIUS = 40.0f;

    private final float phase;
    private final float phase2;
    private final List<Float> turns = new ArrayList<>();
    private final List<float[]> bubbles = new ArrayList<>();
    private final List<float[]> steam = new ArrayList<>();
    private float angle;
    private float direction = 1.0f;
    private float lastTurn = -1.0f;
    private float spoonX = CX + 26.0f;
    private float spoonY = CY;
    private float lastSpoonAngle;
    private float swirl;
    private float swirlSpeed;
    private float credit;
    private float onTarget;
    private float popIn;

    /** So lange wird gerührt (Sekunden; in der einfachen Küche halb so lang). */
    private float length() {
        return this.quick ? DURATION * 0.5f : DURATION;
    }

    StirGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        this.phase = this.random.nextFloat() * 6.28f;
        this.phase2 = this.random.nextFloat() * 6.28f;
        this.angle = this.random.nextFloat() * 6.28f;
        float t = 1.6f + this.random.nextFloat() * 1.2f;
        while (t < DURATION) {
            this.turns.add(t);
            t += 1.8f + this.random.nextFloat() * 1.6f;
        }
        float r = this.radius();
        this.spoonX = CX + Mth.cos(this.angle) * r;
        this.spoonY = CY + Mth.sin(this.angle) * r;
        this.mouseX = this.spoonX;
        this.mouseY = this.spoonY;
        this.lastSpoonAngle = (float) Math.atan2(this.spoonY - CY, this.spoonX - CX);
    }

    @Override
    CookGame kind() {
        return CookGame.STIR;
    }

    private float radius() {
        return wave(this.time, this.phase2, 16.0f, 32.0f);
    }

    private float tolerance() {
        return 11.0f * this.leeway;
    }

    float markerX() {
        return CX + Mth.cos(this.angle) * this.radius();
    }

    float markerY() {
        return CY + Mth.sin(this.angle) * this.radius();
    }

    @Override
    protected void step(float dt) {
        if (this.finished()) {
            return;
        }
        // der Punkt: wechselnd schnell, ab und zu kehrt er um (und holt kurz Schwung)
        while (!this.turns.isEmpty() && this.time >= this.turns.get(0)) {
            this.turns.remove(0);
            this.direction = -this.direction;
            this.lastTurn = this.time;
        }
        float ramp = this.lastTurn < 0 ? 1.0f : Mth.clamp((this.time - this.lastTurn) / 0.4f, 0.15f, 1.0f);
        this.angle += this.direction * wave(this.time, this.phase, 1.3f, 2.5f) * ramp * dt;
        // der Löffel folgt der Maus (oder spielt selbst)
        float tx = this.mouseX;
        float ty = this.mouseY;
        if (this.automatic()) {
            float miss = this.tolerance() * (1.0f - this.auto / 100.0f) * 2.4f;
            float wobble = this.time * 3.1f;
            tx = this.markerX() + Mth.cos(wobble) * miss;
            ty = this.markerY() + Mth.sin(wobble) * miss;
        }
        float dx = tx - CX;
        float dy = ty - CY;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len > POT_RADIUS) {
            tx = CX + dx / len * POT_RADIUS;
            ty = CY + dy / len * POT_RADIUS;
        }
        float follow = this.automatic() ? 1.0f : Math.min(1.0f, dt * 30.0f);
        this.spoonX += (tx - this.spoonX) * follow;
        this.spoonY += (ty - this.spoonY) * follow;
        // die Suppe dreht sich mit dem Löffel
        float spoonAngle = (float) Math.atan2(this.spoonY - CY, this.spoonX - CX);
        float turn = Mth.wrapDegrees((spoonAngle - this.lastSpoonAngle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        this.lastSpoonAngle = spoonAngle;
        float reach = Mth.clamp(Mth.sqrt((this.spoonX - CX) * (this.spoonX - CX) + (this.spoonY - CY) * (this.spoonY - CY)) / POT_RADIUS, 0.0f, 1.0f);
        this.swirlSpeed = this.swirlSpeed * (float) Math.pow(0.25, dt) + (dt > 0 ? turn / dt : 0) * reach * 0.6f * Math.min(1.0f, dt * 8.0f);
        this.swirl += this.swirlSpeed * dt;
        // Treffer
        float d = Mth.sqrt((this.spoonX - this.markerX()) * (this.spoonX - this.markerX()) + (this.spoonY - this.markerY()) * (this.spoonY - this.markerY()));
        float hit = d <= this.tolerance() ? 1.0f : d <= this.tolerance() * 2.0f ? 0.5f : 0.0f;
        this.credit += hit * dt;
        this.onTarget = this.onTarget + (hit - this.onTarget) * Math.min(1.0f, dt * 10.0f);
        // Blasen und Dampf
        if (this.random.nextFloat() < dt * (3.0f + this.onTarget * 6.0f)) {
            float a = this.random.nextFloat() * 6.28f;
            float r = this.random.nextFloat() * 34.0f;
            this.bubbles.add(new float[] {CX + Mth.cos(a) * r, CY + Mth.sin(a) * r, 0.0f});
        }
        if (this.random.nextFloat() < dt * (2.0f + this.onTarget * 5.0f)) {
            float a = this.random.nextFloat() * 6.28f;
            this.steam.add(new float[] {CX + Mth.cos(a) * 30.0f, CY + Mth.sin(a) * 26.0f, 0.0f});
        }
        age(this.bubbles, dt, 0.6f);
        age(this.steam, dt, 1.4f);
        this.popIn -= dt;
        if (hit >= 1.0f && this.popIn <= 0.0f) {
            this.popIn = 0.32f;
            play(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.9f + this.random.nextFloat() * 0.5f, 0.35f);
        }
        if (this.finished()) {
            play(SoundEvents.BREWING_STAND_BREW, 1.2f, 0.5f);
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
        return this.time >= this.length();
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.credit / this.length() * 100.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.STIR_STAGE.at(g, x, y);
        int soup = ARGB.opaque(KitchenArt.soup(this.dish));
        StageArt.STIR_SOUP.at(g, x + CX, y + CY, 0.97f, 0.0f, soup);
        // die Strudel drehen sich mit
        StageArt.STIR_SWIRL.at(g, x + CX, y + CY, 0.95f, this.swirl, 0xC0FFFFFF);
        for (float[] b : this.bubbles) {
            StageSprite bubble = b[2] < 0.4f ? StageArt.CAULDRON_BUBBLE_0 : StageArt.CAULDRON_BUBBLE_1;
            bubble.at(g, x + b[0], y + b[1], 0.4f + b[2] * 0.35f, 0.0f, ARGB.color(Math.round(230 * (1.0f - b[2] * 0.5f)), ARGB.srgbLerp(0.5f, 0xFFFFFFFF, soup)));
        }
        // die Spur des Punkts (wohin er zieht) und der Punkt selbst
        float r = this.radius();
        for (int i = 4; i >= 1; i--) {
            float a = this.angle - this.direction * i * 0.19f;
            StageArt.STIR_MARK.at(g, x + CX + Mth.cos(a) * r, y + CY + Mth.sin(a) * r, 0.5f, 0.0f, StageUi.white(0.42f - i * 0.08f));
        }
        boolean gold = this.onTarget > 0.6f;
        float pulse = 0.92f + 0.10f * Mth.sin(this.time * 9.0f);
        (gold ? StageArt.STIR_MARK_GOLD : StageArt.STIR_MARK).at(g, x + this.markerX(), y + this.markerY(), pulse, 0.0f, 0xFFFFFFFF);
        // der Topf darüber (Rand und Innenwand), dann der Löffel
        StageArt.STIR_POT.at(g, x + CX, y + CY);
        for (float[] s : this.steam) {
            (s[0] % 2.0f < 1.0f ? StageArt.CAULDRON_STEAM_0 : StageArt.CAULDRON_STEAM_1).at(g, x + s[0], y + s[1] - s[2] * 26.0f, 0.4f + s[2] * 0.6f, 0.0f, StageUi.white(0.5f * (1.0f - s[2])));
        }
        StageArt.STIR_SPOON.at(g, x + this.spoonX + 2, y + this.spoonY + 3, 1.0f, 0.0f, 0x50000000);
        StageArt.STIR_SPOON.at(g, x + this.spoonX, y + this.spoonY);
        StageUi.meter(g, font, x + 232, y + 66, this.time > 0.05f ? Mth.clamp(this.credit / this.time, 0.0f, 1.0f) : 1.0f);
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }
}
