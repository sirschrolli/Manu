package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenTermsPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.WarState.Stage;
import io.github.sirschrolli.kingdomsatwar.war.WarState.War;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sie belagern die Siedlung (seit 2.0, Teil 10): Statt gleich anzugreifen, legt sich das Heer davor. Drei Posten sperren die anderen Wege, niemand bringt mehr etwas herein, und die Leute essen
 * aus dem Lager der Siedlung. Wer länger zu essen hat, gewinnt: Hat die Siedlung nach drei Tagen noch etwas, ziehen sie meistens ab; hungert sie, stürmen sie. Wer ihre Vorräte verbrennt, bricht
 * den Ring; und am zweiten Tag bietet ein Herold an, gegen Gold abzuziehen. Die Mauern der Siedlung bleiben heil.
 */
final class TownLeaguer {
    /** So viele Tage hält das Heer durch. */
    static final int DAYS = 3;
    private static final int POSTS = 3;
    private static final int PICKET = 5;

    private TownLeaguer() {}

    /** Belagern sie lieber, als gleich zu stürmen? */
    static boolean wanted(ServerLevel level, War war, Town town) {
        return war.attempt == 0 && war.camp != null && war.siege < 0 && !war.supplies.isEmpty() && war.total >= 60 && level.getRandom().nextInt(100) < 45;
    }

    static void surround(ServerLevel level, War war, Town town) {
        war.stage = Stage.SIEGE;
        war.siege = 0;
        war.hunger = 0;
        war.dawn = Math.floorDiv(level.getOverworldClockTime(), WarPlans.DAY);
        war.since = level.getGameTime();
        war.posts.clear();
        double from = war.camp == null ? 0.0 : Math.toDegrees(Math.atan2(war.camp.getZ() - war.banner.getZ(), war.camp.getX() - war.banner.getX()));
        for (int i = 1; i <= POSTS; i++) {
            BlockPos best = null;
            for (int off : new int[] {0, 12, -12, 24, -24, 36, -36}) {
                for (double far : new double[] {town.radius() + 26.0, town.radius() + 34.0, town.radius() + 18.0}) {
                    BlockPos at = best == null ? WarPlans.ring(level, war.banner, (int) Math.round(from) + i * 90 + off, far) : null;
                    if (at != null && Math.abs(at.getY() - war.banner.getY()) < 14) {
                        best = at;
                    }
                }
            }
            if (best != null) {
                WarCamp.post(level, war, best, war.allies.get(war.posts.size() % war.allies.size()));
                war.posts.add(best);
            }
        }
        man(level, war);
        Component title = Component.translatable("war.kingdomsatwar.siege.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        Component subtitle = Component.translatable("war.kingdomsatwar.siege.subtitle", WarPlans.names(war.allies)).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : WarPlans.audience(level, war)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            player.sendSystemMessage(Component.translatable("war.kingdomsatwar.siege.begins", WarPlans.names(war.allies), town.name(), DAYS).withStyle(ChatFormatting.RED));
            player.sendSystemMessage(Component.translatable("war.kingdomsatwar.siege.hint").withStyle(ChatFormatting.GRAY));
        }
        level.playSound(null, war.banner, ModSounds.TROOP_HORN_ADVANCE.get(), SoundSource.HOSTILE, 5.0f, 0.75f);
        WarPlans.save(level);
        KingdomsAtWar.LOGGER.info("{} wird belagert ({} Krieger, {} Posten)", town.name(), war.total, war.posts.size());
    }

