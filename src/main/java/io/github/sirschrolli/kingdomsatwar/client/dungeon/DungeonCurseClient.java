package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jspecify.annotations.Nullable;

/**
 * Die neuen Flüche (seit 3.2.10), die nur im Spiel des Spielers wirken: Falsche Richtung (jedes Geräusch kommt von der Gegenseite),
 * Blindes Vertrauen (keine Herzen, keine Keulen), Kein Sprint und – für Gruppen – Misstrauen: Ab und zu sieht man einen Gefährten
 * für ein paar Sekunden als Gegner.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DungeonCurseClient {
    /** Misstrauen: wer gerade als Gegner erscheint (Kennung des Gefährten) – und die Gestalt, die man an seiner Stelle sieht. */
    private record Mask(Mob mob, long until) {}
    private static final Map<Integer, Mask> MASKS = new HashMap<>();
    /** Die Kennungen der Trugbilder (nur im Spiel dieses Spielers – sie dürfen keiner echten in die Quere kommen). */
    private static int nextId = -7_000_000;

    private DungeonCurseClient() {}

    // =====================================================================================
    // Falsche Richtung
    // =====================================================================================

    /** Ein Geräusch, nur an der Gegenseite: alles wie beim echten, bis auf den Ort. */
    private record Mirrored(SoundInstance inner, double x, double z) implements SoundInstance {
        @Override
        public Identifier getIdentifier() {
            return this.inner.getIdentifier();
        }

        @Override
        public @Nullable WeighedSoundEvents getOrResolve(SoundManager manager) {
            return this.inner.getOrResolve(manager);
        }

        @Override
        public @Nullable Sound getSound() {
            return this.inner.getSound();
        }

        @Override
        public @Nullable WeighedSoundEvents getSoundEvent() {
            return this.inner.getSoundEvent();
        }

        @Override
        public SoundSource getSource() {
            return this.inner.getSource();
        }

        @Override
        public boolean isLooping() {
            return this.inner.isLooping();
        }

        @Override
        public boolean isRelative() {
            return this.inner.isRelative();
        }

        @Override
        public int getDelay() {
            return this.inner.getDelay();
        }

        @Override
        public float getVolume() {
            return this.inner.getVolume();
        }

        @Override
        public float getPitch() {
            return this.inner.getPitch();
        }

        @Override
        public double getX() {
            return this.x;
        }

        @Override
        public double getY() {
            return this.inner.getY();
        }

        @Override
        public double getZ() {
            return this.z;
        }

        @Override
        public Attenuation getAttenuation() {
            return this.inner.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return this.inner.canStartSilent();
        }

        @Override
        public boolean canPlaySound() {
            return this.inner.canPlaySound();
        }
    }

    @SubscribeEvent
    static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (sound == null || player == null || sound.isRelative() || sound.getAttenuation() != SoundInstance.Attenuation.LINEAR
                || sound instanceof TickableSoundInstance || sound instanceof Mirrored || player.isCreative()
                || !DungeonBane.under(player, DungeonBane.WRONG_DIRECTION)) {
            return;
        }
        // (gespiegelt an der eigenen Stelle: was vorn klingt, kommt von hinten, was links klingt, von rechts)
        double x = 2.0 * player.getX() - sound.getX();
        double z = 2.0 * player.getZ() - sound.getZ();
        event.setSound(new Mirrored(sound, x, z));
    }

    // =====================================================================================
    // Blindes Vertrauen
    // =====================================================================================

    @SubscribeEvent
    static void onGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) && !event.getName().equals(VanillaGuiLayers.FOOD_LEVEL)) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player != null && !player.isCreative() && DungeonBane.under(player, DungeonBane.BLIND_TRUST)) {
            event.setCanceled(true);
        }
    }

    // =====================================================================================
    // Kein Sprint, Misstrauen
    // =====================================================================================

    @SubscribeEvent
    static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != null && !player.isCreative() && DungeonBane.under(player, DungeonBane.NO_SPRINT)) {
            minecraft.options.keySprint.setDown(false);
            player.setSprinting(false);
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            clear(null);
            return;
        }
        if (player.isSprinting() && !player.isCreative() && DungeonBane.under(player, DungeonBane.NO_SPRINT)) {
            player.setSprinting(false);
        }
        boolean distrust = !player.isCreative() && DungeonBane.under(player, DungeonBane.DISTRUST);
        long now = level.getGameTime();
        // die Masken folgen den Gefährten; abgelaufen (oder der Fluch fort), fallen sie
        Iterator<Map.Entry<Integer, Mask>> it = MASKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Mask> entry = it.next();
            Entity mate = level.getEntity(entry.getKey());
            Mob mob = entry.getValue().mob();
            if (!distrust || mate == null || !mate.isAlive() || now >= entry.getValue().until() || mob.level() != level) {
                level.removeEntity(mob.getId(), Entity.RemovalReason.DISCARDED);
                it.remove();
                continue;
            }
            follow(mob, mate);
        }
        if (!distrust || !MASKS.isEmpty() || player.getRandom().nextInt(1800) != 0) {
            return;
        }
        // ein Gefährte in der Nähe erscheint für vier bis sechs Sekunden als Gegner
        Player mate = null;
        for (Player other : level.players()) {
            if (other != player && other.isAlive() && !other.isSpectator() && other.distanceToSqr(player) < 24 * 24) {
                mate = other;
                break;
            }
        }
        if (mate == null) {
            return;
        }
        Mob mob = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.LOAD);
        if (mob == null) {
            return;
        }
        mob.setId(nextId--);
        mob.setSilent(true);
        mob.setNoAi(true);
        follow(mob, mate);
        mob.xo = mob.getX();
        mob.yo = mob.getY();
        mob.zo = mob.getZ();
        level.addEntity(mob);
        MASKS.put(mate.getId(), new Mask(mob, now + 80 + player.getRandom().nextInt(40)));
    }

    /** Die Maske steht, wo der Gefährte steht, und blickt, wohin er blickt. */
    private static void follow(Mob mob, Entity mate) {
        mob.setPos(mate.getX(), mate.getY(), mate.getZ());
        mob.setYRot(mate.getYRot());
        mob.setXRot(mate.getXRot());
        mob.setYHeadRot(mate.getYHeadRot());
        mob.setYBodyRot(mate instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot : mate.getYRot());
        mob.setDeltaMovement(mate.getDeltaMovement());
    }

    /** Misstrauen: Wer gerade eine Maske trägt, den zeichnet das Spiel nicht – man sieht nur die Maske. */
    @SubscribeEvent
    static void onRenderPlayer(RenderPlayerEvent.Pre<?> event) {
        if (!MASKS.isEmpty() && MASKS.containsKey(event.getRenderState().id)) {
            event.setCanceled(true);
        }
    }

    private static void clear(@Nullable ClientLevel level) {
        if (level != null) {
            for (Mask mask : MASKS.values()) {
                level.removeEntity(mask.mob().getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        MASKS.clear();
    }
}
