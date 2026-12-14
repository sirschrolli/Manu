package io.github.sirschrolli.kingdomsatwar.client.renderer.hunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.SpectralRider;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.WildHuntsmanEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Reiter der Wilden Jagd (3.5.2): Ross und Reiter aus {@code tools/entitygen/models/wild_hunt.py}, halb durchscheinend und von
 * innen leuchtend (auch in finsterer Sturmnacht); Augen, Spießblatt, Nüstern, Hufe und Nebel leuchten. Das Ross galoppiert durch die
 * Luft (auch wenn es schwebt), neigt sich, wenn es steigt oder stürzt; Mähne, Schweif und Umhang wehen. Haltungen: Sturmritt (der
 * Spieß gesenkt, der Reiter tief über dem Hals), Blitzspieß (der Spieß gen Himmel, das Ross bäumt sich), Jagdhorn (das Horn am Mund)
 * und Mitreißen (der Arm greift hinab). Beim Erscheinen wird der Reiter sichtbar, beim Abzug und im Tod verblasst er.
 */
public class WildHuntRenderer<T extends SpectralRider> extends MobRenderer<T, CreatureRenderState, WildHuntRenderer.Model> {
    private final Identifier texture;
    private final RenderType glow;
    /** Der ganze Reiter leuchtet ein wenig von innen (der eigene Körper noch einmal, additiv und schwach). */
    private final RenderType sheen;
    private final float size;

    public static class State extends CreatureRenderState {
        public byte pose;
        public float amount;
        public float gallop;
        public float pitch;
        public float fade = 1.0f;
        public boolean huntsman;
    }

    public static final class Model extends EntityModel<CreatureRenderState> {
        private final ModelPart body;
        private final ModelPart neck;
        private final ModelPart head;
        private final ModelPart jaw;
        private final ModelPart earL;
        private final ModelPart earR;
        private final ModelPart[] mane = new ModelPart[3];
        private final ModelPart tail;
        private final ModelPart tailHair;
        private final ModelPart tailEnd;
        private final ModelPart lfLeg;
        private final ModelPart lfShin;
        private final ModelPart rfLeg;
        private final ModelPart rfShin;
        private final ModelPart lhLeg;
        private final ModelPart lhShin;
        private final ModelPart rhLeg;
        private final ModelPart rhShin;
        private final ModelPart rider;
        private final ModelPart torso;
        private final ModelPart headRider;
        private final ModelPart cloak;
        private final ModelPart cloak2;
        private final ModelPart cloak3;
        private final ModelPart rightArm;
        private final ModelPart rightForearm;
        private final ModelPart spear;
        private final ModelPart leftArm;
        private final ModelPart leftForearm;
        private final ModelPart horn;

        public Model(ModelPart root) {
            super(root, RenderTypes::entityTranslucent);
            this.body = root.getChild("body");
            this.neck = this.body.getChild("neck");
            this.head = this.neck.getChild("head");
            this.jaw = this.head.getChild("jaw");
            this.earL = this.head.getChild("ear_l");
            this.earR = this.head.getChild("ear_r");
            for (int i = 0; i < 3; i++) {
                this.mane[i] = this.neck.getChild("mane_" + (i + 1));
            }
            this.tail = this.body.getChild("tail");
            this.tailHair = this.tail.getChild("tail_hair");
            this.tailEnd = this.tailHair.getChild("tail_end");
            this.lfLeg = this.body.getChild("left_front_leg");
            this.lfShin = this.lfLeg.getChild("left_front_shin");
            this.rfLeg = this.body.getChild("right_front_leg");
            this.rfShin = this.rfLeg.getChild("right_front_shin");
            this.lhLeg = this.body.getChild("left_hind_leg");
            this.lhShin = this.lhLeg.getChild("left_hind_shin");
            this.rhLeg = this.body.getChild("right_hind_leg");
            this.rhShin = this.rhLeg.getChild("right_hind_shin");
            this.rider = this.body.getChild("rider");
            this.torso = this.rider.getChild("torso");
            this.headRider = this.torso.getChild("head_rider");
            this.cloak = this.torso.getChild("cloak");
            this.cloak2 = this.cloak.getChild("cloak_2");
            this.cloak3 = this.cloak2.getChild("cloak_3");
            this.rightArm = this.torso.getChild("right_arm");
            this.rightForearm = this.rightArm.getChild("right_forearm");
            this.spear = this.rightForearm.getChild("spear");
            this.leftArm = this.torso.getChild("left_arm");
            this.leftForearm = this.leftArm.getChild("left_forearm");
            this.horn = this.leftForearm.getChild("horn");
        }

        private static void blend(ModelPart part, float a, float x, float y, float z) {
            part.xRot = Mth.lerp(a, part.xRot, x);
            part.yRot = Mth.lerp(a, part.yRot, y);
            part.zRot = Mth.lerp(a, part.zRot, z);
        }

