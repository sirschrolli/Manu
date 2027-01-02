package io.github.sirschrolli.kingdomsatwar.client.festival;

import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFlightEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Rite;
import io.github.sirschrolli.kingdomsatwar.network.CrownScenePayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die eigene Krönung als kleiner Film (seit 2.0): Die Kamera fliegt durch den Thronsaal, während der König auf seinem Thron sitzt. Die Schnitte liegen auf den Takten der Musik. Esc oder
 * Leertaste: Er sieht sie mit eigenen Augen (die Feier geht weiter).
 */
public class CrownScreen extends Screen {
    private final CrownScenePayload scene;
    private @Nullable Marker camera;
    private boolean hudWasHidden;
    private CameraType view = CameraType.FIRST_PERSON;
    private int shot = -1;
    private boolean clean;

    public CrownScreen(CrownScenePayload scene) {
        super(Component.translatable("crown.kingdomsatwar.film"));
        this.scene = scene;
    }

    private float time(float partial) {
        return this.minecraft.level == null ? 0.0f : this.minecraft.level.getGameTime() - this.scene.start() + partial;
    }

    @Override
    protected void init() {
        if (this.camera != null || this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        this.camera = new Marker(EntityTypes.MARKER, this.minecraft.level);
        this.view = this.minecraft.options.getCameraType();
        this.minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        this.fly();
        this.minecraft.setCameraEntity(this.camera);
        this.hudWasHidden = this.minecraft.gui.hud.isHidden();
        if (!this.hudWasHidden) {
            this.minecraft.gui.hud.toggle();
        }
    }

    @Override
    public void tick() {
        Entity king = this.who(this.scene.crowned());
        if (this.minecraft.level == null || this.minecraft.player == null || this.time(0.0f) > Rite.OVER - 4 || this.time(0.0f) > 20.0f && (king == null || king.getVehicle() == null)) {
            this.onClose();                                                                     // (die Feier ist vorbei, oder er ist aufgestanden)
            return;
        }
        this.fly();
    }

    // =====================================================================================
    // Die Kamera
    // =====================================================================================

    private Vec3 at(double d, double s, double h) {
        Vec3 ahead = new Vec3(this.scene.facing().getStepX(), 0.0, this.scene.facing().getStepZ());
        Vec3 beside = new Vec3(-ahead.z, 0.0, ahead.x);
        Vec3 throne = Vec3.atBottomCenterOf(this.scene.throne());
        return new Vec3(throne.x, this.scene.floor(), throne.z).add(ahead.scale(d)).add(beside.scale(s)).add(0.0, h, 0.0);
    }

    private @Nullable Entity who(int id) {
        return this.minecraft.level == null || id == 0 ? null : this.minecraft.level.getEntity(id);
    }

    private static double ease(double t) {
        double c = Mth.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    /** Wo die Kamera zu dieser Zeit steht und wohin sie schaut. */
    private Vec3[] look(int shot, float t) {
        double length = this.scene.length();
        double throne = this.scene.throne().getY() - this.scene.floor();
        Entity king = this.who(this.scene.crowned());
        Entity page = this.who(this.scene.page());
        Entity herald = this.who(this.scene.herald());
        Vec3 head = king == null ? this.at(0.0, 0.0, throne + 1.7) : king.getEyePosition();
        Vec3 ahead = this.at(1.0, 0.0, 0.0).subtract(this.at(0.0, 0.0, 0.0));
        Vec3 beside = this.at(0.0, 1.0, 0.0).subtract(this.at(0.0, 0.0, 0.0));
        int from = CUTS[shot];
        int to = shot + 1 < CUTS.length ? CUTS[shot + 1] : Rite.OVER;
        double u = ease((t - from) / (to - from));
        Vec3 carried = page == null ? this.at(Math.min(length, 9.0), 0.0, 1.0) : page.position().add(0.0, 0.95, 0.0);
        return switch (shot) {
            case 0 -> new Vec3[] {this.at(length - 1.4, 0.0, 3.9).lerp(this.at(length - 6.0, 0.0, 3.1), u), head};
            case 1 -> new Vec3[] {this.at(6.9, 0.5, 1.75).lerp(this.at(6.1, 0.1, 1.7), u), herald == null ? head : herald.getEyePosition().subtract(0.0, 0.1, 0.0)};
            case 2 -> new Vec3[] {this.at(9.0, 3.3, 2.4).lerp(this.at(5.6, 2.9, 2.9), u), head.subtract(0.0, 0.15, 0.0)};
            case 3 -> new Vec3[] {this.at(4.6, -1.4, 2.2).lerp(this.at(4.0, -1.1, 1.9), u), carried.lerp(this.at(length, 0.0, 1.2), 0.35)};
            case 4 -> new Vec3[] {carried.subtract(ahead.scale(1.75 - 0.25 * u)).add(beside.scale(0.95)).add(0.0, 0.42, 0.0), carried.subtract(ahead.scale(0.2))};
            case 5 -> new Vec3[] {carried.add(ahead.scale(2.5)).add(beside.scale(0.75)).add(0.0, 1.1, 0.0), head.subtract(0.0, 0.2, 0.0)};
            case 6 -> {
                Vec3 crown = this.crown(head);
                yield new Vec3[] {this.at(2.9, 1.25, throne + 1.75).lerp(this.at(2.35, 1.0, throne + 1.85), u), head.lerp(crown, 0.55)};
            }
            case 7 -> new Vec3[] {this.at(2.7, 0.3, throne + 1.7).lerp(this.at(Math.max(6.0, Math.min(length - 2.5, 12.0)), 0.0, 4.9), u), head.subtract(0.0, 0.25 * u, 0.0)};
            default -> new Vec3[] {this.at(1.0, 1.9, throne + 2.5).lerp(this.at(0.6, 1.4, throne + 2.8), u), this.at(length - 2.0, 0.0, 1.3)};
        };
    }

    /** Die Schnitte (Ticks nach dem ersten Ton). */
    private static final int[] CUTS = {0, Rite.SPEAKS, Rite.SPEAKS + 112, Rite.SPEAKS + 208, Rite.BRINGS + 64, Rite.BRINGS + 138, Rite.RISES + 4, Rite.CROWNED + 10, Rite.CROWNED + 138};

    private Vec3 crown(Vec3 head) {
        if (this.minecraft.level != null) {
            List<CrownFlightEntity> flying = this.minecraft.level.getEntitiesOfClass(CrownFlightEntity.class, new AABB(head, head).inflate(8.0));
            if (!flying.isEmpty()) {
                return flying.getFirst().place(0.0f);
            }
        }
        return head.add(0.0, 0.25, 0.0);
    }

    private void fly() {
        if (this.camera == null || this.minecraft.level == null) {
            return;
        }
        float t = Math.max(0.0f, this.time(0.0f));
        int now = 0;
        while (now + 1 < CUTS.length && t >= CUTS[now + 1]) {
            now++;
        }
        boolean cut = now != this.shot;
        this.shot = now;
        Vec3[] look = this.look(now, t);
        Vec3 pos = this.free(look[0], look[1]);
        Vec3 way = look[1].subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        if (cut) {
            this.camera.snapTo(pos.x, pos.y, pos.z, yaw, pitch);
            return;
        }
        this.camera.setOldPosAndRot();
        this.camera.setPos(pos.lerp(this.camera.position(), 0.25));
        float turned = this.camera.getYRot() + Mth.wrapDegrees(yaw - this.camera.getYRot()) * 0.4f;
        this.camera.setYRot(turned);
        this.camera.setXRot(this.camera.getXRot() + (pitch - this.camera.getXRot()) * 0.4f);
    }

    /** Vor einer Wand oder Säule bleibt die Kamera stehen. */
    private Vec3 free(Vec3 pos, Vec3 target) {
        Vec3 middle = new Vec3(Mth.lerp(0.6, pos.x, target.x), Math.max(pos.y, this.scene.floor() + 1.2), Mth.lerp(0.6, pos.z, target.z));
        HitResult hit = this.minecraft.level.clip(new ClipContext(middle, pos, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? pos : hit.getLocation().lerp(middle, 0.3 / Math.max(0.3, hit.getLocation().distanceTo(middle)));
    }

    // =====================================================================================
    // Das Bild
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // kein Menühintergrund: die Welt bleibt sichtbar
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        float t = this.time(a);
        int w = this.width;
        int h = this.height;
        float open = (float) ease(t / 30.0);
        int bar = Math.round(h * 0.11f * open);
        int lower = Math.round(h * 0.16f * open);
        graphics.fill(0, 0, w, bar, 0xFF000000);
        graphics.fill(0, h - lower, w, h, 0xFF000000);
        float scale = Mth.clamp(w / 480.0f, 1.0f, 3.0f);
        CrownClient.line(graphics, this.font, this.scene, t, w / 2, h - Math.round(h * 0.08f) - 1, scale);
        // der Name des Königs, sobald die Krone sitzt
        float title = Math.min(Mth.clamp((t - Rite.CROWNED - 3.0f) / 9.0f, 0.0f, 1.0f), Mth.clamp((Rite.STANDS - 2.0f - t) / 12.0f, 0.0f, 1.0f));
        if (title > 0.03f && this.minecraft.player != null) {
            Entity king = this.who(this.scene.crowned());
            Component name = Component.translatable("crown.kingdomsatwar.film.title", (king == null ? this.minecraft.player : king).getName()).withStyle(ChatFormatting.BOLD);
            graphics.pose().pushMatrix();
            graphics.pose().translate(w / 2.0f, h * 0.20f);
            float big = Math.min(scale * 2.1f, (w * 0.9f) / Math.max(1, this.font.width(name)));
            graphics.pose().scale(big, big);
            graphics.centeredText(this.font, name, 0, 0, ARGB.color(title, 0xFFFFD35A));
            graphics.pose().popMatrix();
        }
        // am Anfang, bei jedem Schnitt und am Ende ein Hauch Schwarz; die Krönung selbst ist ein Blitz
        float black = Math.max(1.0f - t / 12.0f, (t - (Rite.OVER - 16.0f)) / 12.0f);
        for (int i = 1; i < CUTS.length; i++) {
            black = Math.max(black, 0.55f - Math.abs(t - CUTS[i]) / 5.0f);
        }
        if (black > 0.01f) {
            graphics.fill(0, 0, w, h, ARGB.black(Mth.clamp(black, 0.0f, 1.0f)));
        }
        float flash = t < Rite.CROWNED ? 0.0f : 0.75f - (t - Rite.CROWNED) / 16.0f;
        if (flash > 0.01f) {
            graphics.fill(0, 0, w, h, ARGB.color(Math.round(flash * 255.0f), 0xFF, 0xF0, 0xC8));
        }
        Component skip = Component.translatable("crown.kingdomsatwar.film.skip");
        graphics.text(this.font, skip, w - this.font.width(skip) - 8, Math.max(3, bar / 2 - 4), 0xFF7A705E, false);
    }

    // =====================================================================================
    // Bedienung und Aufräumen
    // =====================================================================================

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        if (this.clean) {
            return;
        }
        this.clean = true;
        this.minecraft.options.setCameraType(this.view);
        if (this.minecraft.player != null) {
            this.minecraft.setCameraEntity(this.minecraft.player);
        }
        if (!this.hudWasHidden && this.minecraft.gui.hud.isHidden()) {
            this.minecraft.gui.hud.toggle();
        }
    }
}
