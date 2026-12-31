package io.github.sirschrolli.kingdomsatwar.war.feud;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.RavenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Warfields;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was von einer Feldschlacht bleibt (seit 2.0, Teil 10): zertrampelte Erde, Waffen, Schilde und Banner. Am Tag kommen die Krähen, in der Nacht die Plünderer; nach einer Weile stehen dort die
 * Gräber der Gefallenen, und nach ein paar Tagen wächst Gras und Mohn darüber.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Battlefields {
    private static final long DAY = Feuds.DAY;
    /** So viele Fundstücke liegen höchstens auf einem Feld, so viele Stellen sind höchstens zertrampelt. */
    private static final int RELICS = 48;
    private static final int GROUND = 520;
    /** So viele große Trümmer jeder Art, und so viel Platz (Blöcke) zwischen ihnen. */
    private static final int WRECKS = 13;
    private static final double SPREAD = 5.5;
    /** Nach so langer Zeit (Ticks) sind die Toten begraben, beginnt das Gras zu wachsen, ist alles vorbei. */
    private static final long BURIED = 5000L;
    private static final long GROWS = DAY * 5 / 2;
    private static final long GONE = DAY * 6;
    static final String FLOCK = "kaw_battlefield";
    private static final int CROWS = 11;

    private Battlefields() {}

    /** Eine zertrampelte Stelle und wie sie vorher aussah. */
    record Patch(BlockPos pos, BlockState before) {
        static final Codec<Patch> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Patch::pos), BlockState.CODEC.fieldOf("before").forGetter(Patch::before))
                .apply(i, Patch::new));
    }

    /** Ein Schlachtfeld. */
    public static final class Field {
        static final long FIGHTING = Long.MIN_VALUE;
        static final Codec<Field> CODEC = CompoundTag.CODEC.xmap(Field::new, Field::write);

        final UUID id;
        final BlockPos center;
        final Realm a;
        final Realm b;
        float toward;
        /** Seit wann es still ist (Uhr der Oberwelt; {@link #FIGHTING}: Es wird noch gekämpft). */
        long since = FIGHTING;
        int fallenA;
        int fallenB;
        /** Niemand sah die Schlacht: Was von ihr blieb, wird erst hingelegt, wenn jemand kommt. */
        boolean unseen;
        boolean buried;
        /** In welcher Nacht zuletzt Plünderer kamen. */
        long looted = -1L;
        final List<Patch> ground = new ArrayList<>();
        final List<BlockPos> relics = new ArrayList<>();
        final List<BlockPos> graves = new ArrayList<>();
        /** Die eigenen Gefallenen je Spieler. */
        final Map<UUID, List<String>> own = new HashMap<>();

        Field(UUID id, BlockPos center, Realm a, Realm b, float toward) {
            this.id = id;
            this.center = center;
            this.a = a;
            this.b = b;
            this.toward = toward;
        }

        private Field(CompoundTag tag) {
            this.id = tag.read("Id", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
            this.center = tag.read("Center", BlockPos.CODEC).orElse(BlockPos.ZERO);
            Realm one = Realm.byId(tag.getStringOr("A", ""));
            Realm two = Realm.byId(tag.getStringOr("B", ""));
            this.a = one == null ? Realm.EISENMARK : one;
            this.b = two == null ? Realm.RABENSTEIN : two;
            this.toward = tag.getFloatOr("Toward", 0.0f);
            this.since = tag.getLongOr("Since", FIGHTING);
            this.fallenA = tag.getIntOr("FallenA", 0);
            this.fallenB = tag.getIntOr("FallenB", 0);
            this.unseen = tag.getBooleanOr("Unseen", false);
            this.buried = tag.getBooleanOr("Buried", false);
            this.looted = tag.getLongOr("Looted", -1L);
            this.ground.addAll(tag.read("Ground", Patch.CODEC.listOf()).orElse(List.of()));
            this.relics.addAll(tag.read("Relics", BlockPos.CODEC.listOf()).orElse(List.of()));
            this.graves.addAll(tag.read("Graves", BlockPos.CODEC.listOf()).orElse(List.of()));
            tag.read("Own", OWN).ifPresent(map -> map.forEach((player, names) -> this.own.put(player, new ArrayList<>(names))));
        }

        private static final Codec<Map<UUID, List<String>>> OWN = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf());

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.store("Id", UUIDUtil.CODEC, this.id);
            tag.store("Center", BlockPos.CODEC, this.center);
            tag.putString("A", this.a.id());
            tag.putString("B", this.b.id());
            tag.putFloat("Toward", this.toward);
            tag.putLong("Since", this.since);
            tag.putInt("FallenA", this.fallenA);
            tag.putInt("FallenB", this.fallenB);
            tag.putBoolean("Unseen", this.unseen);
            tag.putBoolean("Buried", this.buried);
            tag.putLong("Looted", this.looted);
            tag.store("Ground", Patch.CODEC.listOf(), this.ground);
            tag.store("Relics", BlockPos.CODEC.listOf(), this.relics);
            tag.store("Graves", BlockPos.CODEC.listOf(), this.graves);
            if (!this.own.isEmpty()) {
                tag.store("Own", OWN, this.own);
            }
            return tag;
        }

        public BlockPos center() {
            return this.center;
        }

        public List<BlockPos> relics() {
            return this.relics;
        }

        public List<BlockPos> graves() {
            return this.graves;
        }

        public int trampled() {
            return this.ground.size();
        }
    }

    private static UUID id(Feud feud) {
        return new UUID(feud.id.getMostSignificantBits(), feud.id.getLeastSignificantBits() + feud.round);
    }

    static Field field(ServerLevel level, Feud feud) {
        UUID id = id(feud);
        List<Field> all = Feuds.book(level).fields;
        for (Field field : all) {
            if (field.id.equals(id)) {
                return field;
            }
        }
        Field field = new Field(id, feud.field == null ? BlockPos.ZERO : feud.field, feud.a, feud.b, feud.toward);
        all.add(field);
        return field;
    }

    // =====================================================================================
    // Während der Schlacht
    // =====================================================================================

    /** Ein Krieger fällt: Etwas von ihm bleibt liegen. */
    static void fell(ServerLevel level, Feud feud, RealmWarriorEntity man) {
        Field field = field(level, feud);
        DyeColor color = Vassals.lord(level, man.realm()).field();
        RandomSource random = level.getRandom();
        // ab und zu bleibt mehr liegen als eine Waffe
        BattleWreckBlock.Kind big = switch (man.role()) {
            case CAPTAIN, BANNERMAN, DRUMMER -> random.nextInt(3) < 2 ? BattleWreckBlock.Kind.STANDARD : null;
            case PIKEMAN, LANCER, HALBERDIER, HORSE_ARCHER -> random.nextInt(4) == 0 ? BattleWreckBlock.Kind.LANCES : null;
            case ARCHER, LONGBOWMAN, CROSSBOWMAN, PAVISIER, DRAGONHUNTER -> random.nextInt(4) == 0 ? BattleWreckBlock.Kind.PAVISE : null;
            default -> random.nextInt(8) == 0 ? BattleWreckBlock.Kind.HEAP : null;
        };
        if (big != null && wreck(level, field, man.blockPosition(), big, color)) {
            return;
        }
        if (random.nextFloat() < 0.85f) {
            drop(level, field, man.blockPosition(), kind(man.role(), random), color);
        }
    }

    /** Fällt ein eigener Soldat auf einem Schlachtfeld, steht sein Name später auf einem Stein. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof SoldierEntity soldier) || !(soldier.level() instanceof ServerLevel level) || soldier.getOwnerId() == null) {
            return;
        }
        for (Feud feud : Feuds.book(level).feuds) {
            if (feud.stage == Feud.Stage.BATTLE && feud.field != null && soldier.blockPosition().distSqr(feud.field) < 70.0 * 70.0) {
                field(level, feud).own.computeIfAbsent(soldier.getOwnerId(), key -> new ArrayList<>()).add(soldier.getName().getString());
                Feuds.save(level);
                return;
            }
        }
    }

    private static BattleRelicBlock.Kind kind(WarriorRole role, RandomSource random) {
        if (random.nextInt(9) == 0) {
            return BattleRelicBlock.Kind.HELMET;
        }
        return switch (role) {
            case PIKEMAN, LANCER, HALBERDIER, DRAGONHUNTER -> BattleRelicBlock.Kind.SPEAR;
            case ARCHER, LONGBOWMAN, CROSSBOWMAN, PAVISIER, HORSE_ARCHER -> random.nextInt(4) == 0 ? BattleRelicBlock.Kind.SHIELD : BattleRelicBlock.Kind.ARROWS;
            case BANNERMAN, DRUMMER, CAPTAIN -> BattleRelicBlock.Kind.BANNER;
            case BERSERKER, GREATSWORD -> random.nextBoolean() ? BattleRelicBlock.Kind.AXE : BattleRelicBlock.Kind.SWORD;
            case KNIGHT, GUARD, FOOTMAN -> random.nextInt(5) < 2 ? BattleRelicBlock.Kind.SHIELD : BattleRelicBlock.Kind.SWORD;
            default -> BattleRelicBlock.Kind.values()[random.nextInt(5)];
        };
    }

    static boolean drop(ServerLevel level, Field field, BlockPos near, BattleRelicBlock.Kind kind, DyeColor color) {
        if (field.relics.size() >= RELICS || !griefing(level)) {
            return false;
        }
        RandomSource random = level.getRandom();
        for (int tries = 0; tries < 6; tries++) {
            BlockPos at = FieldBattle.ground(level, near.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1));
            if (at == null || Math.abs(at.getY() - near.getY()) > 3) {
                continue;
            }
            BlockState here = level.getBlockState(at);
            BlockState relic = Warfields.BATTLE_RELIC.get().defaultBlockState().setValue(BattleRelicBlock.KIND, kind).setValue(BattleRelicBlock.COLOR, color)
                    .setValue(BattleRelicBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random));
            if (!here.isAir() && !here.canBeReplaced() || !here.getFluidState().isEmpty() || !relic.canSurvive(level, at)) {
                continue;
            }
            level.setBlock(at, relic, Block.UPDATE_ALL);
            field.relics.add(at.immutable());
            return true;
        }
        return false;
    }

    private static int most(BattleWreckBlock.Kind kind) {
        return switch (kind) {
            case STANDARD, PAVISE, STAKES -> 2;
            case LANCES, HEAP -> 3;
            case CART, PYRE -> 1;
        };
    }

    /** Etwas Großes bleibt liegen, wenn dort Platz ist: ebener Boden ringsum, nicht zu dicht am nächsten, von jeder Art nur wenige. */
    static boolean wreck(ServerLevel level, Field field, BlockPos near, BattleWreckBlock.Kind kind, DyeColor color) {
        if (!griefing(level)) {
            return false;
        }
        List<BlockPos> others = new ArrayList<>();
        int same = 0;
        for (BlockPos relic : field.relics) {
            BlockState state = level.getBlockState(relic);
            if (state.is(Warfields.BATTLE_WRECK.get())) {
                others.add(relic);
                same += state.getValue(BattleWreckBlock.KIND) == kind ? 1 : 0;
            }
        }
        if (same >= most(kind) || others.size() >= WRECKS) {
            return false;
        }
        RandomSource random = level.getRandom();
        for (int tries = 0; tries < 10; tries++) {
            int wide = 1 + tries / 3;
            BlockPos at = FieldBattle.ground(level, near.offset(random.nextInt(wide * 2 + 1) - wide, 0, random.nextInt(wide * 2 + 1) - wide));
            if (at == null || Math.abs(at.getY() - near.getY()) > 3 || others.stream().anyMatch(other -> other.distSqr(at) < SPREAD * SPREAD) || !even(level, at)) {
                continue;
            }
            BlockState here = level.getBlockState(at);
            BlockState wreck = Warfields.BATTLE_WRECK.get().defaultBlockState().setValue(BattleWreckBlock.KIND, kind).setValue(BattleWreckBlock.COLOR, color)
                    .setValue(BattleWreckBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random));
            if (!here.isAir() && !here.canBeReplaced() || !here.getFluidState().isEmpty() || !wreck.canSurvive(level, at)) {
                continue;
            }
            // was ringsum wächst, liegt darunter
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
                flatten(level, field, pos.immutable());
            }
            level.setBlock(at, wreck, Block.UPDATE_ALL);
            field.relics.add(at.immutable());
            level.sendParticles(ParticleTypes.DUST_PLUME, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 14, 0.9, 0.3, 0.9, 0.03);
            return true;
        }
        return false;
    }

    /** Ist der Boden drei Blöcke im Geviert eben und frei? */
    private static boolean even(ServerLevel level, BlockPos at) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos side = at.offset(x, 0, z);
                BlockState below = level.getBlockState(side.below());
                BlockState here = level.getBlockState(side);
                if (!below.isFaceSturdy(level, side.below(), Direction.UP) || !here.getCollisionShape(level, side).isEmpty() || !here.getFluidState().isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Gras und Blumen unter den Stiefeln (sie wachsen später wieder nach). */
    private static void flatten(ServerLevel level, Field field, BlockPos feet) {
        BlockState plant = level.getBlockState(feet);
        if (plant.isAir() || !plant.canBeReplaced() && !plant.is(net.minecraft.tags.BlockTags.FLOWERS) || !plant.getFluidState().isEmpty() || plant.is(Warfields.BATTLE_RELIC.get())
                || plant.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF) || !plant.getCollisionShape(level, feet).isEmpty()) {
            return;
        }
        if (field.ground.size() < GROUND) {
            field.ground.add(new Patch(feet, plant));
            level.setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static boolean griefing(ServerLevel level) {
        return level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    /** Unter so vielen Füßen bleibt von der Wiese nichts übrig. */
    static void trample(ServerLevel level, Feud feud, List<RealmWarriorEntity> men) {
        if (men.isEmpty() || !griefing(level)) {
            return;
        }
        Field field = field(level, feud);
        RandomSource random = level.getRandom();
        for (int i = 0; i < 9 && field.ground.size() < GROUND; i++) {
            RealmWarriorEntity man = men.get(random.nextInt(men.size()));
            if (man.onGround()) {
                churn(level, field, man.blockPosition(), random);
            }
        }
    }

    /** Wo er steht, ist die Wiese dahin, und ein Stück daneben auch: So wachsen die Flecken zusammen. */
    private static void churn(ServerLevel level, Field field, BlockPos feet, RandomSource random) {
        mud(level, field, feet);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = feet.relative(side);
            if (random.nextInt(5) < 2) {
                mud(level, field, next);
            } else if (random.nextBoolean()) {
                flatten(level, field, next);
            }
        }
    }

    private static void mud(ServerLevel level, Field field, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState ground = level.getBlockState(below);
        BlockState plant = level.getBlockState(feet);
        if (!ground.is(Blocks.GRASS_BLOCK)) {
            return;
        }
        if (!plant.isAir() && !plant.is(Warfields.BATTLE_RELIC.get()) && !plant.is(Warfields.BATTLE_WRECK.get())) {
            flatten(level, field, feet.immutable());
            if (!level.getBlockState(feet).isAir()) {
                return;
            }
        }
        field.ground.add(new Patch(below.immutable(), ground));
        int pick = level.getRandom().nextInt(6);
        BlockState mud = pick < 3 ? Blocks.COARSE_DIRT.defaultBlockState() : pick < 5 ? Blocks.DIRT.defaultBlockState() : level.isRaining() ? Blocks.MUD.defaultBlockState()
                : Blocks.ROOTED_DIRT.defaultBlockState();
        level.setBlock(below, mud, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Die Schlacht ist vorbei. */
    static void after(ServerLevel level, Feud feud, boolean seen, int winner) {
        Field field = field(level, feud);
        field.since = Feuds.clock(level);
        field.fallenA = feud.fallenA;
        field.fallenB = feud.fallenB;
        field.unseen = !seen;
        if (seen) {
            baggage(level, field, -winner);
        }
        Feuds.save(level);
    }

    /** Was hinter den Reihen steht: die Spanischen Reiter beider Seiten, der umgestürzte Tross der Verlierer und eine Brandstelle daneben. */
    private static void baggage(ServerLevel level, Field field, int loser) {
        double a = Math.toRadians(field.toward);
        Vec3 ahead = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        Vec3 across = new Vec3(-ahead.z, 0.0, ahead.x);
        Vec3 mid = Vec3.atBottomCenterOf(field.center);
        place(level, field, mid.subtract(ahead.scale(9.0)).add(across.scale(7.0)), BattleWreckBlock.Kind.STAKES, field.a);
        place(level, field, mid.add(ahead.scale(9.0)).subtract(across.scale(7.0)), BattleWreckBlock.Kind.STAKES, field.b);
        Realm beaten = loser > 0 ? field.a : field.b;
        Vec3 back = mid.subtract(ahead.scale(loser * 15.0));
        place(level, field, back.add(across.scale(4.0)), BattleWreckBlock.Kind.CART, beaten);
        place(level, field, back.subtract(across.scale(4.5)), BattleWreckBlock.Kind.PYRE, beaten);
    }

    private static boolean place(ServerLevel level, Field field, Vec3 at, BattleWreckBlock.Kind kind, Realm realm) {
        BlockPos spot = BlockPos.containing(at);
        return wreck(level, field, FieldBattle.ground(level, spot) instanceof BlockPos top ? top : spot, kind, Vassals.lord(level, realm).field());
    }

    // =====================================================================================
    // Danach
    // =====================================================================================

    static void second(ServerLevel level, Feuds.Book book) {
        long now = Feuds.clock(level);
        boolean dirty = false;
        for (Field field : List.copyOf(book.fields)) {
            if (field.since == Field.FIGHTING) {
                if (book.feuds.stream().noneMatch(feud -> id(feud).equals(field.id))) {
                    field.since = now;                                                       // (die Schlacht wurde abgebrochen)
                    dirty = true;
                }
                continue;
            }
            long age = now - field.since;
            if (age < 0L) {
                field.since = now;
                age = 0L;
            }
            if (age > 30 * DAY) {
                book.fields.remove(field);                                                   // (dort war wochenlang niemand mehr)
                dirty = true;
                continue;
            }
            if (!level.isPositionEntityTicking(field.center)) {
                continue;
            }
            double near = nearest(level, field.center);
            if (near > 128.0) {
                continue;
            }
            dirty |= age(level, book, field, age, near);
        }
        if (dirty) {
            Feuds.save(level);
        }
    }

    private static double nearest(ServerLevel level, BlockPos pos) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                best = Math.min(best, Math.hypot(player.getX() - pos.getX(), player.getZ() - pos.getZ()));
            }
        }
        return best;
    }

    private static boolean age(ServerLevel level, Feuds.Book book, Field field, long age, double near) {
        boolean dirty = false;
        RandomSource random = level.getRandom();
        if (field.unseen && near > 20.0) {
            scatter(level, field, age);
            field.unseen = false;
            dirty = true;
        }
        if (!field.buried && (age > BURIED && near > 26.0 || age > DAY)) {
            bury(level, field);
            field.buried = true;
            dirty = true;
        }
        smoulder(level, field);
        long time = Math.floorMod(Feuds.clock(level), DAY);
        boolean day = time > 400L && time < 12000L;
        if (age < GROWS) {
            if (day && !level.isRaining() && random.nextInt(5) == 0) {
                crow(level, field);
            }
            long night = Math.floorDiv(Feuds.clock(level), DAY);
            if (time > 14500L && time < 21500L && field.looted != night && near > 22.0 && field.relics.size() >= 4 && random.nextInt(12) == 0) {
                field.looted = night;
                looters(level, field);
                dirty = true;
            }
        } else {
            // das Gras kommt zurück: Stelle um Stelle, solange jemand zusieht; war lange niemand da, gleich alles auf einmal
            int steps = age > GROWS + DAY ? 14 : random.nextInt(2) + 1;
            for (int i = 0; i < steps; i++) {
                dirty |= grow(level, field, random, age);
            }
            if (field.ground.isEmpty() && field.relics.isEmpty()) {
                for (BlockPos grave : field.graves) {
                    BlockState state = level.getBlockState(grave);
                    if (state.is(Warfields.WAR_GRAVE.get()) && !state.getValue(WarGraveBlock.OLD)) {
                        level.setBlock(grave, state.setValue(WarGraveBlock.OLD, true), Block.UPDATE_ALL);
                    }
                }
                flock(level, field).forEach(RavenEntity::discard);
                book.fields.remove(field);
                dirty = true;
            }
        }
        return dirty;
    }

    /** Über der Brandstelle steht eine Rauchsäule, die man von weitem sieht. */
    private static void smoulder(ServerLevel level, Field field) {
        for (BlockPos relic : field.relics) {
            BlockState state = level.getBlockState(relic);
            if (!state.is(Warfields.BATTLE_WRECK.get()) || BattleWreckBlock.glow(state) == 0) {
                continue;
            }
            RandomSource random = level.getRandom();
            for (ServerPlayer player : level.players()) {
                if (player.blockPosition().distSqr(relic) < 150.0 * 150.0) {
                    for (int i = 0; i < 5; i++) {
                        level.sendParticles(player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, relic.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.1,
                                relic.getY() + 0.8 + random.nextDouble() * 0.6, relic.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.1, 0, 0.0, 1.0, 0.0, 0.07 + random.nextDouble() * 0.02);
                    }
                }
            }
        }
    }

    /** Eine Schlacht ohne Zeugen: Jetzt kommt jemand vorbei – so sieht es dort aus. */
    private static void scatter(ServerLevel level, Field field, long age) {
        RandomSource random = level.getRandom();
        int count = Mth.clamp(field.fallenA + field.fallenB, 10, RELICS - 8);
        for (int i = 0; i < count; i++) {
            BlockPos at = around(field, random, 20.0);
            Realm realm = i % 2 == 0 ? field.a : field.b;
            drop(level, field, FieldBattle.ground(level, at) instanceof BlockPos top ? top : at, BattleRelicBlock.Kind.values()[random.nextInt(8)], Vassals.lord(level, realm).field());
        }
        // erst die großen Trümmer, dann der Schlamm
        BattleWreckBlock.Kind[] big = {BattleWreckBlock.Kind.STANDARD, BattleWreckBlock.Kind.STANDARD, BattleWreckBlock.Kind.LANCES, BattleWreckBlock.Kind.LANCES, BattleWreckBlock.Kind.LANCES,
                BattleWreckBlock.Kind.HEAP, BattleWreckBlock.Kind.HEAP, BattleWreckBlock.Kind.PAVISE, BattleWreckBlock.Kind.PAVISE};
        for (int i = 0; i < big.length; i++) {
            BlockPos at = around(field, random, 15.0);
            wreck(level, field, FieldBattle.ground(level, at) instanceof BlockPos top ? top : at, big[i], Vassals.lord(level, i % 2 == 0 ? field.a : field.b).field());
        }
        baggage(level, field, field.fallenA > field.fallenB ? 1 : -1);
        if (griefing(level)) {
            for (int i = 0; i < 190; i++) {
                // in der Mitte am dichtesten
                BlockPos top = FieldBattle.ground(level, around(field, random, i < 90 ? 9.0 : 17.0));
                if (top != null) {
                    churn(level, field, top, random);
                }
            }
        }
    }

    private static BlockPos around(Field field, RandomSource random, double radius) {
        double a = random.nextDouble() * Math.PI * 2.0;
        double r = Math.sqrt(random.nextDouble()) * radius;
        return field.center.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
    }

    /** Die Gräber: je Reich ein paar Hügel am Rand des Felds, und einer für die eigenen Leute jedes Spielers. */
    static void bury(ServerLevel level, Field field) {
        long day = Math.floorDiv(field.since, DAY) + 1;
        double a = Math.toRadians(field.toward);
        Vec3 ahead = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        Vec3 across = new Vec3(-ahead.z, 0.0, ahead.x);
        for (int side : new int[] {1, -1}) {
            int fallen = side > 0 ? field.fallenA : field.fallenB;
            Realm realm = side > 0 ? field.a : field.b;
            int hills = Math.min(3, (fallen + 11) / 12);
            for (int i = 0; i < hills; i++) {
                int here = fallen / hills + (i < fallen % hills ? 1 : 0);
                Vec3 spot = Vec3.atCenterOf(field.center).add(across.scale(14.0)).subtract(ahead.scale(side * (4.0 + i * 3.0)));
                if (dig(level, field, spot, across.scale(-1.0), Vassals.lord(level, realm).field()) instanceof WarGraveBlockEntity grave) {
                    grave.inscribe(realm, here, day);
                }
            }
        }
        int row = 0;
        for (List<String> names : field.own.values()) {
            for (int from = 0; from < names.size() && row < 6; from += 4) {
                Vec3 spot = Vec3.atCenterOf(field.center).subtract(across.scale(14.0)).add(ahead.scale((row % 2 == 0 ? 1 : -1) * ((row + 1) / 2) * 3.0));
                if (dig(level, field, spot, across, DyeColor.BLUE) instanceof WarGraveBlockEntity grave) {
                    grave.inscribe(names.subList(from, Math.min(names.size(), from + 4)), day);
                }
                row++;
            }
        }
    }

    private static @Nullable WarGraveBlockEntity dig(ServerLevel level, Field field, Vec3 spot, Vec3 looks, DyeColor color) {
        if (!griefing(level)) {
            return null;
        }
        for (int tries = 0; tries < 12; tries++) {
            BlockPos at = FieldBattle.ground(level, BlockPos.containing(spot.x + (tries + 1) / 2 * (tries % 2 == 0 ? 1 : -1) * Math.abs(looks.z), spot.y,
                    spot.z + (tries + 1) / 2 * (tries % 2 == 0 ? 1 : -1) * Math.abs(looks.x)));
            if (at == null || !level.getBlockState(at).isAir() && !level.getBlockState(at).canBeReplaced() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)
                    || !level.getBlockState(at.above()).isAir() && !level.getBlockState(at.above()).canBeReplaced()) {
                continue;
            }
            level.setBlock(at, Warfields.WAR_GRAVE.get().defaultBlockState().setValue(WarGraveBlock.FACING, Direction.getApproximateNearest(looks.x, 0.0, looks.z))
                    .setValue(WarGraveBlock.COLOR, color), Block.UPDATE_ALL);
            field.graves.add(at.immutable());
            return level.getBlockEntity(at) instanceof WarGraveBlockEntity grave ? grave : null;
        }
        return null;
    }

    /** Eine Stelle wächst zu – oder ein Fundstück verschwindet unter Gras und Mohn. */
    private static boolean grow(ServerLevel level, Field field, RandomSource random, long age) {
        if (!field.ground.isEmpty() && (field.relics.isEmpty() || random.nextInt(4) != 0)) {
            Patch patch = field.ground.remove(random.nextInt(field.ground.size()));
            BlockState now = level.getBlockState(patch.pos);
            if (patch.before.is(Blocks.GRASS_BLOCK)) {
                if (now.is(Blocks.COARSE_DIRT) || now.is(Blocks.DIRT) || now.is(Blocks.ROOTED_DIRT) || now.is(Blocks.MUD)) {
                    level.setBlock(patch.pos, patch.before, Block.UPDATE_ALL);
                    BlockPos above = patch.pos.above();
                    if (level.getBlockState(above).isAir() && random.nextInt(4) == 0) {
                        level.setBlock(above, (random.nextInt(3) == 0 ? Blocks.POPPY : Blocks.SHORT_GRASS).defaultBlockState(), Block.UPDATE_ALL);
                    }
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, patch.pos.getX() + 0.5, patch.pos.getY() + 1.1, patch.pos.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0.0);
                }
            } else if (now.isAir() && patch.before.canSurvive(level, patch.pos)) {
                level.setBlock(patch.pos, patch.before, Block.UPDATE_ALL);
            }
            return true;
        }
        if (field.relics.isEmpty()) {
            return false;
        }
        int index = random.nextInt(field.relics.size());
        BlockPos pos = field.relics.get(index);
        BlockState state = level.getBlockState(pos);
        BooleanProperty grown = state.is(Warfields.BATTLE_RELIC.get()) ? BattleRelicBlock.GROWN : state.is(Warfields.BATTLE_WRECK.get()) ? BattleWreckBlock.GROWN : null;
        if (grown == null) {
            field.relics.remove(index);
            return true;
        }
        if (!state.getValue(grown)) {
            level.setBlock(pos, state.setValue(grown, true), Block.UPDATE_ALL);
            return true;
        }
        if (age > GONE) {
            field.relics.remove(index);
            level.setBlock(pos, (Blocks.POPPY.defaultBlockState().canSurvive(level, pos) ? Blocks.POPPY : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }

    // =====================================================================================
    // Krähen und Plünderer
    // =====================================================================================

    static List<RavenEntity> flock(ServerLevel level, Field field) {
        return level.getEntitiesOfClass(RavenEntity.class, new AABB(field.center).inflate(60.0, 40.0, 60.0), raven -> raven.entityTags().contains(FLOCK) && !raven.isTame());
    }

    private static void crow(ServerLevel level, Field field) {
        if (flock(level, field).size() >= CROWS) {
            return;
        }
        RavenEntity crow = BiomeBeasts.RAVEN.get().create(level, EntitySpawnReason.EVENT);
        if (crow == null) {
            return;
        }
        RandomSource random = level.getRandom();
        double a = random.nextDouble() * Math.PI * 2.0;
        crow.snapTo(field.center.getX() + Math.cos(a) * 26.0, field.center.getY() + 16.0 + random.nextInt(6), field.center.getZ() + Math.sin(a) * 26.0, random.nextFloat() * 360.0f, 0.0f);
        crow.finalizeSpawn(level, level.getCurrentDifficultyAt(crow.blockPosition()), EntitySpawnReason.EVENT, null);
        BlockPos goal = field.relics.isEmpty() ? field.center : field.relics.get(random.nextInt(field.relics.size()));
        crow.setAnchor(Vec3.atCenterOf(goal));
        crow.addTag(FLOCK);
        level.addFreshEntity(crow);
    }

    /** In der Nacht kommen sie, um einzusammeln, was die Heere zurückließen. */
    private static void looters(ServerLevel level, Field field) {
        RandomSource random = level.getRandom();
        int count = 2 + random.nextInt(2);
        double a = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < count; i++) {
            BlockPos at = FieldBattle.ground(level, field.center.offset((int) Math.round(Math.cos(a) * 22.0) + i * 2, 0, (int) Math.round(Math.sin(a) * 22.0) + random.nextInt(3)));
            BanditEntity looter = at == null ? null : ModEntities.BANDIT.get().create(level, EntitySpawnReason.EVENT);
            if (looter == null) {
                continue;
            }
            looter.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360.0f, 0.0f);
            looter.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
            looter.plunder(field.center);
            level.addFreshEntity(looter);
        }
        level.playSound(null, field.center, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.HOSTILE, 1.0f, 0.8f);
    }

    /** Das nächste Fundstück, das ein Plünderer einsacken kann. */
    public static @Nullable BlockPos next(ServerLevel level, BlockPos center, BlockPos from) {
        BlockPos best = null;
        for (Field field : Feuds.book(level).fields) {
            if (field.center.distSqr(center) > 4.0) {
                continue;
            }
            for (BlockPos relic : field.relics) {
                if (level.getBlockState(relic).is(Warfields.BATTLE_RELIC.get()) && (best == null || relic.distSqr(from) < best.distSqr(from))) {
                    best = relic;
                }
            }
        }
        return best;
    }

    public static List<Field> all(ServerLevel level) {
        return Collections.unmodifiableList(Feuds.book(level).fields);
    }

    /** Für Tests und Vorführungen: Ein Feld altert (die Uhr der Welt bleibt stehen). */
    public static void devAge(ServerLevel level, Field field, long ticks) {
        field.since -= ticks;
        Feuds.save(level);
    }

    public static void devSecond(ServerLevel level) {
        second(level, Feuds.book(level));
    }
}
