package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Ausrollen (2.0): In der Mitte liegt die Teigkugel, ringsum ist mit Mehl vorgezeichnet, wie groß der Fladen werden soll. Mit gehaltener Taste schiebt man das Nudelholz von
 * innen nach außen – dorthin dehnt sich der Teig. Überall bis an die Linie, aber nicht darüber.
 */
final class RollGame extends CookingGame {
    private static final float DURATION = 11.0f;
    private static final int RAYS = 48;
    private static final float CX = 142.0f;
    private static final float CY = 78.0f;

    private final float[] radius = new float[RAYS];
    private final float[] goal = new float[RAYS];
    private final List<float[]> dust = new ArrayList<>();
    private float pinX = CX;
    private float pinY = CY;
    private float pinAngle;
    private float roll;
    private float settled;
    private float soundIn;
    private float after = -1.0f;

    private float length() {
        return this.quick ? DURATION * 0.6f : DURATION;
    }

    RollGame(Meal dish, long seed, float leeway, int auto) {
        super(dish, seed, leeway, auto);
        String id = dish.id();
        boolean wide = id.contains("maultaschen") || id.contains("flamb") || id.contains("flatbread") || id.contains("cookie") || id.contains("noodle") || id.contains("strudel");
        float a = this.random.nextFloat() * 6.28f;
        for (int i = 0; i < RAYS; i++) {
            float w = i * Mth.TWO_PI / RAYS;
            this.radius[i] = (this.quick ? 27.0f : 23.0f) + 2.5f * Mth.sin(2.0f * w + a) + 1.5f * Mth.sin(3.0f * w - a);
            if (wide) {
                // ein Rechteck mit runden Ecken (Superellipse)
                float c = Math.abs(Mth.cos(w)) / 74.0f;
                float s = Math.abs(Mth.sin(w)) / 44.0f;
                this.goal[i] = (float) Math.pow(Math.pow(c, 5.0) + Math.pow(s, 5.0), -0.2);
            } else {
                this.goal[i] = 52.0f;
            }
        }
        this.mouseX = CX;
        this.mouseY = CY;
    }

    @Override
    CookGame kind() {
        return CookGame.ROLL;
    }

