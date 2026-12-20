package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.sky.FlightBan;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Bann des Labyrinths (seit 3.2.1): Wer zur Arena will, muss den Weg zu Fuß finden. In den Mauern (und ein paar Schritte davor)
 * lässt sich nichts abbauen und nichts setzen – nur Fackeln, um den Weg zu zeichnen (und wieder aufzuheben); Eimer und Feuer wirken
 * dort nicht, keine Explosion und kein Untier reißt eine Lücke; Enderperlen und Chorusfrüchte tragen nicht hinein; über dem Labyrinth
 * tragen keine Schwingen (der Flugbann – wer schon gleitet, sinkt sanft zu Boden); und wer doch auf die Mauern gelangt, den setzt die
 * Hecke in den Gang darunter. Wer im Kreativ- oder Zuschauermodus ist, bleibt frei.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class LabyrinthWard {
    /** So weit über die Außenmauer hinaus lässt sich nichts abbauen und nichts setzen. */
    public static final int MARGIN = 4;
    /** So lange hält der Flugbann nach (er wird erneuert, solange man über dem Labyrinth ist). */
    static final int BAN_TICKS = 40;
    /** Von Hand gebaute Labyrinthe (Tests und Vorführungen) – die Welt kennt sie nicht als Bauwerk. */
    private static final List<Maze> MANUAL = new CopyOnWriteArrayList<>();
    /** Wann jemand zuletzt welchen Hinweis bekam (damit er nicht jeden Tick erscheint). */
    private static final Map<UUID, Long> NOTICED = new HashMap<>();

    private LabyrinthWard() {}

    /**
     * Ein Labyrinth unter dem Bann.
     *
     * @param origin Mitte der Arena, y = Höhe der Gänge (erster freier Block über dem Boden)
     * @param half halbe Breite (die Außenmauern stehen bei ±half)
     * @param top Höhe der Mauern (y = 0 … top − 1)
     * @param cells Zellen je Seite
     * @param air der Luftraum (waagrecht): das Bauteil samt Rasen
     */
    public record Maze(BlockPos origin, int half, int top, int cells, BoundingBox air) {
        /** In den Mauern oder ein paar Schritte davor, wo man nichts abbauen und nichts setzen kann? */
        public boolean guards(BlockPos pos) {
            return Math.abs(pos.getX() - this.origin.getX()) <= this.half + MARGIN && Math.abs(pos.getZ() - this.origin.getZ()) <= this.half + MARGIN
                    && pos.getY() >= this.origin.getY() - 6 && pos.getY() <= this.origin.getY() + this.top + 6;
        }

        /** Im Luftraum, in dem keine Schwingen tragen (über dem Labyrinth und seinem Rasen, beliebig hoch)? */
        public boolean airspace(double x, double y, double z) {
            return x >= this.air.minX() && x < this.air.maxX() + 1 && z >= this.air.minZ() && z < this.air.maxZ() + 1
                    && y >= this.origin.getY() - 6;
        }

        /** Über dem Grundriss (die Außenmauern eingeschlossen)? */
        public boolean footprint(double x, double z) {
            return Math.abs(x - (this.origin.getX() + 0.5)) <= this.half + 0.8 && Math.abs(z - (this.origin.getZ() + 0.5)) <= this.half + 0.8;
        }

        /** Steht man hier oben auf den Mauern (oder Pfosten)? */
        public boolean onWalls(double x, double y, double z) {
            return this.footprint(x, z) && y >= this.origin.getY() + this.top - 0.01 && y <= this.origin.getY() + this.top + 4;
        }

        /** Die Mitte der Zelle, die diesem Punkt am nächsten liegt (Weltkoordinaten, auf Höhe der Gänge). */
        public BlockPos cell(double x, double z) {
            int i = Mth.clamp((int) Math.round((Math.floor(x) - this.origin.getX() + this.half - 2) / Labyrinth.PITCH), 0, this.cells - 1);
            int j = Mth.clamp((int) Math.round((Math.floor(z) - this.origin.getZ() + this.half - 2) / Labyrinth.PITCH), 0, this.cells - 1);
            return new BlockPos(this.origin.getX() - this.half + i * Labyrinth.PITCH + 2, this.origin.getY(),
                    this.origin.getZ() - this.half + j * Labyrinth.PITCH + 2);
        }
    }

    /** Das Labyrinth eines Bauteils. */
    public static Maze of(SitePiece piece) {
        Labyrinth.Layout layout = Labyrinth.layout(piece);
        return new Maze(piece.origin(), layout.half(), layout.top(), layout.cells(), piece.getBoundingBox());
    }

    /** Stellt ein von Hand gebautes Labyrinth unter den Bann (für Tests und Vorführungen). */
    public static Maze manual(SitePiece piece) {
        Maze maze = of(piece);
        MANUAL.add(maze);
        return maze;
    }

    /** Hebt den Bann über allen von Hand gebauten Labyrinthen wieder auf. */
    public static void forgetManual() {
        MANUAL.clear();
    }

    /** Das Labyrinth, in dessen Bereich (waagrecht: Bauteil samt Rasen) dieser Punkt liegt – oder {@code null}. */
    public static @Nullable Maze at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        for (Maze maze : MANUAL) {
            if (maze.airspace(pos.getX(), maze.origin().getY(), pos.getZ())) {
                return maze;
            }
        }
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        if (!server.hasChunk(cx, cz)) {
            return null;
        }
        Structure structure = server.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.LABYRINTH));
        if (structure == null) {
            return null;
        }
        for (StructureStart start : server.structureManager().startsForStructure(cx, cz, structure)) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof SitePiece site && site.kind() == SiteKind.LABYRINTH) {
                    BoundingBox box = piece.getBoundingBox();
                    if (pos.getX() >= box.minX() && pos.getX() <= box.maxX() && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                        return of(site);
                    }
                }
            }
        }
        return null;
    }

    /** Wer vom Bann frei ist: wer im Kreativ- oder Zuschauermodus spielt. */
    private static boolean free(Player player) {
        return player.isCreative() || player.isSpectator();
    }

    /** Darf dieser Spieler hier diesen Block setzen? (Fackeln immer, sonst nichts im Bann.) */
    public static boolean mayPlace(Player player, BlockPos pos, BlockState state) {
        if (free(player) || state.getBlock() instanceof BaseTorchBlock) {
            return true;
        }
        Maze maze = at(player.level(), pos);
        return maze == null || !maze.guards(pos);
    }

    /** Darf dieser Spieler hier abbauen? (Fackeln immer, sonst nichts im Bann.) */
    public static boolean mayBreak(Player player, BlockPos pos, BlockState state) {
        return mayPlace(player, pos, state);
    }

    /** Trägt ein Sprung (Enderperle, Chorusfrucht) hierher? Nicht ins Labyrinth hinein und nicht darin herum. */
    public static boolean mayLeap(Level level, Vec3 target) {
        Maze maze = at(level, BlockPos.containing(target));
        return maze == null || !maze.guards(BlockPos.containing(target));
    }

    /** Kann dieser Spieler gleiten (Elytren, Schwingen …)? */
    static boolean canGlide(LivingEntity entity) {
        if (entity.isFallFlying()) {
            return true;
        }
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (LivingEntity.canGlideUsing(entity.getItemBySlot(slot), slot)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Abbauen, setzen, Eimer und Feuer, Explosionen, Untiere
    // =====================================================================================

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.level().isClientSide() || mayBreak(player, event.getPos(), event.getState())
                || io.github.sirschrolli.kingdomsatwar.item.Blades.cutsWeb(player, event.getState())) {
            return;   // (Spinnweben zerschneidet eine Klinge auch hier, seit 1.0 Beta 5)
        }
        event.setCanceled(true);
        event.setNotifyClient(true);
        notice(player, "no_break");
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()
                || mayPlace(player, event.getPos(), event.getPlacedBlock())) {
            return;
        }
        event.setCanceled(true);
        notice(player, "no_place");
    }

    /** Lava, Wasser und Feuer: nicht an den Mauern (Hecke brennt). */
    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || free(player) || !kindles(event.getItemStack())) {
            return;
        }
        Maze maze = at(player.level(), event.getPos());
        if (maze != null && maze.guards(event.getPos())) {
            event.setCanceled(true);
            notice(player, "no_place");
        }
    }

    /** Ein voller Eimer wirkt über den Blick hinweg: nicht im Bann und nicht nahe davor. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || free(player) || !(event.getItemStack().getItem() instanceof BucketItem bucket)
                || bucket.getContent() == Fluids.EMPTY) {
            return;
        }
        Maze maze = at(player.level(), player.blockPosition());
        if (maze != null && near(maze, player.blockPosition(), 7)) {
            event.setCanceled(true);
            notice(player, "no_place");
        }
    }

    private static boolean near(Maze maze, BlockPos pos, int extra) {
        return Math.abs(pos.getX() - maze.origin().getX()) <= maze.half() + MARGIN + extra
                && Math.abs(pos.getZ() - maze.origin().getZ()) <= maze.half() + MARGIN + extra
                && pos.getY() >= maze.origin().getY() - 6 - extra && pos.getY() <= maze.origin().getY() + maze.top() + 6 + extra;
    }

    private static boolean kindles(ItemStack stack) {
        return stack.getItem() instanceof FlintAndSteelItem || stack.getItem() instanceof FireChargeItem
                || stack.getItem() instanceof BucketItem bucket && bucket.getContent() != Fluids.EMPTY;
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Maze maze = at(event.getLevel(), BlockPos.containing(event.getExplosion().center()));
        if (maze != null) {
            event.getAffectedBlocks().removeIf(maze::guards);
        }
    }

    /** Auch Untiere (ein Verwüster, ein Wither …) reißen keine Lücke in die Mauern. */
    @SubscribeEvent
    static void onMobBreak(LivingDestroyBlockEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        Maze maze = at(event.getEntity().level(), event.getPos());
        if (maze != null && maze.guards(event.getPos())) {
            event.setCanceled(true);
        }
    }

    // =====================================================================================
    // Enderperlen und Chorusfrüchte
    // =====================================================================================

    @SubscribeEvent
    static void onPearl(EntityTeleportEvent.EnderPearl event) {
        leap(event);
    }

    @SubscribeEvent
    static void onChorus(EntityTeleportEvent.ItemConsumption event) {
        leap(event);
    }

    private static void leap(EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof Player player) || free(player) || mayLeap(event.getTargetLevel(), event.getTarget())) {
            return;
        }
        event.setCanceled(true);
        notice(player, "no_leap");
    }

    // =====================================================================================
    // Schwingen und Mauern
    // =====================================================================================

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || free(player)) {
            return;
        }
        // wer gleitet, ist schnell: dann öfter nachsehen
        if (player.tickCount % (player.isFallFlying() ? 2 : 10) != 0) {
            return;
        }
        Maze maze = at(player.level(), player.blockPosition());
        if (maze != null) {
            tick(player, maze);
        }
    }

    /** Der Bann für einen Spieler im Bereich dieses Labyrinths (öffentlich für die Tests). */
    public static void tick(ServerPlayer player, Maze maze) {
        if (free(player)) {
            return;
        }
        if (maze.airspace(player.getX(), player.getY(), player.getZ()) && canGlide(player)) {
            boolean gliding = player.isFallFlying();
            FlightBan.apply(player, BAN_TICKS, null);
            if (gliding) {
                // sanft abgefangen: wer über dem Labyrinth die Schwingen verliert, sinkt zu Boden
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, true));
                notice(player, "no_wings");
            }
        }
        if (player.onGround() && maze.onWalls(player.getX(), player.getY(), player.getZ())) {
            setDown(player, maze);
        }
    }

    /** Wer auf den Mauern steht, den setzt die Hecke in den Gang darunter (die nächste freie Stelle der nächsten Zelle). */
    private static void setDown(ServerPlayer player, Maze maze) {
        if (player.isPassenger()) {
            player.stopRiding();
        }
        ServerLevel level = player.level();
        BlockPos cell = maze.cell(player.getX(), player.getZ());
        BlockPos target = cell;
        search:
        for (int r = 0; r <= 1; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos p = cell.offset(dx, 0, dz);
                    if (level.noCollision(player, player.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(p)))) {
                        target = p;
                        break search;
                    }
                }
            }
        }
        player.teleportTo(level, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, java.util.Set.of(), player.getYRot(),
                player.getXRot(), true);
        player.resetFallDistance();
        level.playSound(null, target, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
        notice(player, "no_walls");
    }

    /** Ein Hinweis über der Schnellleiste – derselbe höchstens alle drei Sekunden. */
    private static void notice(Player player, String key) {
        if (!(player instanceof ServerPlayer server)) {
            return;
        }
        long now = server.level().getGameTime();
        UUID id = new UUID(player.getUUID().getMostSignificantBits(), player.getUUID().getLeastSignificantBits() ^ key.hashCode());
        Long last = NOTICED.get(id);
        if (last != null && now - last < 60 && now >= last) {
            return;
        }
        NOTICED.put(id, now);
        if (NOTICED.size() > 512) {
            NOTICED.clear();
        }
        server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.labyrinth." + key).withColor(0xD8C48A));
    }
}
