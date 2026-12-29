package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.MimicLairs;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Tests zu Version 1.1.6: In Höhlen steht keine Mimik mehr. Die alten, die in der Welt gespeichert sind, verschwinden beim Laden; eine aus einem
 * Bauwerk kehrt nach der Jagd an ihren Platz zurück; Grotten und Gruben gelten nicht als Bauwerk.
 */
final class Fix116GameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEFTOVER =
            ModGameTests.TEST_FUNCTIONS.register("fix116_mimic_leftover", () -> Fix116GameTests::leftover);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HOME =
            ModGameTests.TEST_FUNCTIONS.register("fix116_mimic_home", () -> Fix116GameTests::home);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRAY =
            ModGameTests.TEST_FUNCTIONS.register("fix116_mimic_stray", () -> Fix116GameTests::stray);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAVES =
            ModGameTests.TEST_FUNCTIONS.register("fix116_mimic_caves", () -> Fix116GameTests::caves);

    private Fix116GameTests() {}

    static void init() {}

    /** Jeder in einem eigenen Durchgang und auf einem großen Platz: Kein fremder Spieler sieht hin oder wird gejagt. */
    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, LEFTOVER, "fix116_mimic_leftover", 200);
        TownGameTests.own(event, HOME, "fix116_mimic_home", 3600);
        TownGameTests.own(event, STRAY, "fix116_mimic_stray", 200);
        TownGameTests.own(event, CAVES, "fix116_mimic_caves", 400);
    }

    /** Eine, wie sie aus {@code reason} in die Welt kommt. */
    private static Mimic mimic(GameTestHelper helper, BlockPos rel, EntitySpawnReason reason) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(rel);
        Mimic mimic = Legends.MIMIC.get().create(level, reason);
        mimic.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        mimic.finalizeSpawn(level, level.getCurrentDifficultyAt(at), reason, null);
        level.addFreshEntity(mimic);
        return mimic;
    }

    /** Speichert sie und nimmt sie aus der Welt. */
    private static CompoundTag save(Mimic mimic) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mimic.registryAccess());
        mimic.saveWithoutId(out);
        mimic.discard();
        return out.buildResult();
    }

    /** Lädt sie, wie ihr Chunk es täte ({@code null}: Sie kommt nicht in die Welt). */
    private static @Nullable Mimic load(ServerLevel level, CompoundTag tag) {
        Mimic loaded = Legends.MIMIC.get().create(level, EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        level.addLegacyChunkEntities(Stream.of(loaded));
        return level.getEntity(loaded.getUUID()) == loaded ? loaded : null;
    }

    /** Aus den Höhlen von 1.1 bis 1.1.3: Beim Laden ist sie fort. Wer eine hingestellt, benannt oder gezähmt hat, behält sie, und die aus einer Truhe bleibt. */
    private static void leftover(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        for (EntitySpawnReason reason : List.of(EntitySpawnReason.NATURAL, EntitySpawnReason.CHUNK_GENERATION, EntitySpawnReason.EVENT)) {
            Mimic old = mimic(helper, new BlockPos(8, y, 8), reason);
            helper.assertTrue(load(level, save(old)) == null, "eine von früher (" + reason + ") steht nach dem Laden noch da");
        }
        for (EntitySpawnReason reason : List.of(EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.COMMAND, EntitySpawnReason.DISPENSER)) {
            Mimic placed = load(level, save(mimic(helper, new BlockPos(8, y, 8), reason)));
            helper.assertTrue(placed != null && placed.isDisguised(), "eine mit Absicht hingestellte (" + reason + ") ist nach dem Laden fort");
            placed.discard();
        }
        Mimic named = mimic(helper, new BlockPos(8, y, 8), EntitySpawnReason.NATURAL);
        named.setCustomName(Component.literal("Kiste"));
        named = load(level, save(named));
        helper.assertTrue(named != null, "eine benannte ist nach dem Laden fort");
        named.discard();
        ServerPlayer owner = Fix11WesenGameTests.player(helper, "test-mimic-leftover", helper.absoluteVec(new Vec3(40.5, y, 40.5)), 0.0f);
        Mimic tame = mimic(helper, new BlockPos(8, y, 8), EntitySpawnReason.NATURAL);
        tame.tame(owner);
        tame.pack().setItem(3, new ItemStack(Items.EMERALD, 5));
        tame = load(level, save(tame));
        Fix11WesenGameTests.leave(owner);
        helper.assertTrue(tame != null && tame.isTame() && tame.pack().getItem(3).getCount() == 5, "eine zahme ist nach dem Laden fort oder hat verloren, was in ihr lag");
        tame.discard();
        BlockPos at = helper.absolutePos(new BlockPos(24, y, 24));
        Mimic lying = MimicLairs.lurk(level, Fix114GameTests.chest(level, at), 1.0);
        helper.assertTrue(lying != null, "aus der Truhe wird keine Mimik");
        Mimic back = load(level, save(lying));
        helper.assertTrue(back != null && back.isDisguised() && at.equals(back.home()) && back.belly() == Fix114GameTests.LOOT,
                "die aus einer Truhe ist nach dem Laden fort oder weiß nicht mehr, wo ihre Truhe stand");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            helper.assertTrue(back.isAlive() && back.isDisguised() && at.equals(back.blockPosition()), "die aus einer Truhe verschwindet nach dem Laden");
            back.discard();
        }).thenSucceed();
    }

    private static void away(GameTestHelper helper, Mimic mimic, double x, int y, double z) {
        Vec3 to = helper.absoluteVec(new Vec3(x, y, z));
        mimic.wake();
        mimic.snapTo(to.x, to.y, to.z, 53.0f, 0.0f);
    }

    private static void seated(GameTestHelper helper, Mimic mimic, BlockPos place) {
        helper.assertTrue(mimic.isDisguised() && place.equals(mimic.blockPosition()), "sie setzt sich bei " + mimic.blockPosition() + " statt bei " + place);
        helper.assertTrue(Math.abs(Mth.wrapDegrees(mimic.getYRot() - Direction.EAST.toYRot())) < 1.0f,
                "sie schaut nicht wie die Truhe (" + mimic.getYRot() + " Grad)");
    }

    /**
     * Nach der Jagd geht sie an ihren Platz zurück und ist erst dort wieder eine Truhe. Findet sie nicht hin, steht sie dort, sobald niemand hinsieht;
     * ist er verbaut, setzt sie sich daneben.
     */
    private static void home(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        BlockPos place = helper.absolutePos(new BlockPos(10, y, 24));
        Mimic[] mimic = {null};
        double[] walked = {Double.MAX_VALUE};
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            mimic[0] = MimicLairs.lurk(level, Fix114GameTests.chest(level, place), 1.0);
            helper.assertTrue(mimic[0] != null && place.equals(mimic[0].home()), "sie weiß nicht, wo ihre Truhe stand");
            away(helper, mimic[0], 24.3, y, 28.7);
        }).thenIdle(Mimic.REST_TICKS - 20).thenExecute(() ->
                helper.assertTrue(!mimic[0].isDisguised(), "sie setzt sich hin, bevor sie zurück ist")
        ).thenWaitUntil(() -> {
            // unterwegs ist sie zu Fuß: Einmal muss sie auf halbem Weg zu sehen sein
            walked[0] = Math.min(walked[0], Math.abs(mimic[0].position().distanceTo(Vec3.atBottomCenterOf(place)) - 7.0));
            helper.assertTrue(mimic[0].isDisguised(), "sie ist nach der Jagd noch immer keine Truhe, bei " + mimic[0].blockPosition());
        }).thenExecute(() -> {
            seated(helper, mimic[0], place);
            helper.assertTrue(walked[0] < 1.5, "sie geht nicht zu Fuß zurück");
            // eingesperrt findet sie nicht hin
            for (int x = 33; x <= 35; x++) {
                for (int z = 23; z <= 25; z++) {
                    for (int h = 0; h <= 2; h++) {
                        if (x != 34 || z != 24 || h == 2) {
                            helper.setBlock(new BlockPos(x, y + h, z), Blocks.STONE);
                        }
                    }
                }
            }
            away(helper, mimic[0], 34.5, y, 24.5);
        }).thenIdle(Mimic.REST_TICKS + Mimic.STRAY_TICKS - 20).thenExecute(() ->
                helper.assertTrue(!mimic[0].isDisguised(), "eingesperrt setzt sie sich dort hin, wo sie ist")
        ).thenWaitUntil(() ->
                helper.assertTrue(mimic[0].isDisguised(), "eingesperrt kommt sie nicht an ihren Platz zurück")
        ).thenExecute(() -> {
            seated(helper, mimic[0], place);
            // jemand hat ihren Platz zugebaut
            away(helper, mimic[0], 18.5, y, 24.5);
            level.setBlock(place, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }).thenIdle(Mimic.REST_TICKS - 20).thenWaitUntil(() ->
                helper.assertTrue(mimic[0].isDisguised(), "neben ihrem verbauten Platz setzt sie sich nicht")
        ).thenExecute(() -> {
            helper.assertTrue(!place.equals(mimic[0].blockPosition()) && place.closerThan(mimic[0].blockPosition(), 4.0),
                    "ihr Platz ist verbaut, und sie setzt sich bei " + mimic[0].blockPosition() + " statt daneben");
            mimic[0].discard();
        }).thenSucceed();
    }

    /** Eine aus einer Welt von 1.1.4 oder 1.1.5, die bei {@code at} sitzt und nicht weiß, wo ihre Truhe stand. */
    private static @Nullable Mimic former(ServerLevel level, BlockPos at) {
        CompoundTag tag = save(MimicLairs.lurk(level, Fix114GameTests.chest(level, at), 1.0));
        tag.remove("Home");
        tag.remove("HomeYaw");
        return load(level, tag);
    }

    /** Aus 1.1.4 und 1.1.5: Im Bauwerk bleibt sie, wo sie ist; in einer Grotte wird sie wieder die Truhe; mitten in der Landschaft verschwindet sie. */
    private static void stray(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        BlockPos cave = helper.absolutePos(new BlockPos(6, y, 24));
        BlockPos barrow = helper.absolutePos(new BlockPos(24, y, 24));
        BlockPos grotto = helper.absolutePos(new BlockPos(42, y, 24));
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Structure site = structures.getValue(ModStructures.site(SiteKind.BARROW));
        Structure hole = structures.getValue(ModStructures.site(SiteKind.CRYSTAL_GROTTO));
        helper.assertTrue(site != null && hole != null, "Hügelgrab oder Kristallgrotte fehlt unter den Bauwerken");
        Fix114GameTests.mark(level, site, barrow);
        Fix114GameTests.mark(level, hole, grotto);
        Mimic lost = former(level, cave);
        Mimic stays = former(level, barrow);
        Mimic chest = former(level, grotto);
        helper.startSequence().thenIdle(4).thenExecute(() -> {
            Fix114GameTests.unmark(level, site, barrow);
            Fix114GameTests.unmark(level, hole, grotto);
            helper.assertTrue(lost != null && lost.isRemoved() && level.getBlockState(cave).isAir()
                    && level.getEntitiesOfClass(ItemEntity.class, new AABB(cave).inflate(3.0)).isEmpty(), "die verirrte steht noch in der Höhle");
            helper.assertTrue(stays != null && stays.isAlive() && stays.isDisguised() && barrow.equals(stays.home()), "die im Hügelgrab bleibt nicht");
            helper.assertTrue(chest != null && chest.isRemoved() && level.getBlockEntity(grotto) instanceof ChestBlockEntity box
                    && box.getLootTable() == Fix114GameTests.LOOT && level.getBlockState(grotto).getValue(ChestBlock.FACING) == Direction.EAST,
                    "in der Grotte steht nicht wieder die Truhe: " + level.getBlockState(grotto));
            stays.discard();
        }).thenSucceed();
    }

    /** Was selbst eine Höhle ist, hat keine Mimiken – und jedes davon gibt es wirklich. In Festungen, Gräbern und Kerkern dagegen lauern sie, auch im Dunkeln. */
    private static void caves(GameTestHelper helper) {
        var structures = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (String name : List.of("crystal_grotto", "frost_grotto", "brood_grotto", "witch_grotto", "smuggler_cove", "troll_den", "cyclops_isle",
                "crystal_mine", "gold_mine", "giant_bones", "volcano")) {
            helper.assertTrue(structures.containsKey(KingdomsAtWar.id(name)), "ein Bauwerk " + name + " gibt es nicht");
            helper.assertTrue(MimicLairs.honest(name, false), "in " + name + " lauern noch Mimiken");
        }
        for (String name : List.of("stronghold", "desert_pyramid", "trial_chambers", "ancient_city", "barrow", "crypt", "deep_dungeon", "forgotten_vault")) {
            helper.assertTrue(!MimicLairs.honest(name, true), "in " + name + " lauert keine Mimik mehr");
        }
        helper.assertTrue(MimicLairs.honest("ruined_portal_mountain", true) && !MimicLairs.honest("ruined_portal_mountain", false),
                "ein Portal in einer Höhle gilt nicht als Höhle, oder eines im Freien schon");
        // eine Kammer im Fels sieht aus wie eine Höhle, eine gemauerte nicht (seit 1.1.7)
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        BlockPos raw = new BlockPos(10, y + 3, 10);
        BlockPos walled = new BlockPos(30, y + 3, 10);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -3; dy <= 6; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    boolean air = Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && dy >= 0 && dy <= 2;
                    helper.setBlock(raw.offset(dx, dy, dz), air ? Blocks.AIR : Blocks.DEEPSLATE);
                    helper.setBlock(walled.offset(dx, dy, dz), air ? Blocks.AIR : Blocks.STONE_BRICKS);
                }
            }
        }
        // (das Licht rechnet der Server nebenher)
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(
                level.getBrightness(net.minecraft.world.level.LightLayer.SKY, helper.absolutePos(raw)) == 0
                        && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, helper.absolutePos(walled)) == 0), "in den Kammern ist es noch hell")
        ).thenExecute(() -> {
            helper.assertTrue(MimicLairs.rock(level, helper.absolutePos(raw)), "eine Kammer im Fels gilt nicht als Höhle");
            helper.assertTrue(!MimicLairs.rock(level, helper.absolutePos(walled)), "eine gemauerte Kammer gilt als Höhle");
            helper.assertTrue(!MimicLairs.rock(level, helper.absolutePos(new BlockPos(20, y, 30))), "auch unter freiem Himmel gilt der Boden als Höhle");
        }).thenSucceed();
    }
}
