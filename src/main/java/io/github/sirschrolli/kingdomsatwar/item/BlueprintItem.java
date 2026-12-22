package io.github.sirschrolli.kingdomsatwar.item;

import io.github.sirschrolli.kingdomsatwar.architect.PlanInfo;
import io.github.sirschrolli.kingdomsatwar.architect.PlanLibrary;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Bauplan aus dem Stadtfenster: Rechtsklick auf den Boden richtet dort die Baustelle ein – vor dem Spieler, der Eingang
 * zeigt zu ihm –, Schleichen + Rechtsklick dreht den Plan. Solange man ihn hält, zeigt ein Umriss, wo der Bau stehen würde.
 * Jeder Bauplan trägt einen der Entwürfe seines Gebäudes, der beim Nehmen zufällig gewählt wird – oder einen eigenen,
 * mit dem Vermessungsstab gezeichneten Plan (Dragon Architect; dann mit Grundriss und Ansicht im Tooltip).
 */
public class BlueprintItem extends Item {
    public BlueprintItem(Item.Properties properties) {
        super(properties);
    }

    public static ItemStack of(BuildingType type) {
        return of(type, 0);
    }

    public static ItemStack of(BuildingType type, int design) {
        ItemStack stack = new ItemStack(ModItems.BLUEPRINT.get());
        stack.set(ModDataComponents.BUILDING.get(), type);
        stack.set(ModDataComponents.BUILD_DESIGN.get(), Math.floorMod(design, type.designs()));
        return stack;
    }

    /** Ein Bauplan nach einem eigenen, vermessenen Plan. */
    public static ItemStack of(PlanInfo plan) {
        ItemStack stack = new ItemStack(ModItems.BLUEPRINT.get());
        stack.set(ModDataComponents.BUILDING.get(), BuildingType.CUSTOM);
        stack.set(ModDataComponents.CUSTOM_PLAN.get(), plan);
        return stack;
    }

    /** Ein Bauplan mit zufällig gewähltem Entwurf (der Burgplan beginnt immer mit dem ersten Baustein). */
    public static ItemStack random(BuildingType type, RandomSource random) {
        return of(type, type.randomDesign(random));
    }

    /** Ein Burgplan für eine Siedlung: mit ihrem Raster, damit schon die Vorschau einrastet. */
    public static ItemStack castle(io.github.sirschrolli.kingdomsatwar.economy.town.Town town, int design) {
        ItemStack stack = of(BuildingType.CASTLE, design);
        stack.set(ModDataComponents.CASTLE_GRID.get(), io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid.stamp(town));
        return stack;
    }

    /** Welcher Entwurf (0, wenn der Plan keinen trägt). */
    public static int design(ItemStack stack) {
        BuildingType type = type(stack);
        int design = stack.getOrDefault(ModDataComponents.BUILD_DESIGN.get(), 0);
        return type == null ? 0 : Math.floorMod(design, type.designs());
    }

    public static @Nullable BuildingType type(ItemStack stack) {
        if (stack.has(ModDataComponents.CUSTOM_PLAN.get())) {
            return BuildingType.CUSTOM;
        }
        BuildingType type = stack.get(ModDataComponents.BUILDING.get());
        return type == BuildingType.CUSTOM ? null : type;
    }

    /** Der eigene Plan auf diesem Bauplan ({@code null}: ein Bauplan der Siedlung). */
    public static @Nullable PlanInfo plan(ItemStack stack) {
        return stack.get(ModDataComponents.CUSTOM_PLAN.get());
    }

