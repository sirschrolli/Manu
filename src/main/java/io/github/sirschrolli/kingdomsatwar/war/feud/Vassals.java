package io.github.sirschrolli.kingdomsatwar.war.feud;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;

import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Burgen unter fremdem Banner (seit 2.0, Teil 10): Wer einen Krieg der Reiche verliert, muss dem Sieger huldigen. Sein Herrscher bleibt auf dem Thron, aber über den Zinnen weht das Banner des
 * neuen Herrn, die Besatzung trägt dessen Farben – und wer den einen angreift, bekommt es auch mit dem anderen zu tun. Die Stammburgen der großen Reiche fallen nie.
 */
public final class Vassals {
    private Vassals() {}

    /** Unter wessen Banner dieses Reich steht (unter seinem eigenen, wenn es frei ist). */
    public static Realm lord(ServerLevel level, Realm realm) {
        return Feuds.book(level).lords.getOrDefault(realm, realm);
    }

    public static boolean isVassal(ServerLevel level, Realm realm) {
        return Feuds.book(level).lords.containsKey(realm);
    }

    /** Die Reiche, die diesem huldigen. */
    public static List<Realm> of(ServerLevel level, Realm lord) {
        List<Realm> out = new ArrayList<>();
        for (Map.Entry<Realm, Realm> entry : Feuds.book(level).lords.entrySet()) {
            if (entry.getValue().equals(lord)) {
                out.add(entry.getKey());
            }
        }
        return out;
    }

    /** Der Verlierer huldigt dem Sieger (und mit ihm alle, die ihm huldigten). {@code false}: Ein großes Reich verliert seine Stammburg nicht, nur seine Vasallen. */
    static boolean take(ServerLevel level, Realm loser, Realm victor) {
        Feuds.Book book = Feuds.book(level);
        Realm lord = lord(level, victor);
        for (Realm vassal : of(level, loser)) {
            if (vassal.equals(lord)) {
                book.lords.remove(vassal);
            } else {
                book.lords.put(vassal, lord);
            }
        }
        if (loser.great()) {
            return false;
        }
        book.lords.remove(victor);
        book.lords.put(loser, victor);
        KingdomsAtWar.LOGGER.info("Die Burg von {} steht jetzt unter dem Banner von {}", loser.id(), victor.id());
        refresh(level);
        return true;
    }

    /** Ein Spieler hat dieses Reich erobert: Seine Vasallen sind frei, und es selbst schuldet niemandem mehr etwas. */
    public static List<Realm> free(ServerLevel level, Realm fallen) {
        Feuds.Book book = Feuds.book(level);
        List<Realm> out = of(level, fallen);
        book.lords.values().removeIf(lord -> lord.equals(fallen));
        book.lords.remove(fallen);
        if (!out.isEmpty()) {
            Feuds.save(level);
        }
        refresh(level);
        return out;
    }

    /** Wer mit einem Vasallen Krieg anfängt, hat auch seinen Herrn gegen sich (und umgekehrt). */
    public static List<Realm> dragged(ServerLevel level, Realm realm, UUID player) {
        List<Realm> out = new ArrayList<>(of(level, realm));
        if (isVassal(level, realm)) {
            out.add(lord(level, realm));
        }
        RealmState state = RealmState.of(level);
        out.removeIf(other -> state.isConquered(other) || state.atWar(other, player));
        return out;
    }

    // =====================================================================================
    // Banner und Farben
    // =====================================================================================

    /** Hängt in den geladenen Burgen die richtigen Banner auf und gibt der Besatzung die richtigen Farben. */
    static void refresh(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        Feuds.Book book = Feuds.book(level);
        List<Realm> all = new ArrayList<>(book.lords.keySet());
        all.addAll(book.painted.keySet());
        for (Realm realm : all.stream().distinct().toList()) {
            Realm lord = book.lords.getOrDefault(realm, realm);
            if (book.painted.getOrDefault(realm, realm).equals(lord) || io.github.sirschrolli.kingdomsatwar.war.fall.Takeover.awaits(level, realm)) {
                continue;                                                                      // (wo ein neuer Herrscher gleich Einzug hält, wechseln die Banner vor aller Augen)
            }
            RealmCastlePiece piece = RealmWar.castle(overworld, realm);
            if (piece == null || !loaded(overworld, piece.getBoundingBox())) {
                continue;
            }
            int count = paint(overworld, piece.getBoundingBox(), lord);
            if (lord.equals(realm)) {
                book.painted.remove(realm);
            } else {
                book.painted.put(realm, lord);
            }
            Feuds.save(level);
            KingdomsAtWar.LOGGER.info("In der Burg von {} hängen jetzt {} Banner von {}", realm.id(), count, lord.id());
        }
    }

