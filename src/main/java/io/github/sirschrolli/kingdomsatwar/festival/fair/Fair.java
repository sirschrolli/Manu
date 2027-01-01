package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Was auf einem Festplatz los ist (seit 2.0): ein Tanzboden mit Reigen und Spielleuten, vier Spiele, ein Jongleur und ein Feuerspeier. Was davon Platz findet, entscheidet das Dorf selbst
 * ({@link Ground}); gebaut wird nichts, alles gehört zum {@link FestivalEntity Festplatz} und verschwindet mit ihm. Nicht gespeichert: Wird das Dorf neu geladen, kommen alle wieder.
 */
public final class Fair {
    /** So nah muss jemand sein, damit sich etwas rührt. */
    private static final double NEAR = 72.0;
    private static final int PRIZE = 9;

    final FestivalEntity square;
    final List<Game> games = new ArrayList<>();
    final List<RevellerEntity> artists = new ArrayList<>();
    @Nullable Ring ring;
    /** Das Podest der Spielleute. */
    private @Nullable FairPropEntity podium;
    private boolean laid;
    private boolean awake;
    /** Was jeder heute schon gewonnen hat (Bits je Spiel). */
    private final Map<UUID, Integer> won = new HashMap<>();

    Fair(FestivalEntity square) {
        this.square = square;
    }

    // =====================================================================================
    // Aufbauen
    // =====================================================================================

    private void lay(ServerLevel level) {
        this.laid = true;
        BlockPos center = BlockPos.containing(this.square.position()).below();
        List<AABB> taken = new ArrayList<>();
        // (die geschmückten Masten stehen nur im Bild, aber auch in einem Bild tanzt man nicht durch sie hindurch)
        for (int i = 0; i < this.square.count(); i++) {
            if (this.square.pole(i)) {
                Vec3 pole = this.square.position().add(this.square.poleBase(i));
                taken.add(new AABB(pole, pole).inflate(0.35, 2.0, 0.35));
            }
        }
        RandomSource random = level.getRandom();
        Vec3 floor = Ground.disc(level, center, 3.5, 24.0, taken);
        if (floor != null) {
            this.ring = new Ring(floor);
            double r = this.ring.radius;
            taken.add(new AABB(floor, floor).inflate(r + 2.6, 2.0, r + 2.6));
            for (int i = 0; i < Ring.DANCERS; i++) {
                RevellerEntity who = this.guest(level, "reveller", i % 2 == 0, this.around(level, floor, r + 1.4 + random.nextDouble() * 2.0), random.nextFloat() * 360.0f);
                if (who != null) {
                    who.ring(floor, this.ring.dancers.size(), Ring.DANCERS);
                    this.ring.dancers.add(who);
                }
            }
            // die Spielleute: auf einem Podest am Rand (oder, wo dafür kein Platz ist, am Boden), zum Kreis gewandt
            String[] parts = {"spielt_floete", "spielt_trommel", "spielt_fidel"};
            String[] tools = {"wt_flute", "wt_tabor", "wt_fiddle"};
            double a = Math.atan2(floor.z - this.square.getZ(), floor.x - this.square.getX());
            List<AABB> close = new ArrayList<>(taken);
            close.removeLast();
            close.add(new AABB(floor, floor).inflate(r + 0.7, 2.0, r + 0.7));
            Ground.Plot stand = Ground.find(level, BlockPos.containing(floor).below(), FairProp.PODIUM.width, FairProp.PODIUM.depth, 3, 3.0, 6.5, close, false);
            if (stand != null) {
                taken.add(stand.box(4.4, 3.0));
                this.podium = new FairPropEntity(Fairground.PROP.get(), level);
                this.podium.become(FairProp.PODIUM, stand.turn());
                this.podium.snapTo(stand.at().x, stand.at().y, stand.at().z, 0.0f, 0.0f);
                level.addFreshEntity(this.podium);
            }
            for (int i = 0; i < parts.length; i++) {
                double b = a + (i - 1) * 0.36;
                Vec3 at = stand != null ? Game.at(stand, (i - 1) * 1.15, i == 1 ? 0.25 : -0.05).add(0.0, FairProp.PODIUM.boxHeight, 0.0)
                        : Court.ground(level, floor.add(Math.cos(b) * (r + 1.9), 0.0, Math.sin(b) * (r + 1.9)), 2);
                RevellerEntity who = at == null ? null : this.guest(level, "minstrel", i == 2, at, Game.yaw(floor.subtract(at)));
                if (who != null) {
                    who.led(true);
                    who.lead(at, Game.yaw(floor.subtract(at)));
                    who.part = parts[i];
                    who.tool(tools[i]);
                    this.ring.minstrels.add(who);
                }
            }
        }
        for (FairProp kind : FairProp.GAMES) {
            Ground.Plot plot = Ground.find(level, center, kind.width, kind.depth, kind == FairProp.STRIKER ? 6 : 3, 4.0, kind == FairProp.SACKS ? 42.0 : 32.0, taken, kind != FairProp.STRIKER);
            if (plot != null) {
                taken.add(plot.box(kind.width + 0.8, kind.depth + 0.8));
                this.games.add(this.game(level, kind, plot));
            }
        }
        for (int i = 0; i < 2; i++) {
            Ground.Plot plot = Ground.find(level, center, 3, 3, 3, 3.0, 26.0, taken, false);
            if (plot == null) {
                break;
            }
            taken.add(plot.box(4.0, 4.0));
            RevellerEntity who = this.guest(level, i == 0 ? "juggler" : "fire_eater", false, plot.at(), plot.turn() * 90.0f);
            if (who != null) {
                who.led(true);
                who.lead(plot.at(), plot.turn() * 90.0f);
                who.loop(i == 0 ? "jongliert" : "haelt_fackel", level.getGameTime());
                who.tool(i == 0 ? "" : "wt_torch");
                this.artists.add(who);
            }
        }
        KingdomsAtWar.LOGGER.info("[Dorffeste] {}: {}, Spiele {}, {} Gaukler", this.square.villageName(), floor == null ? "kein Tanzboden" : "Tanzboden",
                this.games.stream().map(game -> game.prop.kind().id()).toList(), this.artists.size());
    }

