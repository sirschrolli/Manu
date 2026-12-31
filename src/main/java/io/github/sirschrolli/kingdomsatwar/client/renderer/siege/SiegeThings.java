package io.github.sirschrolli.kingdomsatwar.client.renderer.siege;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creeper.ThingRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creeper.ThingState;
import io.github.sirschrolli.kingdomsatwar.siege.PowderKegEntity;
import io.github.sirschrolli.kingdomsatwar.siege.SiegePoses;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Drachenkanone und Pulverfass (seit 2.0, Teil 10): geformt wie die Kriecher und Drachen, aus kleinen Würfeln (tools/wesen/kanone.py). */
public final class SiegeThings {
    private SiegeThings() {}

    /** Setzt die Drehung eines Knochens um seine x-Achse (Grad). */
    private static void turn(BeastPose pose, String bone, float degrees) {
        int o = pose.shape.bone(bone) * BeastShape.STEP;
        float half = degrees * Mth.DEG_TO_RAD * 0.5f;
        pose.bones[o] = Mth.sin(half);
        pose.bones[o + 1] = 0.0f;
        pose.bones[o + 2] = 0.0f;
        pose.bones[o + 3] = Mth.cos(half);
    }

    private static void hide(BeastPose pose, String bone) {
        int o = pose.shape.bone(bone) * BeastShape.STEP;
        pose.bones[o + 7] = 0.0f;
        pose.bones[o + 8] = 0.0f;
        pose.bones[o + 9] = 0.0f;
    }

    /** Die Kanone: Das Rohr folgt dem Blick des Schützen, beim Schuss springt sie zurück und schlägt hoch, die Räder drehen sich mit. */
    public static final class Cannon extends ThingRenderer<SiegeWeaponEntity> {
        /** So groß steht sie in der Welt (das Modell ist für 1,0 geformt). */
        public static final float SIZE = 1.2f;
        /** Umfang der Räder (Blöcke). */
        private static final float WHEEL = 8.6f / 16.0f * SIZE;

        public Cannon(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.9f;
        }

        @Override
        protected void show(SiegeWeaponEntity cannon, ThingState state, float age, float partialTicks) {
            Float dev = SiegeWeaponRenderer.DEV_POSE.isEmpty() ? null : SiegeWeaponRenderer.DEV_POSE.get(cannon.getUUID());
            float since = dev != null ? dev : cannon.sinceFired(partialTicks);
            state.yaw = cannon.getYRot(partialTicks);
            state.size = SIZE;
            BeastPose pose = pose("kanone").play("ruhe", 0.0f);
            float kick = SiegePoses.cannonKick(since);
            float swab = SiegePoses.cannonSwab(since, cannon.siege().reload());
            int root = pose.shape.bone("lafette") * BeastShape.STEP;
            pose.bones[root + 6] = kick * 16.0f / SIZE;
            float shake = Math.max(0.0f, cannon.hurtTime() - partialTicks);
            float half = (Mth.sin(shake * 1.7f) * shake * 0.3f) * Mth.DEG_TO_RAD * 0.5f;
            pose.bones[root + 2] = Mth.sin(half);
            pose.bones[root + 3] = Mth.cos(half);
            turn(pose, "rohr", -(cannon.aim() + SiegePoses.cannonBuck(since)) * (1.0f - swab * 0.7f));
            // (wheelRot zählt Räder von 0,375 Blöcken; die der Kanone sind größer)
            float wheel = (Mth.lerp(partialTicks, cannon.wheelRotO, cannon.wheelRot) * 0.375f - kick) / WHEEL * Mth.RAD_TO_DEG;
            turn(pose, "rad_l", wheel);
            turn(pose, "rad_r", wheel);
            boolean burns = since >= 0.0f && since < SiegePoses.CANNON_RELEASE;
            if (!burns) {
                hide(pose, "lunte");
            }
            pose.glow = burns ? 1.0f : 0.0f;
            state.pose = pose;
        }

        @Override
        protected AABB getBoundingBoxForCulling(SiegeWeaponEntity thing, float partialTicks) {
            return super.getBoundingBoxForCulling(thing, partialTicks).inflate(1.2);
        }
    }

    /** Das Pulverfass: aufrecht, oder es liegt und rollt. */
    public static final class Keg extends ThingRenderer<PowderKegEntity> {
        private static final float HALF = 7.0f / 16.0f;
        private static final float RADIUS = 6.0f / 16.0f;

        public Keg(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.42f;
        }

        @Override
        protected void show(PowderKegEntity keg, ThingState state, float age, float partialTicks) {
            BeastPose pose = pose("pulverfass").play("ruhe", 0.0f);
            if (!keg.lit()) {
                hide(pose, "glut");
                pose.glow = 0.0f;
            } else {
                pose.glow = 0.8f + 0.2f * Mth.sin(age * 1.9f);
                // kurz bevor es kracht, bläht es sich
                float left = keg.fuse() - partialTicks;
                state.size = left < 12.0f ? 1.0f + 0.10f * (1.0f - left / 12.0f) : 1.0f;
            }
            state.pose = pose;
            state.lift = keg.lies() ? 1.0f : 0.0f;
            state.pitch = Mth.lerp(partialTicks, keg.rollO, keg.roll);
        }

        @Override
        protected void draw(ThingState state, PoseStack poses, SubmitNodeCollector collector, float yaw, float pitch, float size) {
            if (state.lift < 0.5f) {
                super.draw(state, poses, collector, yaw, 0.0f, size);
                return;
            }
            // auf der Seite: Seine Achse liegt quer zur Richtung, in die es rollt
            poses.translate(0.0f, RADIUS - state.lift, 0.0f);
            poses.rotate(Axis.YP.rotationDegrees(180.0f - yaw));
            poses.rotate(Axis.XP.rotationDegrees(-pitch));
            poses.rotate(Axis.ZP.rotationDegrees(90.0f));
            poses.translate(0.0f, -HALF, 0.0f);
            poses.scale(-size, -size, size);
            poses.translate(0.0f, -1.501f, 0.0f);
            this.models.submit(state, poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
