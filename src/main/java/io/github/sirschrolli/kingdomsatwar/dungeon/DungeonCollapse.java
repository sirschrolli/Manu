package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.network.DungeonClockPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Einsturz (seit 3.2.13): Drei Dinge geben einem Dungeon eine Frist. Die beiden Flüche mit seiner Uhr, die läuft, solange jemand darin ist
 * – beim {@link DungeonBane#COLLAPSE Einsturz} 30, bei der {@link DungeonBane#HOURGLASS Sanduhr} 45 Minuten –, und der Sieg: Ist der
 * Endgegner gefallen, steht der Dungeon noch zehn Minuten (seit 3.3.3, vorher fünf; nach der Uhr der Welt, ob jemand darin ist oder nicht). In den letzten Minuten
 * warnt er: Beim Einsturz bebt es jede Minute, in der letzten rieselt Staub und lösen sich Steine aus der Decke; bei der Sanduhr rinnt
 * Sand. Ist die Frist um, stürzt er ein – wer noch darin ist, ist begraben; nur die Sanduhr wirft sie hinaus (ohne die Beute des
 * Dungeons). Danach ist er nicht mehr spielbar: Sein Schlund ist verschüttet (sobald dessen Gegend geladen ist), und wer zurückkommt,
 * während er noch drin war, den erwischt es auch.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonCollapse {
    /** Die Frist beim Einsturz (Ticks, in denen jemand im Dungeon ist): 30 Minuten. */
    public static final long COLLAPSE_TICKS = 36000L;
    /** Die Frist der Sanduhr: 45 Minuten. */
    public static final long HOURGLASS_TICKS = 54000L;
    /** Ein bezwungener Dungeon steht noch zehn Minuten (seit 3.3.3; vorher fünf). */
    public static final long CONQUERED_TICKS = 12000L;
    /** In der letzten Minute bebt es, Steine fallen (beim Einsturz) oder Sand rinnt (bei der Sanduhr). */
    static final long QUAKE = 1200L;
    /** Die letzten drei Sekunden: Die Decke kommt herunter. */
    static final long FALL = 60L;

    private DungeonCollapse() {}

    /** Die Frist der Flüche (Ticks, in denen jemand darin ist) – oder 0: Er hat keine. */
    public static long limit(DungeonWorlds.Dungeon dungeon) {
        if (dungeon.has(DungeonBane.COLLAPSE)) {
            return COLLAPSE_TICKS;
        }
        return dungeon.has(DungeonBane.HOURGLASS) ? HOURGLASS_TICKS : 0L;
    }

    /** Wie lange dieser Dungeon noch steht (Ticks) – oder −1: Er hat keine Frist. */
    public static long left(MinecraftServer server, DungeonWorlds.Dungeon dungeon) {
        long left = Long.MAX_VALUE;
        long limit = limit(dungeon);
        if (limit > 0) {
            left = Math.max(0L, limit - dungeon.clock());
        }
        if (dungeon.doom() > 0) {
            left = Math.min(left, Math.max(0L, dungeon.doom() - server.overworld().getGameTime()));
        }
        return left == Long.MAX_VALUE ? -1L : left;
    }

    /** Der Endgegner ist gefallen: Der Dungeon steht noch zehn Minuten (einmal – wer ihn noch einmal bezwingt, verlängert nichts). */
    public static void conquered(ServerLevel realm, DungeonWorlds.Dungeon dungeon) {
        if (dungeon.doom() > 0 || dungeon.collapsed()) {
            return;
        }
        MinecraftServer server = realm.getServer();
        dungeon.setDoom(server.overworld().getGameTime() + CONQUERED_TICKS);
        DungeonWorlds.of(server).save(server);
    }

    // =====================================================================================
    // Die Uhr
    // =====================================================================================

    /** Alle zehn Ticks für jeden Dungeon, in dem jemand ist ({@code inside}: die Spieler darin, ohne Zuschauer). */
    static void tick(ServerLevel realm, DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> inside) {
        if (dungeon.collapsed()) {
            return;
        }
        MinecraftServer server = realm.getServer();
        // ein Dungeon, der schon vor 3.2.13 bezwungen war: Er stürzt zehn Minuten nach dem nächsten Besuch ein
        if (dungeon.bossSlain() && dungeon.doom() == 0) {
            conquered(realm, dungeon);
            for (ServerPlayer player : inside) {
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.doomed").withStyle(ChatFormatting.GOLD));
            }
        }
        if (inside.stream().allMatch(ServerPlayer::isCreative)) {
            // (im Kreativmodus läuft keine Uhr der Flüche; die zehn Minuten nach dem Sieg wacht onServerTick)
            return;
        }
        // die Uhr der Flüche: nur, solange jemand darin ist
        long limit = limit(dungeon);
        long curseBefore = Long.MAX_VALUE;
        long curseLeft = Long.MAX_VALUE;
        if (limit > 0) {
            curseBefore = limit - dungeon.clock();
            curseLeft = limit - dungeon.advanceClock(10);
        }
        // die zehn Minuten nach dem Sieg: nach der Uhr der Welt
        long doomLeft = dungeon.doom() > 0 ? dungeon.doom() - server.overworld().getGameTime() : Long.MAX_VALUE;
        long doomBefore = dungeon.doom() > 0 ? doomLeft + 10 : Long.MAX_VALUE;
        long left = Math.min(curseLeft, doomLeft);
        if (left == Long.MAX_VALUE) {
            return;
        }
        // (Sand rinnt, wenn die Sanduhr zuerst abläuft; sonst bebt es)
        boolean sand = limit == HOURGLASS_TICKS && curseLeft <= doomLeft;
        // seit 3.3.2: die Sanduhr am Bildschirmrand – was zuerst abläuft
        DungeonClockPayload clock = clock(limit, curseLeft, doomLeft);
        for (ServerPlayer player : inside) {
            ModNetwork.send(player, clock);
        }
        // (auch wer gerade zusieht, sieht sie)
        for (ServerPlayer watcher : realm.players()) {
            if (!inside.contains(watcher) && watcher.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_WATCH).dungeon()
                    == dungeon.index()) {
                ModNetwork.send(watcher, clock);
            }
        }
        if (left <= 0) {
            close(realm, worlds, dungeon, sand);
            return;
        }
        warn(realm, dungeon, inside, Math.min(curseBefore, doomBefore), left, sand);
        if (left <= QUAKE) {
            quake(realm, dungeon, inside, left, sand);
        }
        // (die Uhr übersteht einen Neustart: jede Minute gemerkt)
        if (limit > 0 && curseBefore / 1200 != curseLeft / 1200) {
            worlds.save(server);
        }
    }

    /**
     * Was die Sanduhr am Bildschirmrand zeigt (seit 3.3.2): die Frist, die zuerst abläuft – die Uhr der Flüche ({@code limit} lang, noch
     * {@code curseLeft}) oder die zehn Minuten nach dem Sieg (noch {@code doomLeft}); {@code Long.MAX_VALUE}: läuft nicht. {@code null},
     * wenn gar nichts läuft.
     */
    static DungeonClockPayload clock(long limit, long curseLeft, long doomLeft) {
        long left = Math.min(curseLeft, doomLeft);
        if (left == Long.MAX_VALUE) {
            return null;
        }
        boolean curse = curseLeft <= doomLeft;
        int kind = !curse ? DungeonClockPayload.CONQUERED : limit == HOURGLASS_TICKS ? DungeonClockPayload.HOURGLASS : DungeonClockPayload.COLLAPSE;
        return new DungeonClockPayload((int) Math.max(0L, left), (int) (curse ? limit : CONQUERED_TICKS), kind);
    }

    /** Was die Sanduhr am Bildschirmrand gerade zeigt (für die Spieltests) – oder {@code null}: Der Dungeon hat keine Frist. */
    public static DungeonClockPayload clock(MinecraftServer server, DungeonWorlds.Dungeon dungeon) {
        long limit = limit(dungeon);
        long curseLeft = limit > 0 ? limit - dungeon.clock() : Long.MAX_VALUE;
        long doomLeft = dungeon.doom() > 0 ? dungeon.doom() - server.overworld().getGameTime() : Long.MAX_VALUE;
        return clock(limit, curseLeft, doomLeft);
    }

    /**
     * Die Warnungen: bei der Sanduhr bei zehn, fünf und einer Minute; beim Einsturz (und nach dem Sieg) in jeder der letzten fünf
     * Minuten (es bebt).
     */
    private static void warn(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> inside, long before, long left, boolean sand) {
        for (int minutes = 10; minutes >= 1; minutes--) {
            long mark = minutes * 1200L;
            if (before <= mark || left > mark) {
                continue;
            }
            if (sand && minutes != 10 && minutes != 5 && minutes != 1 || !sand && minutes > 5) {
                return;
            }
            String key = "message.kingdomsatwar.dungeon." + (sand ? "hourglass" : "collapse") + (minutes == 1 ? "_last" : "");
            for (ServerPlayer player : inside) {
                if (sand) {
                    player.sendOverlayMessage(Component.translatable(key, minutes).withStyle(ChatFormatting.GOLD));
                    realm.playSound(null, player.blockPosition(), SoundEvents.SAND_FALL, SoundSource.AMBIENT, 1.0f, 0.6f);
                } else {
                    player.sendOverlayMessage(Component.translatable(key, minutes).withStyle(ChatFormatting.RED));
                    realm.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.AMBIENT, 0.6f, 0.5f);
                    realm.playSound(null, player.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.2f, 0.5f);
                    ModNetwork.send(player, new ScreenShakePayload(0.15f + 0.08f * (5 - minutes), 30));
                }
            }
            return;
        }
    }

    /** Die letzte Minute: Es bebt immer stärker, Staub rieselt, Steine lösen sich aus der Decke – oder es rinnt Sand. */
    private static void quake(ServerLevel realm, DungeonWorlds.Dungeon dungeon, List<ServerPlayer> inside, long left, boolean sand) {
        RandomSource random = realm.getRandom();
        float urgency = 1.0f - (float) left / QUAKE;
        boolean falling = left <= FALL;
        for (ServerPlayer player : inside) {
            if (player.isCreative()) {
                continue;
            }
            if (falling || left % 60 < 10) {
                ModNetwork.send(player, new ScreenShakePayload(sand ? 0.1f + 0.2f * urgency : falling ? 0.9f : 0.2f + 0.4f * urgency, falling ? 14 : 24));
            }
            BlockState dust = sand ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            for (int k = 0; k < (falling ? 6 : 2); k++) {
                realm.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, dust), player.getX() + (random.nextDouble() - 0.5) * 8.0,
                        player.getY() + 3.0 + random.nextDouble() * 2.0, player.getZ() + (random.nextDouble() - 0.5) * 8.0, 6, 0.6, 0.1, 0.6, 0.0);
            }
            if (sand) {
                if (random.nextFloat() < 0.3f + 0.5f * urgency) {
                    realm.playSound(null, player.blockPosition(), SoundEvents.SAND_FALL, SoundSource.AMBIENT, 0.8f, 0.5f + 0.3f * random.nextFloat());
                }
                continue;
            }
            if (random.nextFloat() < 0.25f + 0.5f * urgency) {
                realm.playSound(null, player.blockPosition(), random.nextBoolean() ? SoundEvents.GRAVEL_BREAK : SoundEvents.DEEPSLATE_BREAK,
                        SoundSource.AMBIENT, 1.0f, 0.4f + 0.2f * random.nextFloat());
            }
            // Steine aus der Decke: erst einzelne, ein paar Schritte entfernt; zuletzt ringsum (sie fallen nach einem Augenblick Staub)
            int rocks = falling ? 3 : random.nextFloat() < 0.15f + 0.45f * urgency ? 1 : 0;
            for (int k = 0; k < rocks; k++) {
                BlockPos ceiling = ceiling(realm, player, random, falling ? 1.0 : 2.5, falling ? 5.0 : 7.0);
                if (ceiling != null) {
                    DungeonShifts.dropRock(realm, ceiling, dungeon.theme());
                }
            }
            if (falling && left % 20 < 10) {
                realm.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 0.7f, 0.4f);
            }
        }
    }

    /** Ein Stück Decke ein paar Schritte vom Spieler (mindestens drei Blöcke über dem Boden, auch in hohen Hallen) – oder keins. */
    private static BlockPos ceiling(ServerLevel level, ServerPlayer player, RandomSource random, double near, double far) {
        for (int attempt = 0; attempt < 4; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dist = near + random.nextDouble() * (far - near);
            BlockPos feet = BlockPos.containing(player.getX() + Math.cos(angle) * dist, player.getY() + 0.1, player.getZ() + Math.sin(angle) * dist);
            // (Gras und Blumen am Boden stören nicht; die Decke ist der erste feste Block darüber, und darunter muss Luft sein)
            if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
                continue;
            }
            for (int dy = 1; dy <= 28; dy++) {
                BlockPos p = feet.above(dy);
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    if (dy >= 3 && level.getBlockState(p.below()).isAir()) {
                        return p.below();
                    }
                    break;
                }
            }
        }
        return null;
    }

    // =====================================================================================
    // Der Einsturz
    // =====================================================================================

    /** Die Frist eines Fluchs ist um – Einsturz oder Sanduhr, wie es der Fluch will (auch für Tests). */
    public static void close(ServerLevel realm, DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon) {
        close(realm, worlds, dungeon, !dungeon.has(DungeonBane.COLLAPSE) && dungeon.has(DungeonBane.HOURGLASS));
    }

    /**
     * Die Frist ist um: Der Dungeon ist zu und stürzt ein. Wer noch darin ist, den begräbt er – oder ({@code sand}: die Sanduhr) wirft ihn
     * hinaus, ohne die Beute des Dungeons. Dann wird sein Schlund verschüttet.
     */
    public static void close(ServerLevel realm, DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon, boolean sand) {
        if (dungeon.collapsed()) {
            return;
        }
        dungeon.collapse(sand);
        worlds.save(realm.getServer());
        KingdomsAtWar.LOGGER.info("Dungeon {} ({}) ist eingestürzt ({})", dungeon.index(), dungeon.theme().id(),
                sand ? "Sanduhr" : dungeon.has(DungeonBane.COLLAPSE) ? "Einsturz" : "bezwungen");
        for (ServerPlayer player : List.copyOf(realm.players())) {
            if (DungeonRealm.index(player.getX()) != dungeon.index() || player.isSpectator() || !player.isAlive()) {
                continue;
            }
            ModNetwork.send(player, new ScreenShakePayload(1.0f, 40));
            realm.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 1.4f, 0.5f);
            realm.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.AMBIENT, 0.5f, 0.4f);
            caught(realm, dungeon, player);
        }
        bury(realm.getServer(), worlds, dungeon);
    }

    /**
     * Wer in diesem eingestürzten Dungeon steckt (beim Einsturz, oder wer später zurückkommt): Er ist begraben – nur bei der Sanduhr
     * steht er draußen, ohne die Beute des Dungeons. Wer im Kreativmodus ist, steht nur draußen.
     */
    static void caught(ServerLevel realm, DungeonWorlds.Dungeon dungeon, ServerPlayer player) {
        if (player.isCreative()) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.collapsed").withStyle(ChatFormatting.GOLD));
            DungeonWorlds.escape(player);
            return;
        }
        if (dungeon.sanded()) {
            DungeonLoot.forfeit(player);
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.hourglass_out").withStyle(ChatFormatting.GOLD));
            DungeonWorlds.escape(player);
            return;
        }
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.collapse_now").withStyle(ChatFormatting.DARK_RED));
        DamageSource rubble = new DamageSource(realm.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.DUNGEON_COLLAPSE));
        player.hurtServer(realm, rubble, Float.MAX_VALUE);
        if (player.isAlive()) {
            // (was ihn auch gerettet hat – im verschütteten Dungeon bleibt er nicht)
            DungeonWorlds.escape(player);
        }
    }

    // =====================================================================================
    // Der Schlund
    // =====================================================================================

    /**
     * Der Schlund eines eingestürzten Dungeons wird verschüttet: Geröll in der Art des Dungeons füllt das Tor. Gibt zurück, ob es erledigt
     * ist (sonst – die Gegend ist nicht geladen – geschieht es später).
     */
    public static boolean bury(MinecraftServer server, DungeonWorlds worlds, DungeonWorlds.Dungeon dungeon) {
        if (!dungeon.collapsed() || dungeon.gateBuried()) {
            return true;
        }
        ServerLevel level = server.getLevel(dungeon.gateLevel());
        BlockPos gate = dungeon.gate();
        if (level == null || !level.isLoaded(gate)) {
            return false;
        }
        List<BlockPos> portal = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(gate.offset(-3, -5, -3), gate.offset(3, 5, 3))) {
            if (level.getBlockState(pos).getBlock() instanceof DungeonGateBlock block && !block.isExit()) {
                portal.add(pos.immutable());
            }
        }
        for (BlockPos pos : portal) {
            BlockState rubble = rubble(dungeon.theme(), pos);
            level.setBlock(pos, rubble, Block.UPDATE_ALL);
            level.levelEvent(2001, pos, Block.getId(rubble));
        }
        if (!portal.isEmpty()) {
            BlockPos middle = portal.get(portal.size() / 2);
            level.playSound(null, middle, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0f, 0.5f);
            level.playSound(null, middle, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 18, 1.0, 1.4, 1.0,
                    0.02);
        }
        dungeon.buryGate();
        worlds.save(server);
        KingdomsAtWar.LOGGER.info("Dungeon {}: Schlund bei {} verschüttet ({} Blöcke)", dungeon.index(), gate.toShortString(), portal.size());
        return true;
    }

    /** Das Geröll im Schlund: gemischt nach der Art des Dungeons (immer dasselbe an derselben Stelle). */
    static BlockState rubble(DungeonTheme theme, BlockPos pos) {
        Block[] mix = switch (theme) {
            case CRYPT -> new Block[] {Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.CRACKED_STONE_BRICKS, Blocks.GRAVEL, Blocks.COBBLED_DEEPSLATE};
            case FORGE -> new Block[] {Blocks.BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BASALT, Blocks.GRAVEL, Blocks.COBBLED_DEEPSLATE};
            case ICE -> new Block[] {Blocks.PACKED_ICE, Blocks.SNOW_BLOCK, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.PACKED_ICE};
            case SUNKEN -> new Block[] {Blocks.MOSSY_COBBLESTONE, Blocks.PRISMARINE, Blocks.GRAVEL, Blocks.SAND, Blocks.COBBLESTONE};
            case TOMB -> new Block[] {Blocks.SANDSTONE, Blocks.SAND, Blocks.CUT_SANDSTONE, Blocks.SAND, Blocks.SMOOTH_SANDSTONE};
            case NEST -> new Block[] {Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.COBWEB, Blocks.MUD_BRICKS};
            case FUNGAL -> new Block[] {Blocks.MOSSY_COBBLESTONE, Blocks.COARSE_DIRT, Blocks.STONE, Blocks.MOSS_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK};
            case CLOCKWORK -> new Block[] {Blocks.POLISHED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.STONE_BRICKS, Blocks.GRAVEL,
                    Blocks.CUT_COPPER.waxed().weathered()};
        };
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        return mix[(int) Math.floorMod(h >>> 33, (long) mix.length)].defaultBlockState();
    }

    /**
     * Alle zwei Sekunden: Bezwungene Dungeons, deren zehn Minuten um sind, stürzen ein – auch wenn niemand mehr darin ist; Schlünde
     * eingestürzter Dungeons, die beim Einsturz nicht geladen waren, werden verschüttet, sobald ihre Gegend es ist.
     */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 40 != 17) {
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(server);
        long now = server.overworld().getGameTime();
        for (DungeonWorlds.Dungeon dungeon : worlds.dungeons()) {
            if (!dungeon.collapsed() && dungeon.doom() > 0 && now >= dungeon.doom()) {
                ServerLevel realm = DungeonWorlds.realm(server, dungeon.theme());
                if (realm != null) {
                    close(realm, worlds, dungeon, false);
                }
            }
            if (dungeon.collapsed() && !dungeon.gateBuried()) {
                bury(server, worlds, dungeon);
            }
        }
    }
}
