package io.github.sirschrolli.kingdomsatwar.client.iridia;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.iridia.IridiaWingsLayer;
import io.github.sirschrolli.kingdomsatwar.iridia.IridiaWings;
import io.github.sirschrolli.kingdomsatwar.network.IridiaWingPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** Iridias Flügel im Spiel: Springen im Gleitflug ist ein Flügelschlag; unter dem Fadenkreuz sieht man, wie viele man noch hat. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class IridiaWingsClient {
    private static final Identifier ICON = KingdomsAtWar.id("textures/gui/iridia/schlag.png");
    private static boolean wasJumping;
    private static boolean wasFlying;
    private static int used;
    private static int wait;

    private IridiaWingsClient() {}

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KingdomsAtWar.id("iridia_wings"), IridiaWingsClient::render);
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var player = event.getPlayerRenderer(skin);
            if (player != null) {
                player.addLayer(new IridiaWingsLayer<>(player));
            }
        }
        if (event.getRenderer(net.minecraft.world.entity.EntityTypes.ARMOR_STAND) instanceof net.minecraft.client.renderer.entity.ArmorStandRenderer stand) {
            stand.addLayer(new IridiaWingsLayer<>(stand));
        }
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, (entity, state) -> {
            if (state instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState && entity.getItemBySlot(EquipmentSlot.CHEST).is(Iridia.WINGS.get())) {
                state.setRenderData(IridiaWingsLayer.CLIMB, (float) (entity.getY() - entity.yo));
                if (state instanceof AvatarRenderState avatar) {
                    avatar.showCape = false;
                }
            }
        });
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            wasJumping = wasFlying = false;
            return;
        }
        boolean jumping = player.input.keyPresses.jump();
        boolean flying = player.isFallFlying();
        wait = Math.max(0, wait - 1);
        if (IridiaWings.rests(player)) {
            used = 0;
        }
        // nur ein neuer Druck, und erst wenn man schon gleitet (der Druck, der das Gleiten beginnt, zählt nicht)
        if (jumping && !wasJumping && flying && wasFlying) {
            beat(player);
        }
        wasJumping = jumping;
        wasFlying = flying;
        for (Player other : mc.level.players()) {
            if (other.isFallFlying() && IridiaWings.wearing(other) && !(other == player && mc.options.getCameraType().isFirstPerson())) {
                trail(other);
            }
        }
    }

    /** Ein Flügelschlag (auch für die Vorführung). Gibt zurück, ob er noch einen hatte. */
    public static boolean beat(LocalPlayer player) {
        if (!player.isFallFlying() || !IridiaWings.wearing(player) || used >= IridiaWings.BEATS || wait > 0) {
            return false;
        }
        used++;
        wait = IridiaWings.BEAT_TICKS;
        player.setDeltaMovement(IridiaWings.beat(player.getDeltaMovement(), player.getLookAngle()));
        player.playSound(Iridia.WINGS_BEAT.get(), 1.0f, 0.92f + 0.08f * used);
        ClientPacketDistributor.sendToServer(IridiaWingPayload.INSTANCE);
        return true;
    }

    private static void trail(Player player) {
        RandomSource random = player.getRandom();
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 motion = player.getDeltaMovement();
        for (int side = -1; side <= 1; side += 2) {
            if (random.nextInt(3) != 0) {
                double out = 0.8 + random.nextDouble() * 0.8;
                player.level().addParticle(ModParticles.FAE_SPARK.get(), player.getX() - Math.cos(yaw) * side * out - motion.x * 0.6, player.getY() + 0.25 - motion.y * 0.6,
                        player.getZ() - Math.sin(yaw) * side * out - motion.z * 0.6, 0.0, -0.01, 0.0);
            }
        }
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isFallFlying() || !IridiaWings.wearing(player)) {
            return;
        }
        int x = g.guiWidth() / 2 - (IridiaWings.BEATS * 11 - 2) / 2;
        int y = g.guiHeight() / 2 + 12;
        for (int i = 0; i < IridiaWings.BEATS; i++) {
            boolean gone = i >= IridiaWings.BEATS - used;
            g.blit(RenderPipelines.GUI_TEXTURED, ICON, x + i * 11, y, gone ? 9.0f : 0.0f, 0.0f, 9, 9, 18, 9);
        }
    }
}
