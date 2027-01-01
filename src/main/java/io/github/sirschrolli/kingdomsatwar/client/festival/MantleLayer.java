package io.github.sirschrolli.kingdomsatwar.client.festival;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Vector3f;

/**
 * Der Krönungsmantel (seit 2.0) ist echter Stoff: eine Bahn aus Samt, die an den Schultern hängt, im Gehen nachschwingt, sich im Wind bauscht und mit ihrer Schleppe über den Boden zieht.
 * Je Tick wird gerechnet, wo ihre Querreihen sind ({@link Cloth}); gezeichnet wird dazwischen. Oben liegt der Kragen aus Hermelin.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class MantleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** So viele Querreihen hat die Bahn, und so viele Punkte jede Reihe. */
    private static final int ROWS = 11;
    private static final int COLUMNS = 7;
    /** So lang (Blöcke) ist sie: von den Schultern bis zum Boden und noch ein Stück weiter. */
    private static final double LONG = 1.92;
    private static final double LINK = LONG / (ROWS - 1);
    private static final RenderType OUTSIDE = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/crown/mantle.png"));
    private static final RenderType INSIDE = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/crown/mantle_lining.png"));
    private static final ContextKey<Worn> MANTLE = new ContextKey<>(KingdomsAtWar.id("royal_mantle"));
    private static final Map<Player, Cloth> CLOTHS = new WeakHashMap<>();

    /** Was das Bild braucht: die Reihen vom Spieler aus (Welt, ohne Drehung) und der Kragen. */
    private record Worn(float[] rows, ItemStackRenderState collar, boolean armored) {}

    /** Die Bahn: eine Kette aus Punkten in der Welt, oben fest. */
    private static final class Cloth {
        private final double[][] now = new double[ROWS][3];
        private final double[][] old = new double[ROWS][3];
        private int age = -1;

        private void tick(Player player) {
            if (this.age == player.tickCount) {
                return;
            }
            boolean fresh = this.age < 0 || player.tickCount - this.age > 6 || player.position().distanceToSqr(this.now[0][0], this.now[0][1], this.now[0][2]) > 36.0;
            this.age = player.tickCount;
            double yaw = Math.toRadians(player.yBodyRot);
            double bx = Math.sin(yaw);
            double bz = -Math.cos(yaw);
            boolean low = player.getPose() == Pose.CROUCHING;
            double top = player.getY() + (low ? 1.14 : 1.40) * player.getScale();
            double back = low ? 0.02 : 0.15;
            double x = player.getX() + bx * back;
            double z = player.getZ() + bz * back;
            if (fresh) {
                for (int i = 0; i < ROWS; i++) {
                    double down = Math.min(i * LINK, top - player.getY() - 0.03);
                    double trail = i * LINK - down;
                    this.now[i][0] = x + bx * (0.05 * i * LINK + trail);
                    this.now[i][1] = top - down;
                    this.now[i][2] = z + bz * (0.05 * i * LINK + trail);
                    this.old[i] = this.now[i].clone();
                }
                return;
            }
            double ground = player.onGround() || player.getVehicle() != null ? player.getY() + 0.02 : player.getY() - 1.2;
            double gust = player.level().canSeeSky(player.blockPosition()) ? 0.006 : 0.0;
            double w = player.tickCount * 0.07 + player.getId();
            for (int i = 0; i < ROWS; i++) {
                double[] p = this.now[i];
                double[] o = this.old[i];
                double vx = (p[0] - o[0]) * 0.80;
                double vy = (p[1] - o[1]) * 0.86;
                double vz = (p[2] - o[2]) * 0.80;
                boolean lies = p[1] <= ground + 0.03;
                if (lies) {
                    vx *= 0.35;                                                                // (der Stoff reibt am Boden)
                    vz *= 0.35;
                }
                o[0] = p[0];
                o[1] = p[1];
                o[2] = p[2];
                if (i == 0) {
                    p[0] = x;
                    p[1] = top;
                    p[2] = z;
                    continue;
                }
                p[0] += vx + Math.sin(w) * gust * i / ROWS;
                p[1] += vy - 0.062;
                p[2] += vz + Math.cos(w * 0.7) * gust * i / ROWS;
            }
            for (int pass = 0; pass < 7; pass++) {
                for (int i = 1; i < ROWS; i++) {
                    double[] a = this.now[i - 1];
                    double[] b = this.now[i];
                    double dx = b[0] - a[0];
                    double dy = b[1] - a[1];
                    double dz = b[2] - a[2];
                    double length = Math.max(1.0e-5, Math.sqrt(dx * dx + dy * dy + dz * dz));
                    double k = (length - LINK) / length;
                    double first = i == 1 ? 0.0 : 0.5;
                    a[0] += dx * k * first;
                    a[1] += dy * k * first;
                    a[2] += dz * k * first;
                    b[0] -= dx * k * (1.0 - first);
                    b[1] -= dy * k * (1.0 - first);
                    b[2] -= dz * k * (1.0 - first);
                }
                // nicht durch den Rücken und die Beine, nicht durch den Boden
                for (int i = 1; i < ROWS; i++) {
                    double[] p = this.now[i];
                    double behind = (p[0] - player.getX()) * bx + (p[2] - player.getZ()) * bz;
                    double beside = (p[0] - player.getX()) * bz - (p[2] - player.getZ()) * bx;
                    double least = back + 0.012 * i;
                    if (behind < least && Math.abs(beside) < 0.6) {
                        p[0] += bx * (least - behind);
                        p[2] += bz * (least - behind);
                    }
                    if (Math.abs(beside) > 0.34) {
                        // (beim raschen Drehen schwingt sie nicht ganz um ihn herum)
                        double too = beside - Math.copySign(0.34, beside);
                        p[0] -= bz * too * 0.5;
                        p[2] += bx * too * 0.5;
                    }
                    p[1] = Math.max(p[1], ground + 0.004 * (ROWS - i));
                }
            }
        }

        private float[] rows(Vec3 from, float partial) {
            float[] out = new float[ROWS * 3];
            for (int i = 0; i < ROWS; i++) {
                out[i * 3] = (float) (Mth.lerp(partial, this.old[i][0], this.now[i][0]) - from.x);
                out[i * 3 + 1] = (float) (Mth.lerp(partial, this.old[i][1], this.now[i][1]) - from.y);
                out[i * 3 + 2] = (float) (Mth.lerp(partial, this.old[i][2], this.now[i][2]) - from.z);
            }
            return out;
        }
    }

    public MantleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var player = event.getPlayerRenderer(skin);
            if (player != null) {
                player.addLayer(new MantleLayer(player));
            }
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        for (Player player : minecraft.level.players()) {
            if (wears(player)) {
                CLOTHS.computeIfAbsent(player, who -> new Cloth()).tick(player);
            } else if (!CLOTHS.isEmpty()) {
                CLOTHS.remove(player);
            }
        }
    }

    private static boolean wears(Player player) {
        return WornAccessories.of(player).get(AccessorySlot.CLOAK.first()).is(Crowning.ROYAL_MANTLE.get());
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, MantleLayer::mark);
    }

    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Player player) || !(state instanceof AvatarRenderState avatar)) {
            return;
        }
        Cloth cloth = wears(player) ? CLOTHS.get(player) : null;
        if (cloth == null || cloth.age < 0) {
            state.setRenderData(MANTLE, null);
            return;
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(!player.level().tickRateManager().isEntityFrozen(player));
        state.setRenderData(MANTLE, new Worn(cloth.rows(new Vec3(state.x, state.y, state.z), partial), FairParts.part(Minecraft.getInstance().getItemModelResolver(), "mantle_collar", player.level()),
                !avatar.chestEquipment.isEmpty()));
        avatar.showCape = false;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Worn worn = state.getRenderData(MANTLE);
        if (worn == null || state.isInvisible) {
            return;
        }
        PlayerModel model = this.getParentModel();
        float out = worn.armored ? 1.0f : 0.0f;
        // der Kragen liegt auf den Schultern
        pose.pushPose();
        model.body.translateAndRotate(pose);
        pose.translate(0.0f, (-0.9f + (worn.armored ? -0.7f : 0.0f)) / 16.0f, 0.0f);
        pose.rotate(Axis.ZP.rotationDegrees(180.0f));
        float wide = worn.armored ? 0.56f : 0.50f;
        pose.scale(wide, 0.5f, worn.armored ? 0.60f : 0.50f);
        pose.translate(0.0f, 0.5f - 10.0f / 16.0f, 0.0f);                                          // (oben ist er bei zehn Punkten zu Ende)
        worn.collar.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        // die Bahn: aus der Welt zurück in den Raum des Modells (dort zeigt y nach unten, und die Figur ist um ihre Achse gedreht)
        float a = (180.0f - state.bodyRot) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(a);
        float cos = Mth.cos(a);
        float scale = state.scale * 0.9375f;
        Vector3f[] grid = new Vector3f[ROWS * COLUMNS];
        for (int i = 0; i < ROWS; i++) {
            float wx = worn.rows[i * 3];
            float wy = worn.rows[i * 3 + 1];
            float wz = worn.rows[i * 3 + 2];
            // um −a um die senkrechte Achse, dann x und y gespiegelt
            float x = -(wx * cos - wz * sin) / scale;
            float y = -wy / scale + 1.501f;
            float z = (wx * sin + wz * cos) / scale;
            float u = i / (float) (ROWS - 1);
            float half = Mth.lerp(Mth.sqrt(u), 4.3f + out * 0.6f, 9.4f) / 16.0f;
            for (int j = 0; j < COLUMNS; j++) {
                float s = j / (COLUMNS - 1.0f) * 2.0f - 1.0f;
                // Falten: nach unten immer mehr; oben legen sich die Ränder um die Schultern nach vorn
                float fold = Mth.sin(s * 7.4f + 0.6f) * 0.045f * u + Mth.sin(s * 15.0f) * 0.012f * u;
                float hug = -s * s * (0.13f * (1.0f - u) + 0.02f);
                grid[i * COLUMNS + j] = new Vector3f(x + s * half, y, z + fold + hug);
            }
        }
        // die oberste Reihe sitzt fest am Rücken, auch wenn er sich vorbeugt; die nächsten folgen weich
        PoseStack body = new PoseStack();
        model.body.translateAndRotate(body);
        for (int i = 0; i < 3; i++) {
            float keep = 1.0f - i / 3.0f;
            for (int j = 0; j < COLUMNS; j++) {
                float s = j / (COLUMNS - 1.0f) * 2.0f - 1.0f;
                float half = Mth.lerp(Mth.sqrt(i / (float) (ROWS - 1)), 4.3f + out * 0.6f, 9.4f) / 16.0f;
                Vector3f fixed = body.last().pose().transformPosition(new Vector3f(s * half, (0.5f + i * 3.0f) / 16.0f, (2.3f + out + i * 0.35f) / 16.0f - s * s * 0.13f));
                grid[i * COLUMNS + j].lerp(fixed, keep);
            }
        }
        collector.submitCustomGeometry(pose, OUTSIDE, (last, buffer) -> sheet(last, buffer, grid, light, 0.014f, false));
        collector.submitCustomGeometry(pose, INSIDE, (last, buffer) -> sheet(last, buffer, grid, light, -0.014f, true));
    }

    /** Eine Seite des Stoffs, um {@code lift} nach außen gehoben. */
    private static void sheet(PoseStack.Pose pose, VertexConsumer buffer, Vector3f[] grid, int light, float lift, boolean inside) {
        Vector3f[] normals = new Vector3f[grid.length];
        for (int i = 0; i < ROWS; i++) {
            for (int j = 0; j < COLUMNS; j++) {
                Vector3f across = new Vector3f(grid[i * COLUMNS + Math.min(j + 1, COLUMNS - 1)]).sub(grid[i * COLUMNS + Math.max(j - 1, 0)]);
                Vector3f down = new Vector3f(grid[Math.min(i + 1, ROWS - 1) * COLUMNS + j]).sub(grid[Math.max(i - 1, 0) * COLUMNS + j]);
                // (x nach links, y nach unten, z nach hinten: quer × hinab zeigt nach hinten, also nach außen)
                Vector3f n = across.cross(down);
                normals[i * COLUMNS + j] = n.lengthSquared() < 1.0e-9f ? new Vector3f(0.0f, 0.0f, 1.0f) : n.normalize();
            }
        }
        for (int i = 0; i + 1 < ROWS; i++) {
            for (int j = 0; j + 1 < COLUMNS; j++) {
                int a = i * COLUMNS + j;
                int b = a + 1;
                int c = a + COLUMNS + 1;
                int d = a + COLUMNS;
                int[] turn = inside ? new int[] {b, a, d, c} : new int[] {a, b, c, d};
                for (int k : turn) {
                    Vector3f n = normals[k];
                    Vector3f p = grid[k];
                    float u = (k % COLUMNS) / (COLUMNS - 1.0f);
                    float v = (k / COLUMNS) / (ROWS - 1.0f);
                    float sign = inside ? -1.0f : 1.0f;
                    buffer.addVertex(pose, p.x + n.x * lift, p.y + n.y * lift, p.z + n.z * lift).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                            .setNormal(pose, n.x * sign, n.y * sign, n.z * sign);
                }
            }
        }
    }
}