        @Override
        public void setupAnim(CreatureRenderState state) {
            super.setupAnim(state);
            State st = state instanceof State s ? s : null;
            float t = state.ageInTicks;
            float gallop = st == null ? 0.5f : st.gallop;
            float s = 0.4f + 0.6f * gallop;
            float p = t * (0.42f + 0.22f * gallop);

            // der Galopp durch die Luft: die Vorderbeine greifen weit aus, die Hinterbeine schieben, die Fesseln knicken ein
            this.lfLeg.xRot += Mth.sin(p) * 0.85f * s - 0.1f;
            this.rfLeg.xRot += Mth.sin(p + 0.45f) * 0.85f * s - 0.1f;
            this.lfShin.xRot += Math.max(0.0f, -Mth.cos(p)) * 1.2f * s;
            this.rfShin.xRot += Math.max(0.0f, -Mth.cos(p + 0.45f)) * 1.2f * s;
            this.lhLeg.xRot += Mth.sin(p + Mth.PI) * 0.75f * s + 0.12f;
            this.rhLeg.xRot += Mth.sin(p + Mth.PI + 0.45f) * 0.75f * s + 0.12f;
            this.lhShin.xRot -= Math.max(0.0f, Mth.cos(p + Mth.PI)) * 0.9f * s;
            this.rhShin.xRot -= Math.max(0.0f, Mth.cos(p + Mth.PI + 0.45f)) * 0.9f * s;
            this.body.y += Mth.cos(p * 2.0f) * 0.9f * s;
            this.body.xRot += Mth.sin(p) * 0.06f * s;
            this.neck.xRot += Mth.sin(p + 0.8f) * 0.12f * s + 0.12f * gallop;
            this.head.xRot -= Mth.sin(p + 0.8f) * 0.08f * s;
            this.rider.y -= Mth.cos(p * 2.0f) * 0.45f * s;
            this.torso.xRot += Mth.sin(p * 2.0f + 0.5f) * 0.03f * s + 0.08f * gallop;
            this.earL.xRot -= 0.3f * gallop;
            this.earR.xRot -= 0.3f * gallop;
            this.jaw.xRot += Math.max(0.0f, Mth.sin(t * 0.05f)) * 0.12f;

            // Mähne, Schweif und Umhang wehen im Sturm (je schneller, desto weiter nach hinten)
            for (int i = 0; i < 3; i++) {
                this.mane[i].xRot += Mth.sin(t * 0.35f + i * 0.9f) * 0.14f - 0.15f * gallop;
                this.mane[i].yRot += Mth.sin(t * 0.27f + i * 1.3f) * 0.12f;
            }
            this.tail.xRot += 0.35f * gallop + Mth.sin(t * 0.22f) * 0.06f;
            this.tailHair.xRot += 0.4f * gallop + Mth.sin(t * 0.3f - 0.6f) * 0.1f;
            this.tailEnd.xRot += 0.3f * gallop + Mth.sin(t * 0.3f - 1.2f) * 0.14f;
            this.tailHair.yRot += Mth.sin(t * 0.25f) * 0.12f;
            this.cloak.xRot += 0.35f * gallop + Mth.sin(t * 0.4f) * 0.08f;
            this.cloak2.xRot += 0.2f * gallop + Mth.sin(t * 0.4f - 0.8f) * 0.14f;
            this.cloak3.xRot += 0.15f * gallop + Mth.sin(t * 0.4f - 1.6f) * 0.2f;
            this.cloak2.yRot += Mth.sin(t * 0.3f) * 0.06f;

            // der Reiter schaut nach seinem Ziel
            this.headRider.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * 0.7f;
            this.headRider.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.5f;

            if (st != null && st.amount > 0.001f) {
                float a = st.amount;
                switch (st.pose) {
                    case SpectralRider.POSE_CHARGE -> {
                        // tief über dem Hals, der Spieß eingelegt, das Ross streckt sich
                        this.torso.xRot += 0.35f * a;
                        this.headRider.xRot -= 0.3f * a;
                        blend(this.rightArm, a, -1.45f, 0.0f, 0.0f);
                        blend(this.rightForearm, a, -0.1f, 0.0f, 0.0f);
                        this.spear.xRot = Mth.lerp(a, this.spear.xRot, 1.45f);
                        this.neck.xRot += 0.35f * a;
                        this.earL.xRot -= 0.4f * a;
                        this.earR.xRot -= 0.4f * a;
                        this.jaw.xRot += 0.3f * a;
                    }
                    case SpectralRider.POSE_THROW -> {
                        // der Spieß gen Himmel, das Ross bäumt sich
                        blend(this.rightArm, a, -2.85f, 0.0f, -0.1f);
                        blend(this.rightForearm, a, -0.2f, 0.0f, 0.0f);
                        this.torso.xRot -= 0.2f * a;
                        this.headRider.xRot -= 0.35f * a;
                        this.body.xRot -= 0.32f * a;
                        this.neck.xRot -= 0.25f * a;
                        this.lfLeg.xRot -= 0.6f * a;
                        this.rfLeg.xRot -= 0.8f * a;
                        this.lfShin.xRot += 0.8f * a;
                        this.rfShin.xRot += 0.9f * a;
                        this.jaw.xRot += 0.35f * a;
                    }
                    case SpectralRider.POSE_HORN -> {
                        // das Horn an den Mund (der Schallbecher schräg nach oben), den Kopf in den Nacken
                        blend(this.leftArm, a, -0.628f, 0.873f, 1.047f);
                        blend(this.leftForearm, a, -1.641f, 0.0f, 0.0f);
                        this.horn.xRot = Mth.lerp(a, this.horn.xRot, 1.571f);
                        this.headRider.xRot -= 0.436f * a;
                        this.torso.xRot -= 0.122f * a;
                    }
                    case SpectralRider.POSE_SNATCH -> {
                        // er greift hinab, das Ross zieht die Beine an
                        blend(this.rightArm, a, -0.25f, 0.0f, 0.65f);
                        blend(this.rightForearm, a, -0.35f, 0.0f, 0.0f);
                        this.torso.zRot += 0.2f * a;
                        this.torso.xRot += 0.15f * a;
                        this.lfShin.xRot += 0.7f * a;
                        this.rfShin.xRot += 0.7f * a;
                        this.lhShin.xRot -= 0.5f * a;
                        this.rhShin.xRot -= 0.5f * a;
                    }
                    default -> {
                    }
                }
            }

            // ein Stoß mit dem Spieß
            float swing = Anim.seconds(state.attack, t);
            if (swing >= 0.0f) {
                float k = Anim.bump(swing, 0.08f, 0.16f, 0.4f);
                this.rightArm.xRot -= 0.6f * k;
                this.rightForearm.xRot += 0.3f * k;
                this.torso.xRot += 0.12f * k;
            }
        }
    }

