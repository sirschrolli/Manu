package io.github.sirschrolli.kingdomsatwar.client.renderer.spell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Die Erdwelle ({@link SpellFxEntity.Kind#QUAKE}, seit 2.0): Kein Licht, keine Magie – wo die Welle gerade ankommt, springen Brocken aus
 * dem Boden, jeder mit dem Bild des Blocks, aus dem er bricht, drehen sich in der Luft und fallen zurück.
 */
final class QuakeDebris {
    /** So lange (Ticks) ist ein Brocken in der Luft, so hoch springt er. */
    private static final float FLIGHT = 7.5f;
    private static final float JUMP = 0.62f;
    /** Abstand der Ringe und der Brocken darin. */
    private static final float RING = 0.62f;
    private static final float GAP = 0.72f;

    /** Ein Brocken in diesem Augenblick (vom Ursprung der Welle aus). */
    record Chunk(float x, float y, float z, float size, Matrix3f turn, TextureAtlasSprite sprite, float u, float v) {}

    private QuakeDebris() {}

    static void extract(SpellFxEntity entity, SpellFxRenderState state, List<Chunk> out) {
        out.clear();
        Level level = entity.level();
        Vec3 at = entity.position();
        if (entity.endOffset().lengthSqr() > 0.01) {
            spray(level, at, entity.endOffset(), state, out);
            return;
        }
        float grow = Math.max(0.05f, state.param);
        float reach = state.size + grow * state.life;
        RandomSource random = RandomSource.create(state.seed * 3121L + 17L);
        Map<Long, TextureAtlasSprite> sprites = new HashMap<>();
        Map<Long, Float> heights = new HashMap<>();
        for (int ring = 0; state.size + ring * RING < reach; ring++) {
            float radius = state.size + ring * RING;
            int count = Math.max(6, Math.round(Mth.TWO_PI * radius / GAP));
            float start = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < count; i++) {
                float jitter = random.nextFloat();
                float spin = random.nextFloat();
                float size = 0.20f + 0.26f * random.nextFloat() * random.nextFloat() + 0.06f;
                float r = radius + (random.nextFloat() - 0.5f) * RING;
                float a = start + (i + (random.nextFloat() - 0.5f) * 0.7f) * Mth.TWO_PI / count;
                float u = random.nextFloat() * 0.5f;
                float v = random.nextFloat() * 0.5f;
                float t = (state.age - (r - state.size) / grow - jitter * 1.4f) / FLIGHT;
                if (t <= 0.0f || t >= 1.0f) {
                    continue;
                }
                float dx = Mth.cos(a) * r;
                float dz = Mth.sin(a) * r;
                BlockPos column = BlockPos.containing(at.x + dx, at.y + 0.05, at.z + dz);
                long key = column.asLong();
                if (!heights.containsKey(key)) {
                    float height = Float.NaN;
                    for (int dy = 1; dy >= -2; dy--) {
                        BlockPos pos = column.above(dy - 1);
                        BlockState ground = level.getBlockState(pos);
                        if (!ground.getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                            height = (float) (pos.getY() + ground.getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) - at.y);
                            sprites.put(key, Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(ground).sprite());
                            break;
                        }
                    }
                    heights.put(key, height);
                }
                float ground = heights.get(key);
                TextureAtlasSprite sprite = sprites.get(key);
                if (Float.isNaN(ground) || sprite == null) {
                    continue;
                }
                float up = 4.0f * JUMP * (0.6f + 0.7f * jitter) * t * (1.0f - t);
                Matrix3f turn = new Matrix3f().rotateY(-a).rotateZ(-t * (1.2f + 2.4f * spin)).rotateY(spin * Mth.TWO_PI);
                out.add(new Chunk(dx + Mth.cos(a) * t * 0.3f, ground + up - size * 0.2f, dz + Mth.sin(a) * t * 0.3f, size, turn, sprite, u, v));
            }
        }
    }

    /** Geröll, das in eine Richtung fliegt ({@code way}: so weit): Brocken aus dem Boden unter der Wirkung, im flachen Bogen, gestreut. */
    private static void spray(Level level, Vec3 at, Vec3 way, SpellFxRenderState state, List<Chunk> out) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.3, at.z);
        BlockState ground = level.getBlockState(below);
        if (ground.isAir()) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(ground).sprite();
        RandomSource random = RandomSource.create(state.seed * 7919L + 5L);
        float length = (float) way.horizontalDistance();
        float dir = (float) Mth.atan2(way.z, way.x);
        float ticks = length / Math.max(0.05f, state.param);
        for (int i = 0; i < 34; i++) {
            float side = (random.nextFloat() + random.nextFloat() - 1.0f) * 0.55f;
            float fast = 0.72f + 0.4f * random.nextFloat();
            float high = 0.35f + 0.9f * random.nextFloat();
            float spin = random.nextFloat();
            float size = 0.16f + 0.34f * random.nextFloat() * random.nextFloat() + 0.05f;
            float u = random.nextFloat() * 0.5f;
            float v = random.nextFloat() * 0.5f;
            float t = (state.age - random.nextFloat() * 1.2f) / ticks;
            if (t <= 0.0f || t >= 1.35f) {
                continue;
            }
            float r = state.size + length * fast * Math.min(1.0f, t);
            float a = dir + side;
            float up = t < 1.0f ? 0.25f * (1.0f - t) + 4.0f * high * t * (1.0f - t) : 0.0f;
            Matrix3f turn = new Matrix3f().rotateY(-a).rotateZ(-Math.min(1.0f, t) * (5.0f + 7.0f * spin)).rotateY(spin * Mth.TWO_PI);
            out.add(new Chunk(Mth.cos(a) * r, up + size * 0.4f, Mth.sin(a) * r, size * (t < 1.0f ? 1.0f : (1.35f - t) / 0.35f), turn, sprite, u, v));
        }
    }

    static void submit(SpellFxRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.debris.isEmpty()) {
            return;
        }
        Identifier atlas = state.debris.getFirst().sprite().atlasLocation();
        RenderType type = RenderTypes.entityCutout(atlas);
        List<Chunk> chunks = List.copyOf(state.debris);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> {
            for (Chunk chunk : chunks) {
                box(pose, buffer, chunk, light);
            }
        });
    }

    private static final float[][] FACES = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final float[] SHADE = {1.0f, 0.55f, 0.72f, 0.72f, 0.85f, 0.85f};

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Chunk c, int light) {
        float h = c.size * 0.5f;
        for (int f = 0; f < 6; f++) {
            Vector3f n = new Vector3f(FACES[f]);
            Vector3f s = Math.abs(n.y) > 0.5f ? new Vector3f(1.0f, 0.0f, 0.0f) : new Vector3f(-n.z, 0.0f, n.x);
            Vector3f t = new Vector3f(n).cross(s);
            int shade = Math.round(255.0f * SHADE[f]);
            int color = ARGB.color(255, shade, shade, shade);
            Vector3f wn = c.turn.transform(new Vector3f(n));
            float w = Math.min(0.5f, c.size);
            corner(pose, buffer, c, n, s, t, h, -1, -1, c.u, c.v, color, light, wn);
            corner(pose, buffer, c, n, s, t, h, 1, -1, c.u + w, c.v, color, light, wn);
            corner(pose, buffer, c, n, s, t, h, 1, 1, c.u + w, c.v + w, color, light, wn);
            corner(pose, buffer, c, n, s, t, h, -1, 1, c.u, c.v + w, color, light, wn);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Chunk c, Vector3f n, Vector3f s, Vector3f t, float h, int a, int b, float u,
            float v, int color, int light, Vector3f normal) {
        Vector3f p = new Vector3f(n).add(s.x * a, s.y * a, s.z * a).add(t.x * b, t.y * b, t.z * b).mul(h);
        c.turn.transform(p);
        buffer.addVertex(pose, c.x + p.x, c.y + p.y, c.z + p.z).setColor(color).setUv(c.sprite.getU(u), c.sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
