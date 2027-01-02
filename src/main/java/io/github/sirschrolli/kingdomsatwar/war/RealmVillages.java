package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Die Dörfer der Reiche (seit 3.0): Jedes Dorf gehört dem Reich, in dessen Land es liegt ({@link RealmMap#owner}). Kommt zum ersten
 * Mal jemand in die Nähe, steht auf dem Dorfplatz ein Fahnenmast mit dem Banner des Reichs – nach der Eroberung mit dem Wappen des
 * Eroberers –, und wer das Dorf betritt, liest über der Leiste, wem es gehört. Die Händler eines Reichs von Händlern geben Rabatt;
 * liegt das Reich mit dem Spieler im Krieg, verlangen sie mehr ({@link #discount}).
 */
public final class RealmVillages {
    private RealmVillages() {}

    /** Ein Dorf (Mitte des Dorfplatzes) und sein Fahnenmast (wo das Banner steht). */
    public record Pole(BlockPos center, BlockPos banner) {
        public static final Codec<Pole> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("center").forGetter(Pole::center),
                BlockPos.CODEC.fieldOf("banner").forGetter(Pole::banner)).apply(instance, Pole::new));
    }

    /** So nah muss jemand kommen, damit das Dorf seinen Fahnenmast bekommt. */
    private static final int NEAR = 96;
    /** Wer so nah an der Mitte ist, ist im Dorf (für die Meldung über der Leiste). */
    private static final int INSIDE = 36;
    /** Rabatt der Händler in einem Reich, das der Spieler erobert hat (in Prozent). */
    public static final int CONQUERED_DISCOUNT = 10;
    /** Aufschlag der Händler eines Reichs, mit dem der Spieler im Krieg liegt (in Prozent). */
    public static final int WAR_MARKUP = 25;

    /** In welchem Dorf jeder Spieler gerade ist (nicht gespeichert). */
    private static final Map<UUID, BlockPos> IN = new HashMap<>();

    /** Alle zwei Sekunden (aus {@link RealmWar}): Fahnenmasten setzen und auffrischen, Meldung beim Betreten. */
    static void tick(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            BlockPos inside = null;
            for (VillageLocator.Found village : VillageLocator.within(level, player.blockPosition(), NEAR)) {
                if (village.night()) {
                    continue;
                }
                Pole pole = pole(level, village);
                if (pole != null) {
                    refresh(level, pole);
                }
                double dx = player.getX() - village.center().getX();
                double dz = player.getZ() - village.center().getZ();
                if (dx * dx + dz * dz < INSIDE * INSIDE) {
                    inside = village.center();
                    BlockPos before = IN.put(player.getUUID(), inside);
                    if (!inside.equals(before)) {
                        announce(level, player, village);
                    }
                }
            }
            if (inside == null) {
                IN.remove(player.getUUID());
            }
        }
        IN.keySet().removeIf(id -> level.getServer().getPlayerList().getPlayer(id) == null);
    }

    /** Wem das Dorf gehört – über der Leiste, wenn man es betritt. */
    public static void announce(ServerLevel level, ServerPlayer player, VillageLocator.Found village) {
        Realm owner = RealmMap.owner(level, village.center());
        RealmState state = RealmState.of(level);
        Component name = Component.literal(village.name().isEmpty() ? "?" : village.name());
        // seit 2.0, Teil 10: Es wurde geplündert und wartet auf Hilfe
        io.github.sirschrolli.kingdomsatwar.war.ruin.Ruin ruin = io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.at(level, village.center());
        if (ruin != null && ruin.stage() == io.github.sirschrolli.kingdomsatwar.war.ruin.Ruin.Stage.BURNT) {
            player.sendSystemMessage(Component.translatable("ruin.kingdomsatwar.enter", name).withStyle(ChatFormatting.RED), true);
            return;
        }
        Component message;
        // seit 3.0.1: ein Dorf im abgesteckten Land einer Siedlung gehört zu deren Land
        io.github.sirschrolli.kingdomsatwar.economy.town.Town land = TownLand.at(level, village.center());
        if (land != null) {
            message = land.mayManage(player.getUUID())
                    ? Component.translatable("realm.kingdomsatwar.village.own_land", name, land.name()).withStyle(ChatFormatting.GOLD)
                    : Component.translatable("realm.kingdomsatwar.village.town_land", name, land.name(), land.ownerName())
                            .withStyle(ChatFormatting.YELLOW);
        } else if (state.isConquered(owner) && player.getUUID().equals(state.conqueror(owner))) {
            message = Component.translatable("realm.kingdomsatwar.village.yours", name, owner.displayName()).withStyle(ChatFormatting.GOLD);
        } else if (state.isConquered(owner)) {
            message = Component.translatable("realm.kingdomsatwar.village.conquered", name, owner.displayName()).withStyle(ChatFormatting.GRAY);
        } else if (state.atWar(owner, player.getUUID())) {
            message = Component.translatable("realm.kingdomsatwar.village.war", name, owner.displayName()).withStyle(ChatFormatting.RED);
        } else {
            message = Component.translatable("realm.kingdomsatwar.village", name,
                    owner.displayName().copy().withStyle(style -> style.withColor(owner.color())));
        }
        player.sendSystemMessage(message, true);
        // seit 2.0: Der Herold erzählt hier von seinen Taten (nicht bei Leuten, mit denen er im Krieg liegt)
        if (!state.atWar(owner, player.getUUID())) {
            io.github.sirschrolli.kingdomsatwar.court.Heralds.enter(level, player, village);
        }
    }

    // =====================================================================================
    // Der Fahnenmast
    // =====================================================================================

    /** Der Fahnenmast des Dorfs – gesetzt, sobald der Dorfplatz geladen ist (oder {@code null}, solange nicht). */
    public static @Nullable Pole pole(ServerLevel level, VillageLocator.Found village) {
        List<Pole> poles = level.getServer().overworld().getData(ModAttachments.REALM_VILLAGES);
        for (Pole pole : poles) {
            if (pole.center().equals(village.center())) {
                return pole;
            }
        }
        BlockPos center = village.center();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.hasChunk((center.getX() >> 4) + dx, (center.getZ() >> 4) + dz)) {
                    return null;
                }
            }
        }
        BlockPos foot = spot(level, center);
        // auch ohne Platz merken (sonst wird bei jedem Besuch neu gesucht): der Mast steht dann eben nicht
        BlockPos banner = foot == null ? center.above(64) : foot.above(3);
        if (foot != null) {
            raise(level, foot, center, village.style());
        }
        Pole pole = new Pole(center, banner);
        List<Pole> updated = new ArrayList<>(poles);
        updated.add(pole);
        level.getServer().overworld().setData(ModAttachments.REALM_VILLAGES, List.copyOf(updated));
        return pole;
    }

    /**
     * Ein Platz für den Mast am Rand des Dorfplatzes: fester Boden auf der Höhe des Platzes, darüber fünf Blöcke frei, ringsum nichts
     * im Weg (Bänke, Stände, Türen) – Ring um Ring von innen nach außen.
     */
    static @Nullable BlockPos spot(ServerLevel level, BlockPos center) {
        for (int r = 4; r <= 14; r++) {
            int steps = Math.max(12, r * 6);
            for (int i = 0; i < steps; i++) {
                double angle = i * Math.PI * 2.0 / steps + r * 0.61;
                int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos ground = new BlockPos(x, top - 1, z);
                if (Math.abs(ground.getY() - center.getY()) > 1 || !fits(level, ground)) {
                    continue;
                }
                return ground.above();
            }
        }
        return null;
    }

    private static boolean fits(ServerLevel level, BlockPos ground) {
        BlockState below = level.getBlockState(ground);
        if (!below.isFaceSturdy(level, ground, Direction.UP) || below.is(BlockTags.LEAVES) || !below.getFluidState().isEmpty()) {
            return false;
        }
        for (int dy = 1; dy <= 5; dy++) {
            BlockState state = level.getBlockState(ground.above(dy));
            if (!state.isAir() && !(dy == 1 && state.canBeReplaced() && state.getFluidState().isEmpty())) {
                return false;
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int dy = 1; dy <= 2; dy++) {
                BlockState state = level.getBlockState(ground.above(dy).relative(side));
                if (!state.isAir() && !(state.canBeReplaced() && state.getFluidState().isEmpty())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Den Mast aufrichten: drei Zaunpfähle aus dem Holz des Dorfs, obenauf das Banner mit Blick zur Mitte des Platzes. */
    private static void raise(ServerLevel level, BlockPos foot, BlockPos center, VillageStyle style) {
        Block fence = switch (style) {
            case NORDIC -> Blocks.SPRUCE_FENCE;
            case CLAY -> Blocks.ACACIA_FENCE;
            case STILT -> Blocks.MANGROVE_FENCE;
            default -> Blocks.DARK_OAK_FENCE;
        };
        for (int dy = 0; dy < 3; dy++) {
            level.setBlock(foot.above(dy), fence.defaultBlockState(), Block.UPDATE_ALL);
        }
        // das Banner schaut zur Mitte (wie eines, das ein Spieler dort stehend aufgestellt hätte)
        double dx = foot.getX() - center.getX();
        double dz = foot.getZ() - center.getZ();
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        BlockPos at = foot.above(3);
        level.setBlock(at, Blocks.BANNER.pick(DyeColor.WHITE).defaultBlockState()
                .setValue(BannerBlock.ROTATION, RotationSegment.convertToSegment(yaw + 180.0f)), Block.UPDATE_ALL);
        paint(level, at, heraldry(level, center));
    }

    /** Was auf dem Banner eines Dorfs zu sehen ist: das Wappen des Reichs, nach der Eroberung das des Eroberers. */
    static ItemStack heraldry(ServerLevel level, BlockPos center) {
        if (TownLand.at(level, center) != null) {
            // im Land einer Siedlung: das Wappen der Spieler (seit 3.0.1)
            return RealmWar.kingdomBanner(level);
        }
        Realm owner = RealmMap.owner(level, center);
        return RealmState.of(level).isConquered(owner) ? RealmWar.kingdomBanner(level) : owner.banner(level.registryAccess());
    }

    /** Hat sich der Herr des Dorfs geändert (erobert), bekommt das Banner das neue Wappen. */
    private static void refresh(ServerLevel level, Pole pole) {
        BlockPos pos = pole.banner();
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BannerBlock) || !(level.getBlockEntity(pos) instanceof BannerBlockEntity banner)) {
            return;
        }
        ItemStack want = heraldry(level, pole.center());
        DyeColor color = want.getItem() instanceof BannerItem item ? item.getColor() : DyeColor.WHITE;
        BannerPatternLayers layers = want.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        if (((AbstractBannerBlock) state.getBlock()).getColor() == color && banner.getPatterns().equals(layers)) {
            return;
        }
        level.setBlock(pos, Blocks.BANNER.pick(color).defaultBlockState().setValue(BannerBlock.ROTATION, state.getValue(BannerBlock.ROTATION)),
                Block.UPDATE_ALL);
        paint(level, pos, want);
    }

    static void paint(ServerLevel level, BlockPos pos, ItemStack heraldry) {
        if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
            banner.applyComponentsFromItemStack(heraldry);
            banner.setChanged();
            level.sendBlockUpdated(pos, banner.getBlockState(), banner.getBlockState(), Block.UPDATE_ALL);
        }
    }

    // =====================================================================================
    // Handel
    // =====================================================================================

    /**
     * Was das Reich am Preis eines Dorfhändlers ändert (in Prozent, wie der Rabatt durch Ansehen): Händlerreiche geben ein Fünftel,
     * im eroberten Land gibt es {@value #CONQUERED_DISCOUNT} mehr, im Krieg verlangen sie {@value #WAR_MARKUP} mehr.
     */
    public static int discount(Player player, Entity trader) {
        if (!(trader.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return 0;
        }
        // seit 2.0, Teil 10: Ein Dorf, das er wieder aufgebaut hat, vergisst ihm das nie
        int thanks = io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins.thanks(level, trader.blockPosition(), player);
        if (thanks > 0) {
            return thanks + Math.max(0, owned(level, player, trader));
        }
        int own = owned(level, player, trader);
        // und wo man eben erst von seinen Taten gehört hat, gibt es auch einen kleinen Nachlass (seit 2.0)
        return own < 0 ? own : own + io.github.sirschrolli.kingdomsatwar.court.Heralds.discount(level, trader.blockPosition(), player);
    }

    private static int owned(ServerLevel level, Player player, Entity trader) {
        io.github.sirschrolli.kingdomsatwar.economy.town.Town land = TownLand.at(level, trader.blockPosition());
        if (land != null) {
            // im eigenen Land wie in einem eroberten Reich (seit 3.0.1); im Land eines anderen Spielers nichts
            return land.mayManage(player.getUUID()) ? CONQUERED_DISCOUNT + Reign.marketBonus(level.getServer(), land) : 0;
        }
        Realm owner = RealmMap.owner(level, trader.blockPosition());
        RealmState state = RealmState.of(level);
        if (state.isConquered(owner)) {
            return player.getUUID().equals(state.conqueror(owner)) ? CONQUERED_DISCOUNT : 0;
        }
        if (WarPlans.blockaded(level, owner, player.getUUID())) {
            return -2 * WAR_MARKUP;                                                          // seit 2.0: Handelssperre der Verbündeten
        }
        if (state.atWar(owner, player.getUUID())) {
            return -WAR_MARKUP;
        }
        // seit 3.0.2: mit Handelsvertrag oder Bündnis noch mehr
        // (und seit 2.0 je nachdem, wie gern man ihn dort hat)
        return Math.round(owner.tradeDiscount() * 100.0f) + Diplomacy.discount(level, owner, player.getUUID()) + Goodwill.discount(level, owner, player.getUUID());
    }
}
