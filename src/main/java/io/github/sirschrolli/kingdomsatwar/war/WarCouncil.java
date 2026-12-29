package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Rat der Herrscher (seit 2.0): Vom Mittag bis zum Abend des verabredeten Tages stehen die Verbündeten im Thronsaal des Anführers
 * beisammen und beraten, wie sie den Spieler loswerden. Wer sich hineinschleicht (in den Farben des Reichs, siehe {@link Disguise}) und
 * eine halbe Minute zuhört, kennt danach ihren Plan. Wer entdeckt wird oder zuschlägt, sprengt den Rat: Ein Verbündeter springt ab.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WarCouncil {
    /** Die Gäste sind so gekennzeichnet; sie kämpfen nicht und verschwinden nach dem Rat. */
    static final String GUEST = "kaw_council";
    /** So lange (Ticks) beraten sie. */
    private static final long WINDOW = 8000L;
    /** So nah muss man sein, um etwas zu verstehen, und so lange (Sekunden) zuhören. */
    private static final double EARSHOT = 15.0;
    static final int LISTEN = 30;
    private static final int LINES = 8;

    private WarCouncil() {}

    /** Wo sie sich treffen, so gut man es weiß. */
    static Component where(ServerLevel level, War war, ServerPlayer player) {
        ChunkPos seat = RealmWar.seatChunk(level.getServer().overworld(), war.leader());
        if (seat == null) {
            return Component.translatable("war.kingdomsatwar.council.somewhere", war.leader().shortName());
        }
        int dx = seat.getMiddleBlockX() - player.getBlockX();
        int dz = seat.getMiddleBlockZ() - player.getBlockZ();
        return Component.translatable("war.kingdomsatwar.council.where", war.leader().shortName(), (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz) / 10.0) * 10,
                Reign.compass(dx, dz), seat.getMiddleBlockX(), seat.getMiddleBlockZ());
    }

    static void tick(ServerLevel level, War war) {
        long now = level.getGameTime();
        if (now < war.due - WINDOW || war.disturbed) {
            return;
        }
        RealmCastlePiece piece = RealmWar.castle(level, war.leader());
        if (piece == null) {
            return;
        }
        BlockPos throne = piece.world(piece.plan().throne());
        List<ServerPlayer> players = WarPlans.near(level, throne, 80.0);
        if (players.isEmpty() || !level.isPositionEntityTicking(throne)) {
            return;
        }
        Vec3 table = Vec3.atBottomCenterOf(throne).add(Vec3.atLowerCornerOf(piece.rotation().rotate(Direction.SOUTH).getUnitVec3i()).scale(4.5));
        List<RealmLordEntity> guests = guests(level, throne);
        if (guests.isEmpty()) {
            guests = assemble(level, war, piece, throne);
            if (guests.isEmpty()) {
                return;
            }
        }
        // entdeckt?
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(throne).inflate(44.0, 20.0, 44.0), w -> w.isAlive() && w.getTarget() instanceof ServerPlayer)) {
            if (man.getTarget() instanceof ServerPlayer player && player.distanceToSqr(table) < 40.0 * 40.0) {
                disturb(level, war, player);
                return;
            }
        }
        if (now % 80 < 20) {
            RealmLordEntity speaker = guests.get(level.getRandom().nextInt(guests.size()));
            speaker.perform(level.getRandom().nextBoolean() && speaker.look().moves().has("befehl") ? "befehl" : "droht");
            int line = 1 + (int) (now / 80 % LINES);
            for (ServerPlayer player : players) {
                if (player.distanceToSqr(table) < EARSHOT * EARSHOT) {
                    player.sendSystemMessage(Component.translatable("war.kingdomsatwar.council.line", speaker.rulerName(),
                            Component.translatable("war.kingdomsatwar.council.line." + line, player.getDisplayName())), true);
                }
            }
        }
        for (ServerPlayer player : players) {
            if (player.distanceToSqr(table) < EARSHOT * EARSHOT && (war.known & War.HEARD) == 0 && ++war.heard >= LISTEN) {
                war.known |= War.HEARD;
                player.sendSystemMessage(Component.translatable("war.kingdomsatwar.council.heard").withStyle(ChatFormatting.GREEN));
                player.sendSystemMessage(WarPlans.details(level, war).withStyle(ChatFormatting.GOLD));
                Achievements.grant(player, "kingdoms/war_council");
                WarPlans.save(level);
            }
        }
    }

    static List<RealmLordEntity> guests(ServerLevel level, BlockPos throne) {
        return level.getEntitiesOfClass(RealmLordEntity.class, new AABB(throne).inflate(28.0, 14.0, 28.0), lord -> lord.isAlive() && lord.entityTags().contains(GUEST));
    }

    /** Die Gäste treffen ein: im Halbkreis vor dem Thron, einander zugewandt. */
    private static List<RealmLordEntity> assemble(ServerLevel level, War war, RealmCastlePiece piece, BlockPos throne) {
        List<RealmLordEntity> out = new ArrayList<>();
        for (int i = 1; i < war.allies.size(); i++) {
            if (!(ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.EVENT) instanceof RealmLordEntity lord)) {
                continue;
            }
            Realm realm = war.allies.get(i);
            RealmState.Throne seat = RealmState.of(level).throne(realm);
            Vec3 at = place(level, piece, i, war.allies.size());
            lord.setRealm(realm);
            lord.setHead(seat.reign, seat.grudge);
            float yaw = (float) (Mth.atan2(throne.getZ() + 0.5 - at.z, throne.getX() + 0.5 - at.x) * Mth.RAD_TO_DEG) - 90.0f;
            lord.snapTo(at.x, at.y, at.z, yaw, 0.0f);
            lord.setYBodyRot(yaw);
            lord.setYHeadRot(yaw);
            lord.addTag(GUEST);
            lord.setNoAi(true);
            lord.setPersistenceRequired();
            level.addFreshEntity(lord);
            out.add(lord);
        }
        if (!out.isEmpty()) {
            KingdomsAtWar.LOGGER.info("Der Rat der Herrscher tagt bei {}: {} Gäste", war.leader().id(), out.size());
        }
        return out;
    }

    /** Wo in der Halle dieser Burg der Verbündete Nummer {@code i} (ab 1) von {@code allies} steht: im Halbkreis vor dem Thron. */
    public static Vec3 place(ServerLevel level, RealmCastlePiece piece, int i, int allies) {
        BlockPos throne = piece.world(piece.plan().throne());
        Vec3 forward = Vec3.atLowerCornerOf(piece.rotation().rotate(Direction.SOUTH).getUnitVec3i());
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
        double a = (i - allies * 0.5) * 1.1;
        return room(level, throne, Vec3.atBottomCenterOf(throne).add(side.scale(Math.sin(a) * 2.6)).add(forward.scale(4.5 + Math.cos(a) * 1.4)), forward);
    }

    /** Die Höhe des Bodens hier (der Thron steht auf einem Podest, sie stehen davor). */
    private static double floor(ServerLevel level, BlockPos from) {
        BlockPos at = from;
        for (int i = 0; i < 6 && level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(); i++) {
            at = at.below();
        }
        // (ein Teppich zählt mit seiner eigenen Dicke, nicht als ganzer Block)
        BlockPos under = at.below();
        var shape = level.getBlockState(under).getCollisionShape(level, under);
        return shape.isEmpty() ? at.getY() : under.getY() + shape.max(Direction.Axis.Y);
    }

    /**
     * Ein freier Platz dort oder ein paar Schritte davor und dahinter: Boden der Halle unter den Füßen und Platz für den Kopf (in einem Bergfried ist
     * nach fünf Schritten die Wand), und wo eine Wache steht, stellt sich kein Herrscher hin.
     */
    private static Vec3 room(ServerLevel level, BlockPos throne, Vec3 at, Vec3 forward) {
        Vec3 crowded = null;
        for (double step : new double[] {0.0, 1.3, -1.3, 2.4, -2.4, -3.2}) {
            Vec3 spot = at.add(forward.scale(step));
            double floor = floor(level, BlockPos.containing(spot.x, throne.getY() + 1.0, spot.z));
            AABB body = new AABB(spot.x - 0.35, floor + 0.05, spot.z - 0.35, spot.x + 0.35, floor + 1.95, spot.z + 0.35);
            if (floor > throne.getY() + 0.6 || floor < throne.getY() - 3.0 || !level.noCollision(body)) {
                continue;
            }
            if (level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(spot, spot).inflate(0.7, 3.0, 0.7), man -> man.isAlive()).isEmpty()) {
                return new Vec3(spot.x, floor, spot.z);
            }
            crowded = crowded == null ? new Vec3(spot.x, floor, spot.z) : crowded;
        }
        return crowded == null ? at : crowded;
    }

    /** Der Rat ist geplatzt: Die Gäste eilen davon, einer traut dem Bündnis nicht mehr, und der Krieg verschiebt sich um einen Tag. */
    static void disturb(ServerLevel level, War war, @Nullable ServerPlayer player) {
        if (war.disturbed || war.stage != Stage.COUNCIL) {
            return;
        }
        adjourn(level, war);
        war.disturbed = true;
        war.due += 24000L;
        Component gone = null;
        if (war.allies.size() > 1) {
            gone = war.allies.removeLast().displayName();
        }
        war.total = Math.max(90, Math.round(war.total * 0.75f));
        WarPlans.tell(level, war, gone == null ? Component.translatable("war.kingdomsatwar.council.disturbed").withStyle(ChatFormatting.GREEN)
                : Component.translatable("war.kingdomsatwar.council.disturbed.leaves", gone).withStyle(ChatFormatting.GREEN));
        if (player != null) {
            Achievements.grant(player, "kingdoms/war_council");
            level.playSound(null, player.blockPosition(), ModSounds.SOLDIER_WARCRY.get(), SoundSource.HOSTILE, 1.5f, 0.7f);
        }
        WarPlans.save(level);
    }

    /** Die Gäste gehen nach Hause (falls ihre Halle geladen ist; sonst verschwinden sie beim nächsten Laden). */
    static void adjourn(ServerLevel level, War war) {
        RealmCastlePiece piece = RealmWar.castle(level, war.leader());
        if (piece == null) {
            return;
        }
        for (RealmLordEntity guest : guests(level, piece.world(piece.plan().throne()))) {
            WarPlans.puff(level, guest.position());
            guest.discard();
        }
    }

    /** Wer die Hand gegen einen Gast erhebt, sprengt den Rat (die Gäste selbst sind unverletzlich – sie lassen sich nicht wehrlos töten). */
    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof RealmLordEntity lord && lord.level() instanceof ServerLevel level && lord.entityTags().contains(GUEST)) {
            event.setCanceled(true);
            if (event.getSource().getEntity() instanceof ServerPlayer player) {
                for (War war : WarPlans.state(level).wars()) {
                    if (war.stage == Stage.COUNCIL && war.allies.contains(lord.realm())) {
                        disturb(level, war, player);
                        return;
                    }
                }
            }
        }
    }

    /** Ein Gast, dessen Rat längst vorbei ist (seine Burg war beim Ende nicht geladen). */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof RealmLordEntity lord && lord.entityTags().contains(GUEST) && event.getLevel() instanceof ServerLevel level
                && level.dimension() == Level.OVERWORLD && WarPlans.state(level).wars().stream().noneMatch(war -> war.stage == Stage.COUNCIL)) {
            event.setCanceled(true);
        }
    }
}
