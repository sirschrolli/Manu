package io.github.sirschrolli.kingdomsatwar.client.vampire;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.wild.WildRenderers;
import io.github.sirschrolli.kingdomsatwar.vampire.BatForm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.ambient.BatModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Fledermausgestalt im Bild (seit 2.1.1): Statt des Spielers zeichnet das Spiel eine große Vampirfledermaus mit glühenden
 * Augen – für alle, die ihn sehen, in jeder Ansicht und auch im Inventar. Sie hält nichts: Rüstung, Gegenstände in den Händen,
 * Rucksack und Namensschild verschwinden mit dem Körper, in der eigenen Sicht ist keine Hand zu sehen und kein Rahmen um den
 * Block vor ihr. Ein Sprung hebt sie vom Boden in die Luft; je schneller sie fliegt, desto weiter neigt sie sich nach vorn.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BatFormClient {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/bat/vampire_form.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/bat/vampire_form_eyes.png"));
    /** So viel größer als eine wilde Vampirfledermaus (deren Modell sie hat). */
    static final float SIZE = 1.35f;

    /** Wie die Fledermaus gerade aussieht: ihr eigener Zustand fürs Modell, wohin sie schaut, wie weit sie sich vorneigt. */
    record Look(BatRenderState bat, float yaw, float tilt) {
    }

    private static final ContextKey<Look> LOOK = new ContextKey<>(KingdomsAtWar.id("bat_form"));
    private static @Nullable BatModel model;

    private BatFormClient() {}

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        model = new BatModel(event.getEntityModels().bakeLayer(WildRenderers.BAT));
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                mark(avatar, state);
            }
        });
    }

    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        if (!BatForm.isBat(entity)) {
            state.setRenderData(LOOK, null);
            return;
        }
        BatRenderState bat = new BatRenderState();
        bat.ageInTicks = state.ageInTicks;
        bat.flyAnimationState.startIfStopped(0);
        float partial = state.partialTick;
        float yaw = Mth.rotLerp(partial, entity.yHeadRotO, entity.getYHeadRot());
        // je schneller sie fliegt, desto weiter neigt sie sich nach vorn
        double dx = entity.getX() - entity.xo;
        double dz = entity.getZ() - entity.zo;
        float speed = (float) Math.sqrt(dx * dx + dz * dz);
        float tilt = 28.0f * Mth.clamp(speed / 0.45f, 0.0f, 1.0f);
        state.setRenderData(LOOK, new Look(bat, yaw, tilt));
        state.nameTag = null;
    }

    /** Statt des Spielers die Fledermaus. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onRender(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Look look = state.getRenderData(LOOK);
        if (look == null || model == null) {
            return;
        }
        event.setCanceled(true);
        if (state.isInvisible) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.rotate(Axis.YP.rotationDegrees(180.0f - look.yaw()));
        pose.translate(0.0f, 0.5f, 0.0f);
        pose.rotate(Axis.XP.rotationDegrees(-look.tilt()));
        pose.translate(0.0f, -0.5f, 0.0f);
        pose.scale(-SIZE, -SIZE, SIZE);
        pose.translate(0.0f, -1.501f, 0.0f);
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        collector.submitModel(model, look.bat(), pose, model.renderType(TEXTURE), state.lightCoords, overlay, state.outlineColor);
        collector.order(1).submitModel(model, look.bat(), pose, GLOW, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }

    /** In der eigenen Sicht: keine Hand, nichts in der Hand (auch nicht für den, der ihr im Dungeon zusieht – seit 3.2.13). */
    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        if (BatForm.isBat(io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonWatchClient.eyes(Minecraft.getInstance()))) {
            event.setCanceled(true);
        }
    }

    /** Die Fledermaus fasst nichts an: kein Rahmen um den Block, auf den sie schaut. */
    @SubscribeEvent
    static void onOutline(net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent event) {
        if (BatForm.isBat(Minecraft.getInstance().player)) {
            event.setCanceled(true);
        }
    }

    /** Ein Sprung hebt die Fledermaus vom Boden (sonst bräuchte es wie im Kreativmodus zwei). */
    @SubscribeEvent
    static void onInput(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && BatForm.isBat(player) && event.getInput().keyPresses.jump()
                && !player.isInWater() && !player.isPassenger()) {
            Abilities abilities = player.getAbilities();
            if (!abilities.flying) {
                abilities.flying = true;
                player.onUpdateAbilities();
            }
        }
    }
}
