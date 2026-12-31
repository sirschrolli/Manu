package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Drachen von 2.0: jede Art ausgewachsen in ihrer Gegend, dazu alle Altersstufen nebeneinander und am Hang. */
final class DragonLooksShowcase {
    private DragonLooksShowcase() {}

    private static Block[] ground(DragonType type) {
        return switch (type) {
            case FIRE -> new Block[] {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE};
            case ICE -> new Block[] {Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK};
            case LIGHTNING -> new Block[] {Blocks.DEEPSLATE, Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.STONE};
            case NATURE -> new Block[] {Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.PODZOL};
            case EARTH -> new Block[] {Blocks.STONE, Blocks.ANDESITE, Blocks.COARSE_DIRT, Blocks.GRAVEL};
            case WATER -> new Block[] {Blocks.SAND, Blocks.SAND, Blocks.PRISMARINE, Blocks.GRAVEL};
        };
    }

    static void floor(ServerLevel level, Stage stage, Block[] blocks, int wide, boolean hills) {
        for (int x = -wide; x <= wide; x++) {
            for (int z = -wide; z <= wide; z++) {
                double r = Math.sqrt(x * x + z * z);
                int rise = !hills || r < 9 ? 0 : (int) Math.max(0, (r - 9) * 0.35 + 1.6 * Math.sin(x * 0.37 + z * 0.11) + 1.2 * Math.cos(z * 0.31 - x * 0.17));
                int pick = Math.floorMod((x * 73856093) ^ (z * 19349663) ^ (x * z * 83492791) >> 3, 7);
                Block block = blocks[pick < 3 ? 0 : pick < 5 ? 1 : pick < 6 ? 3 : r > 5 ? 2 : 0];
                for (int y = -1; y < rise; y++) {
                    level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static Block[] ground(DragonBreed breed) {
        return switch (breed) {
            case CRYSTAL -> new Block[] {Blocks.CALCITE, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK, Blocks.CALCITE};
            case BONE -> new Block[] {Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.BONE_BLOCK, Blocks.BLACKSTONE};
            case PYGMY -> new Block[] {Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK};
            case TWIN -> new Block[] {Blocks.BLACKSTONE, Blocks.SNOW_BLOCK, Blocks.MAGMA_BLOCK, Blocks.PACKED_ICE};
            default -> ground(breed.element());
        };
    }

    static DragonEntity put(ServerLevel level, Stage stage, DragonType type, DragonStage age, double x, double y, double z, float yaw) {
        return put(level, stage, DragonBreed.of(type), age, x, y, z, yaw);
    }

    static DragonEntity put(ServerLevel level, Stage stage, DragonBreed breed, DragonStage age, double x, double y, double z, float yaw) {
        DragonEntity d = ModEntities.dragonType(breed).create(level, EntitySpawnReason.COMMAND);
        d.setNoAi(true);
        d.setPersistenceRequired();
        d.applyStage(age, false);
        RulerShowcase.place(level, d, new Vec3(OX + x, stage.y + y, OZ + z), yaw, true);
        return d;
    }

    static void kinds(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            String id = type.id();
            if (!Step.wanted("drache_" + id)) {
                continue;
            }
            DragonEntity[] who = {null};
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, true);
                who[0] = put(level, stage, type, DragonStage.ADULT, 0.0, 0.0, 0.0, 0.0f);
            }));
            steps.add(RulerShowcase.at(stage, 6.5, 3.0, 8.5, 0.0, 2.7, 1.2));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_" + id));
            steps.add(RulerShowcase.at(stage, 11.5, 3.4, -0.5, 0.0, 2.2, -0.5));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_seite"));
            steps.add(RulerShowcase.at(stage, 3.0, 4.6, 7.2, 0.3, 4.2, 3.6));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_" + id + "_kopf"));
            steps.add(RulerShowcase.at(stage, 7.5, 5.0, 10.5, 0.0, 3.4, 0.5));
            steps.add(Step.server(level -> who[0].roar()));
            steps.add(Step.waitTicks(26));
            steps.add(Step.screenshot("drache_" + id + "_bruellt"));
            steps.add(Step.waitTicks(40));
        }
    }

    /** Die vier seltenen: ausgewachsen in ihrer Gegend, von der Seite, im Flug mit Odem; dazu alle Alter. */
    static void rare(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonBreed breed : DragonBreed.values()) {
            String id = "drache_" + breed.id();
            if (!breed.rare() || !Step.wanted(id)) {
                continue;
            }
            DragonEntity[] who = {null};
            float f = Math.max(0.12f, breed.size(DragonStage.ADULT));
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(breed), 26, true);
                who[0] = put(level, stage, breed, DragonStage.ADULT, 0.0, 0.0, 0.0, 0.0f);
            }));
            if (breed == DragonBreed.TWIN) {
                steps.add(RulerShowcase.at(stage, 2.6, 3.6, 11.6, 0.0, 2.9, 1.5));           // von vorn, damit man beide Köpfe sieht
            } else {
                steps.add(RulerShowcase.at(stage, 6.5 * f, 3.0 * f, 8.5 * f, 0.0, 2.7 * f, 1.2 * f));
            }
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot(id));
            steps.add(RulerShowcase.at(stage, 11.5 * f, 3.4 * f, -0.5 * f, 0.0, 2.2 * f, -0.5 * f));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot(id + "_seite"));
            steps.add(Step.server(level -> {
                who[0].setPos(OX + 0.0, stage.y + 3.0, OZ + 0.0);
                who[0].setFlying(true);
            }));
            steps.add(RulerShowcase.at(stage, 10.0 * f, 1.0 + 3.0 * f, 11.0 * f, 0.0, 3.0 + 2.6 * f, 2.4 * f));
            steps.add(Step.waitTicks(24));
            steps.add(Step.server(level -> who[0].startBreath(Vec3.directionFromRotation(10.0f, 0.0f))));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot(id + "_flug"));
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                double[] at = breed == DragonBreed.PYGMY ? new double[] {-1.1, -0.6, -0.05, 0.6, 1.4} : new double[] {-10.0, -7.4, -3.6, 1.8, 9.4};
                for (DragonStage age : DragonStage.values()) {
                    put(level, stage, breed, age, at[age.ordinal()], 0.0, 0.0, -38.0f);
                }
            }));
            double g = breed == DragonBreed.PYGMY ? 0.14 : 1.0;
            steps.add(RulerShowcase.at(stage, -1.0 * g, 4.4 * g + 0.2, 17.0 * g, 0.0, 2.2 * g, 0.0));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot(id + "_alter"));
        }
    }

    /** Der Zwergdrache auf der Schulter: von vorn, von hinten, geduckt, und wie er hinaufklettert (Film). */
    static void shoulder(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] who = new DragonEntity[3];
        Mannequin[] men = new Mannequin[3];
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonBreed.PYGMY), 26, true);
            DragonStage[] ages = {DragonStage.HATCHLING, DragonStage.ADULT, DragonStage.ELDER};
            for (int i = 0; i < 3; i++) {
                Mannequin man = Mannequin.create(EntityTypes.MANNEQUIN, level);
                man.setPos(OX - 1.7 + i * 1.7, stage.y, OZ);
                man.setYRot(-12.0f);
                man.setYBodyRot(-12.0f);
                man.setYHeadRot(-12.0f);
                level.addFreshEntity(man);
                men[i] = man;
                who[i] = put(level, stage, DragonBreed.PYGMY, ages[i], -1.7 + i * 1.7, 0.0, 1.0, 0.0f);
                who[i].setOwner(man);
                who[i].setTame(true, false);
            }
        }));
        steps.add(RulerShowcase.at(stage, 0.4, 1.9, 3.9, 0.0, 1.45, 0.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            for (int i = 0; i < 3; i++) {
                io.github.sirschrolli.kingdomsatwar.entity.dragon.Perch.climb(who[i], men[i]);
            }
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("schulter_vorn"));
        steps.add(RulerShowcase.at(stage, 1.6, 2.1, -3.2, 0.0, 1.35, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("schulter_hinten"));
        steps.add(RulerShowcase.at(stage, -0.75, 1.75, 1.35, 0.1, 1.62, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("schulter_nah"));
        steps.add(Step.server(level -> {
            for (Mannequin man : men) {
                man.setPose(net.minecraft.world.entity.Pose.CROUCHING);
            }
        }));
        steps.add(RulerShowcase.at(stage, -3.2, 1.6, 1.6, 0.0, 1.2, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("schulter_geduckt"));
    }

    static void ages(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            if (!Step.wanted("drache_alter_" + type.id())) {
                continue;
            }
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, false);
                double[] at = {-10.0, -7.4, -3.6, 1.8, 9.4};
                for (DragonStage age : DragonStage.values()) {
                    put(level, stage, type, age, at[age.ordinal()], 0.0, 0.0, -38.0f);
                }
            }));
            steps.add(RulerShowcase.at(stage, -1.0, 4.4, 17.0, 0.0, 2.2, 0.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_alter_" + type.id()));
            steps.add(RulerShowcase.at(stage, -8.6, 1.3, 3.2, -9.0, 0.6, 0.0));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_junge_" + type.id()));
        }
    }

    // =====================================================================================
    // Was er trägt, wer auf ihm sitzt, wie er zuschlägt
    // =====================================================================================

    static void dress(DragonEntity d, boolean steel, boolean draconium, boolean saddle, boolean bags) {
        d.setTame(true, false);
        if (steel || draconium) {
            d.setItemSlot(EquipmentSlot.BODY, new ItemStack(steel ? ModItems.STEEL_DRAGON_ARMOR.get() : ModItems.DRACONIUM_DRAGON_ARMOR.get()));
        }
        if (saddle) {
            d.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModItems.DRAGON_SADDLE.get()));
        }
        if (bags) {
            d.attachBags();
        }
    }

    static void gear(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        record Look(String name, DragonType type, DragonStage age, boolean steel, boolean draconium, boolean saddle, boolean bags) {}
        for (Look look : new Look[] {new Look("stahl", DragonType.WATER, DragonStage.ADULT, true, false, true, true),
                new Look("drakonium", DragonType.ICE, DragonStage.ADULT, false, true, false, false),
                new Look("sattel", DragonType.NATURE, DragonStage.ADULT, false, false, true, true),
                new Look("uralt", DragonType.EARTH, DragonStage.ELDER, false, true, true, true)}) {
            if (!Step.wanted("drache_zeug_" + look.name())) {
                continue;
            }
            float f = look.age().scale();
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(look.type()), 26, true);
                dress(put(level, stage, look.type(), look.age(), 0.0, 0.0, 0.0, 0.0f), look.steel(), look.draconium(), look.saddle(), look.bags());
            }));
            steps.add(RulerShowcase.at(stage, 6.5 * f, 3.4 * f, 8.0 * f, 0.0, 2.6 * f, 1.0));
            steps.add(Step.waitTicks(60));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("drache_zeug_" + look.name()));
            steps.add(RulerShowcase.at(stage, 7.0 * f, 6.4 * f, -5.0 * f, 0.0, 2.4 * f, 0.6));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("drache_zeug_" + look.name() + "_hinten"));
        }
    }

    static Mannequin rider(ServerLevel level, net.minecraft.world.entity.Entity dragon) {
        Mannequin m = Mannequin.create(EntityTypes.MANNEQUIN, level);
        m.snapTo(dragon.getX(), dragon.getY(), dragon.getZ(), dragon.getYRot(), 0.0f);
        level.addFreshEntity(m);
        m.startRiding(dragon, true, false);
        return m;
    }

    private static ItemStack banner(ServerLevel level, io.github.sirschrolli.kingdomsatwar.war.Realm realm) {
        return realm.banner(level.registryAccess());
    }

    /** Das Wappen am Sattel, Narben und Ringe, und wie er schläft. */
    static void crest(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        record Look(String name, DragonBreed breed, io.github.sirschrolli.kingdomsatwar.war.Realm realm, boolean sleeps) {}
        for (Look look : new Look[] {new Look("feuer", DragonBreed.FIRE, io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN, false),
                new Look("eis", DragonBreed.ICE, io.github.sirschrolli.kingdomsatwar.war.Realm.EISENMARK, false),
                new Look("zwilling", DragonBreed.TWIN, io.github.sirschrolli.kingdomsatwar.war.Realm.DORNFELS, false),
                new Look("natur", DragonBreed.NATURE, null, true)}) {
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(look.breed()), 30, false);
                DragonEntity d = put(level, stage, look.breed(), DragonStage.ADULT, 0.0, 0.0, 0.0, 0.0f);
                java.util.UUID id = java.util.UUID.randomUUID();
                while (look.sleeps() && io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter.of(id) != io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter.LAZY) {
                    id = java.util.UUID.randomUUID();
                }
                if (look.sleeps()) {
                    d.discard();
                    d = ModEntities.dragonType(look.breed()).create(level, EntitySpawnReason.COMMAND);
                    d.setUUID(id);
                    d.setNoAi(true);
                    d.setPersistenceRequired();
                    d.applyStage(DragonStage.ADULT, false);
                    RulerShowcase.place(level, d, new Vec3(OX, stage.y, OZ), 0.0f, true);
                    d.setTame(true, false);
                    d.setInSittingPose(true);
                } else {
                    dress(d, false, false, true, false);
                    d.fly(banner(level, look.realm()));
                    d.marks().wear(3, 5);
                }
            }));
            if (look.sleeps()) {
                steps.add(Step.waitTicks(20));
                steps.add(Step.once(minecraft -> minecraft.level.entitiesForRendering().forEach(e -> {
                    if (e instanceof DragonEntity d) {
                        d.lull();
                    }
                })));
            }
            steps.add(RulerShowcase.at(stage, 8.5, 4.0, 9.0, 0.0, 3.4, 0.5));
            steps.add(Step.waitTicks(70));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("wappen_" + look.name()));
            steps.add(RulerShowcase.at(stage, -9.0, 4.6, -8.0, 0.0, 3.0, -1.0));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("wappen_" + look.name() + "_hinten"));
        }
    }

    /** Der Drachenhorst: einer landet, einer schläft im Nest, unten bürstet der Pfleger einen Jungen. */
    static void roost(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            for (BlockPos pos : BlockPos.betweenClosed(OX - 44, stage.y, OZ - 44, OX + 44, stage.y + 14, OZ + 44)) {
                if (!level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            floor(level, stage, ground(DragonType.NATURE), 40, false);
            BlockPos foot = BlockPos.containing(OX, stage.y, OZ);
            io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.DRAGON_ROOST.blueprint(0).placeAll(level, foot, net.minecraft.world.level.block.Rotation.NONE);
            var plan = io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.DRAGON_ROOST.blueprint(0);
            BlockPos nest = plan.anchor("nest", BlockPos.ZERO);
            BlockPos deck = plan.anchor("deck", BlockPos.ZERO);
            DragonEntity sleeper = ModEntities.DRAGONS.get(DragonType.EARTH).get().create(level, EntitySpawnReason.COMMAND);
            java.util.UUID id = java.util.UUID.randomUUID();
            while (io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter.of(id) != io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter.LAZY) {
                id = java.util.UUID.randomUUID();
            }
            sleeper.setUUID(id);
            sleeper.applyStage(DragonStage.ADOLESCENT, false);
            RulerShowcase.place(level, sleeper, new Vec3(OX + 0.5, stage.y + nest.getY(), OZ + nest.getZ() + 0.5), 180.0f, true);
            sleeper.setTame(true, false);
            sleeper.setInSittingPose(true);
            DragonEntity host = put(level, stage, DragonBreed.ICE, DragonStage.ADULT, 1.0, deck.getY(), deck.getZ() + 0.5, 200.0f);
            dress(host, false, false, true, false);
            host.fly(banner(level, io.github.sirschrolli.kingdomsatwar.war.Realm.SILBERAU));
            DragonEntity flyer = put(level, stage, DragonBreed.FIRE, DragonStage.ADULT, -17.0, 13.0, -10.0, 250.0f);
            flyer.setFlying(true);
            DragonEntity young = put(level, stage, DragonBreed.WATER, DragonStage.JUVENILE, -8.5, 0.0, -11.0, 120.0f);
            var keeper = ModEntities.CITIZEN.get().create(level, EntitySpawnReason.COMMAND);
            keeper.setProfession(io.github.sirschrolli.kingdomsatwar.economy.town.Profession.DRAGON_KEEPER);
            RulerShowcase.place(level, keeper, new Vec3(OX - 7.0, stage.y, OZ - 13.4), 30.0f, true);
            keeper.setWorking(true);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.level.entitiesForRendering().forEach(e -> {
            if (e instanceof DragonEntity d && d.isInSittingPose()) {
                d.lull();
            }
        })));
        steps.add(RulerShowcase.at(stage, -19.0, 13.0, -31.0, 0.0, 10.5, 0.0));
        steps.add(Step.waitTicks(70));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("horst_ganz"));
        steps.add(RulerShowcase.at(stage, -8.5, 15.5, -14.5, 0.5, 11.0, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("horst_deck"));
        steps.add(RulerShowcase.at(stage, -13.6, 2.2, -15.6, -8.0, 1.2, -12.2));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("horst_pfleger"));
    }

    /** Gefärbte Drachen in einer Reihe: vier Feuer-, vier Eisdrachen. */
    static void dyed(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        net.minecraft.world.item.DyeColor[][] rows = {{null, net.minecraft.world.item.DyeColor.BLUE, net.minecraft.world.item.DyeColor.PURPLE, net.minecraft.world.item.DyeColor.BLACK},
                {net.minecraft.world.item.DyeColor.RED, net.minecraft.world.item.DyeColor.YELLOW, net.minecraft.world.item.DyeColor.LIME, net.minecraft.world.item.DyeColor.WHITE}};
        DragonBreed[] breeds = {DragonBreed.FIRE, DragonBreed.ICE};
        for (int row = 0; row < 2; row++) {
            int r = row;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(DragonType.NATURE), 34, false);
                for (int i = 0; i < 4; i++) {
                    DragonEntity d = put(level, stage, breeds[r], DragonStage.ADULT, -12.0 + i * 8.0, 0.0, -Math.abs(i - 1.5) * 2.0, 24.0f);
                    d.dye(rows[r][i]);
                }
            }));
            steps.add(RulerShowcase.at(stage, 1.0, 5.0, 21.0, 0.0, 2.6, 0.0));
            steps.add(Step.waitTicks(80));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.screenshot("gefaerbt_" + breeds[row].shape()));
        }
    }

    /** Zu zweit im Drachensattel: abheben, eine Kurve fliegen, wieder landen. */
    static void ride(Deque<Step> steps, boolean bare) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        String name = bare ? "film_drache_blank" : "film_drache_ritt";
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.ICE), 26, false);
            DragonEntity d = put(level, stage, bare ? DragonType.FIRE : DragonType.ICE, DragonStage.ADULT, -14.0, 0.0, -8.0, -90.0f);
            dress(d, false, false, !bare, !bare);
            rider(level, d);
            if (!bare) {
                rider(level, d);
                d.fly(banner(level, io.github.sirschrolli.kingdomsatwar.war.Realm.SILBERAU));
                d.marks().wear(2, 4);
            }
            who[0] = d;
        }));
        int[] tick = {0};
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.record(name, 120, minecraft -> {
            DragonEntity d = who[0];
            if (d == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                if (t == 8) {
                    d.setFlying(true);
                }
                double speed = t < 14 ? 0.0 : Math.min(0.42, (t - 14) * 0.03);
                double climb = t < 16 ? 0.0 : t < 46 ? 0.16 : t > 92 ? -0.10 : 0.0;
                float yaw = d.getYRot() + (t > 34 && t < 88 ? 3.6f : 0.0f);
                d.setYRot(yaw);
                d.setYBodyRot(yaw);
                d.setYHeadRot(yaw);
                Vec3 dir = Vec3.directionFromRotation(0, yaw);
                d.setPos(d.getX() + dir.x * speed, d.getY() + climb, d.getZ() + dir.z * speed);
                for (net.minecraft.world.entity.Entity p : d.getPassengers()) {
                    p.setYRot(yaw);
                    p.setYHeadRot(yaw);
                    p.setYBodyRot(yaw);
                    d.positionRider(p);
                }
            });
            Vec3 fwd = Vec3.directionFromRotation(0, d.getYRot());
            Vec3 right = Vec3.directionFromRotation(0, d.getYRot() + 90.0f);
            double turn = t * 0.035;
            Vec3 cam = d.position().add(right.scale(8.4 * Math.cos(turn))).add(fwd.scale(1.0 - 8.4 * Math.sin(turn))).add(0.0, 4.6, 0.0);
            Vec3 look = d.position().add(fwd.scale(1.0)).add(0.0, 2.7, 0.0).subtract(cam);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", cam.x, cam.y - 1.62, cam.z, yaw, pitch));
        }));
    }

    // =====================================================================================
    // Ein Tal, durch das ein Drache fliegt
    // =====================================================================================

    private static double smooth(double x) {
        x = Math.max(0.0, Math.min(1.0, x));
        return x * x * (3.0 - 2.0 * x);
    }

    /** Wie hoch das Land an dieser Stelle ist (Blöcke über dem Boden der Bühne; unter null steht Wasser). */
    private static int rise(int x, int z) {
        double side = Math.abs(z + 6.0 * Math.sin(x * 0.045));
        double slope = smooth((side - 11.0) / 30.0);
        double n = 3.4 * Math.sin(x * 0.13 + z * 0.05) + 2.6 * Math.cos(z * 0.17 - x * 0.07) + 1.4 * Math.sin(x * 0.31 + z * 0.27);
        double ends = smooth((Math.abs(x) - 70.0) / 24.0) * 10.0;
        return (int) Math.round(-3.0 + slope * 34.0 + n * (0.15 + slope) + ends);
    }

    private static final int LEDGE_X = -62;
    private static final int LEDGE_Z = -22;
    private static final int LEDGE_Y = 17;

    private static void valley(ServerLevel level, int cx, int y, int cz) {
        java.util.Random random = new java.util.Random(7L);
        for (int x = -92; x <= 92; x++) {
            for (int z = -52; z <= 52; z++) {
                int h = rise(x, z);
                boolean ledge = (x - LEDGE_X) * (x - LEDGE_X) + (z - LEDGE_Z) * (z - LEDGE_Z) < 46;
                if (ledge) {
                    h = LEDGE_Y;
                }
                int steep = Math.max(Math.abs(rise(x + 1, z) - rise(x - 1, z)), Math.abs(rise(x, z + 1) - rise(x, z - 1)));
                int spot = Math.floorMod((x * 73856093) ^ (z * 19349663), 11);
                Block top = h >= 24 || h >= 19 && spot > 4 ? Blocks.SNOW_BLOCK : ledge || steep > 3 ? (spot < 4 ? Blocks.ANDESITE : Blocks.STONE)
                        : h <= 0 ? (spot < 5 ? Blocks.GRAVEL : Blocks.SAND) : spot == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
                for (int dy = Math.min(h - 3, -4); dy < Math.max(h, 0); dy++) {
                    Block block = dy == h - 1 ? top : dy < h ? Blocks.STONE : Blocks.WATER;
                    level.setBlock(new BlockPos(cx + x, y + dy, cz + z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                if (h > 0 && h < 17 && !ledge && steep < 4) {
                    BlockPos up = new BlockPos(cx + x, y + h, cz + z);
                    if (random.nextInt(46) == 0) {
                        spruce(level, up, 5 + random.nextInt(4));
                    } else if (top == Blocks.GRASS_BLOCK && random.nextInt(5) == 0) {
                        level.setBlock(up, (random.nextInt(4) == 0 ? Blocks.FERN : random.nextInt(7) == 0 ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static final int RAFT_X = 35;
    private static final int RAFT_Z = 1;

    /** Ein Floß mit Mast und Segel mitten auf dem See, darauf eine Zielscheibe von Mann. */
    private static net.minecraft.world.entity.LivingEntity raft(ServerLevel level, int cx, int y, int cz) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean rim = Math.abs(x) == 4 || Math.abs(z) == 3;
                level.setBlock(new BlockPos(cx + RAFT_X + x, y - 1, cz + RAFT_Z + z), (rim ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int i = 0; i < 8; i++) {
            level.setBlock(new BlockPos(cx + RAFT_X + 1, y + i, cz + RAFT_Z), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int z = -2; z <= 2 && i > 2 && i < 7; z++) {
                level.setBlock(new BlockPos(cx + RAFT_X + 2, y + i, cz + RAFT_Z + z), net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getValue(net.minecraft.resources.Identifier.withDefaultNamespace(i % 2 == 1 ? "red_wool" : "white_wool")).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        Mannequin man = Mannequin.create(EntityTypes.MANNEQUIN, level);
        man.snapTo(cx + RAFT_X - 1.5, y, cz + RAFT_Z + 0.5, 90.0f, 0.0f);
        man.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
        level.addFreshEntity(man);
        return man;
    }

    private static void spruce(ServerLevel level, BlockPos at, int high) {
        var leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true);
        for (int i = high; i >= 1; i--) {
            int r = i == high ? 0 : Math.min(2, 1 + (high - i) % 2 + (high - i) / 4);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) + Math.abs(z) <= r + (r > 1 ? 1 : 0) && (x != 0 || z != 0 || i == high)) {
                        BlockPos p = at.offset(x, i, z);
                        if (level.getBlockState(p).isAir()) {
                            level.setBlock(p, leaves, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        for (int i = 0; i < high; i++) {
            level.setBlock(at.above(i), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(at.above(high + 1), leaves, Block.UPDATE_CLIENTS);
    }

    /** Sein Weg: Zeit, Ort (x, Höhe, z). */
    private static final double[][] WAY = {{0, LEDGE_X, LEDGE_Y, LEDGE_Z}, {46, LEDGE_X, LEDGE_Y, LEDGE_Z}, {56, -60, 19.0, -20.6}, {70, -52, 20.0, -16}, {90, -36, 12.5, -7}, {112, -15, 4.2, 3},
            {134, 5, 3.0, 5}, {154, 23, 7.0, 0}, {174, 40, 13.0, -6}, {194, 57, 14.5, 1}, {214, 72, 10.0, 9}, {240, 92, 9.0, 4}, {270, 118, 12.0, 0}};

    private static Vec3 way(double t) {
        int i = 1;
        while (i < WAY.length - 2 && WAY[i + 1][0] <= t) {
            i++;
        }
        double[] a = WAY[i - 1];
        double[] b = WAY[i];
        double[] c = WAY[i + 1];
        double[] d = WAY[Math.min(WAY.length - 1, i + 2)];
        if (t <= b[0]) {
            c = b;
            b = a;
            a = WAY[0];
            d = WAY[i + 1];
        }
        double u = Math.max(0.0, Math.min(1.0, (t - b[0]) / Math.max(1.0, c[0] - b[0])));
        double[] out = new double[3];
        for (int k = 0; k < 3; k++) {
            double m0 = (c[k + 1] - a[k + 1]) / Math.max(1.0, c[0] - a[0]) * (c[0] - b[0]);
            double m1 = (d[k + 1] - b[k + 1]) / Math.max(1.0, d[0] - b[0]) * (c[0] - b[0]);
            if (b[0] < 46) {
                m0 = 0.0;
                m1 = 0.0;
            }
            double u2 = u * u;
            double u3 = u2 * u;
            out[k] = (2 * u3 - 3 * u2 + 1) * b[k + 1] + (u3 - 2 * u2 + u) * m0 + (-2 * u3 + 3 * u2) * c[k + 1] + (u3 - u2) * m1;
        }
        return new Vec3(out[0], out[1], out[2]);
    }

    /** Vom Felsen hinab ins Tal, knapp über den See, eine Kurve, ein Feuerstoß und an der Kamera vorbei. */
    static void flight(Deque<Step> steps, DragonType type) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        int cx = OX;
        int cz = OZ + 300;
        DragonEntity[] who = {null};
        net.minecraft.world.entity.LivingEntity[] aim = {null};
        steps.add(Step.command("tp @s " + cx + " 130 " + cz));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(58);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            valley(level, cx, stage.y, cz);
            clearView(level, new Vec3(cx, stage.y, cz));
            DragonEntity d = ModEntities.DRAGONS.get(type).get().create(level, EntitySpawnReason.COMMAND);
            d.setNoAi(true);
            d.setPersistenceRequired();
            d.applyStage(DragonStage.ADULT, false);
            RulerShowcase.place(level, d, new Vec3(cx + LEDGE_X, stage.y + LEDGE_Y, cz + LEDGE_Z), -62.0f, true);
            dress(d, false, false, true, true);
            d.fly(banner(level, io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN));
            d.marks().wear(2, 5);
            aim[0] = raft(level, cx, stage.y, cz);
            Mannequin rider = rider(level, d);
            rider.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            rider.setItemSlot(EquipmentSlot.LEGS, new ItemStack(net.minecraft.world.item.Items.LEATHER_LEGGINGS));
            rider.setItemSlot(EquipmentSlot.FEET, new ItemStack(net.minecraft.world.item.Items.IRON_BOOTS));
            who[0] = d;
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> {
            Vec3[] view = view(0, new Vec3(cx, stage.y, cz));
            RulerShowcase.look(minecraft, view[0], view[1]);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(60));
        int[] tick = {0};
        steps.add(Step.record("film_drache_tal", 252, minecraft -> {
            DragonEntity d = who[0];
            int t = tick[0]++;
            Vec3 base = new Vec3(cx, stage.y, cz);
            Vec3 now = way(t);
            Vec3 next = way(t + 1.5).subtract(way(t - 0.5));
            float yaw = t < 50 ? -62.0f : (float) (-Math.atan2(next.x, next.z) * 180.0 / Math.PI);
            minecraft.getSingleplayerServer().execute(() -> {
                if (t == 6) {
                    d.roar();
                }
                if (t == 46) {
                    d.setFlying(true);
                }
                if (t == 122) {
                    d.setTarget(aim[0]);
                    d.startBreath(null);
                }
                if (t > 136 && t < 170 && t % 3 == 0) {
                    ServerLevel level = (ServerLevel) d.level();
                    for (int k = 0; k < 4; k++) {
                        BlockPos at = new BlockPos(cx + RAFT_X - 3 + level.getRandom().nextInt(7), stage.y, cz + RAFT_Z - 2 + level.getRandom().nextInt(5));
                        if (level.getBlockState(at).isAir()) {
                            level.setBlock(at, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
                if (t == 172) {
                    d.setTarget(null);
                }
                float turned = net.minecraft.util.Mth.approachDegrees(d.getYRot(), yaw, 5.0f);
                d.setYRot(turned);
                d.setYBodyRot(turned);
                d.setYHeadRot(turned);
                Vec3 p = base.add(now);
                d.setPos(p.x, p.y, p.z);
                for (net.minecraft.world.entity.Entity e : d.getPassengers()) {
                    e.setYRot(turned);
                    e.setYHeadRot(turned);
                    e.setYBodyRot(turned);
                    d.positionRider(e);
                }
            });
            Vec3[] view = view(t, base);
            RulerShowcase.look(minecraft, view[0], view[1]);
        }));
    }

    /** Wo die Kamera über dem Tal in diesem Bild steht und wohin sie schaut. */
    private static Vec3[] view(int t, Vec3 base) {
        Vec3 next = way(t + 1.5).subtract(way(t - 0.5));
        Vec3 at = base.add(way(t));
        Vec3 fwd = Vec3.directionFromRotation(0, t < 50 ? -62.0f : (float) (-Math.atan2(next.x, next.z) * 180.0 / Math.PI));
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 eye;
        Vec3 look = at.add(0.0, 2.6, 0.0);
        if (t < 58) {
            double w = t / 58.0;
            eye = base.add(LEDGE_X + 12.5 - 3.0 * w, LEDGE_Y + 2.6 + 0.6 * w, LEDGE_Z + 1.0 + 9.0 * w);
            look = look.add(fwd.scale(1.0)).add(0.0, 0.8, 0.0);
        } else if (t < 112) {
            double w = (t - 58) / 54.0;
            eye = at.add(right.scale(12.5 - 2.0 * w)).add(fwd.scale(-3.0 + 7.0 * w)).add(0.0, 5.0 - 2.4 * w, 0.0);
        } else if (t < 158) {
            double w = (t - 112) / 46.0;
            eye = at.add(right.scale(13.5 - 2.5 * w)).add(fwd.scale(9.0 - 5.0 * w)).add(0.0, 3.0 + 1.5 * w, 0.0);
            look = look.add(fwd.scale(4.5));
        } else if (t < 204) {
            eye = at.add(fwd.scale(-9.4)).add(0.0, 6.2, 0.0).add(right.scale(1.4));
            look = at.add(fwd.scale(8.0)).add(0.0, 1.8, 0.0);
        } else {
            eye = base.add(79.0, 9.5, 14.5);
        }
        return new Vec3[] {eye, look};
    }

    /** Bäume, die der Kamera im Weg stünden, kommen weg. */
    private static void clearView(ServerLevel level, Vec3 base) {
        for (int t = 0; t < 252; t += 2) {
            Vec3[] view = view(t, base);
            for (int k = 0; k < 2; k++) {
                BlockPos at = BlockPos.containing(view[0].lerp(view[1], k * 0.45));
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-4, -4, -4), at.offset(4, 5, 4))) {
                    if (level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Rolle, Looping, Kehre, und ein Sprung aus dem Sattel, den er auffängt: über demselben Tal, aus der Nähe verfolgt. */
    static void stunts(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        int cx = OX;
        int cz = OZ + 300;
        DragonEntity[] who = {null};
        steps.add(Step.command("tp @s " + cx + " 130 " + cz));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.fov().set(62);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            valley(level, cx, stage.y, cz);
            DragonEntity d = ModEntities.DRAGONS.get(DragonType.LIGHTNING).get().create(level, EntitySpawnReason.COMMAND);
            d.removeAllGoals(goal -> true);
            d.setPersistenceRequired();
            d.applyStage(DragonStage.ADULT, false);
            RulerShowcase.place(level, d, new Vec3(cx - 44.0, stage.y + 34.0, cz - 6.0), -90.0f, false);
            dress(d, false, false, true, false);
            d.fly(banner(level, io.github.sirschrolli.kingdomsatwar.war.Realm.EISENMARK));
            d.setFlying(true);
            Mannequin rider = rider(level, d);
            rider.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
            rider.setItemSlot(EquipmentSlot.LEGS, new ItemStack(net.minecraft.world.item.Items.LEATHER_LEGGINGS));
            d.setNoAi(true);
            who[0] = d;
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(minecraft -> RulerShowcase.look(minecraft, new Vec3(cx - 48.0, stage.y + 40.0, cz + 11.0), new Vec3(cx - 44.0, stage.y + 36.0, cz - 6.0))));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(3000));
        steps.add(Step.waitTicks(40));
        int[] tick = {0};
        Vec3[] eye = {null};
        steps.add(Step.record("film_drache_kunst", 190, minecraft -> {
            DragonEntity d = who[0];
            if (d == null) {
                return;
            }
            int t = tick[0]++;
            minecraft.getSingleplayerServer().execute(() -> {
                if (t == 0) {
                    d.setNoAi(false);
                    d.setPos(cx - 44.0, stage.y + 34.0, cz - 6.0);
                    d.setYRot(-90.0f);
                    d.setFlying(true);
                }
                if (d.flight().stunt() == null) {
                    d.setDeltaMovement(Vec3.directionFromRotation(0.0f, d.getYRot()).scale(0.72).add(0.0, t < 20 ? 0.0 : 0.02, 0.0));
                    d.setYBodyRot(d.getYRot());
                    d.setYHeadRot(d.getYRot());
                }
                if (t == 18) {
                    d.flight().begin(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStunt.ROLL_RIGHT);
                } else if (t == 58) {
                    d.flight().begin(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStunt.LOOP);
                } else if (t == 124) {
                    d.flight().begin(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStunt.TURN);
                }
                for (net.minecraft.world.entity.Entity e : d.getPassengers()) {
                    e.setYRot(d.getYRot());
                    e.setYHeadRot(d.getYRot());
                    e.setYBodyRot(d.getYRot());
                }
            });
            if (minecraft.level.getEntity(d.getId()) instanceof DragonEntity shown) {
                Vec3 at = shown.position().add(0.0, 2.0, 0.0);
                Vec3 wanted = at.add(t < 110 ? -4.0 : 8.0, 4.0, 17.0);
                eye[0] = eye[0] == null ? wanted : eye[0].lerp(wanted, 0.09);
                RulerShowcase.look(minecraft, eye[0], at);
            }
        }));
    }

    /** Das Drachenfenster: mit Sattel und Taschen, dazu ein Schlüpfling. */
    static void window(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] held = {null};
        for (int i = 0; i < 2; i++) {
            boolean young = i == 1;
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(DragonType.LIGHTNING), 26, false);
                DragonEntity d = put(level, stage, young ? DragonType.WATER : DragonType.LIGHTNING, young ? DragonStage.HATCHLING : DragonStage.ADULT, 0.0, 0.0, 0.0, 20.0f);
                net.minecraft.server.level.ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
                d.tame(player);
                dress(d, !young, false, !young, !young);
                if (!young) {
                    d.setHealth(96.0f);
                    d.bags().setItem(0, new ItemStack(ModItems.STEEL_INGOT.get(), 41));
                    d.bags().setItem(1, new ItemStack(net.minecraft.world.item.Items.ARROW, 64));
                    d.bags().setItem(11, new ItemStack(ModItems.DRAGON_FOOD.get(), 17));
                    d.bags().setItem(12, new ItemStack(ModItems.DRAGON_HORN.get()));
                    d.fly(banner(level, io.github.sirschrolli.kingdomsatwar.war.Realm.EISENMARK));
                    d.marks().wear(1, 2);
                }
                held[0] = d;
            }));
            steps.add(RulerShowcase.at(stage, 6.0, 3.0, 8.0, 0.0, 2.0, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu.open(
                    level.getServer().getPlayerList().getPlayers().getFirst(), held[0])));
            steps.add(Step.waitTicks(24));
            steps.add(Step.screenshot("fenster_drache" + (young ? "_jung" : "")));
            steps.add(Step.server(level -> level.getServer().getPlayerList().getPlayers().getFirst().closeContainer()));
            steps.add(Step.waitTicks(6));
        }
    }

    /** Der Odem jeder Art, von der Seite. */
    static void breaths(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        for (DragonType type : DragonType.values()) {
            if (!Step.wanted("drache_odem_" + type.id())) {
                continue;
            }
            DragonEntity[] who = {null};
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                floor(level, stage, ground(type), 26, false);
                who[0] = put(level, stage, type, DragonStage.ADULT, 5.0, 0.0, 0.0, 90.0f);
            }));
            steps.add(RulerShowcase.at(stage, -1.5, 3.4, 13.5, -1.5, 2.4, 0.0));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(800));
            steps.add(Step.server(level -> who[0].startBreath(Vec3.directionFromRotation(12.0f, 90.0f))));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("drache_odem_" + type.id()));
            steps.add(Step.waitTicks(40));
        }
    }

    /** Biss nach vorn, Pranke dicht vor der Brust, Schwanz nach hinten, dann der Odem. */
    static void blows(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        DragonEntity[] who = {null};
        net.minecraft.world.entity.LivingEntity[] foe = {null};
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.FIRE), 26, false);
            who[0] = put(level, stage, DragonType.FIRE, DragonStage.ADULT, 0.0, 0.0, 0.0, 90.0f);
            foe[0] = WildSpiderShowcase.dummy(level, stage, -5.2, 0.2, -90.0f);
        }));
        steps.add(RulerShowcase.at(stage, -1.0, 3.2, 12.5, -0.6, 2.2, 0.0));
        List<WildSpiderShowcase.Cue> cues = List.of(
                new WildSpiderShowcase.Cue(6, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(26, level -> foe[0].teleportTo(OX - 2.6, stage.y, OZ + 1.0)),
                new WildSpiderShowcase.Cue(30, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(54, level -> foe[0].teleportTo(OX + 4.2, stage.y, OZ + 1.4)),
                new WildSpiderShowcase.Cue(60, level -> who[0].strike(level, foe[0])),
                new WildSpiderShowcase.Cue(94, level -> foe[0].teleportTo(OX - 11.0, stage.y, OZ)),
                new WildSpiderShowcase.Cue(98, level -> who[0].startBreath(foe[0].getEyePosition().subtract(who[0].headPosition()).normalize())));
        WildSpiderShowcase.film(steps, "film_drache_hiebe", 156, cues, minecraft -> { });
    }

    /** Auf Stufen und am Hang: Jeder Fuß steht auf seinem Block. */
    static void slopes(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            floor(level, stage, ground(DragonType.EARTH), 24, false);
            for (int x = -12; x <= 12; x++) {
                for (int z = -10; z <= 10; z++) {
                    int rise = x < 0 ? Math.max(0, z + 4) / 2 : (x > 4 ? (z + 20) % 3 : 0);
                    for (int y = 0; y < Math.min(rise, 5); y++) {
                        level.setBlock(new BlockPos(OX + x, stage.y + y, OZ + z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            put(level, stage, DragonType.ICE, DragonStage.ADULT, -6.0, 2.0, 0.0, 0.0f);
            put(level, stage, DragonType.FIRE, DragonStage.ADULT, 7.5, 2.0, 0.0, 20.0f);
        }));
        steps.add(RulerShowcase.at(stage, 1.0, 5.0, 14.0, 0.5, 2.6, 0.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("drache_hang"));
        steps.add(RulerShowcase.at(stage, -16.0, 4.0, 1.0, -6.0, 3.0, 0.0));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("drache_hang_seite"));
    }
}
