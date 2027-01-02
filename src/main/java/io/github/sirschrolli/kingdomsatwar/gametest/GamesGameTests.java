package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests.TEST_FUNCTIONS;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;

import io.github.sirschrolli.kingdomsatwar.games.Arena;
import io.github.sirschrolli.kingdomsatwar.games.ArenaBook;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPlan;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPropEntity;
import io.github.sirschrolli.kingdomsatwar.games.ArenaTestAccess;
import io.github.sirschrolli.kingdomsatwar.games.Arenas;
import io.github.sirschrolli.kingdomsatwar.games.BeastHunt;
import io.github.sirschrolli.kingdomsatwar.games.CrowdEntity;
import io.github.sirschrolli.kingdomsatwar.games.Fighter;
import io.github.sirschrolli.kingdomsatwar.games.GladiatorEntity;
import io.github.sirschrolli.kingdomsatwar.games.ThrownAxeEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Große Arena (seit 2.0): Sie steht richtig, die Ränge füllen sich, und in ihr stirbt niemand. */
public final class GamesGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD = test("arena_build", GamesGameTests::build);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUEL = test("arena_duel", GamesGameTests::duel);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARTS = test("arena_arts", GamesGameTests::arts);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HUNT = test("arena_hunt", GamesGameTests::hunt);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOURNEY = test("arena_tourney", GamesGameTests::tourney);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TALK = test("arena_talk", GamesGameTests::talk);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN = test("arena_town", GamesGameTests::town);

    private GamesGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, BUILD, "arena_build", 700);
        TownGameTests.own(event, DUEL, "arena_duel", 6000);
        TownGameTests.own(event, ARTS, "arena_arts", 3000);
        TownGameTests.own(event, HUNT, "arena_hunt", 4000);
        TownGameTests.own(event, TOURNEY, "arena_tourney", 12000);
        TownGameTests.own(event, TALK, "arena_talk", 900);
        TownGameTests.own(event, TOWN, "arena_town", 900);
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    /** Ein Feld weit draußen, auf dem eine Arena steht. */
    private record Pit(ServerLevel level, Town.Building building, UUID id, List<long[]> chunks) {
        Arena arena() {
            return Arenas.open(this.level, this.id, this.building);
        }

        boolean loaded() {
            for (long[] c : this.chunks) {
                if (!this.level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack((int) c[0], (int) c[1]))) {
                    return false;
                }
            }
            return true;
        }

        AABB area() {
            return new AABB(this.building.origin()).inflate(46.0);
        }

        <T extends Entity> List<T> all(Class<T> type) {
            return this.level.getEntitiesOfClass(type, this.area(), Entity::isAlive);
        }

        void close() {
            Arenas.shut(this.id);
            this.level.getEntitiesOfClass(Entity.class, this.area(), e -> !(e instanceof Player)).forEach(Entity::discard);
            for (long[] c : this.chunks) {
                this.level.setChunkForced((int) c[0], (int) c[1], false);
            }
        }
    }

    private static Pit field(GameTestHelper helper, int slot, Rotation rotation, int half) {
        ServerLevel level = helper.getLevel();
        BlockPos base = ModGameTests.anchor(helper);
        BlockPos origin = new BlockPos(base.getX() - 9000 - slot * 400, 150, base.getZ() + 9000);
        List<long[]> chunks = new ArrayList<>();
        for (int cx = (origin.getX() - half) >> 4; cx <= (origin.getX() + half) >> 4; cx++) {
            for (int cz = (origin.getZ() - half) >> 4; cz <= (origin.getZ() + half) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                chunks.add(new long[] {cx, cz});
            }
        }
        return new Pit(level, new Town.Building(BuildingType.GRAND_ARENA, origin, rotation, 0, Optional.of(WonderPlans.ARENA), 0), UUID.randomUUID(), chunks);
    }

    private static Pit pit(GameTestHelper helper, int slot, Rotation rotation) {
        Pit pit = field(helper, slot, rotation, 44);
        WonderPlans.blueprint(WonderPlans.ARENA).placeAll(pit.level, pit.building.origin(), rotation);
        return pit;
    }

    private static void loaded(GameTestHelper helper, Pit pit, Runnable then) {
        ModGameTests.await(helper, () -> ModGameTests.awaitLoading(pit.loaded()), 400, () -> "Die Chunks der Arena laden nicht", then);
    }

    private static ServerPlayer player(GameTestHelper helper, Pit pit, Vec3 local) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-arena", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        put(player, pit, local);
        helper.onEachTick(() -> {
            if (!player.isRemoved()) {
                player.doTick();
            }
        });
        return player;
    }

    private static void put(ServerPlayer player, Pit pit, Vec3 local) {
        Vec3 at = ArenaPlan.at(pit.building, local.x, local.y, local.z);
        player.snapTo(at.x, at.y, at.z, ArenaPlan.yaw(pit.building, 0.0f), 0.0f);
        player.connection.resetPosition();
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void strong(ServerPlayer player, double health) {
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        player.setHealth(player.getMaxHealth());
        player.removeAllEffects();
    }

    private static void finish(GameTestHelper helper, Pit pit, ServerPlayer... players) {
        pit.close();
        for (ServerPlayer player : players) {
            ArenaBook.of(helper.getLevel().getServer()).player(helper.getLevel().getServer(), player.getUUID(), ArenaBook.Record.NEW);
        }
        TownGameTests.leave(helper, players);
        helper.succeed();
    }

    private static int bars(Pit pit, int z) {
        int n = 0;
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y < 4; y++) {
                var state = pit.level.getBlockState(ArenaPlan.block(pit.building, x, y, z));
                n += state.is(Blocks.IRON_BARS) || state.is(Blocks.BARRIER) ? 1 : 0;
            }
        }
        return n;
    }

    // =====================================================================================
    // Die Prüfungen
    // =====================================================================================

    /** In jeder Drehung stimmt jede Stelle; die Leute sitzen auf Bänken, die Tore gehen auf und zu, und wird sie geschlossen, bleibt nichts stehen. */
    private static void build(GameTestHelper helper) {
        for (Rotation rotation : Rotation.values()) {
            Town.Building turned = new Town.Building(BuildingType.GRAND_ARENA, new BlockPos(70, 20, -35), rotation, 0, Optional.of(WonderPlans.ARENA), 0);
            for (Vec3 p : new Vec3[] {new Vec3(3.25, 1.0, -7.5), new Vec3(-12.0, 4.5, 2.25), new Vec3(0.0, 0.0, 15.0)}) {
                Vec3 back = ArenaPlan.from(turned, ArenaPlan.at(turned, p.x, p.y, p.z));
                helper.assertTrue(back.distanceTo(p) < 1.0e-6, rotation + ": " + p + " wird zu " + back);
                BlockPos block = ArenaPlan.block(turned, (int) Math.round(p.x), (int) p.y, (int) Math.round(p.z));
                Vec3 middle = ArenaPlan.at(turned, Math.round(p.x), (int) p.y, Math.round(p.z));
                helper.assertTrue(BlockPos.containing(middle.add(0.0, 0.01, 0.0)).equals(block), rotation + ": Der Block zu " + p + " ist " + block + ", nicht " + middle);
            }
        }
        Pit pit = pit(helper, 0, Rotation.COUNTERCLOCKWISE_90);
        ServerPlayer player = player(helper, pit, new Vec3(0.0, 0.05, -20.0));
        loaded(helper, pit, () -> {
            Arena arena = pit.arena();
            int wrong = 0;
            for (ArenaPlan.Seat seat : ArenaPlan.seats()) {
                BlockPos at = ArenaPlan.block(pit.building, seat.x(), seat.y(), seat.z());
                wrong += pit.level.getBlockState(at).isAir() && !pit.level.getBlockState(at.below()).isAir() ? 0 : 1;
            }
            helper.assertTrue(wrong == 0 && ArenaPlan.seats().size() > CrowdEntity.MOST, wrong + " von " + ArenaPlan.seats().size() + " Plätzen sind keine");
            ModGameTests.await(helper, () -> arena.master() != null && pit.all(ArenaPropEntity.class).size() == 3, 60,
                    () -> "Es fehlt etwas: Meister " + arena.master() + ", " + pit.all(ArenaPropEntity.class).size() + " von 3 Dingen", () -> {
                helper.assertTrue(bars(pit, 11) == 9 && bars(pit, -11) == 0, "Der Zwinger ist offen (" + bars(pit, 11) + ") oder das Tor zu (" + bars(pit, -11) + ")");
                ArenaTestAccess.gates(arena, true);
                helper.assertTrue(bars(pit, 11) == 0 && bars(pit, -11) == 0, "Die Gitter gehen nicht auf");
                ArenaTestAccess.gates(arena, false);
                helper.assertTrue(bars(pit, 11) == 9 && bars(pit, -11) == 20, "Die Gitter gehen nicht zu: " + bars(pit, 11) + ", " + bars(pit, -11));
                arena.crowd().fill(300);
                GladiatorEntity master = arena.master();
                helper.assertTrue(arena.around(master) && !arena.onSand(master) && arena.around(player) && !arena.onSand(player), "Er steht falsch: " + arena.local(master.position()));
                helper.assertTrue(!master.hurtServer(pit.level, pit.level.damageSources().playerAttack(player), 50.0f) && master.getHealth() == master.getMaxHealth(), "Den Meister kann man schlagen");
                helper.runAfterDelay(120, () -> {
                    helper.assertTrue(arena.crowd().count() == 300 || arena.bout() == null, "Die Menge fehlt: " + arena.crowd().count());
                    helper.assertTrue(master.onGround() && Math.abs(arena.local(master.position()).y) < 0.6, "Der Meister schwebt: " + arena.local(master.position()));
                    Arenas.shut(pit.id);
                    helper.assertTrue(pit.all(CrowdEntity.class).isEmpty() && pit.all(GladiatorEntity.class).isEmpty() && pit.all(ArenaPropEntity.class).isEmpty(), "Es bleibt etwas stehen");
                    helper.assertTrue(bars(pit, 11) == 9 && bars(pit, -11) == 0, "Die Gitter stehen falsch, wenn niemand mehr da ist");
                    finish(helper, pit, player);
                });
            });
        });
    }

    /** Ein Zweikampf von Anfang bis Ende: Wer verliert, lebt; wer gewinnt, bekommt Geld und steigt auf; und der Besiegte kniet. */
    private static void duel(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        Pit pit = pit(helper, 1, Rotation.CLOCKWISE_90);
        ServerPlayer player = player(helper, pit, new Vec3(0.0, 0.05, -20.0));
        ArenaBook book = ArenaBook.of(pit.level.getServer());
        loaded(helper, pit, () -> {
            Arena arena = pit.arena();
            helper.assertTrue(ArenaTestAccess.duel(arena, player, Fighter.BAKER) && !ArenaTestAccess.duel(arena, player, Fighter.LION), "Zwei Kämpfe zugleich");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(ArenaTestAccess.phase(arena).equals("CALLED") && ArenaTestAccess.gates(arena, false, true), "Es beginnt ohne ihn: " + ArenaTestAccess.phase(arena));
                put(player, pit, new Vec3(0.0, 0.05, -5.4));
                ModGameTests.await(helper, () -> ArenaTestAccess.phase(arena).equals("FIGHTS"), 700, () -> "Der Kampf beginnt nicht: " + ArenaTestAccess.phase(arena) + " "
                        + (ArenaTestAccess.rival(arena) == null ? null : arena.local(ArenaTestAccess.rival(arena).position())), () -> {
                    helper.assertTrue(ArenaTestAccess.gates(arena, false, false), "Ein Tor steht offen");
                    helper.assertTrue(arena.local(ArenaTestAccess.rival(arena).position()).distanceTo(new Vec3(0.0, 0.0, 4.6)) < 1.6, "Er steht falsch: " + arena.local(ArenaTestAccess.rival(arena).position()));
                    ModGameTests.await(helper, () -> !ArenaTestAccess.phase(arena).equals("FIGHTS"), 1500, () -> "Er schlägt ihn nicht: " + player.getHealth() + " " + ArenaTestAccess.rival(arena).swordplay().doing(), () -> {
                        helper.assertTrue(player.isAlive() && player.getHealth() >= player.getMaxHealth() * 0.39f, "Er ist gestorben: " + player.getHealth());
                        helper.assertTrue(book.player(player.getUUID()).rung() == 0, "Verloren und trotzdem aufgestiegen");
                        ModGameTests.await(helper, () -> arena.bout() == null, 900, () -> "Nach der Niederlage ist nicht Schluss: " + ArenaTestAccess.phase(arena), () -> win(helper, pit, arena, player, book));
                    });
                });
            });
        });
    }

    private static void win(GameTestHelper helper, Pit pit, Arena arena, ServerPlayer player, ArenaBook book) {
        helper.assertTrue(pit.all(GladiatorEntity.class).size() == 1 && ArenaTestAccess.gates(arena, false, true), "Er ist noch da, oder die Tore stehen falsch");
        strong(player, 400.0);
        put(player, pit, new Vec3(0.0, 0.05, -5.4));
        ArenaTestAccess.duel(arena, player, Fighter.BAKER);
        ModGameTests.await(helper, () -> ArenaTestAccess.phase(arena).equals("FIGHTS"), 700, () -> "Der zweite Kampf beginnt nicht", () -> {
            int purse = Coins.total(player);
            GladiatorEntity rival = ArenaTestAccess.rival(arena);
            float before = ArenaTestAccess.favour(arena);
            rival.hurtServer(pit.level, pit.level.damageSources().playerAttack(player), 12.0f);
            helper.assertTrue(rival.getHealth() < rival.getMaxHealth() && rival.getHealth() > 1.0f || rival.swordplay().doing().length() > 0, "Er spürt nichts");
            helper.assertTrue(ArenaTestAccess.favour(arena) != before, "Die Menge merkt nichts davon");
            ModGameTests.await(helper, () -> {
                rival.damageCooldownTime = 0;
                rival.hurtServer(pit.level, pit.level.damageSources().playerAttack(player), 60.0f);
                return !ArenaTestAccess.phase(arena).equals("FIGHTS");
            }, 200, () -> "Er ist nicht zu besiegen: " + rival.getHealth(), () -> {
                helper.assertTrue(rival.isAlive() && rival.stance().equals("kniet"), "Er kniet nicht: " + rival.stance());
                helper.assertTrue(Coins.total(player) > purse && book.player(player.getUUID()).rung() == 1, "Kein Preisgeld, kein Aufstieg");
                ModGameTests.await(helper, () -> arena.bout() == null, 900, () -> "Nach dem Sieg ist nicht Schluss: " + ArenaTestAccess.phase(arena), () -> {
                    helper.assertTrue(pit.all(GladiatorEntity.class).size() == 1, "Der Besiegte ist noch da");
                    // wer mitten im Kampf verschwindet, lässt nichts zurück
                    put(player, pit, new Vec3(0.0, 0.05, -5.4));
                    ArenaTestAccess.fight(arena, player, Fighter.FOX, arena.at(new Vec3(0.0, 0.05, 3.0)));
                    put(player, pit, new Vec3(0.0, 0.05, -28.0));
                    ModGameTests.await(helper, () -> arena.bout() == null, 1200, () -> "Er ist fort, und es geht weiter: " + ArenaTestAccess.phase(arena), () -> {
                        helper.assertTrue(pit.all(GladiatorEntity.class).size() == 1 && player.isAlive(), "Der Fuchs ist noch da");
                        finish(helper, pit, player);
                    });
                });
            });
        });
    }

    /** Jede der neun besonderen Künste tut, was sie soll. */
    private static void arts(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        Pit pit = pit(helper, 2, Rotation.NONE);
        ServerPlayer player = player(helper, pit, new Vec3(0.0, 0.05, -2.5));
        loaded(helper, pit, () -> art(helper, pit, player, 0));
    }

    private static void art(GameTestHelper helper, Pit pit, ServerPlayer player, int i) {
        if (i >= Fighter.LADDER.size()) {
            finish(helper, pit, player);
            return;
        }
        Arena arena = pit.arena();
        Fighter who = Fighter.LADDER.get(i);
        strong(player, 600.0);
        put(player, pit, new Vec3(0.0, 0.05, -2.5));
        double far = who == Fighter.NET || who == Fighter.NORTH ? 7.0 : who == Fighter.FOX || who == Fighter.PLUME || who == Fighter.LION ? 5.5 : 3.0;
        GladiatorEntity foe = ArenaTestAccess.fight(arena, player, who, arena.at(new Vec3(0.0, 0.05, -2.5 + far)));
        // jede Bewegung, die er je machen könnte, gibt es auch (sonst stürzte das Spiel mitten im Kampf ab)
        List<String> clips = new ArrayList<>(List.of("taumelt", "kniet_nieder", "kniet", "steht_auf", "gruesst", "jubelt", who == Fighter.LION ? "scheitelhau" : who.special.clip()));
        who.arts.forEach(a -> clips.add(a.clip()));
        if (who.guard > 0.0f) {
            clips.add(foe.fencingTimes().has("blockt") ? "blockt" : "wall");
        }
        clips.removeIf(foe.fencingTimes()::has);
        helper.assertTrue(clips.isEmpty(), who.id + " kennt diese Bewegungen nicht: " + clips);
        double[] high = {0.0};
        helper.runAfterDelay(4, () -> {
            foe.swordplay().show(pit.level, player);
            ModGameTests.await(helper, () -> {
                high[0] = Math.max(high[0], arena.local(foe.position()).y);
                if (who == Fighter.FENCER) {
                    foe.damageCooldownTime = 0;
                    foe.hurtServer(pit.level, pit.level.damageSources().playerAttack(player), 3.0f);
                }
                return proof(pit, foe, player, high[0]);
            }, 130, () -> who.id + ": Seine Kunst wirkt nicht; Leben " + player.getHealth() + ", Höhe " + high[0] + ", tut " + foe.swordplay().doing(), () -> helper.runAfterDelay(45, () -> {
                helper.assertTrue(player.isAlive() && foe.isAlive() && arena.onSand(foe), who.id + " steht nicht mehr auf dem Sand: " + arena.local(foe.position()));
                helper.assertTrue(foe.getHealth() > foe.getMaxHealth() * 0.5f, who.id + " hat sich selbst verletzt: " + foe.getHealth());
                art(helper, pit, player, i + 1);
            }));
        });
    }

    private static boolean proof(Pit pit, GladiatorEntity foe, ServerPlayer player, double high) {
        boolean hurt = player.getHealth() < 599.0f;
        return switch (foe.who()) {
            case BAKER -> player.hasEffect(MobEffects.BLINDNESS) && hurt;
            case KETTLE -> player.hasEffect(MobEffects.NAUSEA) && hurt;
            case NET -> player.hasEffect(MobEffects.SLOWNESS) && hurt;
            case NORTH -> !pit.all(ThrownAxeEntity.class).isEmpty() && hurt;
            case PLUME, LION -> high > 1.4 && hurt;
            case FENCER -> foe.swordplay().doing().equals("windmuehle");
            default -> hurt;
        };
    }

    /** Fünf Runden Bestien: Sie kommen heraus, sie greifen an, sie lassen nichts liegen; und wer fällt, lebt. */
    private static void hunt(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        Pit pit = pit(helper, 3, Rotation.CLOCKWISE_180);
        ServerPlayer player = player(helper, pit, new Vec3(0.0, 0.05, -4.0));
        loaded(helper, pit, () -> {
            strong(player, 1000.0);
            helper.assertTrue(ArenaTestAccess.hunt(pit.arena(), player), "Die Hatz beginnt nicht");
            round(helper, pit, player, 1);
        });
    }

    private static void round(GameTestHelper helper, Pit pit, ServerPlayer player, int n) {
        Arena arena = pit.arena();
        if (!(arena.bout() instanceof BeastHunt hunt)) {
            helper.fail("In Runde " + n + " ist die Hatz schon aus");
            return;
        }
        ModGameTests.await(helper, () -> hunt.round() == n && !hunt.beasts().isEmpty(), 300, () -> "Runde " + n + " beginnt nicht: " + hunt.round(), () -> {
            player.setHealth(player.getMaxHealth());
            ModGameTests.await(helper, () -> player.getHealth() < player.getMaxHealth() - 0.5f, 500, () -> "Runde " + n + ": Keine Bestie greift an: "
                    + hunt.beasts().stream().map(beast -> beast.getType().toShortString() + arena.local(beast.position())).toList(), () ->
                    ModGameTests.await(helper, () -> {
                        for (Mob beast : List.copyOf(hunt.beasts())) {
                            beast.damageCooldownTime = 0;
                            beast.hurtServer(pit.level, pit.level.damageSources().playerAttack(player), 4000.0f);
                        }
                        // (auch die Brut der Spinnen muss fort sein, ehe es weitergeht)
                        return n < BeastHunt.ROUNDS ? hunt.round() > n : hunt.beasts().isEmpty();
                    }, 300, () -> "Runde " + n + ": Sie sind nicht zu besiegen: " + hunt.beasts(), () -> {
                        if (n < BeastHunt.ROUNDS) {
                            round(helper, pit, player, n + 1);
                            return;
                        }
                        ModGameTests.await(helper, () -> arena.bout() == null, 400, () -> "Nach der letzten Runde ist nicht Schluss", () -> {
                            ArenaBook.Record record = ArenaBook.of(pit.level.getServer()).player(player.getUUID());
                            helper.assertTrue(record.hunt() == BeastHunt.ROUNDS && Coins.total(player) > 0, "Nichts aufgeschrieben: " + record);
                            long hides = pit.all(net.minecraft.world.entity.item.ItemEntity.class).stream().filter(item -> item.getItem().is(net.minecraft.world.item.Items.LEATHER)
                                    || item.getItem().is(net.minecraft.world.item.Items.STRING)).count();
                            helper.assertTrue(hides == 0, "Die Bestien lassen etwas fallen: " + hides);
                            // noch einmal, und diesmal fällt er
                            strong(player, 20.0);
                            put(player, pit, new Vec3(0.0, 0.05, -4.0));
                            ArenaTestAccess.hunt(arena, player);
                            ModGameTests.await(helper, () -> arena.bout() == null, 1500, () -> "Er fällt nicht: " + player.getHealth(), () -> {
                                helper.assertTrue(player.isAlive() && !arena.onSand(player) && pit.all(net.minecraft.world.entity.animal.wolf.Wolf.class).isEmpty(), "Er lebt nicht, oder sie sind noch da");
                                finish(helper, pit, player);
                            });
                        });
                    }));
        });
    }

    /** Vier Kämpfer, zwei Runden; wer richtig setzt, bekommt mehr zurück, als er gesetzt hat. */
    private static void tourney(GameTestHelper helper) {
        Pit pit = pit(helper, 4, Rotation.NONE);
        ServerPlayer player = player(helper, pit, new Vec3(12.0, 8.0, 0.0));
        ServerPlayer other = player(helper, pit, new Vec3(-12.0, 8.0, 0.0));
        player.setNoGravity(true);
        other.setNoGravity(true);
        loaded(helper, pit, () -> {
            Arena arena = pit.arena();
            Coins.give(player, 100);
            Coins.give(other, 100);
            helper.assertTrue(ArenaTestAccess.tourney(arena), "Das Turnier beginnt nicht");
            helper.assertTrue(ArenaTestAccess.bet(arena, player, true, 27) && ArenaTestAccess.bet(arena, other, false, 27), "Keine Wette");
            helper.assertTrue(!ArenaTestAccess.bet(arena, player, false, 27) && Coins.total(player) == 73, "Zwei Wetten von einem: " + Coins.total(player));
            ModGameTests.await(helper, () -> Coins.total(player) > 73 || Coins.total(other) > 73, 3200, () -> "Es gewinnt niemand", () -> {
                boolean first = Coins.total(player) > 73;
                helper.assertTrue(Coins.total(first ? player : other) > 100 && Coins.total(first ? other : player) == 73, "Falsch ausgezahlt: " + Coins.total(player) + ", " + Coins.total(other));
                ModGameTests.await(helper, () -> arena.bout() == null, 8000, () -> "Das Turnier endet nicht", () -> {
                    helper.assertTrue(pit.all(GladiatorEntity.class).size() == 1, "Es ist noch jemand da");
                    helper.assertTrue(ArenaTestAccess.gates(arena, false, true), "Die Tore stehen falsch");
                    finish(helper, pit, player, other);
                });
            });
        });
    }

    /** Das Fenster des Meisters, das Startgeld, und was über die Spieler aufgeschrieben wird. */
    private static void talk(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        Pit pit = pit(helper, 5, Rotation.NONE);
        ServerPlayer player = player(helper, pit, new Vec3(-3.3, 0.05, -28.5));
        MinecraftServer server = pit.level.getServer();
        loaded(helper, pit, () -> {
            Arena arena = pit.arena();
            ModGameTests.await(helper, () -> arena.master() != null, 60, () -> "Kein Meister", () -> {
                GladiatorEntity master = arena.master();
                // zum Zweikampf: nur der Erste der Leiter steht ihm offen
                master.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
                master.answered(player, 0);
                master.answered(player, 0);
                helper.assertTrue(ArenaTestAccess.phase(arena).equals("CALLED"), "Aus dem Gespräch wird kein Zweikampf");
                master.answered(player, 0);                                                    // (eine Antwort ohne Frage)
                master.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
                master.answered(player, 0);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(arena.bout() == null, "Er kommt nicht mehr heraus");
                    // das Turnier kostet: ohne Geld nichts, mit Geld geht es los
                    master.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
                    master.answered(player, 2);
                    helper.assertTrue(arena.bout() == null, "Das Turnier ist umsonst");
                    Coins.give(player, 40);
                    master.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
                    master.answered(player, 2);
                    helper.assertTrue(arena.bout() != null && Coins.total(player) == 22, "Das Startgeld stimmt nicht: " + Coins.total(player));
                    ArenaTestAccess.stop(arena);
                    // was im Buch steht, steht nach dem Laden noch drin
                    ArenaBook book = ArenaBook.of(server);
                    book.player(server, player.getUUID(), new ArenaBook.Record(4, 3, 2, 1, 12L, 5));
                    book.famed(server, pit.id, 37);
                    DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                    ArenaBook again = ArenaBook.CODEC.parse(ops, ArenaBook.CODEC.encodeStart(ops, book).getOrThrow()).getOrThrow();
                    helper.assertTrue(again.player(player.getUUID()).equals(book.player(player.getUUID())) && again.fame(pit.id) == 37, "Nach dem Laden steht etwas anderes da");
                    helper.assertTrue(arena.audience() > 90 + 22 * 5 && arena.audience() <= CrowdEntity.MOST, "Der Ruhm zieht niemanden an: " + arena.audience());
                    // der Siegerkranz macht ein wenig stärker
                    net.minecraft.world.item.ItemStack laurel = new net.minecraft.world.item.ItemStack(ArenaGames.LAUREL.get());
                    float most = player.getMaxHealth();
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, laurel);
                    helper.runAfterDelay(4, () -> {
                        helper.assertTrue(player.getMaxHealth() == most + 4.0f, "Der Kranz wirkt nicht: " + player.getMaxHealth());
                        finish(helper, pit, player);
                    });
                });
            });
        });
    }

    /** Als Wunder einer Siedlung: erst die Stadt darf sie bauen, und nur einmal; steht sie, kommt das Leben von selbst. */
    private static void town(GameTestHelper helper) {
        Pit pit = field(helper, 6, Rotation.NONE, 76);
        ServerLevel level = pit.level;
        MinecraftServer server = level.getServer();
        BlockPos origin = pit.building.origin();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-64, -3, -44), origin.offset(40, -1, 44))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        ServerPlayer owner = player(helper, pit, new Vec3(-46.0, 0.05, 2.0));
        loaded(helper, pit, () -> {
            Town town = TownGameTests.found(helper, owner, helper.relativePos(origin.offset(-50, 0, 0)));
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.GRAND_ARENA, 0, origin, Rotation.NONE), TownManager.PlaceResult.TIER, "Ein Lager baut eine Arena");
            for (int i = 0; i < TownTier.CITY.residents(); i++) {
                helper.assertTrue(TownManager.spawnCitizen(level, town, Profession.BUILDER) != null, "Bürger Nr. " + (i + 1));
            }
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.GRAND_ARENA, 0, origin, Rotation.NONE), TownManager.PlaceResult.PLACED, "Die Stadt darf nicht bauen");
            Coins.give(owner, 9000);
            int purse = Coins.total(owner);
            helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.GRAND_ARENA, origin, Rotation.NONE), TownManager.PlaceResult.PLACED, "Der Bau beginnt nicht");
            helper.assertTrue(town.projects().size() == 1 && Coins.total(owner) < purse, "Kein Bauplatz, oder umsonst: " + town.projects().size());
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.GRAND_ARENA, 0, origin, Rotation.NONE), TownManager.PlaceResult.ONLY_ONE, "Zwei Arenen");
            TownManager.cancelProject(owner, town, 0);
            TownManager.buildInstantly(level, town, BuildingType.GRAND_ARENA, origin, Rotation.NONE);
            helper.assertTrue(town.count(BuildingType.GRAND_ARENA) == 1, "Sie steht nicht im Buch der Siedlung");
            DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Town again = Town.CODEC.parse(ops, Town.CODEC.encodeStart(ops, town).getOrThrow()).getOrThrow();
            helper.assertTrue(again.buildings().equals(town.buildings()), "Nach dem Laden fehlt sie");
            ModGameTests.await(helper, () -> Arenas.of(town.id()) != null && Arenas.of(town.id()).master() != null, 120, () -> "Es kommt kein Leben in die Arena", () -> {
                Arena arena = Arenas.of(town.id());
                helper.assertTrue(arena.audience() == 90 + 22 * 5, "So viele kommen: " + arena.audience());
                TownManager.disband(server, town);
                ArenaTestAccess.stop(arena);
                Arenas.shut(town.id());
                finish(helper, pit, owner);
            });
        });
    }
}
