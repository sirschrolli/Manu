package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.games.Fighter;
import io.github.sirschrolli.kingdomsatwar.games.GladiatorEntity;
import io.github.sirschrolli.kingdomsatwar.games.ThrownAxeEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jspecify.annotations.Nullable;

/** Zeichnet die Kämpfer der Großen Arena und ihren Meister (seit 2.0): aus dem Kleiderschrank der Truppen, dazu, was nur sie tragen – Kessel, Eberkopf, Löwenmähne, Brotschieber. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class GladiatorRenderer extends WardrobeRenderer<GladiatorEntity> {
    public GladiatorRenderer(EntityRendererProvider.Context context) {
        super(context, ModModelLayers.TROOP_ARENA, TroopModel.Part.ARENA);
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArenaGames.GLADIATOR.get(), GladiatorRenderer::new);
        event.registerEntityRenderer(ArenaGames.THROWN_AXE.get(), Axe::new);
    }

    @Override
    @Nullable String weapon(GladiatorEntity fighter) {
        return null;                                                                           // (seine Waffe gehört zu seiner Kluft)
    }

    @Override
    TroopLook dress(GladiatorEntity fighter, TroopRenderState state, String kind, @Nullable String weapon) {
        Fighter who = fighter.who();
        TroopLook look = TroopLook.fighter(who.id, kind, kind.equals(ASLEEP));
        String palette = "arena_" + who.id;
        state.gear = TroopTextures.wardrobe(palette);
        state.folk = TroopTextures.folk(look.people());
        state.badges = TroopTextures.arena(palette);
        return look;
    }

    @Override
    @Nullable String stance(GladiatorEntity fighter) {
        String stance = fighter.stance();
        return stance.isEmpty() || !fighter.fencingTimes().has(stance) ? null : stance;
    }

    /** Eine Axt der Nordfrau im Flug: dieselbe wie in ihrer Hand, sie überschlägt sich. */
    static final class Axe extends EntityRenderer<ThrownAxeEntity, Axe.State> {
        static final class State extends EntityRenderState {
            @Nullable Identifier texture;
            float yaw;
            float spin;
        }

        private final ModelPart part;

        Axe(EntityRendererProvider.Context context) {
            super(context);
            ModelPart root = context.bakeLayer(ModModelLayers.TROOP_GEAR);
            ModelPart found = root.createPartLookup().apply("wp_axes_weapon_r");
            this.part = found == null ? root : found;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(ThrownAxeEntity axe, State state, float partialTicks) {
            super.extractRenderState(axe, state, partialTicks);
            state.texture = TroopTextures.wardrobe("arena_" + Fighter.NORTH.id);
            state.yaw = axe.getYRot();
            state.spin = (axe.tickCount + partialTicks) * 44.0f;
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.texture != null) {
                stack.pushPose();
                stack.translate(0.0f, 0.2f, 0.0f);
                stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
                stack.rotate(Axis.XP.rotationDegrees(-state.spin));
                stack.scale(0.0625f * 15.0f, 0.0625f * 15.0f, 0.0625f * 15.0f);
                stack.translate(0.0f, 0.36f, 0.0f);
                this.part.resetPose();
                this.part.x = this.part.y = this.part.z = 0.0f;
                this.part.xRot = this.part.yRot = this.part.zRot = 0.0f;
                collector.submitModelPart(this.part, stack, RenderTypes.entityCutout(state.texture), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
                stack.popPose();
            }
            super.submit(state, stack, collector, camera);
        }
    }
}