    /** Besetzt die Posten an den Wegen (jeden Morgen kommen neue Leute aus dem Lager). */
    private static void man(ServerLevel level, War war) {
        WarriorRole[] roles = {WarriorRole.FOOTMAN, WarriorRole.CROSSBOWMAN, WarriorRole.HALBERDIER, WarriorRole.FOOTMAN, WarriorRole.ARCHER};
        for (int i = 0; i < war.posts.size(); i++) {
            BlockPos post = war.posts.get(i);
            List<RealmWarriorEntity> there = level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(post).inflate(30.0, 16.0, 30.0), man -> man.isAlive() && war.id.equals(man.raid()));
            for (int k = there.size(); k < PICKET && war.men.size() < war.total - war.fallen; k++) {
                double a = k * 2.0 * Math.PI / PICKET;
                BlockPos at = WarPlans.ground(level, post.offset((int) Math.round(Math.cos(a) * 3.0), 0, (int) Math.round(Math.sin(a) * 3.0)));
                RealmWarriorEntity man = at == null ? null : WarPlans.muster(level, war, roles[k % roles.length], war.allies.get(i % war.allies.size()), at);
                if (man != null) {
                    man.setRaidGoal(at);
                }
            }
        }
    }

    static int eaters(ServerLevel level, War war, Town town) {
        int soldiers = level.getEntitiesOfClass(SoldierEntity.class, new AABB(war.banner).inflate(town.radius() + 12.0, 40.0, town.radius() + 12.0),
                soldier -> soldier.isAlive() && war.player.equals(soldier.getOwnerId())).size();
        return town.residents().size() + soldiers;
    }

    static void tick(ServerLevel level, War war, Town town) {
        long now = level.getGameTime();
        WarPlans.updateBar(level, war);
        // ihre eigenen Vorräte sind ihre schwache Stelle
        if (war.camp != null && WarCamp.burnt(level, war) > 0) {
            WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.siege.burnt", war.supplies.size()).withStyle(ChatFormatting.GREEN));
            if (war.supplies.isEmpty()) {
                WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.siege.broken", WarPlans.names(war.allies)).withStyle(ChatFormatting.GREEN));
                leave(level, war, town);
                return;
            }
            WarPlans.save(level);
        }
        if (WarPlans.present(level, war, 220.0) == null) {
            if (now > war.since + WarPlans.PATIENCE * 2L) {
                WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.leaves", WarPlans.names(war.allies)).withStyle(ChatFormatting.GRAY));
                WarPlans.cancel(level, war);
            } else {
                war.dawn = Math.floorDiv(level.getOverworldClockTime(), WarPlans.DAY);            // (ohne Herrn vergeht kein Tag)
            }
            return;
        }
        war.since = now;
        long clock = level.getOverworldClockTime();
        long day = Math.floorDiv(clock, WarPlans.DAY);
        if (day != war.dawn && Math.floorMod(clock, WarPlans.DAY) < 12000L) {
            war.dawn = day;
            dawn(level, war, town);
        }
    }

    /** Ein neuer Tag vor den Mauern: Die Leute essen aus dem Lager, draußen verbrauchen sie ihre eigenen Stapel. */
    static void dawn(ServerLevel level, War war, Town town) {
        war.siege++;
        int eaters = eaters(level, war, town);
        int need = eaters * TownFood.MEAL;
        int got = TownFood.take(level, town, need);
        int days = TownFood.days(TownFood.pantry(level, town), eaters);
        boolean hungry = need > 0 && got * 2 < need;
        if (hungry) {
            war.hunger++;
        }
        if (war.siege >= DAYS) {
            // wer hat den längeren Atem?
            boolean storm = war.hunger > 0 || level.getRandom().nextInt(100) < 30;
            if (storm) {
                WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.siege.storm." + (war.hunger > 0 ? "hungry" : "angry"), town.name()).withStyle(ChatFormatting.RED));
                WarPlans.begin(level, war, town);
            } else {
                WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.siege.gives_up", WarPlans.names(war.allies), town.name()).withStyle(ChatFormatting.GREEN));
                leave(level, war, town);
            }
            return;
        }
        WarPlans.tell(level, war, Component.translatable(hungry ? "war.kingdomsatwar.siege.day.hungry" : "war.kingdomsatwar.siege.day", war.siege + 1, town.name(), days)
                .withStyle(hungry ? ChatFormatting.RED : ChatFormatting.GOLD));
        man(level, war);
        if (war.siege == 1) {
            herald(level, war, town);
        }
        WarPlans.save(level);
    }

    /** Sie geben auf: Das zählt als Sieg, und wer durchgehalten hat, bekommt einen Fortschritt dafür. */
    private static void leave(ServerLevel level, War war, Town town) {
        for (ServerPlayer player : WarPlans.audience(level, war)) {
            Achievements.grant(player, "kingdoms/held_out");
        }
        WarPlans.win(level, war, town);
    }

    static int ransom(War war) {
        return 90 + war.total;
    }

    /** Am zweiten Tag kommt ein Herold: Für Gold ziehen sie ab. */
    static @Nullable MessengerEntity herald(ServerLevel level, War war, Town town) {
        ServerPlayer player = WarPlans.present(level, war, town.radius() + 60.0);
        if (player == null || war.camp == null) {
            return null;
        }
        Vec3 way = Vec3.atCenterOf(war.camp).subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
        for (int tries = 0; tries < 18; tries++) {
            double turn = (tries % 2 == 0 ? 1 : -1) * (tries / 2) * 0.35;
            Vec3 there = way.yRot((float) turn).scale(26.0 - tries % 3 * 5.0);
            BlockPos at = WarPlans.ground(level, BlockPos.containing(player.position().add(there)));
            MessengerEntity herald = at == null || Math.abs(at.getY() - player.getY()) > 9.0 ? null
                    : io.github.sirschrolli.kingdomsatwar.registry.Envoys.MESSENGER.get().create(level, EntitySpawnReason.EVENT);
            if (herald == null) {
                continue;
            }
            herald.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
            herald.sue(war.leader(), player, MessengerEntity.RANSOM);
            level.addFreshEntity(herald);
            player.sendSystemMessage(Component.translatable("war.kingdomsatwar.siege.herald", war.leader().shortName()).withStyle(ChatFormatting.YELLOW));
            return herald;
        }
        return null;
    }

    private static @Nullable War of(ServerLevel level, ServerPlayer player, MessengerEntity herald) {
        for (War war : WarPlans.state(level).wars) {
            Town town = Towns.of(level.getServer()).byId(war.town);
            if (war.stage == Stage.SIEGE && war.leader().equals(herald.realm()) && (war.player.equals(player.getUUID()) || town != null && town.mayManage(player.getUUID()))) {
                return war;
            }
        }
        return null;
    }

    static void terms(ServerPlayer player, MessengerEntity herald) {
        ServerLevel level = player.level();
        War war = of(level, player, herald);
        Town town = war == null ? null : Towns.of(level.getServer()).byId(war.town);
        if (war == null || town == null) {
            player.sendOverlayMessage(Component.translatable("feud.kingdomsatwar.messenger.late"));
            herald.answered();
            return;
        }
        ModNetwork.send(player, new OpenTermsPayload(herald.getId(), OpenTermsPayload.TOWN, war.leader().id(), Component.literal(town.name()), ransom(war),
                TownFood.days(TownFood.pantry(level, town), eaters(level, war, town)), Math.max(0, war.total - war.fallen)));
    }

    /** 0: Er zahlt. 1: Er jagt den Herold davon. */
    static void answer(ServerPlayer player, MessengerEntity herald, int choice) {
        ServerLevel level = player.level();
        War war = of(level, player, herald);
        if (war == null) {
            herald.answered();
            return;
        }
        if (choice == 0) {
            if (!Coins.pay(player, ransom(war))) {
                player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(ransom(war))).withStyle(ChatFormatting.RED));
                return;
            }
            herald.answered();
            WarPlans.tell(level, war, Component.translatable("war.kingdomsatwar.siege.paid", WarPlans.names(war.allies), Coins.format(ransom(war))).withStyle(ChatFormatting.YELLOW));
            WarPlans.cancel(level, war);
        } else {
            herald.answered();
            player.sendSystemMessage(Component.translatable("war.kingdomsatwar.siege.refused", herald.realm().shortName()).withStyle(ChatFormatting.GOLD));
        }
    }
}
