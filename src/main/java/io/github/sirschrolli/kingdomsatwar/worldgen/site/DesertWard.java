package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * Der Bann der Wüste (seit 3.3.3): Im Fallentempel (seinem ganzen Bauplatz, über und unter der Erde) und im ganzen Sandgrab gibt kein
 * Stein nach – man kann nichts abbauen, also auch nicht um die Fallen herum graben oder durch die Wand in die Schatzkammer. Setzen lässt
 * sich dort nur eine Fackel (und wieder aufheben); Eimer und Feuer wirken nicht, keine Explosion und kein Untier reißt eine Lücke. Wer
 * im Kreativ- oder Zuschauermodus ist, bleibt frei. (Wie der Bann des Labyrinths, {@link LabyrinthWard}.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DesertWard {
    /** Von Hand gebaute Fallentempel (Tests und Vorführungen) – die Welt kennt sie nicht als Bauwerk. */
    private static final List<BoundingBox> MANUAL = new CopyOnWriteArrayList<>();
    /** Wann jemand zuletzt welchen Hinweis bekam (damit er nicht jeden Tick erscheint). */
    private static final Map<UUID, Long> NOTICED = new HashMap<>();

    private DesertWard() {}

    /** Stellt einen von Hand gebauten Fallentempel unter den Bann (für Tests und Vorführungen). */
    public static void manual(SitePiece temple) {
        MANUAL.add(temple.getBoundingBox());
    }

    /** Hebt den Bann über allen von Hand gebauten Fallentempeln wieder auf. */
    public static void forgetManual() {
        MANUAL.clear();
    }

    /** Liegt dieser Block unter dem Bann – im Sandgrab oder am Fallentempel? */
    public static boolean guards(Level level, BlockPos pos) {
        return tomb(level, pos) || temple(level, pos);
    }

    /**
     * Im Sandgrab: die ganze Welt der Sandgräber. (Auf dem Testserver vertritt eine Welt alle Dungeonwelten – dort nur der Bereich eines
     * Sandgrabs.)
     */
    public static boolean tomb(Level level, BlockPos pos) {
        DungeonTheme theme = DungeonTheme.of(level.dimension());
        if (theme != null) {
            return theme == DungeonTheme.TOMB;
        }
        if (!(level instanceof ServerLevel server) || !DungeonWorlds.isRealm(level)) {
            return false;
        }
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(server.getServer()).byIndex(DungeonRealm.index(pos.getX()));
        if (dungeon == null || dungeon.theme() != DungeonTheme.TOMB) {
            return false;
        }
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = dungeon.plan().grid * DungeonRealm.CELL;
        return pos.getX() >= corner.getX() - 2 && pos.getX() <= corner.getX() + size + 2 && pos.getZ() >= corner.getZ() - 2
                && pos.getZ() <= corner.getZ() + size + 2 && pos.getY() >= DungeonRealm.VOID_Y && pos.getY() <= DungeonRealm.TOP_Y + 40;
    }

    /** Auf dem Bauplatz eines Fallentempels (über und unter der Erde)? */
    public static boolean temple(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        for (BoundingBox box : MANUAL) {
            if (box.isInside(pos)) {
                return true;
            }
        }
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        if (level.dimension() != Level.OVERWORLD || !server.hasChunk(cx, cz)) {
            return false;
        }
        Structure structure = server.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.TRAP_TEMPLE));
        if (structure == null) {
            return false;
        }
        for (StructureStart start : server.structureManager().startsForStructure(cx, cz, structure)) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof SitePiece site && site.kind() == SiteKind.TRAP_TEMPLE && piece.getBoundingBox().isInside(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Wer vom Bann frei ist: wer im Kreativ- oder Zuschauermodus spielt. */
    private static boolean free(Player player) {
        return player.isCreative() || player.isSpectator();
    }

    /** Darf dieser Spieler hier diesen Block setzen oder abbauen? (Fackeln immer, sonst nichts im Bann.) */
    public static boolean may(Player player, BlockPos pos, BlockState state) {
        return free(player) || state.getBlock() instanceof BaseTorchBlock || !guards(player.level(), pos);
    }

    // =====================================================================================
    // Abbauen, setzen, Eimer und Feuer, Explosionen, Untiere
    // =====================================================================================

    /** Im Sandgrab weiß es schon das eigene Spiel: kein Riss im Stein, kein vergebliches Hacken. */
    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (event.getPosition().isEmpty() || free(player) || event.getState().getBlock() instanceof BaseTorchBlock
                || io.github.sirschrolli.kingdomsatwar.item.Blades.cutsWeb(player, event.getState())) {
            return;   // (Spinnweben zerschneidet eine Klinge auch hier, seit 1.0 Beta 5)
        }
        if (DungeonTheme.of(player.level().dimension()) == DungeonTheme.TOMB || !player.level().isClientSide() && guards(player.level(),
                event.getPosition().get())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.level().isClientSide() || may(player, event.getPos(), event.getState())
                || io.github.sirschrolli.kingdomsatwar.item.Blades.cutsWeb(player, event.getState())) {
            return;
        }
        event.setCanceled(true);
        event.setNotifyClient(true);
        notice(player, "no_break");
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || may(player, event.getPos(), event.getPlacedBlock())) {
            return;
        }
        event.setCanceled(true);
        notice(player, "no_place");
    }

    /** Feuer und volle Eimer: nicht im Bann. */
    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || free(player) || !kindles(event.getItemStack())) {
            return;
        }
        if (guards(player.level(), event.getPos()) || guards(player.level(), event.getPos().relative(event.getFace() == null
                ? net.minecraft.core.Direction.UP : event.getFace()))) {
            event.setCanceled(true);
            notice(player, "no_place");
        }
    }

    /** Ein voller Eimer wirkt über den Blick hinweg: nicht im Bann. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || free(player) || !(event.getItemStack().getItem() instanceof BucketItem bucket)
                || bucket.getContent() == Fluids.EMPTY) {
            return;
        }
        if (guards(player.level(), player.blockPosition())) {
            event.setCanceled(true);
            notice(player, "no_place");
        }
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
        event.getAffectedBlocks().removeIf(pos -> guards(event.getLevel(), pos));
    }

    /** Auch Untiere (ein Verwüster, ein Wither …) reißen keine Lücke. */
    @SubscribeEvent
    static void onMobBreak(LivingDestroyBlockEvent event) {
        if (!event.getEntity().level().isClientSide() && guards(event.getEntity().level(), event.getPos())) {
            event.setCanceled(true);
        }
    }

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
        server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.desert_ward." + key).withColor(0xD8C48A));
    }
}
