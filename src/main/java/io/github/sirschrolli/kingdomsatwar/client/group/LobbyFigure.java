package io.github.sirschrolli.kingdomsatwar.client.group;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Ein Mitspieler als Figur im Fenster (seit 1.0 Beta 17): sein Aussehen und – wenn er in Sichtweite steht – seine Rüstung. Wer bereit ist,
 * reckt sein Schwert in die Höhe. Die Figur gibt es nur im Bild: Sie kommt nie in die Welt, und so sieht man auch, wer weit weg steht.
 */
final class LobbyFigure {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final RemotePlayer body;
    private final int number;
    /** Für die gemalten Freunde auf der Karte: was sie immer tragen. */
    private ItemStack @Nullable [] worn;
    /** Wie weit das Schwert schon oben ist (0 bis 1). */
    private float raised;
    private long last;

    LobbyFigure(ClientLevel level, UUID id, String name, int number) {
        this.body = new RemotePlayer(level, new GameProfile(id, name));
        this.body.setId(-1_300_000_000 - number);   // eine eigene Nummer, damit niemand sie mit einem Wesen der Welt verwechselt
        this.number = number;
    }

    void wear(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        this.worn = new ItemStack[] {head, chest, legs, feet};
    }

    boolean belongsTo(@Nullable ClientLevel level) {
        return this.body.level() == level;
    }

    /**
     * Zeichnet die Figur in das Rechteck, die Füße auf seiner unteren Kante (Koordinaten des echten Bildschirms – ein Maßstab gilt für
     * Figuren nicht). {@code size}: Pixel je Block, {@code turn}: wohin sie sich dreht (Grad, 0: zum Betrachter), {@code ready}: mit
     * erhobenem Schwert, {@code hop}: wie hoch sie gerade hüpft (Blöcke), {@code seconds}: die Uhr für ihre Bewegung.
     */
    void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float size, float turn, boolean ready, float hop, float seconds) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        float dt = this.last == 0L ? 1.0f : Math.min(0.1f, (now - this.last) / 1000.0f);
        this.last = now;
        this.raised = Mth.clamp(this.raised + (ready ? dt : -dt) * 6.0f, 0.0f, 1.0f);
        this.dress(minecraft);

        // (die Figur gehört zu keiner Welt, niemand zählt ihre Ticks: Ihre Uhr ist die der Halle)
        float ticks = 20.0f * (seconds + this.number * 1.37f);
        this.body.tickCount = Mth.floor(ticks);
        EntityRenderState made = minecraft.getEntityRenderDispatcher().getRenderer(this.body).createRenderState(this.body, Mth.frac(ticks));
        made.shadowPieces.clear();
        made.outlineColor = 0;
        made.nameTag = null;
        if (made instanceof AvatarRenderState state) {
            float time = seconds + this.number * 1.37f;
            state.ageInTicks = time * 20.0f;
            state.bodyRot = 180.0f + turn;
            state.yRot = -turn * 0.6f + 7.0f * Mth.sin(time * 0.6f);
            state.xRot = 2.0f + 3.0f * Mth.sin(time * 0.43f + 1.0f);
            state.walkAnimationSpeed = 0.0f;
            state.isCrouching = false;
            state.isPassenger = false;
            state.isSpectator = false;
            state.showHat = true;
            state.showJacket = true;
            state.showLeftPants = true;
            state.showRightPants = true;
            state.showLeftSleeve = true;
            state.showRightSleeve = true;
            state.showCape = true;
            state.scale = 1.0f;
            if (this.raised >= 0.5f) {
                // der Arm schräg nach vorn oben, die Klinge zum Himmel (wie mit einem Fernrohr, nur dass er keins hält)
                state.rightArmPose = HumanoidModel.ArmPose.SPYGLASS;
            }
        }
        Quaternionf rotation = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf tilt = new Quaternionf().rotateX(4.0f * Mth.DEG_TO_RAD);   // ein wenig von oben gesehen
        rotation.mul(tilt);
        Vector3f feet = new Vector3f(0.0f, (y1 - y0) / 2.0f / size - 0.05f - hop, 0.0f);
        g.entity(made, size, feet, rotation, tilt, x0, y0, x1, y1);
    }

    private void dress(Minecraft minecraft) {
        Player real = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(this.body.getUUID());
        for (int i = 0; i < ARMOR.length; i++) {
            this.body.setItemSlot(ARMOR[i], this.worn != null ? this.worn[i] : real == null ? ItemStack.EMPTY : real.getItemBySlot(ARMOR[i]));
        }
        ItemStack own = real == null ? ItemStack.EMPTY : real.getMainHandItem();
        // bereit heißt: Schwert in die Höhe – das eigene, wenn er eines in der Hand hat
        this.body.setItemSlot(EquipmentSlot.MAINHAND, this.raised < 0.5f || own.is(ItemTags.SWORDS) ? own : new ItemStack(Items.IRON_SWORD));
    }
}
