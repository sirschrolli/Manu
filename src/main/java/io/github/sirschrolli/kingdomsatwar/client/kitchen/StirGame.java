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
        KitchenArt.stove(g, x, y, 0, 0, KitchenArt.STAGE_W, KitchenArt.STAGE_H);
        int soup = KitchenArt.soup(this.dish);
        int px = x + Math.round(CX) - KitchenArt.SOUP_SIZE / 2;
        int py = y + Math.round(CY) - KitchenArt.SOUP_SIZE / 2;
        KitchenArt.stove(g, px, py, KitchenArt.SOUP_U, KitchenArt.POT_V, KitchenArt.SOUP_SIZE, KitchenArt.SOUP_SIZE, ARGB.opaque(soup));
        // die Strudel drehen sich mit
        g.pose().pushMatrix();
        g.pose().translate(x + CX, y + CY);
        g.pose().rotate(this.swirl);
        KitchenArt.stove(g, -KitchenArt.SOUP_SIZE / 2, -KitchenArt.SOUP_SIZE / 2, KitchenArt.SWIRL_U, KitchenArt.POT_V, KitchenArt.SOUP_SIZE,
                KitchenArt.SOUP_SIZE, ARGB.color(150, 255, 255, 255));
        g.pose().popMatrix();
        for (float[] b : this.bubbles) {
            int frame = Math.min(2, (int) (b[2] * 3.0f));
            KitchenArt.stove(g, x + Math.round(b[0]) - 4, y + Math.round(b[1]) - 4, KitchenArt.BUBBLE_U + frame * 8, KitchenArt.POT_V, 8, 8,
                    ARGB.color(220, 255, 255, 255));
        }
        // die Spur des Punkts (wohin er zieht) und der Punkt selbst
        float r = this.radius();
        for (int i = 3; i >= 1; i--) {
            float a = this.angle - this.direction * i * 0.22f;
            int tx = x + Math.round(CX + Mth.cos(a) * r);
            int ty = y + Math.round(CY + Mth.sin(a) * r);
            int alpha = 50 + (3 - i) * 40;
            g.fill(tx - 1, ty - 1, tx + 2, ty + 2, ARGB.color(alpha, 255, 240, 200));
        }
        boolean gold = this.onTarget > 0.6f;
        float pulse = 0.8f + 0.2f * Mth.sin(this.time * 9.0f);
        int mx = x + Math.round(this.markerX()) - 8;
        int my = y + Math.round(this.markerY()) - 8;
        KitchenArt.stove(g, mx, my, gold ? KitchenArt.MARKER_GOLD_U : KitchenArt.MARKER_U, KitchenArt.POT_V, 16, 16,
                ARGB.color(Math.round(255 * pulse), 255, 255, 255));
        // der Topf darüber (Rand und Innenwand), dann der Löffel
        KitchenArt.stove(g, x + Math.round(CX) - KitchenArt.POT_SIZE / 2, y + Math.round(CY) - KitchenArt.POT_SIZE / 2, 0, KitchenArt.POT_V,
                KitchenArt.POT_SIZE, KitchenArt.POT_SIZE);
        for (float[] s : this.steam) {
            int frame = Math.min(2, (int) (s[2] * 3.0f));
            int alpha = Math.round(170 * (1.0f - s[2]));
            KitchenArt.stove(g, x + Math.round(s[0]) - 8, y + Math.round(s[1] - s[2] * 22.0f) - 8, KitchenArt.STEAM_U + frame * 16, KitchenArt.POT_V,
                    16, 16, ARGB.color(alpha, 255, 255, 255));
        }
        KitchenArt.stove(g, x + Math.round(this.spoonX) - KitchenArt.SPOON_TIP_X, y + Math.round(this.spoonY) - KitchenArt.SPOON_TIP_Y,
                KitchenArt.SPOON_U, KitchenArt.POT_V, KitchenArt.SPOON_SIZE, KitchenArt.SPOON_SIZE);
        // rechts: wie gut es gerade läuft; unten: die Zeit
        this.meter(g, font, x + 262, y + 20);                       // neben dem Kohl, nicht darauf
        int barW = 180;
        int bx = x + (KitchenArt.STAGE_W - barW) / 2;
        int by = y + KitchenArt.STAGE_H - 9;
        g.fill(bx - 1, by - 1, bx + barW + 1, by + 4, 0xC0201810);
        g.fill(bx, by, bx + Math.round(barW * (1.0f - this.progress())), by + 3, 0xFFE8C070);
    }

    /** Die Anzeige rechts: Punkte bisher, als Füllstand. */
    private void meter(GuiGraphicsExtractor g, Font font, int x, int y) {
        int h = 90;
        float sofar = this.time > 0.05f ? Mth.clamp(this.credit / this.time, 0.0f, 1.0f) : 1.0f;
        g.fill(x - 1, y - 1, x + 11, y + h + 1, 0xC0201810);
        int fill = Math.round(h * sofar);
        int color = sofar >= 0.9f ? 0xFFF07CFF : sofar >= 0.7f ? 0xFFFFB640 : sofar >= 0.45f ? 0xFF7CDC6C : 0xFFC8C8C8;
        g.fill(x, y + h - fill, x + 10, y + h, color);
        for (int mark : new int[] {45, 70, 90}) {
            int my = y + h - Math.round(h * mark / 100.0f);
            g.fill(x - 2, my, x + 12, my + 1, 0xA0FFFFFF);
        }
        g.centeredText(font, Component.literal(Math.round(sofar * 100) + ""), x + 5, y + h + 4, 0xFFF0DCB4);
    }
}