    /** Zusätzliche Drehung (0–3 Vierteldrehungen im Uhrzeigersinn). */
    public static int turn(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.BUILD_TURN.get(), 0);
    }

    /** Drehung des Plans: der Eingang zeigt zum Spieler, dazu die selbst gewählten Vierteldrehungen. */
    public static Rotation rotation(Direction playerFacing, int turn) {
        Direction front = playerFacing.getOpposite();
        Rotation base = switch (front) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        Rotation r = base;
        for (int i = 0; i < (turn & 3); i++) {
            r = r.getRotated(Rotation.CLOCKWISE_90);
        }
        return r;
    }

    /** Ursprung des Plans, wenn auf diesen Block geklickt wird (Fußboden eine Lage über dem Gelände). */
    public static BlockPos origin(BlockPos clicked, Direction face) {
        return face == Direction.UP ? clicked.above() : clicked.relative(face);
    }

    /**
     * Seit 1.0 Beta 13: wo der Bau hinkommt, wenn man auf {@code at} zeigt (siehe {@link #origin}). Früher stand er mit seiner
     * Mitte dort – bei großen Häusern stand man dann mitten im Rahmen. Jetzt steht er vor einem: Die nahe Seite liegt an der
     * Stelle, auf die man zeigt (und nie näher als einen Block vor dem eigenen Körper), quer dazu steht er mittig vor dem Blick.
     * Gilt für die Vorschau und das Aufstellen gleichermaßen; Burgbausteine rasten weiter im Raster ihrer Siedlung ein.
     */
    public static BlockPos inFront(ItemStack stack, BuildingType type, BlockPos at, Rotation rotation, Direction facing, double x, double z) {
        if (type.castle()) {
            return at;
        }
        BoundingBox box = outline(stack, type, at, rotation);
        int midX = Math.floorDiv(box.minX() + box.maxX(), 2);
        int midZ = Math.floorDiv(box.minZ() + box.maxZ(), 2);
        // der Körper ist 0,6 breit: der erste Block des Rahmens liegt hinter dem Block, in den er noch hineinragt
        return switch (facing) {
            case NORTH -> at.offset(at.getX() - midX, 0, Math.min(at.getZ(), Mth.floor(z - 0.31) - 1) - box.maxZ());
            case SOUTH -> at.offset(at.getX() - midX, 0, Math.max(at.getZ(), Mth.floor(z + 0.31) + 1) - box.minZ());
            case WEST -> at.offset(Math.min(at.getX(), Mth.floor(x - 0.31) - 1) - box.maxX(), 0, at.getZ() - midZ);
            case EAST -> at.offset(Math.max(at.getX(), Mth.floor(x + 0.31) + 1) - box.minX(), 0, at.getZ() - midZ);
            default -> at;
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            BuildingType type = type(stack);
            if (type != null && type.castle()) {
                // der Burgplan dreht sich selbst: Schleichen + Rechtsklick wählt den nächsten Baustein
                int next = (design(stack) + 1) % type.designs();
                stack.set(ModDataComponents.BUILD_DESIGN.get(), next);
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("item.kingdomsatwar.blueprint.castle.piece",
                            Component.translatable(type.designKey(next))).withStyle(ChatFormatting.GOLD));
                }
            } else {
                stack.set(ModDataComponents.BUILD_TURN.get(), (turn(stack) + 1) & 3);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BuildingType type = type(stack);
        if (player == null || type == null) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            return this.use(context.getLevel(), player, context.getHand());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Rotation rotation = rotation(player.getDirection(), turn(stack));
            BlockPos origin = inFront(stack, type, origin(context.getClickedPos(), context.getClickedFace()), rotation, player.getDirection(),
                    player.getX(), player.getZ());
            TownManager.PlaceResult result;
            PlanInfo carried = plan(stack);
            if (carried != null) {
                // was auf dem Papier steht, prüft der Server an seinem eigenen Verzeichnis nach
                PlanInfo real = PlanLibrary.of(serverPlayer.level().getServer()).info(carried.id());
                result = real == null ? TownManager.PlaceResult.UNKNOWN : TownManager.placeCustom(serverPlayer, real, origin, rotation);
            } else {
                result = TownManager.placeProject(serverPlayer, type, design(stack), origin, rotation);
            }
            if (result == TownManager.PlaceResult.PLACED) {
                stack.consume(1, player);
                if (!stack.isEmpty() && type.castle()) {
                    // der Rest des Stapels kennt nun die Höhe der Burg (für die Vorschau) und bleibt beim gewählten Baustein
                    var town = io.github.sirschrolli.kingdomsatwar.economy.town.Towns.of(serverPlayer.level().getServer())
                            .managedAt(serverPlayer.getUUID(), serverPlayer.level().dimension(), origin);
                    if (town != null) {
                        stack.set(ModDataComponents.CASTLE_GRID.get(), io.github.sirschrolli.kingdomsatwar.economy.town.CastleGrid.stamp(town));
                    }
                } else if (!stack.isEmpty() && carried == null && type.offered() > 1) {
                    // der nächste Plan vom Stapel zeigt wieder einen zufälligen Entwurf
                    stack.set(ModDataComponents.BUILD_DESIGN.get(), type.randomDesign(serverPlayer.getRandom()));
                }
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable(result.key()).withStyle(ChatFormatting.RED));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Umriss der Baustelle in der Welt (für die Vorschau). */
    public static BoundingBox outline(ItemStack stack, BuildingType type, BlockPos origin, Rotation rotation) {
        PlanInfo plan = plan(stack);
        return plan != null ? plan.worldBounds(origin, rotation) : type.blueprint(design(stack)).worldBounds(origin, rotation);
    }

    /** Stelle vor dem Eingang in der Welt (für die Vorschau). */
    public static BlockPos entrance(ItemStack stack, BuildingType type, BlockPos origin, Rotation rotation) {
        PlanInfo plan = plan(stack);
        BlockPos local = plan != null ? plan.shape().entrance() : type.blueprint(design(stack)).entrance();
        return Blueprint.world(origin, rotation, local);
    }

    @Override
    public Component getName(ItemStack stack) {
        PlanInfo plan = plan(stack);
        if (plan != null) {
            return Component.translatable("item.kingdomsatwar.blueprint.of", Component.literal(plan.name()));
        }
        BuildingType type = type(stack);
        if (type != null && type.castle()) {
            return Component.translatable("item.kingdomsatwar.blueprint.of", Component.translatable(type.designKey(design(stack))));
        }
        return type == null ? super.getName(stack)
                : Component.translatable("item.kingdomsatwar.blueprint.of", Component.translatable(type.translationKey()));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        PlanInfo plan = plan(stack);
        return plan == null ? Optional.empty() : Optional.of(new PlanTooltip(plan));
    }

    /** Grundriss und Ansicht eines eigenen Plans im Tooltip. */
    public record PlanTooltip(PlanInfo plan) implements TooltipComponent {}

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
            TooltipFlag flag) {
        PlanInfo plan = plan(stack);
        if (plan != null) {
            customHoverText(plan, builder);
            return;
        }
        BuildingType type = type(stack);
        if (type == null) {
            return;
        }
        int design = design(stack);
        Blueprint blueprint = type.blueprint(design);
        if (design < type.firstOffered()) {
            // ein Bauplan von früher: der Entwurf wird nicht mehr neu ausgegeben, gebaut wird er trotzdem
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.design_old", Component.translatable(type.designKey(design)))
                    .withStyle(ChatFormatting.GOLD));
        } else if (type.offered() > 1) {
            builder.accept(Component.translatable(type.castle() ? "item.kingdomsatwar.blueprint.castle.design" : "item.kingdomsatwar.blueprint.design",
                    Component.translatable(type.designKey(design)), design + 1 - type.firstOffered(), type.offered()).withStyle(ChatFormatting.GOLD));
        }
        builder.accept(Component.translatable(type.descriptionKey()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.price", Coins.format(type.price())).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.size", blueprint.bounds().getXSpan(), blueprint.bounds().getZSpan())
                .withStyle(ChatFormatting.GRAY));
        if (type.beds() > 0) {
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.beds", type.beds()).withStyle(ChatFormatting.GRAY));
        }
        if (type.costsMaterials()) {
            int[] costs = type.costs(design);
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.materials", costs[Material.WOOD.ordinal()],
                    costs[Material.STONE.ordinal()], costs[Material.METAL.ordinal()]).withStyle(ChatFormatting.GRAY));
        }
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.use").withStyle(ChatFormatting.DARK_GRAY));
        if (type.castle()) {
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.castle.grid").withStyle(ChatFormatting.DARK_GRAY));
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.castle.next").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.turn").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void customHoverText(PlanInfo plan, Consumer<Component> builder) {
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.custom.by", plan.authorName()).withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.custom.size", plan.shape().sizeX(), plan.height(), plan.shape().sizeZ(),
                plan.costs().blocks()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.price", Coins.format(plan.price())).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.materials", plan.costs().units(Material.WOOD),
                plan.costs().units(Material.STONE), plan.costs().units(Material.METAL)).withStyle(ChatFormatting.GRAY));
        int shown = 0;
        for (PlanInfo.Precious p : plan.costs().precious()) {
            if (shown++ == 4) {
                builder.accept(Component.translatable("item.kingdomsatwar.blueprint.custom.more_precious", plan.costs().precious().size() - 4)
                        .withStyle(ChatFormatting.DARK_AQUA));
                break;
            }
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.custom.precious", p.count(), new ItemStack(p.item()).getHoverName())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (!plan.shape().beds().isEmpty()) {
            builder.accept(Component.translatable("item.kingdomsatwar.blueprint.beds", plan.shape().beds().size()).withStyle(ChatFormatting.GRAY));
        }
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.use").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.blueprint.turn").withStyle(ChatFormatting.DARK_GRAY));
    }
}
