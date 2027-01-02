package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import io.github.sirschrolli.kingdomsatwar.registry.Whales;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wo Wale auftauchen: nicht über die gewöhnliche Spawn-Liste (dort stünden sie Delfinen und Kalmaren im Weg, und ein Rudel bräuchte zu viel Platz auf einmal), sondern
 * hier, ein ganzer Verband auf einmal, weit genug vom Spieler, dass er nicht aus dem Nichts erscheint. In Sichtweite ist immer höchstens einer.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class WhalePods {
    /** So oft wird nachgesehen (Ticks) und so oft klappt es (im Schnitt alle fünf Minuten auf See). */
    private static final int EVERY = 300;
    private static final int CHANCE = 20;
    /** In diesem Umkreis gibt es keinen zweiten Verband. */
    private static final double ALONE = 190.0;
    private static final double NEAR = 44.0;
    private static final double FAR = 92.0;

    private WhalePods() {}

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD && level.dimension() != UrmeerDimension.LEVEL || level.getGameTime() % EVERY != 71
                || !level.tickRateManager().runsNormally() || !level.getGameRules().get(GameRules.SPAWN_MOBS)) {
            return;
        }
        RandomSource random = level.getRandom();
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isSpectator() && random.nextInt(CHANCE) == 0) {
                near(level, player, null);
            }
        }
    }

    /** Ein Verband im Meer um diesen Spieler ({@code kind} {@code null}: wer hier zu Hause ist); leer, wenn es hier nicht geht. */
    public static List<WhaleEntity> near(ServerLevel level, ServerPlayer player, @Nullable WhaleKind kind) {
        if (kind == null && !level.getEntitiesOfClass(WhaleEntity.class, new AABB(player.blockPosition()).inflate(ALONE, 200.0, ALONE)).isEmpty()) {
            return List.of();
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < (kind == null ? 10 : 60); i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double far = (kind == null ? NEAR : 18.0) + random.nextDouble() * ((kind == null ? FAR : 48.0) - (kind == null ? NEAR : 18.0));
            BlockPos top = surface(level, Mth.floor(player.getX() + Math.cos(a) * far), Mth.floor(player.getZ() + Math.sin(a) * far));
            if (top == null) {
                continue;
            }
            int water = depth(level, top);
            WhaleKind who = kind != null ? water >= kind.depth ? kind : null : WhaleKind.pick(level.getBiome(top), water, random);
            if (who != null && wide(level, top, who)) {
                return spawn(level, top, who, random);
            }
        }
        return List.of();
    }

    /** Der oberste Wasserblock hier, offen zum Himmel (Eis gilt auch, darunter leben Narwale); {@code null}: kein Meer oder nicht geladen. */
    private static @Nullable BlockPos surface(ServerLevel level, int x, int z) {
        if (!level.isLoaded(new BlockPos(x, level.getSeaLevel(), z))) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        for (int i = 0; i < 6; i++) {
            if (SeaCreatures.isWater(level, p)) {
                return p.immutable();
            }
            p.move(0, -1, 0);
        }
        return null;
    }

    private static int depth(ServerLevel level, BlockPos top) {
        return 1 + SeaCreatures.depthBelow(level, top, 40);
    }

    /** Auch ringsum ist das Meer tief genug. */
    private static boolean wide(ServerLevel level, BlockPos top, WhaleKind kind) {
        int r = Mth.ceil(kind.length) + 4;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            BlockPos p = surface(level, top.getX() + Mth.floor(Math.cos(a) * r), top.getZ() + Mth.floor(Math.sin(a) * r));
            if (p == null || depth(level, p) < kind.depth * 0.75) {
                return false;
            }
        }
        return true;
    }

    /** Setzt einen Verband aus: die Großen versetzt nebeneinander, oft ein Kalb an der Seite seiner Mutter. */
    public static List<WhaleEntity> spawn(ServerLevel level, BlockPos top, WhaleKind kind, RandomSource random) {
        List<WhaleEntity> pod = new ArrayList<>();
        int count = kind.podMin + random.nextInt(kind.podMax - kind.podMin + 1);
        boolean calf = count > 1 && random.nextFloat() < 0.45f;
        float yaw = random.nextFloat() * 360.0f;
        double down = Math.min(depth(level, top) * 0.5, 9.0);
        for (int i = 0; i < count; i++) {
            WhaleEntity whale = Whales.type(kind).create(level, EntitySpawnReason.EVENT);
            if (whale == null) {
                continue;
            }
            double side = i == 0 ? 0.0 : (i % 2 == 0 ? 1.0 : -1.0) * kind.width * 1.7 * ((i + 1) / 2);
            double back = i * kind.length * 0.25;
            double rad = yaw * Mth.DEG_TO_RAD;
            double x = top.getX() + 0.5 + Math.cos(rad) * side + Math.sin(rad) * back;
            double z = top.getZ() + 0.5 + Math.sin(rad) * side - Math.cos(rad) * back;
            whale.snapTo(x, top.getY() - down - kind.height * 0.5, z, yaw, 0.0f);
            whale.yBodyRot = whale.yHeadRot = yaw;
            whale.finalizeSpawn(level, level.getCurrentDifficultyAt(top), EntitySpawnReason.EVENT, null);
            if (calf && i == count - 1) {
                whale.grow(0.5f);
            }
            level.addFreshEntity(whale);
            pod.add(whale);
        }
        return pod;
    }

    // =====================================================================================
    // Zum Ausprobieren: /kaw wal [Art] [Kunststück]
    // =====================================================================================

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("wal").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> call(context.getSource(), null));
        for (WhaleKind kind : WhaleKind.values()) {
            root.then(Commands.literal(kind.shape).executes(context -> call(context.getSource(), kind)));
        }
        for (Trick trick : Trick.values()) {
            root.then(Commands.literal(trick.name().toLowerCase(Locale.ROOT)).executes(context -> show(context.getSource(), trick)));
        }
        return root;
    }

    private enum Trick {
        SPRUNG(WhaleAct.BREACH), BLASEN(WhaleAct.BLOW), TAUCHEN(WhaleAct.DIVE), SCHLAG(WhaleAct.SLAP), WINKEN(WhaleAct.WAVE), SINGEN(WhaleAct.SING), SCHAUEN(WhaleAct.SPY),
        FECHTEN(WhaleAct.FENCE);

        final WhaleAct act;

        Trick(WhaleAct act) {
            this.act = act;
        }
    }

    private static int call(CommandSourceStack source, @Nullable WhaleKind kind) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<WhaleEntity> pod = List.of();
        if (kind != null) {
            pod = near(level, player, kind);
        } else {
            // wer hier zu Hause ist – auch wenn schon andere in der Nähe sind
            for (int i = 0; i < 20 && pod.isEmpty(); i++) {
                pod = near(level, player, WhaleKind.values()[level.getRandom().nextInt(WhaleKind.values().length)]);
            }
        }
        if (pod.isEmpty()) {
            source.sendFailure(Component.translatable("command.kingdomsatwar.whale.no_sea"));
            return 0;
        }
        WhaleEntity first = pod.getFirst();
        int count = pod.size();
        source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.whale.here", count, first.getType().getDescription(), (int) first.distanceTo(player)), false);
        return count;
    }

    private static int show(CommandSourceStack source, Trick trick) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<WhaleEntity> whales = new ArrayList<>(level.getEntitiesOfClass(WhaleEntity.class, player.getBoundingBox().inflate(96.0), WhaleEntity::isAlive));
        whales.sort(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(player)));
        for (WhaleEntity whale : whales) {
            if (!whale.isCalf() && whale.perform(level, trick.act)) {
                source.sendSuccess(() -> Component.translatable("command.kingdomsatwar.whale.watch", whale.getDisplayName()), false);
                return 1;
            }
        }
        source.sendFailure(Component.translatable("command.kingdomsatwar.whale.nobody"));
        return 0;
    }
}
