package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Wer auf einem Drachen sitzt, sitzt wirklich im Sattel (seit 2.0): Er hebt und senkt sich mit dem Leib, legt sich mit ihm in die Kurve und neigt sich im
 * Steigflug zurück. Das Spiel selbst kennt nur einen festen Punkt über dem Drachen; hier wird der Reiter von dort an die Stelle gerückt, an der sein Sattel in
 * diesem Bild ist.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DragonRiders {
    /** Verschiebung zum gewohnten Platz, Drehung um den Sattel und wie hoch der Reiter über seinen Füßen sitzt. */
    private record Seat(float x, float y, float z, Quaternionf turn, float hip) {}

    private static final ContextKey<Seat> SEAT = new ContextKey<>(KingdomsAtWar.id("dragon_seat"));
    private static final ContextKey<Boolean> PUSHED = new ContextKey<>(KingdomsAtWar.id("dragon_seat_pushed"));

    private DragonRiders() {}

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {},
                (entity, state) -> state.setRenderData(SEAT, seat(entity, state)));
    }

    private static @Nullable Seat seat(LivingEntity rider, LivingEntityRenderState state) {
        if (!(rider.getVehicle() instanceof DragonEntity dragon)
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dragon) instanceof DragonRenderer renderer)) {
            return null;
        }
        float partial = state.partialTick;
        DragonPoser poser = renderer.pose(dragon, partial);
        float size = dragon.getScale();
        float yaw = Mth.rotLerp(partial, dragon.yBodyRotO, dragon.yBodyRot);
        Vec3 plain = dragon.seat(dragon.getPassengers().indexOf(rider));
        // vom festen Platz des Spiels zum Sattel: derselbe Punkt, aber am Brustkorb festgemacht
        Vector3f at = poser.seat((float) plain.x, (float) plain.y, (float) plain.z, new Vector3f()).mul(size).rotateY(-yaw * Mth.DEG_TO_RAD);
        Quaternionf turn = new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD).mul(poser.seatTurn(new Quaternionf())).rotateY(yaw * Mth.DEG_TO_RAD);
        float hip = (float) rider.getVehicleAttachmentPoint(dragon).y;
        double dx = Mth.lerp(partial, dragon.xo, dragon.getX()) - state.x;
        double dy = Mth.lerp(partial, dragon.yo, dragon.getY()) - state.y;
        double dz = Mth.lerp(partial, dragon.zo, dragon.getZ()) - state.z;
        return new Seat((float) dx + at.x, (float) dy + at.y, (float) dz + at.z, turn, hip);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderPre(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Seat seat = state.getRenderData(SEAT);
        if (seat == null || event.isCanceled()) {
            state.setRenderData(PUSHED, null);
            return;
        }
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(seat.x, seat.y, seat.z);
        stack.rotate(seat.turn);
        stack.translate(0.0f, -seat.hip, 0.0f);
        state.setRenderData(PUSHED, Boolean.TRUE);
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        if (Boolean.TRUE.equals(state.getRenderData(PUSHED))) {
            state.setRenderData(PUSHED, null);
            event.getPoseStack().popPose();
        }
    }
}
