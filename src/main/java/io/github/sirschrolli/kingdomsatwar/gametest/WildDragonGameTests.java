package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGrapple;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairBlockEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLairs;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildTestAccess;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DragonCrag;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Wilde Drachen (seit 2.0): ihr Schlaf, ihr Hort, der Griff nach dem Gegner, der Raubzug und das Knäuel zweier Drachen in der Luft. */
final class WildDragonGameTests {

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLEEP = test("wild_dragon_sleep", WildDragonGameTests::sleep);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAIR = test("wild_dragon_lair", WildDragonGameTests::lair);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRIP = test("wild_dragon_grip", WildDragonGameTests::grip);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAID = test("wild_dragon_raid", WildDragonGameTests::raid);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRAPPLE = test("wild_dragon_grapple", WildDragonGameTests::grapple);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAG = test("wild_dragon_crag", WildDragonGameTests::crag);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIDER = test("wild_dragon_rider", WildDragonGameTests::rider);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIVAL = test("wild_dragon_rival", WildDragonGameTests::rival);

    private WildDragonGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> what) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> what);
    }

    static void init() {}

    /** Jeder für sich: Ein wilder Drache nähme sonst Spieler und Drachen aus dem Test nebenan aufs Korn. */
    static void register(RegisterGameTestsEvent event) {
        for (var test : List.of(SLEEP, LAIR, GRIP, RAID, GRAPPLE, CRAG, RIDER, RIVAL)) {
            TownGameTests.own(event, test, test.getId().getPath(), 600);
        }
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        // (der gewöhnliche Testspieler gilt immer als kreativ: Den beachtet kein wilder Drache)
        return Fix11WesenGameTests.player(helper, "test-wild-" + players++, at, 0.0f);
    }

    private static int players;

    private static BlockPos spot(GameTestHelper helper, int x, int z) {
        return helper.absolutePos(new BlockPos(x, TownGameTests.ground(helper), z));
    }

    /** Ein wilder Drache mit Nest an dieser Stelle; sein Hort ist eingetragen, einen Kern gibt es nicht. */
    private static DragonEntity wild(GameTestHelper helper, DragonBreed breed, BlockPos nest) {
        ServerLevel level = helper.getLevel();
        WildLairs.Lair lair = WildTestAccess.settle(level, nest.below(3), breed, false);
        DragonEntity dragon = WildTestAccess.wake(level, lair, nest);
        helper.assertTrue(dragon != null && dragon.isAsleep() && dragon.isWild(), "Er liegt nicht schlafend im Nest");
        return dragon;
    }

    private static void gone(ServerLevel level, DragonEntity dragon, BlockPos core) {
        dragon.discard();
        WildTestAccess.forget(level, core);
    }

    /** Wer schleicht, weckt ihn nicht; wer neben ihm gräbt, hat ihn bald auf den Beinen – und gegen sich. */
    private static void sleep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos nest = spot(helper, 24, 20);
        DragonEntity dragon = wild(helper, DragonBreed.ICE, nest);
        helper.assertTrue(!dragon.shouldBeSaved() && dragon.getMaxHealth() > 300.0f, "Er wird gespeichert oder ist zu schwach: " + dragon.getMaxHealth());
        ServerPlayer thief = player(helper, dragon.position().add(9.0, 0.0, 0.0));
        thief.setShiftKeyDown(true);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(dragon.isAsleep() && dragon.wild().stir() < 40.0f, "Der Schleichende stört ihn: " + dragon.wild().stir());
            thief.setShiftKeyDown(false);
            for (int i = 0; i < 12 && dragon.isAsleep(); i++) {
                WildDragon.noise(level, thief, thief.position(), 16.0f);
            }
            helper.assertTrue(!dragon.isAsleep(), "Er schläft trotz des Lärms weiter: " + dragon.wild().stir() + ", Störer lebt " + thief.isAlive() + ", " + thief.distanceTo(dragon) + " Blöcke weit");
            ModGameTests.await(helper, () -> dragon.getTarget() == thief, 60, () -> "Er geht nicht auf den Störenfried los", () -> {
                Fix11WesenGameTests.leave(thief);
                gone(level, dragon, nest.below(3));
                helper.succeed();
            });
        });
    }

    /** Der Kern ruft ihn, sobald jemand kommt; ist er tot, bleibt der Hort leer – bis lange danach ein anderer einzieht. */
    private static void lair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos nest = spot(helper, 24, 24);
        BlockPos core = nest.below(2);
        level.setBlock(core, DragonWilds.WILD_LAIR_CORE.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockEntity(core) instanceof WildLairBlockEntity, "Der Kern hat kein Gedächtnis");
        ((WildLairBlockEntity) level.getBlockEntity(core)).furnish(DragonBreed.EARTH, true, 2, 90.0f, null);
        ServerPlayer player = player(helper, Vec3.atBottomCenterOf(spot(helper, 6, 6)));
        player.setShiftKeyDown(true);
        ModGameTests.await(helper, () -> WildTestAccess.at(level, core) != null && level.getEntity(WildTestAccess.at(level, core).dragon()) instanceof DragonEntity, 60,
                () -> "Der Hort bleibt leer", () -> {
                    WildLairs.Lair lair = WildTestAccess.at(level, core);
                    DragonEntity dragon = (DragonEntity) level.getEntity(lair.dragon());
                    helper.assertTrue(dragon.getBreed() == DragonBreed.EARTH && dragon.getStage() == DragonStage.ELDER && dragon.isAsleep(), "Der Falsche liegt im Nest");
                    UUID first = lair.dragon();
                    dragon.hurtServer(level, level.damageSources().playerAttack(player), 10.0f);
                    helper.assertTrue(!dragon.isAsleep(), "Ein Hieb weckt ihn nicht");
                    dragon.hurtServer(level, level.damageSources().genericKill(), 100000.0f);
                    helper.assertTrue(!lair.alive(), "Sein Hort weiß nicht, dass er tot ist");
                    helper.runAfterDelay(50, () -> {
                        helper.assertTrue(!lair.alive() && level.getEntity(first) == null, "Er ist wieder da");
                        WildTestAccess.longAgo(level, lair);
                        ModGameTests.await(helper, () -> lair.alive() && !lair.dragon().equals(first) && level.getEntity(lair.dragon()) instanceof DragonEntity, 80,
                                () -> "Niemand zieht ein", () -> {
                                    Fix11WesenGameTests.leave(player);
                                    level.getEntity(lair.dragon()).discard();
                                    level.removeBlock(core, false);
                                    WildTestAccess.forget(level, core);
                                    helper.succeed();
                                });
                    });
                });
    }

    /** Er packt jemanden mit den Klauen; der hängt an ihm, kommt frei und fällt, und danach ist wieder alles, wie es war. */
    private static void grip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos nest = spot(helper, 24, 20);
        DragonEntity dragon = wild(helper, DragonBreed.FIRE, nest);
        ServerPlayer victim = player(helper, dragon.position().add(4.0, 0.0, 0.0));
        dragon.setNoAi(true);
        dragon.wild().awake(level, victim);
        dragon.setFlying(true);
        dragon.setPos(dragon.position().add(0.0, 10.0, 0.0));
        float before = victim.getHealth();
        helper.assertTrue(dragon.wild().grip(level, victim, true) && victim.getVehicle() == dragon && dragon.grips(), "Er bekommt ihn nicht zu fassen");
        helper.assertTrue(victim.getHealth() < before && dragon.getControllingPassenger() == null && !dragon.ridden(), "Der Gepackte lenkt den Drachen");
        victim.stopRiding();
        helper.assertTrue(victim.getVehicle() == null && victim.getY() > nest.getY() + 6.0, "Er hängt fest oder steht schon unten: " + victim.getY());
        helper.runAfterDelay(3, () -> {
            dragon.setNoAi(false);
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(!dragon.grips(), "Seine Klauen bleiben zu");
                Fix11WesenGameTests.leave(victim);
                gone(level, dragon, nest.below(3));
                helper.succeed();
            });
        });
    }

    /** Er kommt aus der Richtung seines Horts, kreist über dem Ort, und wer ihn hart trifft, vertreibt ihn. */
    private static void raid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos center = spot(helper, 24, 24);
        BlockPos core = center.offset(600, 0, 0);
        ServerPlayer hero = player(helper, Vec3.atBottomCenterOf(center));
        WildLairs.Lair lair = WildTestAccess.settle(level, core, DragonBreed.FIRE, false);
        DragonEntity dragon = WildTestAccess.raid(level, lair, center);
        helper.assertTrue(dragon != null && dragon.isFlying() && dragon.onWarOrder() && lair.away() && dragon.getX() > center.getX() + 20.0, "Er kommt nicht (oder von der falschen Seite)");
        helper.assertTrue(WildTestAccess.over(level, center), "Die Leute wissen nichts von ihm");
        double far = dragon.position().horizontalDistance();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(dragon.isAlive() && (dragon.isFlying() || dragon.getTarget() != null), "Er ist abgestürzt: " + dragon.getHealth() + " Leben, bei " + dragon.position()
                    + (dragon.isRemoved() ? ", fort (" + dragon.getRemovalReason() + ")" : ""));
            float share = dragon.getHealth();
            for (int i = 0; i < 40 && dragon.wild().mood() != WildDragon.Mood.LEAVE; i++) {
                dragon.setInvulnerableTime(0);
                dragon.damageCooldownTime = 0;
                dragon.hurtServer(level, level.damageSources().playerAttack(hero), 14.0f);
            }
            helper.assertTrue(dragon.isAlive() && dragon.wild().mood() == WildDragon.Mood.LEAVE && dragon.getHealth() < share && !WildTestAccess.over(level, center),
                    "Er gibt nicht auf (" + dragon.getHealth() + " von " + share + ")");
            dragon.wild().vanish(level);
            helper.assertTrue(dragon.isRemoved() && !lair.away() && lair.alive() && lair.health() < 0.95f, "Sein Hort hat ihn vergessen");
            Fix11WesenGameTests.leave(hero);
            WildTestAccess.forget(level, core);
            helper.succeed();
        });
    }

    /** Der Drachenreiter eines Reichs: sitzt auf, der Drache fliegt für ihn; ohne Drachen kämpft er zu Fuß, ohne Reiter fliegt der Drache davon. */
    private static void rider(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos[] spots = {spot(helper, 12, 24), spot(helper, 36, 24)};
        DragonEntity[] dragons = new DragonEntity[2];
        io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity[] riders = new io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity[2];
        for (int i = 0; i < 2; i++) {
            var rider = ModEntities.REALM_WARRIORS.get(io.github.sirschrolli.kingdomsatwar.war.WarriorRole.DRAGON_RIDER).get().create(level, EntitySpawnReason.EVENT);
            rider.setRealm(io.github.sirschrolli.kingdomsatwar.war.Realm.DORNFELS);
            rider.snapTo(spots[i].getX() + 0.5, spots[i].getY() + 14.0, spots[i].getZ() + 0.5, 0.0f, 0.0f);
            rider.finalizeSpawn(level, level.getCurrentDifficultyAt(spots[i]), EntitySpawnReason.EVENT, null);
            level.addFreshEntity(rider);
            helper.assertTrue(rider.getVehicle() instanceof DragonEntity, "Er sitzt auf keinem Drachen");
            riders[i] = rider;
            dragons[i] = (DragonEntity) rider.getVehicle();
        }
        helper.assertTrue(dragons[0].isMount() && dragons[0].getBreed() == DragonBreed.FIRE && dragons[0].isSaddled() && !dragons[0].banner().isEmpty()
                && dragons[0].getControllingPassenger() == null, "Sein Drache ist nicht gerüstet: " + dragons[0].isMount() + ", " + dragons[0].getBreed() + ", Sattel "
                + dragons[0].isSaddled() + ", " + dragons[0].banner());
        ServerPlayer player = player(helper, Vec3.atBottomCenterOf(spot(helper, 24, 10)));
        helper.assertTrue(dragons[0].mobInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.PASS, "Man kann den fremden Drachen zähmen");
        ModGameTests.await(helper, () -> dragons[0].onWarOrder() && dragons[0].isFlying(), 60, () -> "Der Drache fliegt nicht für seinen Reiter", () -> {
            riders[0].hurtServer(level, level.damageSources().genericKill(), 10000.0f);
            dragons[1].hurtServer(level, level.damageSources().genericKill(), 10000.0f);
            ModGameTests.await(helper, () -> dragons[0].wild().mood() == WildDragon.Mood.LEAVE && riders[1].isRemoved(), 200,
                    () -> "Ohne Reiter: " + dragons[0].wild().mood() + ", ohne Drachen: " + riders[1].isRemoved(), () -> {
                        var afoot = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity.class,
                                new net.minecraft.world.phys.AABB(spots[1]).inflate(24.0), e -> e.role() == io.github.sirschrolli.kingdomsatwar.war.WarriorRole.KNIGHT);
                        helper.assertTrue(afoot.size() == 1, "Zu Fuß kämpfen " + afoot.size());
                        afoot.getFirst().discard();
                        dragons[0].wild().vanish(level);
                        Fix11WesenGameTests.leave(player);
                        helper.succeed();
                    });
        });
    }

    /** Unter Wilden geht es ums Revier: Wer unterliegt, räumt das Nest, und der Sieger zieht ein. */
    private static void rival(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos nest = spot(helper, 24, 20);
        DragonEntity lord = wild(helper, DragonBreed.WATER, nest);
        ServerPlayer witness = player(helper, Vec3.atBottomCenterOf(spot(helper, 4, 4)));
        witness.setGameMode(GameType.CREATIVE);
        lord.wild().awake(level, null);
        DragonEntity rival = WildDragon.challenge(level, lord);
        helper.assertTrue(rival != null && rival.isWild() && rival.getTarget() == lord && lord.getTarget() == rival, "Niemand fordert ihn heraus");
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < 60 && lord.wild().mood() != WildDragon.Mood.LEAVE; i++) {
                lord.setInvulnerableTime(0);
                lord.damageCooldownTime = 0;
                lord.hurtServer(level, level.damageSources().mobAttack(rival), 40.0f);
            }
            WildLairs.Lair lair = WildTestAccess.at(level, nest.below(3));
            helper.assertTrue(lord.isAlive() && lord.wild().mood() == WildDragon.Mood.LEAVE && nest.equals(rival.wild().nest()) && lair.dragon().equals(rival.getUUID()),
                    "Der Verlierer: " + lord.getHealth() + ", " + lord.wild().mood());
            lord.wild().vanish(level);
            helper.assertTrue(lair.alive(), "Der Hort gilt als leer");
            Fix11WesenGameTests.leave(witness);
            gone(level, rival, nest.below(3));
            helper.succeed();
        });
    }

    /** Zwei Drachen verkrallen sich in der Luft, stürzen, beißen sich; einer schlägt auf und liegt benommen da. */
    private static void grapple(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos middle = spot(helper, 24, 24);
        DragonEntity[] pair = new DragonEntity[2];
        for (int i = 0; i < 2; i++) {
            DragonEntity d = ModEntities.dragonType(i == 0 ? DragonBreed.FIRE : DragonBreed.ICE).create(level, EntitySpawnReason.COMMAND);
            d.applyStage(DragonStage.ADULT, false);
            d.setHealth(d.getMaxHealth());
            d.snapTo(middle.getX() + 0.5 + (i == 0 ? -2.4 : 2.4), middle.getY() + 22.0, middle.getZ() + 0.5, i == 0 ? -90.0f : 90.0f, 0.0f);
            level.addFreshEntity(d);
            d.setFlying(true);
            d.removeAllGoals(goal -> true);
            pair[i] = d;
        }
        float[] health = {pair[0].getHealth(), pair[1].getHealth()};
        helper.assertTrue(DragonGrapple.begin(pair[0], pair[1]) && pair[0].isLocked() && pair[1].isLocked(), "Sie verkrallen sich nicht");
        double top = pair[0].getY();
        helper.runAfterDelay(20, () -> helper.assertTrue(pair[0].isLocked() && pair[0].getY() < top - 1.0 && pair[0].distanceTo(pair[1]) < 7.0f,
                "Sie stürzen nicht gemeinsam: " + (top - pair[0].getY()) + " Blöcke tiefer, " + pair[0].distanceTo(pair[1]) + " auseinander"));
        ModGameTests.await(helper, () -> !pair[0].isLocked() && !pair[1].isLocked(), 120, () -> "Sie lassen nicht los", () -> {
            helper.assertTrue(pair[0].getHealth() < health[0] && pair[1].getHealth() < health[1], "Einer blieb unverletzt");
            helper.assertTrue(pair[0].isStunned() != pair[1].isStunned(), "Es gibt keinen Verlierer");
            DragonEntity loser = pair[0].isStunned() ? pair[0] : pair[1];
            ModGameTests.await(helper, () -> !loser.isStunned(), 160, () -> "Er bleibt für immer liegen", () -> {
                helper.assertTrue(!DragonGrapple.begin(pair[0], pair[1]), "Sie verkrallen sich gleich wieder");
                pair[0].discard();
                pair[1].discard();
                helper.succeed();
            });
        });
    }

    /** Jeder Drachenfels: Kern, Gold, Truhen mit Beute, das Ei – und alles über Chunkgrenzen hinweg wie in einem Zug gebaut. */
    private static void crag(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int i = 0;
        for (DragonBreed breed : DragonBreed.values()) {
            if (breed == DragonBreed.PYGMY) {
                continue;
            }
            BlockPos origin = new BlockPos(9000 + 160 * i++, 100, 26000);
            SitePiece piece = DragonCrag.sample(origin, breed, true, true);
            BoundingBox area = piece.getBoundingBox();
            for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
                for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(area.minX(), 95, area.minZ(), area.maxX(), 99, area.maxZ())) {
                level.setBlock(pos, (pos.getY() == 99 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), Block.UPDATE_NONE);
            }
            for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
                for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                    ChunkPos chunk = new ChunkPos(cx, cz);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                            new BoundingBox(chunk.getMinBlockX(), level.getMinY() + 1, chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ()), chunk, origin);
                }
            }
            int piles = 0;
            int eggs = 0;
            int chests = 0;
            int highest = 0;
            WildLairBlockEntity core = null;
            for (BlockPos pos : BlockPos.betweenClosed(area.minX(), 100, area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                var state = level.getBlockState(pos);
                piles += state.is(DragonWilds.COIN_PILE.get()) ? 1 : 0;
                eggs += state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock egg && egg.getBreed() == breed ? 1 : 0;
                highest = state.isAir() ? highest : Math.max(highest, pos.getY() - 100);
                if (level.getBlockEntity(pos) instanceof WildLairBlockEntity c) {
                    core = c;
                }
                if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity box && (ModLootTables.SITE_DRAGON_CRAG.equals(box.getLootTable())
                        || ModLootTables.SITE_DRAGON_CRAG_HOARD.equals(box.getLootTable()))) {
                    chests++;
                }
            }
            helper.assertTrue(piles > 90 && eggs == 1 && chests == 3 && highest >= 22, breed + ": " + piles + " Münzhaufen, " + eggs + " Eier, " + chests + " Truhen, " + highest + " hoch");
            helper.assertTrue(core != null && core.breed() == breed && core.egg() != null
                    && level.getBlockState(core.egg()).getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock, breed + ": der Kern weiß nicht, wer hier haust");
            helper.assertTrue(level.getBlockState(core.nest()).isAir() && level.getBlockState(core.nest().above(8)).isAir() && level.getBlockState(core.nest().above(20)).isAir()
                    && level.getBlockState(core.nest().below()).is(DragonWilds.COIN_PILE.get()), breed + ": Er liegt nicht auf seinem Gold unter freiem Himmel");
        }
        helper.succeed();
    }
}
