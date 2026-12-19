package io.github.sirschrolli.kingdomsatwar.client.renderer.biome;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.CompanionBird;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.OwlEntity;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Rabe und Eule (2.5.4): Arten je Bild, in der Kurve geneigt; hockend auf Befehl, die Eule dösend bei Tag. */
public class CompanionBirdRenderer<E extends CompanionBird, M extends EntityModel<CompanionBirdRenderState>>
        extends MobRenderer<E, CompanionBirdRenderState, M> {
    /**
     * Nur für die Vorführung: feste Haltung je Vogel (UUID) – {Zeit in Ticks, Flügelschlag 0..1 (NaN: wie er fliegt), Kopfdrehung
     * gegen den Leib in Grad (fehlt oder NaN: wie er schaut; sonst bleibt der Leib, wohin das Tier gestellt ist)}.
     */
    public static final Map<UUID, float[]> DEV_POSE = new ConcurrentHashMap<>();

    private final Identifier[] textures;

    public CompanionBirdRenderer(EntityRendererProvider.Context context, M model, float shadow, Identifier... textures) {
        super(context, model, shadow);
        this.textures = textures;
    }

    @Override
    public Identifier getTextureLocation(CompanionBirdRenderState state) {
        return this.textures[Math.floorMod(state.variant, this.textures.length)];
    }

    @Override
    protected void scale(CompanionBirdRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(state.ageScale, state.ageScale, state.ageScale);
        }
    }

    @Override
    public CompanionBirdRenderState createRenderState() {
        return new CompanionBirdRenderState();
    }

    @Override
    public void extractRenderState(E entity, CompanionBirdRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.variant = entity.getVariant();
        float[] dev = DEV_POSE.get(entity.getUUID());
        if (dev != null) {
            state.ageInTicks = dev[0];
        }
        float age = state.ageInTicks;
        boolean flying = entity.isFlying() && !entity.isInWater();
        state.fly = Anim.follow(entity, 0, flying ? 1.0f : 0.0f, age, 6.0f);
        double vy = entity.getY() - entity.yo;
        float wantFlap = vy > 0.02 || entity.getTarget() != null ? 1.0f
                : vy < -0.04 ? 0.0f : (Mth.sin(age * 0.07f + entity.getId()) > 0.3f ? 0.85f : 0.1f);
        state.flap = Anim.follow(entity, 1, wantFlap, age, 5.0f);
        float turn = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        state.bank = Anim.follow(entity, 2, flying ? Mth.clamp(-turn * 0.09f, -0.7f, 0.7f) : 0.0f, age, 4.0f);
        double flat = Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo);
        state.pitch = Anim.follow(entity, 3, flying ? (float) Mth.clamp(-Math.atan2(vy, Math.max(flat, 0.05)), -0.6, 0.6) : 0.0f, age, 4.0f);
        state.sit = Anim.follow(entity, 4, entity.isInSittingPose() && !flying ? 1.0f : 0.0f, age, 4.0f);
        state.dozing = entity instanceof OwlEntity owl && owl.isDozing();
        state.tame = entity.isTame();
        state.cargo = entity instanceof io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon pigeon ? pigeon.cargoKind() : 0;
        state.call.copyFrom(entity.callAnimation);
        state.peck.copyFrom(entity.peckAnimation);
        if (dev != null && !Float.isNaN(dev[1])) {
            state.flap = dev[1];
        }
        if (dev != null && dev.length > 2 && !Float.isNaN(dev[2])) {
            state.bodyRot = entity.getYRot();
            state.yRot = dev[2];
        }
    }

    @Override
    protected void setupRotations(CompanionBirdRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        if (state.bank != 0.0f) {
            poseStack.translate(0.0f, 0.35f, 0.0f);
            poseStack.rotate(Axis.ZP, state.bank);
            poseStack.translate(0.0f, -0.35f, 0.0f);
        }
    }
}