    private Vec3 around(ServerLevel level, Vec3 center, double far) {
        for (int tries = 0; tries < 10; tries++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            Vec3 at = Court.ground(level, center.add(Math.cos(a) * far, 0.0, Math.sin(a) * far), 2);
            if (at != null) {
                return at;
            }
        }
        return center;
    }

    private Game game(ServerLevel level, FairProp kind, Ground.Plot plot) {
        FairPropEntity prop = new FairPropEntity(Fairground.PROP.get(), level);
        prop.become(kind, plot.turn());
        Vec3 at = switch (kind) {
            case SACKS -> Game.at(plot, 0.0, SackRace.START - 1.5);
            case HORSESHOES -> Game.at(plot, 1.0, Horseshoes.LINE + 0.3);
            case STRIKER -> Game.at(plot, 0.0, -0.9);
            default -> plot.at();
        };
        prop.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(prop);
        Game game = switch (kind) {
            case STRIKER -> new Striker(this, prop, plot);
            case SACKS -> new SackRace(this, prop, plot);
            case HORSESHOES -> new Horseshoes(this, prop, plot);
            default -> new PieContest(this, prop, plot);
        };
        int extra = kind == FairProp.SACKS || kind == FairProp.PIES ? 3 : 0;
        for (int i = 0; i < extra; i++) {
            Vec3 spot = kind == FairProp.SACKS ? game.at((i - 1) * 1.7, SackRace.START - 2.1) : game.at((i - 1) * 1.5, -1.3);
            RevellerEntity who = this.guest(level, "reveller", level.getRandom().nextBoolean(), spot, Game.yaw(Revel.ahead(plot.turn())));
            if (who != null) {
                game.people.add(who);
            }
        }
        return game;
    }

    private @Nullable RevellerEntity guest(ServerLevel level, String trade, boolean female, Vec3 at, float yaw) {
        RevellerEntity who = Fairground.REVELLER.get().create(level, EntitySpawnReason.EVENT);
        if (who == null) {
            return null;
        }
        who.become(trade, TownNames.citizen(level.getRandom(), female), female, null);
        who.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        level.addFreshEntity(who);
        return who;
    }

    // =====================================================================================
    // Jeden Tick
    // =====================================================================================

    void tick(ServerLevel level) {
        if (level.getGameTime() % 20 == 3 || !this.laid) {
            this.awake = level.getNearestPlayer(this.square.getX(), this.square.getY(), this.square.getZ(), NEAR, false) != null;
        }
        if (!this.awake) {
            return;
        }
        if (this.laid && level.getGameTime() % 100 == 57 && this.gone()) {
            this.over(level);                                                                  // (ein Stück des Dorfs war nicht geladen: alle noch einmal)
            this.laid = false;
        }
        if (!this.laid) {
            this.lay(level);
        }
        if (this.ring != null) {
            this.ring.tick(level);
        }
        for (Game game : this.games) {
            game.tick(level);
        }
        for (RevellerEntity who : this.artists) {
            if (who.trade().equals("fire_eater")) {
                this.fire(level, who);
            }
        }
    }

    private boolean gone() {
        boolean ring = this.ring != null && (this.ring.dancers.stream().anyMatch(Entity::isRemoved) || this.ring.minstrels.stream().anyMatch(Entity::isRemoved));
        return ring || this.artists.stream().anyMatch(Entity::isRemoved) || this.games.stream().anyMatch(game -> game.prop.isRemoved() || game.people.stream().anyMatch(Entity::isRemoved));
    }