    /** In dieser Burg hängen noch die Banner ihres Eroberers: Sobald sie geladen ist, kommen wieder die eigenen. */
    public static void repaint(ServerLevel level, Realm realm) {
        Feuds.book(level).painted.put(realm, realm.equals(Realm.EISENMARK) ? Realm.RABENSTEIN : Realm.EISENMARK);
        Feuds.save(level);
        refresh(level);
    }

    public static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Tauscht alle Banner in diesem Kasten gegen die eines Reichs. */
    static int paint(ServerLevel level, BoundingBox box, Realm realm) {
        int count = 0;
        for (BlockPos pos : banners(level, box)) {
            count += paint(level, pos, realm) ? 1 : 0;
        }
        return count;
    }

    /** Wo in diesem Kasten (er muss geladen sein) Banner hängen oder stehen. */
    public static List<BlockPos> banners(ServerLevel level, BoundingBox box) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                LevelChunk chunk = level.getChunk(x, z);
                for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                    if (entry.getValue() instanceof BannerBlockEntity && box.isInside(entry.getKey()) && level.getBlockState(entry.getKey()).getBlock() instanceof AbstractBannerBlock) {
                        out.add(entry.getKey().immutable());
                    }
                }
            }
        }
        return out;
    }

    /** Dieses eine Banner trägt jetzt Farben und Wappen dieses Reichs. {@code false}: Dort ist gar keins. */
    public static boolean paint(ServerLevel level, BlockPos pos, Realm realm) {
        BlockState old = level.getBlockState(pos);
        BlockState next = old.getBlock() instanceof WallBannerBlock ? realm.wallBanner().defaultBlockState().setValue(WallBannerBlock.FACING, old.getValue(WallBannerBlock.FACING))
                : old.getBlock() instanceof AbstractBannerBlock && old.hasProperty(BannerBlock.ROTATION)
                        ? realm.standingBanner().defaultBlockState().setValue(BannerBlock.ROTATION, old.getValue(BannerBlock.ROTATION)) : null;
        if (next == null) {
            return false;
        }
        level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
            dress(level, pos, banner, realm.banner(level.registryAccess()).getOrDefault(DataComponents.BANNER_PATTERNS, net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY));
        }
        return true;
    }

    /** In dieser Burg hängen jetzt überall die eigenen Banner (jemand hat sie schon einzeln getauscht). */
    public static void painted(ServerLevel level, Realm realm) {
        Feuds.book(level).painted.remove(realm);
        Feuds.save(level);
    }

    private static void dress(ServerLevel level, BlockPos pos, BannerBlockEntity banner, net.minecraft.world.level.block.entity.BannerPatternLayers arms) {
        var item = new net.minecraft.world.item.ItemStack(level.getBlockState(pos).getBlock().asItem());
        item.set(DataComponents.BANNER_PATTERNS, arms);
        banner.applyComponentsFromItemStack(item);
        banner.setChanged();
        level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), Block.UPDATE_CLIENTS);
    }

    /** Wessen Farben dieser Krieger trägt. */
    public static Realm livery(ServerLevel level, RealmWarriorEntity man) {
        return man.castle() != null || man.raid() != null ? lord(level, man.realm()) : man.realm();
    }

    /** „unter dem Banner von Eisenmark“ ({@code null}: Es ist frei). */
    public static net.minecraft.network.chat.@Nullable Component under(ServerLevel level, Realm realm) {
        return isVassal(level, realm) ? net.minecraft.network.chat.Component.translatable("feud.kingdomsatwar.under", lord(level, realm).shortName()) : null;
    }
}
