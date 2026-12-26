package io.github.sirschrolli.kingdomsatwar.inn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Herberge (seit 3.2.6). Am {@link io.github.sirschrolli.kingdomsatwar.block.inn.InnRegisterBlock Gästebuch} mietet man ein Zimmer
 * für die Nacht ({@link #PRICE} Bronze): Man bekommt einen {@link RoomKeyItem Zimmerschlüssel} und eines der Gästebetten – die Betten
 * im Umkreis des Gästebuchs ({@link #RANGE} Blöcke, senkrecht {@link #HEIGHT}; wie die Pritschen beim Pult des Kerkermeisters). In
 * einem Gästebett schläft nur, wer es gemietet hat. Wer darin die Nacht durchschläft, wacht <b>ausgeruht</b> auf
 * ({@link ModEffects#WELL_RESTED}, einen Tag lang): Er heilt wieder so schnell, als gäbe es die Härte nicht, und bekommt ein Viertel
 * mehr Erfahrung. Danach ist das Zimmer wieder frei, und der Schlüssel bleibt beim Wirt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Inn {
    /** So weit (Blöcke, in jede Richtung; senkrecht {@link #HEIGHT}) vom Gästebuch stehen seine Gästebetten. */
    public static final int RANGE = 12;
    public static final int HEIGHT = 4;
    /** Was ein Zimmer für eine Nacht kostet (Bronze). */
    public static final int PRICE = 6;
    /** So lange ist man ausgeruht (ein Tag). */
    public static final int RESTED_TICKS = 24000;
    /** Um so viel mehr Erfahrung bekommt, wer ausgeruht ist. */
    public static final float RESTED_XP = 1.25f;
    /** So lange nach dem Morgen gilt das Zimmer noch (damit das Aufwachen es noch sieht). */
    private static final long GRACE = 600L;

    /** Wer gerade in seinem gemieteten Gästebett liegt (Spieler → Bett). */
    private static final Map<UUID, BlockPos> SLEEPING = new HashMap<>();

    private Inn() {}

    /**
     * Ein gemietetes Zimmer: das Gästebett (Kopfende) in welcher Welt und bis wann (Tageszeit der Welt – der Morgen nach der Nacht, für
     * die es gemietet ist; wer die Nacht verschläft, springt mit der Zeit dorthin und findet es beim Aufwachen noch gültig).
     */
    public record Room(ResourceKey<Level> level, BlockPos bed, long until) {
        public static final Room NONE = new Room(Level.OVERWORLD, BlockPos.ZERO, 0L);
        public static final Codec<Room> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("level").forGetter(Room::level),
                BlockPos.CODEC.fieldOf("bed").forGetter(Room::bed),
                Codec.LONG.fieldOf("until").forGetter(Room::until)).apply(instance, Room::new));

        /** Gilt das Zimmer in dieser Welt noch? */
        public boolean valid(Level world) {
            return this.until > 0L && world.dimension().equals(this.level) && world.getOverworldClockTime() <= this.until + GRACE;
        }
    }

    // =====================================================================================
    // Das Gästebuch
    // =====================================================================================

    /** Rechtsklick aufs Gästebuch: Wer hier schon ein Zimmer hat, dem zeigt es sein Bett; sonst mietet man eines. */
    public static void use(ServerPlayer player, BlockPos register) {
        ServerLevel level = player.level();
        level.playSound(null, register, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.0f);
        List<BlockPos> beds = beds(level, register);
        Room room = player.getData(ModAttachments.INN_ROOM);
        if (room.valid(level) && beds.contains(room.bed())) {
            show(player, room.bed());
            player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.your_room", beds.indexOf(room.bed()) + 1).withStyle(ChatFormatting.GOLD));
            return;
        }
        if (beds.isEmpty()) {
            player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.no_beds").withStyle(ChatFormatting.RED));
            return;
        }
        BlockPos free = null;
        for (BlockPos bed : beds) {
            if (free(level, bed)) {
                free = bed;
                break;
            }
        }
        if (free == null) {
            player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.full").withStyle(ChatFormatting.RED));
            return;
        }
        if (!Coins.pay(player, PRICE)) {
            player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.price", Coins.format(PRICE)).withStyle(ChatFormatting.RED));
            return;
        }
        int number = beds.indexOf(free) + 1;
        long until = morning(level);
        player.setData(ModAttachments.INN_ROOM, new Room(level.dimension(), free.immutable(), until));
        RoomKeyItem.remove(player);
        ItemStack key = RoomKeyItem.of(number, until);
        if (!player.getInventory().add(key)) {
            player.spawnAtLocation(level, key);
        }
        show(player, free);
        level.playSound(null, register, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7f, 1.6f);
        player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.rented", number, Coins.format(PRICE)).withStyle(ChatFormatting.GREEN));
    }

    /** Die Gästebetten eines Gästebuchs (ihr Kopfende), von unten nach oben und von Nord nach Süd – so haben die Zimmer feste Nummern. */
    public static List<BlockPos> beds(Level level, BlockPos register) {
        List<BlockPos> beds = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(register.offset(-RANGE, -HEIGHT, -RANGE), register.offset(RANGE, HEIGHT, RANGE))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD) {
                beds.add(pos.immutable());
            }
        }
        beds.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(p -> p.getZ()).thenComparingInt(p -> p.getX()));
        return beds;
    }

    /** Das Gästebuch, zu dem dieses Bett (Kopfende) gehört – oder {@code null}: ein gewöhnliches Bett. */
    public static @Nullable BlockPos registerFor(Level level, BlockPos bed) {
        for (BlockPos pos : BlockPos.betweenClosed(bed.offset(-RANGE, -HEIGHT, -RANGE), bed.offset(RANGE, HEIGHT, RANGE))) {
            if (level.getBlockState(pos).is(Inns.INN_REGISTER.get())) {
                return pos.immutable();
            }
        }
        return null;
    }

    /** Ist dieses Gästebett frei – liegt niemand darin, hat es kein Spieler gemietet und kein Reisender für sich? */
    public static boolean free(ServerLevel level, BlockPos bed) {
        BlockState state = level.getBlockState(bed);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.OCCUPIED)) {
            return false;
        }
        for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
            Room room = other.getData(ModAttachments.INN_ROOM);
            if (room.valid(level) && room.bed().equals(bed)) {
                return false;
            }
        }
        return !Travelers.claimed(level, bed);
    }

    /** Der nächste Morgen (Tageszeit), bis zu dem ein jetzt gemietetes Zimmer gilt. */
    static long morning(Level level) {
        long day = level.getOverworldClockTime();
        return (Math.floorDiv(day, 24000L) + 1L) * 24000L;
    }

    /** Zeigt dem Spieler sein Bett: grüne Funken darüber (nur er sieht sie). */
    private static void show(ServerPlayer player, BlockPos bed) {
        player.level().sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, false, bed.getX() + 0.5, bed.getY() + 0.8, bed.getZ() + 0.5,
                14, 0.45, 0.25, 0.45, 0.0);
    }

    // =====================================================================================
    // Schlafen und Aufwachen
    // =====================================================================================

    /** In einem Gästebett schläft nur, wer es gemietet hat. */
    @SubscribeEvent
    static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos bed = event.getPos();
        if (registerFor(level, bed) == null) {
            return;
        }
        Room room = player.getData(ModAttachments.INN_ROOM);
        if (room.valid(level) && room.bed().equals(bed)) {
            SLEEPING.put(player.getUUID(), bed.immutable());
            return;
        }
        if (player.isCreative()) {
            return;
        }
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        player.sendOverlayMessage(Component.translatable(room.valid(level) ? "inn.kingdomsatwar.not_your_bed" : "inn.kingdomsatwar.guest_bed")
                .withStyle(ChatFormatting.RED));
    }

    /** Wer in seinem Zimmer die Nacht durchschläft, wacht ausgeruht auf. Wer vorher aufsteht, nicht. */
    @SubscribeEvent
    static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos bed = SLEEPING.remove(player.getUUID());
        if (bed == null || event.wakeImmediately() || event.updateLevel()) {
            return;
        }
        Room room = player.getData(ModAttachments.INN_ROOM);
        if (room.valid(player.level()) && room.bed().equals(bed)) {
            rest(player);
        }
    }

    /** Die Nacht ist vorbei: ausgeruht, das Zimmer wieder frei, der Schlüssel beim Wirt. */
    public static void rest(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(ModEffects.WELL_RESTED, RESTED_TICKS, 0, false, false, true));
        player.setData(ModAttachments.INN_ROOM, Room.NONE);
        RoomKeyItem.remove(player);
        player.sendSystemMessage(Component.translatable("inn.kingdomsatwar.rested").withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
        Achievements.grant(player, "adventure/inn_rest");
    }

    /** Ausgeruht: ein Viertel mehr Erfahrung von besiegten Gegnern. */
    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() != null && event.getAttackingPlayer().hasEffect(ModEffects.WELL_RESTED)) {
            event.setDroppedExperience(Mth.ceil(event.getDroppedExperience() * RESTED_XP));
        }
    }
}