    /** Alle paar Sekunden holt er Luft und speit eine Flamme. */
    private void fire(ServerLevel level, RevellerEntity who) {
        long t = (level.getGameTime() + who.getId() * 31L) % 190L;
        if (t == 0) {
            who.act("speit_feuer");
        } else if (t == 14) {
            level.playSound(null, who, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.8f, 1.1f);
        }
        if (t >= 13 && t < 28) {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, who.getYRot());
            Vec3 mouth = who.position().add(0.0, 1.62, 0.0).add(ahead.scale(1.0));
            RandomSource random = level.getRandom();
            for (int i = 0; i < 5; i++) {
                double speed = 0.16 + random.nextDouble() * 0.16;
                level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 0, ahead.x + (random.nextDouble() - 0.5) * 0.34, 0.30 + (random.nextDouble() - 0.5) * 0.3,
                        ahead.z + (random.nextDouble() - 0.5) * 0.34, speed);
            }
            if (t % 4 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, mouth.x + ahead.x * 1.8, mouth.y + 0.6, mouth.z + ahead.z * 1.8, 2, 0.2, 0.1, 0.2, 0.01);
            }
        }
    }

    // =====================================================================================
    // Wer mitmacht
    // =====================================================================================

    boolean has(Entity entity) {
        if (entity instanceof FairPropEntity) {
            return entity == this.podium || this.games.stream().anyMatch(game -> game.prop == entity);
        }
        return this.artists.contains(entity) || this.ring != null && (this.ring.dancers.contains(entity) || this.ring.minstrels.contains(entity))
                || this.games.stream().anyMatch(game -> game.people.contains(entity));
    }

    /** Ein Spieler spricht einen Festgast an. */
    boolean talk(ServerLevel level, ServerPlayer player, RevellerEntity who) {
        if (this.ring != null && (this.ring.dancers.contains(who) || this.ring.minstrels.contains(who))) {
            return this.ring.join(level, player);
        }
        for (Game game : this.games) {
            if (game.people.contains(who)) {
                game.click(level, player);
                return true;
            }
        }
        if (this.artists.contains(who)) {
            player.sendOverlayMessage(Component.translatable("fair.kingdomsatwar.artist", who.personName()).withStyle(ChatFormatting.GOLD));
            if (who.trade().equals("juggler")) {
                who.act("lacht");
            }
            return true;
        }
        return false;
    }

    @Nullable Game of(FairPropEntity prop) {
        for (Game game : this.games) {
            if (game.prop == prop) {
                return game;
            }
        }
        return null;
    }

    /** Ringsum wird gejubelt. */
    void cheer(ServerLevel level) {
        if (this.ring != null && this.ring.phase == Ring.Phase.REST) {
            for (RevellerEntity who : this.ring.dancers) {
                if (level.getRandom().nextInt(3) > 0) {
                    who.act(level.getRandom().nextBoolean() ? "lacht" : "winkt");
                }
            }
        }
        level.playSound(null, this.square.getX(), this.square.getY(), this.square.getZ(), ModSounds.VENTOR_CROWD.get(), SoundSource.NEUTRAL, 0.9f, 1.05f);
    }

    /** Gewonnen: Beim ersten Mal an diesem Festtag gibt es einen Preis, danach nur noch Beifall. */
    void prize(ServerPlayer player, FairProp kind) {
        int before = this.won.getOrDefault(player.getUUID(), 0);
        int now = before | 1 << kind.ordinal();
        Achievements.grant(player, "adventure/fair_won");
        if (now == before) {
            return;
        }
        this.won.put(player.getUUID(), now);
        ItemStack prize = switch (kind) {
            case SACKS -> new ItemStack(Fairground.FLOWER_WREATH.get());
            case HORSESHOES -> new ItemStack(Fairground.HORSESHOE.get(), 3);
            default -> new ItemStack(Fairground.GINGERBREAD_HEART.get());
        };
        player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.prize", prize.getHoverName().copy().withStyle(ChatFormatting.WHITE), Coins.format(PRIZE)).withStyle(ChatFormatting.GREEN));
        if (!player.getInventory().add(prize)) {
            player.drop(prize, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        Coins.give(player, PRIZE);
        if (FairProp.GAMES.stream().allMatch(game -> (now & 1 << game.ordinal()) != 0)) {
            Achievements.grant(player, "adventure/fair_champion");
        }
    }

    // =====================================================================================
    // Abbauen
    // =====================================================================================

    void over(ServerLevel level) {
        if (this.ring != null) {
            this.ring.over(level);
            this.ring.people().forEach(Entity::discard);
        }
        for (Game game : this.games) {
            game.over(level);
            game.people.forEach(Entity::discard);
            game.prop.discard();
        }
        this.artists.forEach(Entity::discard);
        if (this.podium != null) {
            this.podium.discard();
            this.podium = null;
        }
        this.games.clear();
        this.artists.clear();
        this.ring = null;
    }
}
