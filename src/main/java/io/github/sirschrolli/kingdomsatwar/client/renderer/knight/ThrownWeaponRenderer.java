package io.github.sirschrolli.kingdomsatwar.client.renderer.knight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Eine geworfene Wurfwaffe (seit 2.5.0): das Modell der Waffe selbst. Messer und Speer fliegen mit der Spitze voran (das Messer
 * überschlägt sich dabei), das Beil wirbelt um seinen schweren Kopf und bleibt mit der Schneide stecken, der Stiel hängt schräg
 * heraus. Die Bola wirbelt flach durch die Luft, liegt flach am Boden – und hängt, wenn sie trifft, um die Beine des Getroffenen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class ThrownWeaponRenderer extends EntityRenderer<ThrownWeaponEntity, ThrownWeaponRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public ThrowingWeaponItem.Kind kind = ThrowingWeaponItem.Kind.KNIFE;
        public float xRot;
        public float yRot;
        public float spin;
        public float shake;
        public float age;
        public boolean stuck;
        public boolean wrapped;
        public float wrapScale = 1.0f;
        public Vec3 offset = Vec3.ZERO;
    }

    /**
     * Das Beil, gesteckt: gewendet und um so viel gedreht, dass die Schneide (nicht der Stiel) ein wenig abwärts im Holz sitzt und der
     * Stiel schräg nach unten hängt.
     */
    private static final float AXE_STUCK = -120.0f;

    private final ItemModelResolver itemModelResolver;
    /**
     * Je Art die Waffe, wie sie gezeichnet wird (der Spieler kennt den Gegenstand des Geschosses nicht, nur die Art), zuletzt der Frostspeer.
     * Erst beim Zeichnen angelegt: Wenn das Spiel startet und diese Klasse entsteht, gibt es noch keine Gegenstände – ein Stapel im
     * Konstruktor ließe das Laden aller Ressourcen scheitern.
     */
    private final ItemStack[] stacks = new ItemStack[ThrowingWeaponItem.Kind.values().length + 1];

    public ThrownWeaponRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Knights.THROWN_WEAPON.get(), ThrownWeaponRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private ItemStack stack(ThrowingWeaponItem.Kind kind, boolean frost) {
        int index = frost ? this.stacks.length - 1 : kind.ordinal();
        if (this.stacks[index] == null) {
            this.stacks[index] = new ItemStack(frost ? DungeonSpoils.FROST_SPEAR.get() : Knights.weapon(kind).get());
        }
        return this.stacks[index];
    }

    @Override
    public void extractRenderState(ThrownWeaponEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        ThrowingWeaponItem.Kind kind = entity.kind();
        state.kind = kind;
        this.itemModelResolver.updateForNonLiving(state.item, this.stack(kind, entity.frost()), ItemDisplayContext.NONE, entity);
        state.xRot = entity.getXRot(partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.stuck = entity.stuck();
        state.age = entity.tickCount + partialTicks;
        state.spin = state.stuck ? 0.0f : state.age * kind.spin;
        state.shake = entity.shakeTime - partialTicks;
        LivingEntity victim = entity.wrapped();
        state.wrapped = victim != null;
        if (victim != null) {
            // genau an den Beinen (nicht einen Tick hinterher)
            state.offset = ThrownWeaponEntity.legs(victim, partialTicks).subtract(entity.getPosition(partialTicks));
            state.wrapScale = Math.max(0.75f, victim.getBbWidth() * 1.5f);
        } else {
            state.offset = Vec3.ZERO;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        if (state.kind == ThrowingWeaponItem.Kind.BOLA) {
            bola(state, poseStack);
        } else {
            blade(state, poseStack);
        }
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** Messer, Beil, Speer: wie ein Pfeil ausgerichtet (+X in Flugrichtung), das Bild schräg (Griff links unten, Spitze rechts oben). */
    private static void blade(State state, PoseStack poseStack) {
        float scale = state.kind.scale;
        poseStack.rotate(Axis.YP.rotationDegrees(state.yRot - 90.0f));
        poseStack.rotate(Axis.ZP.rotationDegrees(state.xRot));
        if (state.shake > 0.0f) {
            // gerade eingeschlagen: sie zittert nach
            poseStack.rotate(Axis.ZP.rotationDegrees(-Mth.sin(state.shake * 3.0f) * state.shake));
        }
        // die Stelle des Bildes, die dort sitzt, wo die Waffe ist (beim Steckenbleiben ein Stück im Block)
        float ax;
        float ay;
        float angle;
        switch (state.kind) {
            case AXE -> {
                // das Beil dreht sich um seinen Kopf; gesteckt sitzt die Schneide im Holz (die Schneide liegt im Bild auf der oberen
                // Seite des Stiels – gewendet hängt der Stiel nach unten statt nach oben)
                ax = 0.03f;
                ay = 0.22f;
                if (state.stuck) {
                    poseStack.rotate(Axis.XP.rotationDegrees(180.0f));
                    angle = AXE_STUCK;
                } else {
                    angle = -45.0f - state.spin;
                }
            }
            case JAVELIN -> {
                ax = 0.3f;
                ay = 0.3f;
                angle = -45.0f;
            }
            default -> {
                ax = 0.25f;
                ay = 0.25f;
                angle = -45.0f - state.spin;
            }
        }
        poseStack.rotate(Axis.ZP.rotationDegrees(angle));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-ax, -ay, 0.0f);
    }

    /** Die Bola: flach (das Bild nach oben), um den Knoten wirbelnd; am Boden liegt sie still, um die Beine dreht sie sich langsam. */
    private static void bola(State state, PoseStack poseStack) {
        float scale = state.wrapped ? state.wrapScale : state.kind.scale;
        poseStack.translate(state.offset.x, state.offset.y + (state.stuck ? 0.07 : 0.0), state.offset.z);
        float turn = state.wrapped ? state.age * 4.0f : state.spin;
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yRot + turn));
        // um die Beine wackelt sie ein wenig, als zerrte der Gefesselte daran
        float tilt = state.wrapped ? 9.0f * Mth.sin(state.age * 0.35f) : 0.0f;
        poseStack.rotate(Axis.XP.rotationDegrees(-90.0f + tilt));
        poseStack.scale(scale, scale, scale);
        // der Knoten (dort treffen sich die Schnüre) in die Mitte
        poseStack.translate(0.03f, -0.09f, 0.0f);
    }
}