    public WildHuntRenderer(EntityRendererProvider.Context context, String variant, float size) {
        super(context, new Model(context.bakeLayer(ModModelLayers.WILD_HUNT)), 0.0f);
        this.texture = KingdomsAtWar.id("textures/entity/wild_hunt/" + variant + ".png");
        this.glow = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/wild_hunt/" + variant + "_glow.png"));
        this.sheen = RenderTypes.eyes(this.texture);
        this.size = size;
        this.addLayer(new Glow(this));
    }

    /** Die leuchtenden Stellen – sie verblassen mit dem Reiter. */
    final class Glow extends RenderLayer<CreatureRenderState, Model> {
        Glow(RenderLayerParent<CreatureRenderState, Model> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.isInvisible) {
                return;
            }
            float fade = Mth.clamp(state instanceof State s ? s.fade : 1.0f, 0.0f, 1.0f);
            float pulse = 0.5f + Mth.sin(state.ageInTicks * 0.08f) * 0.06f;
            collector.order(1).submitModel(this.getParentModel(), state, poseStack, WildHuntRenderer.this.sheen, light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(fade * pulse * 255.0f), 0xB8E4FF), null, state.outlineColor);
            collector.order(2).submitModel(this.getParentModel(), state, poseStack, WildHuntRenderer.this.glow, light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(fade * 255.0f), 0xFFFFFF), null, state.outlineColor);
        }
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return this.texture;
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.swingAnimation);
        if (state instanceof State s) {
            s.pose = entity.shownPose();
            s.amount = entity.poseAmount(partialTicks);
            s.gallop = entity.gallop(partialTicks);
            s.pitch = entity.flightPitch(partialTicks);
            float death = state.deathTime > 0.0f ? Mth.clamp(1.0f - state.deathTime / 20.0f, 0.0f, 1.0f) : 1.0f;
            s.fade = entity.fade(partialTicks) * death;
            s.huntsman = entity instanceof WildHuntsmanEntity;
        }
        state.scale *= this.size;
    }

    /** Im Flug neigt sich das Ross: steigt es, hebt es die Brust, stürzt es, senkt es den Kopf. Im Tod kippt es nicht um. */
    @Override
    protected void setupRotations(CreatureRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        float death = state.deathTime;
        state.deathTime = 0.0f;
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        state.deathTime = death;
        if (state instanceof State s && Math.abs(s.pitch) > 0.01f) {
            poseStack.translate(0.0f, 1.0f, 0.0f);
            poseStack.rotateDegrees(Axis.XP, s.pitch);
            poseStack.translate(0.0f, -1.0f, 0.0f);
        }
    }

    @Override
    protected @Nullable RenderType getRenderType(CreatureRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        if (!isBodyVisible && !forceTransparent && !appearGlowing) {
            return null;
        }
        return appearGlowing && !isBodyVisible ? RenderTypes.outline(this.texture) : RenderTypes.entityTranslucent(this.texture);
    }

    @Override
    protected int getModelTint(CreatureRenderState state) {
        float fade = state instanceof State s ? s.fade : 1.0f;
        return ARGB.color(Math.round(Mth.clamp(fade, 0.0f, 1.0f) * 235.0f), 0xFFFFFF);
    }

    /** Geister leuchten von innen. */
    @Override
    protected int getBlockLightLevel(T entity, BlockPos pos) {
        return 15;
    }
}
