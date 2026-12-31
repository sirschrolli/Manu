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
    /** Verschiebung zum gewohnten Platz, Drehung um den Sattel, wie hoch der Reiter über seinen Füßen sitzt und ob er lenkt. */
    private record Seat(float x, float y, float z, Quaternionf turn, float hip, boolean first) {}

    private static final ContextKey<Seat> SEAT = new ContextKey<>(KingdomsAtWar.id("dragon_seat"));
    private static final ContextKey<Boolean> PUSHED = new ContextKey<>(KingdomsAtWar.id("dragon_seat_pushed"));

    private DragonRiders() {}

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {},
                (entity, state) -> {
                    state.setRenderData(SEAT, seat(entity, state.partialTick, state.x, state.y, state.z));
                    if (entity.getVehicle() instanceof DragonEntity dragon && dragon.grips() && state instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState human) {
                        human.isPassenger = false;                                     // (er hängt in den Klauen und sitzt nicht)
                    }
                    if (entity.getVehicle() instanceof DragonEntity dragon && dragon.flight().loops()) {
                        // im Überschlag hält er sich fest und schaut geradeaus, wohin auch immer sein Blick gerade schwenkt
                        state.bodyRot = Mth.rotLerp(state.partialTick, dragon.yBodyRotO, dragon.yBodyRot);
                        state.yRot = 0.0f;
                        state.xRot = 0.0f;
                    }
                });
    }

    /** Wo ein Punkt an {@code rider} wirklich ist, wenn der auf einem Drachen sitzt (sonst: unverändert). */
    static Vec3 lift(LivingEntity rider, Vec3 point, float partial) {
        Vec3 at = rider.getPosition(partial);
        Seat seat = seat(rider, partial, at.x, at.y, at.z);
        if (seat == null) {
            return point;
        }
        Vector3f p = point.subtract(at).toVector3f().sub(0.0f, seat.hip, 0.0f).rotate(seat.turn);
        return at.add(seat.x + p.x, seat.y + p.y, seat.z + p.z);
    }

    /** Wie steil es für {@code rider} gerade hinaufgeht (Grad; im Sturz negativ; 0 im Überschlag und für jeden, der nicht reitet). */
    public static float climb(LivingEntity rider, float partial, float bodyYaw) {
        Vec3 at = rider.getPosition(partial);
        Seat seat = seat(rider, partial, at.x, at.y, at.z);
        if (seat == null) {
            return 0.0f;
        }
        float up = seat.turn.transform(new Vector3f(0.0f, 1.0f, 0.0f)).y;
        float ahead = seat.turn.transform(new Vector3f(-Mth.sin(bodyYaw * Mth.DEG_TO_RAD), 0.0f, Mth.cos(bodyYaw * Mth.DEG_TO_RAD))).y;
        return (float) Math.asin(Mth.clamp(ahead, -1.0f, 1.0f)) * Mth.RAD_TO_DEG * Mth.clamp((up - 0.35f) / 0.35f, 0.0f, 1.0f);
    }

    private static @Nullable Seat seat(LivingEntity rider, float partial, double x, double y, double z) {
        if (!(rider.getVehicle() instanceof DragonEntity dragon) || dragon.grips()
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dragon) instanceof DragonRenderer renderer)) {
            return null;
        }
        DragonPoser poser = renderer.pose(dragon, partial);
        float size = dragon.getScale();
        float yaw = Mth.rotLerp(partial, dragon.yBodyRotO, dragon.yBodyRot);
        Vec3 plain = dragon.seat(dragon.getPassengers().indexOf(rider));
        // vom festen Platz des Spiels zum Sattel: derselbe Punkt, aber am Brustkorb festgemacht
        Vector3f at = poser.seat((float) plain.x, (float) plain.y, (float) plain.z, new Vector3f()).mul(size).rotateY(-yaw * Mth.DEG_TO_RAD);
        Quaternionf turn = new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD).mul(poser.seatTurn(new Quaternionf())).rotateY(yaw * Mth.DEG_TO_RAD);
        float hip = (float) rider.getVehicleAttachmentPoint(dragon).y;
        double dx = Mth.lerp(partial, dragon.xo, dragon.getX()) - x;
        double dy = Mth.lerp(partial, dragon.yo, dragon.getY()) - y;
        double dz = Mth.lerp(partial, dragon.zo, dragon.getZ()) - z;
        return new Seat((float) dx + at.x, (float) dy + at.y, (float) dz + at.z, turn, hip, dragon.getFirstPassenger() == rider);
    }

    /** Wo der Zwergdrache gerade auf der Schulter von {@code owner} sitzt (in der Welt). */
    public static Vec3 perch(LivingEntity owner, boolean right, float partial) {
        float yaw = Mth.rotLerp(partial, owner.yBodyRotO, owner.yBodyRot);
        Vec3 at = owner.getPosition(partial).add(io.github.sirschrolli.kingdomsatwar.entity.dragon.Perch.shoulder(owner, right, yaw, owner.getXRot(partial)));
        return lift(owner, at, partial);
    }

    /** Rittlings: die Beine zu beiden Seiten hinab, wer lenkt, hält sich vorn am Knauf (solange die Arme nichts anderes tun). */
    public static void sit(net.minecraft.client.model.HumanoidModel<?> model, net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        Seat seat = state.getRenderData(SEAT);
        if (seat == null) {
            return;
        }
        float spread = seat.first ? 0.92f : 0.80f;
        model.rightLeg.xRot = -0.86f;
        model.rightLeg.yRot = 0.10f;
        model.rightLeg.zRot = spread;
        model.leftLeg.xRot = -0.86f;
        model.leftLeg.yRot = -0.10f;
        model.leftLeg.zRot = -spread;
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