    @Override
    protected void step(float dt) {
        for (int i = this.dust.size() - 1; i >= 0; i--) {
            float[] p = this.dust.get(i);
            p[2] += dt / 0.7f;
            if (p[2] >= 1.0f) {
                this.dust.remove(i);
            }
        }
        if (this.after >= 0.0f) {
            this.after += dt;
            return;
        }
        float tx = this.mouseX;
        float ty = this.mouseY;
        boolean down = this.pressed;
        if (this.automatic()) {
            // von der Mitte aus dorthin, wo am meisten fehlt
            int worst = 0;
            for (int i = 0; i < RAYS; i++) {
                if (this.goal[i] - this.radius[i] > this.goal[worst] - this.radius[worst]) {
                    worst = i;
                }
            }
            float w = worst * Mth.TWO_PI / RAYS;
            float t = this.time * 1.6f % 1.0f;
            float r = Math.max(8.0f, this.radius[worst]) * (t < 0.7f ? t / 0.7f : 1.0f - (t - 0.7f) / 0.3f);
            tx = CX + Mth.cos(w) * r;
            ty = CY + Mth.sin(w) * r;
            down = t < 0.7f && this.goal[worst] - this.radius[worst] > (100 - this.auto) * 0.3f;
        }
        tx = Mth.clamp(tx, 40.0f, 244.0f);
        ty = Mth.clamp(ty, 12.0f, 140.0f);
        float follow = Math.min(1.0f, dt * 18.0f);
        float mx = (tx - this.pinX) * follow;
        float my = (ty - this.pinY) * follow;
        float move = Mth.sqrt(mx * mx + my * my);
        float most = 330.0f * dt;
        if (move > most && move > 0.0f) {
            mx *= most / move;
            my *= most / move;
            move = most;
        }
        this.pinX += mx;
        this.pinY += my;
        if (move > 0.35f) {
            // das Holz stellt sich quer zur Bewegung
            float want = (float) Math.atan2(my, mx) + Mth.HALF_PI;
            float diff = Mth.wrapDegrees((want - this.pinAngle) * Mth.RAD_TO_DEG);
            if (diff > 90.0f) {
                diff -= 180.0f;
            } else if (diff < -90.0f) {
                diff += 180.0f;
            }
            this.pinAngle += diff * Mth.DEG_TO_RAD * Math.min(1.0f, dt * 14.0f);
        }
        if (down && move > 0.05f) {
            this.roll += move;
            float px = this.pinX - CX;
            float py = this.pinY - CY;
            float dist = Mth.sqrt(px * px + py * py);
            for (int i = 0; i < RAYS; i++) {
                float w = i * Mth.TWO_PI / RAYS;
                float ux = Mth.cos(w);
                float uy = Mth.sin(w);
                float out = (mx * ux + my * uy) / move;
                float half = px * ux + py * uy;
                if (out <= 0.25f || half < -8.0f || dist > this.radius[i] + 16.0f) {
                    continue;
                }
                // je weiter der Teig schon ist, desto zäher wird er
                float ease = Mth.clamp(1.35f - this.radius[i] / this.goal[i], 0.12f, 1.0f);
                this.radius[i] = Math.min(this.goal[i] + 26.0f, this.radius[i] + move * out * out * 0.20f * ease * (this.quick ? 1.3f : 1.0f));
            }
            float before = this.radius[RAYS - 1];
            for (int i = 0; i < RAYS; i++) {
                float here = this.radius[i];
                float mean = (before + this.radius[(i + 1) % RAYS]) / 2.0f;
                this.radius[i] = here + (mean - here) * Math.min(1.0f, move * 0.02f);
                before = here;
            }
            this.soundIn -= move;
            if (this.soundIn <= 0.0f) {
                this.soundIn = 46.0f;
                play(SoundEvents.WOOL_STEP, 0.8f + this.random.nextFloat() * 0.2f, 0.5f);
                this.dust.add(new float[] {this.pinX + (this.random.nextFloat() - 0.5f) * 40.0f, this.pinY + (this.random.nextFloat() - 0.5f) * 14.0f, 0.0f});
            }
        }
        this.settled = this.average() >= 0.975f ? this.settled + dt : 0.0f;
        if (this.time >= this.length() || this.settled > 0.5f) {
            this.after = 0.0f;
            play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6f, 0.4f);
        }
    }

    /** Wie genau der Rand auf der Linie liegt (0–1). */
    private float average() {
        float sum = 0.0f;
        for (int i = 0; i < RAYS; i++) {
            float off = Math.abs(this.radius[i] - this.goal[i]);
            float free = 3.5f * this.leeway;
            sum += off <= free ? 1.0f : Mth.clamp(1.0f - (off - free) / (20.0f * this.leeway), 0.0f, 1.0f);
        }
        return sum / RAYS;
    }

    @Override
    boolean finished() {
        return this.after > 0.35f;
    }

    @Override
    int score() {
        return Math.clamp(Math.round(this.average() * 100.0f), 0, 100);
    }

    @Override
    float progress() {
        return Mth.clamp(this.time / this.length(), 0.0f, 1.0f);
    }

    /** Der Rand des Teigs in dieser Zeile (Punkte neben der Mitte): links und rechts – oder nichts. */
    private boolean row(float dy, float[] out) {
        float lo = 1.0e6f;
        float hi = -1.0e6f;
        for (int i = 0; i < RAYS; i++) {
            float a = i * Mth.TWO_PI / RAYS;
            float b = (i + 1) * Mth.TWO_PI / RAYS;
            float ay = Mth.sin(a) * this.radius[i];
            float by = Mth.sin(b) * this.radius[(i + 1) % RAYS];
            if (ay <= dy == by <= dy) {
                continue;
            }
            float ax = Mth.cos(a) * this.radius[i];
            float bx = Mth.cos(b) * this.radius[(i + 1) % RAYS];
            float cx = ax + (bx - ax) * (dy - ay) / (by - ay);
            lo = Math.min(lo, cx);
            hi = Math.max(hi, cx);
        }
        out[0] = lo;
        out[1] = hi;
        return hi > lo;
    }

    @Override
    void render(GuiGraphicsExtractor g, Font font, int x, int y) {
        StageArt.DOUGH_TABLE_STAGE.at(g, x, y);
        float[] edge = new float[2];
        // erst der Schatten und die Dicke des Teigs, dann seine Oberseite, Zeile für Zeile
        for (int k = -160; k < 160; k++) {
            float dy = k * 0.5f + 0.25f;
            if (this.row(dy, edge)) {
                StageUi.line(g, x + CX + edge[0] - 1, y + CY + dy + 3.0f, x + CX + edge[1] + 2, y + CY + dy + 3.5f, 0x50402010);
            }
        }
        for (int k = -160; k < 160; k++) {
            float dy = k * 0.5f + 0.25f;
            if (this.row(dy, edge)) {
                StageUi.line(g, x + CX + edge[0], y + CY + dy + 1.5f, x + CX + edge[1], y + CY + dy + 2.0f, 0xFFB08C50);
            }
        }
        StageSprite dough = StageArt.DOUGH_TABLE_DOUGH;
        for (int k = -110; k < 110; k++) {
            float dy = k * 0.5f + 0.25f;
            if (!this.row(dy, edge)) {
                continue;
            }
            int l = Math.round(edge[0] * 2);
            int r = Math.round(edge[1] * 2);
            int from = Math.max(l, -dough.w() / 2);
            int to = Math.min(r, dough.w() / 2);
            dough.part(g, x + CX + from * 0.5f, y + CY + k * 0.5f, dough.w() / 2 + from, dough.h() / 2 + k, to - from, 1, 0xFFFFFFFF);
            float rim = Math.min(3.0f, (edge[1] - edge[0]) / 4.0f);
            StageUi.line(g, x + CX + edge[0], y + CY + k * 0.5f, x + CX + edge[0] + rim, y + CY + k * 0.5f + 0.5f, 0x50FFFFFF);
            StageUi.line(g, x + CX + edge[1] - rim, y + CY + k * 0.5f, x + CX + edge[1], y + CY + k * 0.5f + 0.5f, 0x38805020);
        }
        // die Linie im Mehl
        int dots = 72;
        for (int i = 0; i < dots; i++) {
            float w = (i + 0.5f) * RAYS / dots;
            int a = (int) w % RAYS;
            float r = Mth.lerp(w - (int) w, this.goal[a], this.goal[(a + 1) % RAYS]);
            float t = (i + 0.5f) * Mth.TWO_PI / dots;
            float off = Math.abs(Mth.lerp(w - (int) w, this.radius[a], this.radius[(a + 1) % RAYS]) - r);
            int color = off <= 3.5f * this.leeway ? 0xFF58B848 : 0xD0803C18;
            float px = x + CX + Mth.cos(t) * r;
            float py = y + CY + Mth.sin(t) * r;
            StageUi.line(g, px - 1.0f, py - 1.0f, px + 1.0f, py + 1.0f, color);
        }
        for (float[] p : this.dust) {
            StageArt.DOUGH_TABLE_PUFF.at(g, x + p[0], y + p[1], 0.7f + p[2], 0.0f, StageUi.white(0.7f * (1.0f - p[2])));
        }
        if (this.after < 0.0f) {
            float bob = this.pressed ? 1.0f : 1.05f;
            StageArt.DOUGH_TABLE_PIN.draw(g, x + this.pinX + 2, y + this.pinY + (this.pressed ? 3 : 6), 0.6f * bob, 0.6f * bob, this.pinAngle, 0x60000000);
            StageArt.DOUGH_TABLE_PIN.draw(g, x + this.pinX, y + this.pinY, 0.6f * bob, 0.6f * bob * (1.0f + 0.02f * Mth.sin(this.roll * 0.4f)), this.pinAngle, 0xFFFFFFFF);
        }
        StageUi.meter(g, font, x + 270, y + 70, this.average());
        StageUi.time(g, x + 142, y + 145, 1.0f - this.progress());
    }
}
