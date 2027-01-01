package io.github.sirschrolli.kingdomsatwar.client.renderer.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Der Strom des Blitzaals (seit 2.0): Solange er lädt, kriechen kleine Lichtbogen über seinen Leib, immer mehr; beim Schlag springt ein ganzes Geäst aus ihm heraus –
 * und dicke Bogen dorthin, wo jemand im Wasser ist. Alle zwei Ticks sehen sie anders aus.
 */
final class DeepArcs {
    /** So lange (Ticks) steht das Geäst nach dem Schlag im Wasser. */
    static final float LASTS = 11.0f;

    private DeepArcs() {}

    static void draw(DeepFishRenderer.State state, Vec3 eye, PoseStack.Pose pose, VertexConsumer buffer) {
        RandomSource random = RandomSource.create(state.seed * 7919L + (long) Math.floor(state.ageInTicks * 0.5f));
        Vector3f from = new Vector3f(eye.toVector3f());
        Vector3f[] spine = state.spine;
        int last = spine.length - 1;
        if (state.zap >= 0.0f) {
            float fade = Math.max(0.0f, 1.0f - state.zap / LASTS);
            fade *= 0.75f + 0.25f * random.nextFloat();
            for (Vector3f victim : state.struck) {
                for (int i = 0; i < 3; i++) {
                    bolt(pose, buffer, from, spine[random.nextInt(last + 1)], new Vector3f(victim).add(spread(random, 0.3f)), random, 0.34f, 0.055f, fade);
                }
            }
            int count = Math.round(7.0f + 11.0f * fade);
            for (int i = 0; i < count; i++) {
                Vector3f a = spine[random.nextInt(last + 1)];
                Vector3f b = spread(random, 1.0f).normalize().mul(2.2f + 3.4f * random.nextFloat()).add(a);
                bolt(pose, buffer, from, a, b, random, 0.42f, 0.040f, fade * 0.9f);
                if (random.nextInt(5) < 3) {
                    Vector3f knee = new Vector3f(a).lerp(b, 0.45f + 0.25f * random.nextFloat());
                    bolt(pose, buffer, from, knee, spread(random, 1.0f).normalize().mul(0.9f + 1.5f * random.nextFloat()).add(knee), random, 0.24f, 0.024f, fade * 0.7f);
                }
            }
            return;
        }
        int count = Math.round(1.0f + state.charge * 9.0f);
        for (int i = 0; i < count; i++) {
            int k = random.nextInt(last);
            Vector3f a = new Vector3f(spine[k]).add(spread(random, 0.34f));
            Vector3f b = new Vector3f(spine[Math.min(last, k + 1 + random.nextInt(2))]).add(spread(random, 0.34f + 0.5f * state.charge));
            bolt(pose, buffer, from, a, b, random, 0.20f, 0.016f + 0.014f * state.charge, 0.45f + 0.55f * state.charge);
        }
    }

    private static Vector3f spread(RandomSource random, float wide) {
        return new Vector3f((random.nextFloat() * 2.0f - 1.0f) * wide, (random.nextFloat() * 2.0f - 1.0f) * wide, (random.nextFloat() * 2.0f - 1.0f) * wide + 1.0e-4f);
    }

    /** Ein gezackter Bogen: außen ein blauer Schein, innen fast weiß, zur Spitze hin dünner. */
    private static void bolt(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, Vector3f b, RandomSource random, float jag, float width, float alpha) {
        Vector3f d = new Vector3f(b).sub(a);
        float length = d.length();
        if (length < 0.05f || alpha <= 0.02f) {
            return;
        }
        d.div(length);
        Vector3f u = (Math.abs(d.y) < 0.9f ? new Vector3f(0.0f, 1.0f, 0.0f) : new Vector3f(1.0f, 0.0f, 0.0f)).cross(d).normalize();
        Vector3f v = new Vector3f(d).cross(u);
        int pieces = Mth.clamp(Math.round(length / 0.36f), 3, 18);
        Vector3f before = new Vector3f(a);
        float thick = width;
        for (int i = 1; i <= pieces; i++) {
            float t = i / (float) pieces;
            Vector3f at = new Vector3f(a).lerp(b, t);
            if (i < pieces) {
                float off = jag * Mth.sin(Mth.PI * Math.min(1.0f, t * 1.15f));
                at.add(new Vector3f(u).mul((random.nextFloat() * 2.0f - 1.0f) * off)).add(new Vector3f(v).mul((random.nextFloat() * 2.0f - 1.0f) * off));
            }
            float thin = width * (1.0f - 0.7f * t);
            ribbon(pose, buffer, eye, before, at, thick * 3.6f, thin * 3.6f, 60, 150, 255, alpha * 0.34f);
            ribbon(pose, buffer, eye, before, at, thick, thin, 226, 248, 255, alpha);
            before = at;
            thick = thin;
        }
    }

    /** Ein Band von a nach b, das sich dem Auge zuwendet. */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, Vector3f b, float wa, float wb, int red, int green, int blue, float alpha) {
        Vector3f side = new Vector3f(b).sub(a).cross(new Vector3f(eye).sub(a));
        if (side.lengthSquared() < 1.0e-9f) {
            return;
        }
        side.normalize();
        int opaque = Mth.clamp(Math.round(alpha * 255.0f), 0, 255);
        buffer.addVertex(pose, a.x - side.x * wa, a.y - side.y * wa, a.z - side.z * wa).setColor(red, green, blue, opaque);
        buffer.addVertex(pose, a.x + side.x * wa, a.y + side.y * wa, a.z + side.z * wa).setColor(red, green, blue, opaque);
        buffer.addVertex(pose, b.x + side.x * wb, b.y + side.y * wb, b.z + side.z * wb).setColor(red, green, blue, opaque);
        buffer.addVertex(pose, b.x - side.x * wb, b.y - side.y * wb, b.z - side.z * wb).setColor(red, green, blue, opaque);
    }
}
