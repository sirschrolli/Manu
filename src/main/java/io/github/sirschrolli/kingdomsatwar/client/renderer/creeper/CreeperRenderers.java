package io.github.sirschrolli.kingdomsatwar.client.renderer.creeper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CrystalSpear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.GasCloud;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.KelpRope;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** Die Zeichner für Samen, Stacheln, Wurzeln, Kristallspeere, Faulgas und das Tangseil. */
public final class CreeperRenderers {
    private CreeperRenderers() {}

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CreeperEntities.AFTERMATH.get(), AftermathRenderer::new);
        event.registerEntityRenderer(CreeperEntities.CREEPER_SHOT.get(), Shot::new);
        event.registerEntityRenderer(CreeperEntities.ROOT_SNARE.get(), Roots::new);
        event.registerEntityRenderer(CreeperEntities.CRYSTAL_SPEAR.get(), Spear::new);
        event.registerEntityRenderer(CreeperEntities.GAS_CLOUD.get(), Gas::new);
        event.registerEntityRenderer(CreeperEntities.KELP_ROPE.get(), Rope::new);
        event.registerEntityRenderer(CreeperEntities.URKRIECHER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.monster.UrkriecherRenderer::new);
    }

    private static final class Shot extends ThingRenderer<CreeperShot> {
        Shot(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void show(CreeperShot shot, ThingState state, float age, float partialTicks) {
            boolean spine = shot.kind() == CreeperShot.Kind.SPINE;
            float glows = shot.glows(partialTicks);
            state.pose = pose(spine ? "stachel" : "samen").play(glows >= 0.0f ? "brennt" : "ruhe", glows >= 0.0f ? glows : age);
            // (Geschosse messen ihre Richtung andersherum als Lebewesen)
            state.yaw = -state.yaw;
            state.pitch = spine ? Mth.lerp(partialTicks, shot.xRotO, shot.getXRot()) : 0.0f;
            state.size = shot.kind() == CreeperShot.Kind.LAMP ? 1.35f : 1.0f;
            state.lift = spine ? 0.21f : 0.0f;
        }
    }

    private static final class Roots extends ThingRenderer<RootSnare> {
        Roots(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void show(RootSnare roots, ThingState state, float age, float partialTicks) {
            BeastPose pose = pose("wurzelgriff");
            int sinks = roots.sinksAt();
            if (sinks > 0) {
                pose.play("los", age - sinks);
            } else if (age < RootSnare.WARNS) {
                pose.play("warnen", age);
            } else if (age < RootSnare.WARNS + RootSnare.GRABS) {
                pose.play("packen", age - RootSnare.WARNS);
            } else {
                pose.play("halten", age);
            }
            state.pose = pose;
            state.size = roots.size() * 1.25f;
        }
    }

    private static final class Spear extends ThingRenderer<CrystalSpear> {
        /** So lange (Ticks) schießen sie heraus. */
        private static final float RISES = 9.0f;

        Spear(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void show(CrystalSpear spear, ThingState state, float age, float partialTicks) {
            BeastPose pose = pose("kristallspeer");
            float up = age - CrystalSpear.WARNS;
            if (up < 0.0f) {
                pose.play("warnen", age);
            } else if (up < RISES) {
                pose.play("hoch", up);
            } else if (up < CrystalSpear.STANDS) {
                pose.play("ruhe", up);
            } else {
                pose.play("weg", up - CrystalSpear.STANDS);
            }
            state.pose = pose;
        }
    }

    /** Das Faulgas: durchsichtige Ballen, die ineinanderquellen, und Blasen darin – bis alles auf einmal aufflammt. */
    private static final class Gas extends ThingRenderer<GasCloud> {
        private static final Identifier PUFFS = Identifier.fromNamespaceAndPath(KingdomsAtWar.MODID, "textures/entity/beast/gas.png");
        private static final int COUNT = 16;

        static final class State extends ThingState {
            float age;
            int seed;
        }

        Gas(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ThingState createRenderState() {
            return new State();
        }

        @Override
        protected void show(GasCloud cloud, ThingState state, float age, float partialTicks) {
            BeastPose pose = pose("gaswolke");
            if (age >= GasCloud.DRIFTS) {
                pose.play("zuenden", age - GasCloud.DRIFTS);
            } else if (age < 12.0f) {
                pose.play("wachsen", age);
            } else {
                pose.play("ruhe", age);
            }
            state.pose = pose;
            state.lift = -0.9f;
            if (state instanceof State gas) {
                gas.age = age;
                gas.seed = cloud.getId() * 31;
            }
        }

        @Override
        public void submit(ThingState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, poses, collector, camera);
            if (!(state instanceof State gas)) {
                return;
            }
            float flash = Mth.clamp((gas.age - GasCloud.DRIFTS) / GasCloud.FLASHES, 0.0f, 1.0f);
            float grown = Mth.clamp(gas.age / 11.0f, 0.0f, 1.0f);
            float wide = 0.35f + 0.65f * (1.0f - (1.0f - grown) * (1.0f - grown)) + flash * 0.9f;
            float thick = Math.min(1.0f, gas.age / 5.0f) * (1.0f - flash);
            if (thick <= 0.02f) {
                return;
            }
            Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation);
            Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation);
            int light = flash > 0.0f ? 0xF000F0 : state.lightCoords;
            collector.submitCustomGeometry(poses, RenderTypes.entityTranslucent(PUFFS), (pose, buffer) -> {
                for (int i = 0; i < COUNT; i++) {
                    float turn = i * 2.39996f + gas.seed + gas.age * (i % 2 == 0 ? 0.035f : -0.028f);
                    float high = 1.0f - 2.0f * (i + 0.5f) / COUNT;
                    float round = Mth.sqrt(1.0f - high * high);
                    float far = (0.35f + 0.65f * (i * 7 % COUNT) / COUNT) * wide;
                    float x = Mth.cos(turn) * round * far;
                    float y = high * far * 0.62f + 0.06f * Mth.sin(gas.age * 0.13f + i);
                    float z = Mth.sin(turn) * round * far;
                    float size = (0.52f + 0.22f * (i * 5 % 7) / 7.0f) * (0.6f + 0.4f * wide) * (1.0f + 0.08f * Mth.sin(gas.age * 0.21f + i * 1.7f));
                    float roll = i * 1.3f + gas.age * 0.02f * (i % 2 == 0 ? 1.0f : -1.0f);
                    // beim Zünden wird aus Grüngelb erst Weiß, dann Orange
                    int red = 255;
                    int green = (int) (255.0f - 110.0f * Math.max(0.0f, flash - 0.25f));
                    int blue = (int) (255.0f - 200.0f * flash);
                    int color = (int) (thick * 235.0f) << 24 | red << 16 | green << 8 | blue;
                    puff(pose, buffer, x, y, z, right, up, size, roll, i % 4, color, light);
                }
            });
        }

        private static void puff(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3f right, Vector3f up, float size, float roll, int tile, int color, int light) {
            float cos = Mth.cos(roll) * size;
            float sin = Mth.sin(roll) * size;
            float u = (tile % 2) * 0.5f;
            float v = (tile / 2) * 0.5f;
            corner(pose, buffer, x, y, z, right, up, -cos + sin, -sin - cos, u, v + 0.5f, color, light);
            corner(pose, buffer, x, y, z, right, up, cos + sin, sin - cos, u + 0.5f, v + 0.5f, color, light);
            corner(pose, buffer, x, y, z, right, up, cos - sin, sin + cos, u + 0.5f, v, color, light);
            corner(pose, buffer, x, y, z, right, up, -cos - sin, -sin + cos, u, v, color, light);
        }

        private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3f right, Vector3f up, float a, float b, float u, float v, int color, int light) {
            buffer.addVertex(pose.pose(), x + right.x * a + up.x * b, y + right.y * a + up.y * b, z + right.z * a + up.z * b)
                    .setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
        }
    }

    /** Das Tangseil: Glied an Glied vom Arm des Kriechers bis zur Kralle, es hängt ein wenig durch. */
    private static final class Rope extends ThingRenderer<KelpRope> {
        /** So lang (Blöcke) ist ein Glied. */
        private static final float LINK = 0.5f;

        static final class State extends ThingState {
            final ThingState claw = new ThingState();
            Vec3 from = Vec3.ZERO;
        }

        Rope(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ThingState createRenderState() {
            return new State();
        }

        private static BeastPose only(String bone) {
            BeastPose pose = pose("tang").play("ruhe", 0.0f);
            for (int i = 0; i < pose.shape.bones.length; i++) {
                if (!pose.shape.bones[i].name().equals(bone)) {
                    int o = i * BeastShape.STEP;
                    pose.bones[o + 7] = pose.bones[o + 8] = pose.bones[o + 9] = 0.0f;
                }
            }
            return pose;
        }

        @Override
        protected void show(KelpRope rope, ThingState state, float age, float partialTicks) {
            state.pose = only("glied");
            if (!(state instanceof State line)) {
                return;
            }
            line.claw.pose = only("kralle");
            line.claw.pose.cull = BeastView.culls();
            Entity owner = rope.thrower();
            Vec3 here = rope.getPosition(partialTicks);
            if (owner == null) {
                line.from = Vec3.ZERO;
                return;
            }
            float yaw = Mth.rotLerp(partialTicks, owner.yRotO, owner.getYRot());
            line.from = owner.getPosition(partialTicks).add(0.0, owner.getBbHeight() * 0.6, 0.0).add(Vec3.directionFromRotation(0.0f, yaw).scale(0.75))
                    .add(Vec3.directionFromRotation(0.0f, yaw + 90.0f).scale(0.25)).subtract(here);
        }

        @Override
        public void submit(ThingState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
            if (!(state instanceof State line)) {
                return;
            }
            line.pose.detail(state.distanceToCameraSq, 1.0f);
            line.claw.pose.detail(state.distanceToCameraSq, 1.0f);
            line.claw.lightCoords = state.lightCoords;
            line.claw.outlineColor = state.outlineColor;
            Vec3 from = line.from;
            double far = from.length();
            int links = Mth.clamp(Mth.ceil(far / LINK), 1, 40);
            double sag = Math.min(0.5, far * 0.05);
            Vec3 at = from;
            for (int i = 1; i <= links; i++) {
                double u = (double) i / links;
                Vec3 next = from.scale(1.0 - u).add(0.0, -Math.sin(Math.PI * u) * sag, 0.0);
                piece(line, poses, collector, at, next.subtract(at), i * 37.0f);
                at = next;
            }
            Vec3 way = from.scale(-1.0);
            piece(line.claw, poses, collector, Vec3.ZERO, way.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : way, 0.0f);
        }

        private void piece(ThingState state, PoseStack poses, SubmitNodeCollector collector, Vec3 at, Vec3 way, float roll) {
            float yaw = (float) (-Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG);
            float pitch = (float) (Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
            poses.pushPose();
            poses.translate(at.x, at.y, at.z);
            this.draw(state, poses, collector, yaw, pitch, 1.0f);
            poses.popPose();
        }

        @Override
        protected AABB getBoundingBoxForCulling(KelpRope rope, float partialTicks) {
            return super.getBoundingBoxForCulling(rope, partialTicks).inflate(12.0, 6.0, 12.0);
        }
    }
}
