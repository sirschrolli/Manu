package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Fallen der Dungeons (seit 3.2.5) – groß, sichtbar und im Takt, damit man sie lesen und überwinden kann:
 *
 * <ul>
 *   <li><b>Stachelfeld:</b> der ganze Boden des Raums Stachelplatten; Streifen von Stacheln wandern schräg über das Feld, dazwischen
 *   sichere Bahnen – wer den Takt liest, kommt durch.</li>
 *   <li><b>Pfeilgalerie:</b> Fratzen in zwei Mauern schießen reihum Pfeile quer durch den Raum, vier Säulen geben Deckung; eine
 *   Druckplatte in der Mitte löst eine ganze Salve aus.</li>
 *   <li><b>Düsenfeld:</b> Gitter im Boden, zwei Gruppen im Wechsel – in der Schmiede Flammen, im Eis Frost, im Versunkenen Dampf, in der
 *   Gruft Giftdunst. Kurz vorher raucht es.</li>
 *   <li><b>Abgrund:</b> der Boden eine Grube (Lava, Pulverschnee, Wasser mit Sog oder Stacheln); hinüber führen nur schmale Pfade aus
 *   Platten, die kurz nach dem Betreten wegbrechen und erst später wiederkommen. In den Ecken Leitern hinaus.</li>
 *   <li><b>Gänge:</b> in manchen Gängen ein Stachelfeld an der Kreuzung.</li>
 * </ul>
 *
 * Wo die Fallen liegen, folgt allein aus dem Grundriss ({@link #layout}): Der Bau setzt die Blöcke, und solange jemand in der Nähe ist,
 * läuft hier ihr Takt. „Stumme Fallen“ machen kein Geräusch, beim „Fallenmeister“ schießen in jedem Fallenraum auch noch Pfeile aus
 * den Mauern, und unter „verborgenen Platten“ ist die Druckplatte unsichtbar.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonTraps {
    private DungeonTraps() {}

    public enum Type { SPIKE_FIELD, DART_GALLERY, VENTS, PIT, CORRIDOR }

    /** Ein Pfeilschlitz: wo, wohin, wann im Takt. */
    public record Dart(BlockPos pos, Direction facing, int phase) {}

    /**
     * Die Falle eines Raums (Raumkoordinaten des Dungeons, relativ zu seiner Ecke): Stachelplatten (auf dem Boden), Pfeilschlitze (in den
     * Mauern), Düsen (zwei Gruppen, im Boden), Bröckelplatten (im Boden über der Grube) und die Druckplatte.
     */
    public record Layout(int room, int floor, Type type, int x0, int z0, int x1, int z1, int y0, List<BlockPos> spikes, List<Dart> darts,
            List<BlockPos> ventsA, List<BlockPos> ventsB, List<BlockPos> crumble, @Nullable BlockPos plate) {}

    /** Takt der Pfeile (Ticks zwischen zwei Schüssen eines Schlitzes). */
    static final int DART_PERIOD = 40;
    /** So viele Ticks vorher klickt es. */
    static final int WARNING = 11;
    /** Takt der Düsen: Gruppe A feuert in [0, 30), Gruppe B in [40, 70). */
    static final int VENT_PERIOD = 80;
    /** So lange nach dem Betreten bricht eine Bröckelplatte weg, und so lange bleibt sie fort. */
    static final int CRUMBLE_DELAY = 12;
    static final int CRUMBLE_BACK = 160;
    public static final String TRAP_ARROW = "kaw_trap_arrow";

    // =====================================================================================
    // Wo die Fallen liegen
    // =====================================================================================

    /** Die Falle dieses Raums – oder {@code null} (keine Falle); {@code master}: unter dem Fallenmeister (doppelt so viele). */
    public static @Nullable Layout layout(DungeonPlan plan, Room room, boolean master) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y0 = DungeonBuilder.y0(room);
        List<BlockPos> spikes = new ArrayList<>();
        List<Dart> darts = new ArrayList<>();
        List<BlockPos> ventsA = new ArrayList<>();
        List<BlockPos> ventsB = new ArrayList<>();
        List<BlockPos> crumble = new ArrayList<>();
        BlockPos plate = null;
        if (room.kind == Kind.PASSAGE) {
            // (nur im gewohnten Gang und im Höhlentunnel: über Spalten, Stufen und Brücken kein Stachelfeld)
            if (Math.floorMod(room.variant, 3) != 0 && !master
                    || room.form != DungeonForms.Form.CORRIDOR && room.form != DungeonForms.Form.TUNNEL) {
                return null;
            }
            int cx = x0 + DungeonRealm.CELL / 2;
            int cz = z0 + DungeonRealm.CELL / 2;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    spikes.add(new BlockPos(cx + dx, y0, cz + dz));
                }
            }
            return new Layout(room.id, room.floor, Type.CORRIDOR, x0, z0, x1, z1, y0, spikes, darts, ventsA, ventsB, crumble, null);
        }
        if (room.kind != Kind.TRAP) {
            return null;
        }
        Type type = Type.values()[Math.floorMod(room.variant, 4)];
        if (type == Type.PIT && bossBelow(plan, room)) {
            type = Type.SPIKE_FIELD;
        }
        switch (type) {
            case SPIKE_FIELD -> {
                for (int x = x0 + 1; x <= x1 - 1; x++) {
                    for (int z = z0 + 1; z <= z1 - 1; z++) {
                        if (!pilaster(x, z, x0, x1, z0, z1)) {
                            spikes.add(new BlockPos(x, y0, z));
                        }
                    }
                }
            }
            case DART_GALLERY -> {
                walls(plan, room, darts, y0 + 1, false);
                plate = new BlockPos((x0 + x1) / 2, y0, (z0 + z1) / 2);
            }
            case VENTS -> {
                for (int x = x0 + 2; x <= x1 - 2; x++) {
                    for (int z = z0 + 2; z <= z1 - 2; z++) {
                        int u = Math.floorMod(x - x0, DungeonRealm.CELL);
                        int v = Math.floorMod(z - z0, DungeonRealm.CELL);
                        if (u % 3 == 2 && v % 3 == 2) {
                            BlockPos vent = new BlockPos(x, y0 - 1, z);
                            ((u / 3 + v / 3) % 2 == 0 ? ventsA : ventsB).add(vent);
                        }
                    }
                }
            }
            case PIT -> {
                // die Pfade: von jedem Durchgang zur Mitte seines Felds, und von Feld zu Feld der Halle
                for (int i = room.i0; i <= room.i1; i++) {
                    for (int j = room.j0; j <= room.j1; j++) {
                        int cx = i * DungeonRealm.CELL + DungeonRealm.CELL / 2;
                        int cz = j * DungeonRealm.CELL + DungeonRealm.CELL / 2;
                        crumble.add(new BlockPos(cx, y0 - 1, cz));
                        for (Direction dir : Direction.Plane.HORIZONTAL) {
                            DungeonPlan.Link link = plan.link(room.floor, i, j, dir);
                            if (link == null) {
                                continue;
                            }
                            // (zum Durchgang bis an den Ring an der Mauer; zum Nachbarfeld derselben Halle bis an dessen Pfad)
                            int reach = link == DungeonPlan.Link.OPEN ? DungeonRealm.CELL / 2 : DungeonRealm.CELL / 2 - 2;
                            for (int d = 1; d <= reach; d++) {
                                crumble.add(new BlockPos(cx + dir.getStepX() * d, y0 - 1, cz + dir.getStepZ() * d));
                            }
                        }
                    }
                }
            }
            default -> { }
        }
        if (master && type != Type.DART_GALLERY) {
            walls(plan, room, darts, y0 + 1, true);
        }
        return new Layout(room.id, room.floor, type, x0, z0, x1, z1, y0, spikes, darts, ventsA, ventsB, crumble, plate);
    }

    /** Steht an dieser Stelle (auf dem Ring an der Wand) ein Wandpfeiler? */
    static boolean pilaster(int x, int z, int x0, int x1, int z0, int z1) {
        boolean ringX = x == x0 + 1 || x == x1 - 1;
        boolean ringZ = z == z0 + 1 || z == z1 - 1;
        int u = Math.floorMod(x - x0, DungeonRealm.CELL);
        int v = Math.floorMod(z - z0, DungeonRealm.CELL);
        return ringZ && (u == 4 || u == 10) || ringX && (v == 4 || v == 10);
    }

    /**
     * Pfeilschlitze in zwei gegenüberliegenden Mauern (bei einer Halle in den langen, sonst in denen mit weniger Durchgängen), auf
     * Brusthöhe, zwischen den Pfeilern und neben den Türen; {@code sparse}: nur jeder zweite.
     */
    private static void walls(DungeonPlan plan, Room room, List<Dart> darts, int y, boolean sparse) {
        boolean northSouth;
        if (room.width() != room.length()) {
            northSouth = room.width() > room.length();
        } else {
            int ns = (plan.link(room.floor, room.i0, room.j0, Direction.NORTH) != null ? 1 : 0)
                    + (plan.link(room.floor, room.i0, room.j0, Direction.SOUTH) != null ? 1 : 0);
            int ew = (plan.link(room.floor, room.i0, room.j0, Direction.EAST) != null ? 1 : 0)
                    + (plan.link(room.floor, room.i0, room.j0, Direction.WEST) != null ? 1 : 0);
            northSouth = ns <= ew;
        }
        int k = 0;
        for (Direction wall : northSouth ? new Direction[] {Direction.NORTH, Direction.SOUTH} : new Direction[] {Direction.WEST, Direction.EAST}) {
            for (int i = room.i0; i <= room.i1; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    if (room.covers(i + wall.getStepX(), j + wall.getStepZ())) {
                        continue;
                    }
                    boolean door = plan.link(room.floor, i, j, wall) != null;
                    for (int u : new int[] {2, 3, 5, 6, 7, 8, 9, 11, 12}) {
                        if (door && u >= 5 && u <= 9 || sparse && u % 2 == 1) {
                            continue;
                        }
                        int x = switch (wall) {
                            case WEST -> i * DungeonRealm.CELL;
                            case EAST -> (i + 1) * DungeonRealm.CELL;
                            default -> i * DungeonRealm.CELL + u;
                        };
                        int z = switch (wall) {
                            case NORTH -> j * DungeonRealm.CELL;
                            case SOUTH -> (j + 1) * DungeonRealm.CELL;
                            default -> j * DungeonRealm.CELL + u;
                        };
                        darts.add(new Dart(new BlockPos(x, y, z), wall.getOpposite(), (u * 5 + k++ * 3) % DART_PERIOD));
                    }
                }
            }
        }
    }

    /** Liegt unter einem Feld des Raums die Halle des Endgegners (dort ist kein Platz für eine Grube)? */
    private static boolean bossBelow(DungeonPlan plan, Room room) {
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                Room below = plan.roomAt(room.floor + 1, i, j);
                if (below != null && below.kind == Kind.BOSS) {
                    return true;
                }
            }
        }
        return false;
    }

    // =====================================================================================
    // Was die Fallen anrichten
    // =====================================================================================

    static DamageSource trap(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.DUNGEON_TRAP));
    }

    private static boolean immune(Entity entity) {
        return entity instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    /** Wer auf ausgefahrenen Stacheln steht: verletzt und gebremst. */
    public static void impale(ServerLevel level, LivingEntity living) {
        // (die ganze Wächterrüstung schützt ganz; mit Fallengespür bremsen die Stacheln nicht – den Schaden mindert SpoilsEvents)
        if (immune(living) || io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.trapFactor(living) <= 0.0f) {
            return;
        }
        if (living.hurtServer(level, trap(level), 3.0f) && io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.trapSense(living) == 0) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, false, false, false));
        }
    }

    /** Ein Pfeil aus dem Mund einer Fratze. */
    static void fire(ServerLevel realm, BlockPos pos, Direction facing, boolean silent) {
        Vec3 start = Vec3.atCenterOf(pos).add(facing.getStepX() * 0.72, -0.1, facing.getStepZ() * 0.72);
        Arrow arrow = new Arrow(realm, start.x, start.y, start.z, new ItemStack(Items.ARROW), null);
        arrow.shoot(facing.getStepX(), 0.02, facing.getStepZ(), 1.8f, 1.5f);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(2.0);
        arrow.addTag(TRAP_ARROW);
        realm.addFreshEntity(arrow);
        if (!silent) {
            realm.playSound(null, pos, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 0.5f, 1.4f);
        }
    }

    /** Eine Düse feuert (oder warnt kurz vorher). */
    static void vent(ServerLevel realm, BlockPos pos, DungeonTheme theme, boolean warn, boolean silent) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        ParticleOptions main = switch (theme) {
            case FORGE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case SUNKEN -> ParticleTypes.CLOUD;
            case CRYPT -> new DustParticleOptions(0x6FA83A, 1.6f);
            // seit 3.3.3: im Sandgrab bläst die Düse Sand – er brennt in den Augen
            case TOMB -> new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.SAND.defaultBlockState());
            // seit 3.3.4: im Spinnennest stäubt die Düse klebrige Fäden – sie halten fest
            case NEST -> ParticleTypes.ITEM_COBWEB;
            // seit 3.3.5: in der Pilzhöhle pufft die Düse Sporen – schwindelig und schwer
            case FUNGAL -> new net.minecraft.core.particles.DustParticleOptions(0x9A7A4A, 1.6f);
            // seit 3.3.6: im Uhrwerk zischt aus der Düse kochender Dampf – er verbrüht und stößt hoch
            case CLOCKWORK -> ParticleTypes.CLOUD;
        };
        if (warn) {
            realm.sendParticles(theme == DungeonTheme.FORGE ? ParticleTypes.SMOKE : main, x, y + 0.1, z, 2, 0.15, 0.05, 0.15, 0.01);
            return;
        }
        for (int k = 0; k < 4; k++) {
            realm.sendParticles(main, x, y + k * 0.75, z, 3, 0.15, 0.25, 0.15, 0.02);
        }
        if (theme == DungeonTheme.FORGE && realm.getRandom().nextInt(3) == 0) {
            realm.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        AABB column = new AABB(pos.getX(), y, pos.getZ(), pos.getX() + 1.0, y + 3.0, pos.getZ() + 1.0);
        for (LivingEntity living : realm.getEntitiesOfClass(LivingEntity.class, column, e -> e.isAlive() && !immune(e)
                && io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.trapFactor(e) > 0.0f)) {
            switch (theme) {
                case FORGE -> {
                    living.igniteForSeconds(4.0f);
                    living.hurtServer(realm, trap(realm), 2.0f);
                }
                case ICE -> {
                    living.setTicksFrozen(Math.min(living.getTicksFrozen() + 40, living.getTicksRequiredToFreeze() + 60));
                    living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, false));
                    living.hurtServer(realm, trap(realm), 2.0f);
                }
                case SUNKEN -> {
                    if (living.hurtServer(realm, trap(realm), 2.0f)) {
                        living.setDeltaMovement(living.getDeltaMovement().add(0.0, 0.9, 0.0));
                        if (living instanceof ServerPlayer player) {
                            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
                        }
                    }
                }
                case CRYPT -> {
                    living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1, false, false, false));
                    living.hurtServer(realm, trap(realm), 1.0f);
                }
                case TOMB -> {
                    living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false, false));
                    living.hurtServer(realm, trap(realm), 2.0f);
                }
                case NEST -> {
                    living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3, false, false, false));
                    living.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0, false, false, false));
                    living.hurtServer(realm, trap(realm), 1.0f);
                }
                case FUNGAL -> {
                    living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, false));
                    living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, false, false));
                    living.hurtServer(realm, trap(realm), 1.0f);
                }
                case CLOCKWORK -> {
                    if (living.hurtServer(realm, trap(realm), 2.0f)) {
                        living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false, false));
                        living.setDeltaMovement(living.getDeltaMovement().add(0.0, 0.5, 0.0));
                        if (living instanceof ServerPlayer player) {
                            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
                        }
                    }
                }
            }
        }
        if (!silent && realm.getGameTime() % 8 == 0) {
            SoundEvent sound = switch (theme) {
                case FORGE -> SoundEvents.BLAZE_SHOOT;
                case ICE -> SoundEvents.POWDER_SNOW_BREAK;
                case SUNKEN -> SoundEvents.FIRE_EXTINGUISH;
                case CRYPT -> SoundEvents.SOUL_ESCAPE.value();
                case TOMB -> SoundEvents.SAND_BREAK;
                // im Nest zischen seit 4.0.9 die Spinnlinge der Mod (bis dahin die Spinne von Minecraft)
                case NEST -> io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SPIDERLING.ambient().get();
                case FUNGAL -> SoundEvents.PUFFER_FISH_BLOW_OUT;
                case CLOCKWORK -> SoundEvents.LAVA_EXTINGUISH;
            };
            realm.playSound(null, pos.above(), sound, SoundSource.BLOCKS, 0.4f, 0.8f + realm.getRandom().nextFloat() * 0.3f);
        }
    }

    // =====================================================================================
    // Der Takt
    // =====================================================================================

    /** Die Fallen jedes Dungeons (nach Samen), einmal ausgerechnet. */
    private static final Map<Long, Map<Integer, Layout>> LAYOUTS = new HashMap<>();
    /** Wann in welchem Raum (Dungeon, Raum) zuletzt die Druckplatte eine Salve auslöste. */
    private static final Map<Long, Long> VOLLEY = new HashMap<>();
    /** Bröckelplatten, die gleich wegbrechen oder wiederkommen. */
    private static final Map<BlockPos, Crumble> CRUMBLING = new LinkedHashMap<>();

    private record Crumble(ResourceKey<Level> level, long fallAt, long backAt, BlockState state) {}

    static @Nullable Layout layoutOf(DungeonWorlds.Dungeon dungeon, Room room) {
        Map<Integer, Layout> map = LAYOUTS.computeIfAbsent(dungeon.seed(), s -> new HashMap<>());
        if (map.containsKey(room.id)) {
            return map.get(room.id);
        }
        Layout layout = layout(dungeon.plan(), room, dungeon.has(DungeonBane.TRAP_MASTER));
        map.put(room.id, layout);
        if (LAYOUTS.size() > 32) {
            LAYOUTS.clear();
        }
        return layout;
    }

    /** Eine Falle, wie das Fallenfinder-Amulett und die Seelenglocke sie zeigen: wo (die sichtbare Fläche) und in welcher Farbe. */
    public record Mark(Vec3 at, int color) {}

    /** Stacheln rot, Pfeilschlitze und Druckplatten orange, Düsen violett, Bröckelplatten gelb. */
    public static final int MARK_SPIKES = 0xFF3B30;
    public static final int MARK_DARTS = 0xFF9F0A;
    public static final int MARK_VENTS = 0xBF5AF2;
    public static final int MARK_CRUMBLE = 0xFFD60A;

    /** Alle Fallen um {@code entity} auf seiner Ebene, höchstens {@code radius} Blöcke entfernt. */
    public static List<Mark> trapsNear(DungeonWorlds.Dungeon dungeon, Entity entity, double radius) {
        List<Mark> out = new ArrayList<>();
        int floor = DungeonRealm.floorOf(entity.getY() + 0.1);
        int[] cell = DungeonRealm.cell(dungeon.index(), entity.getX(), entity.getZ());
        if (floor < 0 || cell == null || dungeon.floorsBuilt() <= floor) {
            return out;
        }
        DungeonPlan plan = dungeon.plan();
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int reach = (int) Math.ceil(radius / DungeonRealm.CELL) + 1;
        double r2 = radius * radius;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int di = -reach; di <= reach; di++) {
            for (int dj = -reach; dj <= reach; dj++) {
                Room room = plan.roomAt(floor, cell[0] + di, cell[1] + dj);
                if (room == null || !seen.add(room.id) || room.kind != Kind.TRAP && room.kind != Kind.PASSAGE) {
                    continue;
                }
                Layout layout = layoutOf(dungeon, room);
                if (layout == null) {
                    continue;
                }
                for (BlockPos local : layout.spikes()) {
                    mark(out, corner.offset(local), 0.5, 0.2, 0.5, MARK_SPIKES, entity, r2);
                }
                for (Dart dart : layout.darts()) {
                    mark(out, corner.offset(dart.pos()), 0.5 + dart.facing().getStepX() * 0.62, 0.45, 0.5 + dart.facing().getStepZ() * 0.62,
                            MARK_DARTS, entity, r2);
                }
                for (BlockPos local : layout.ventsA()) {
                    mark(out, corner.offset(local), 0.5, 1.08, 0.5, MARK_VENTS, entity, r2);
                }
                for (BlockPos local : layout.ventsB()) {
                    mark(out, corner.offset(local), 0.5, 1.08, 0.5, MARK_VENTS, entity, r2);
                }
                for (BlockPos local : layout.crumble()) {
                    mark(out, corner.offset(local), 0.5, 1.06, 0.5, MARK_CRUMBLE, entity, r2);
                }
                if (layout.plate() != null) {
                    mark(out, corner.offset(layout.plate()), 0.5, 0.12, 0.5, MARK_DARTS, entity, r2);
                }
            }
        }
        return out;
    }

    private static void mark(List<Mark> out, BlockPos pos, double dx, double dy, double dz, int color, Entity entity, double r2) {
        Vec3 at = new Vec3(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
        if (at.distanceToSqr(entity.position()) <= r2) {
            out.add(new Mark(at, color));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        DungeonWorlds worlds = null;
        java.util.Set<ServerLevel> seen = new java.util.HashSet<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            ServerLevel realm = DungeonWorlds.realm(server, theme);
            // (auf dem Testserver vertritt eine Welt alle vier – sie zählt nur einmal)
            if (realm == null || !seen.add(realm)) {
                continue;
            }
            crumbleTick(realm);
            if (realm.players().isEmpty()) {
                continue;
            }
            if (worlds == null) {
                worlds = DungeonWorlds.of(server);
            }
            long now = realm.getGameTime();
            // die Räume um jeden Spieler (sein eigener und die Nachbarn auf seiner Ebene)
            Map<Long, Object[]> active = new LinkedHashMap<>();
            for (ServerPlayer player : realm.players()) {
                // (auch wer nur zuschaut, sieht die Fallen arbeiten – auslösen kann er sie nicht)
                DungeonWorlds.Dungeon dungeon = worlds.at(player);
                if (dungeon == null) {
                    continue;
                }
                DungeonPlan plan = dungeon.plan();
                int floor = DungeonRealm.floorOf(player.getY() + 0.1);
                int[] cell = DungeonRealm.cell(dungeon.index(), player.getX(), player.getZ());
                if (floor < 0 || cell == null) {
                    continue;
                }
                for (int di = -1; di <= 1; di++) {
                    for (int dj = -1; dj <= 1; dj++) {
                        Room room = plan.roomAt(floor, cell[0] + di, cell[1] + dj);
                        if (room != null && (room.kind == Kind.TRAP || room.kind == Kind.PASSAGE)) {
                            active.putIfAbsent((long) dungeon.index() << 20 | room.id, new Object[] {dungeon, room});
                        }
                    }
                }
            }
            for (Map.Entry<Long, Object[]> entry : active.entrySet()) {
                DungeonWorlds.Dungeon dungeon = (DungeonWorlds.Dungeon) entry.getValue()[0];
                Room room = (Room) entry.getValue()[1];
                if (dungeon.floorsBuilt() <= room.floor) {
                    continue;
                }
                Layout layout = layoutOf(dungeon, room);
                if (layout != null) {
                    run(realm, dungeon, layout, entry.getKey(), now);
                }
            }
            if (now % 20 == 0) {
                // die Pfeile der Fallen bleiben nicht liegen
                for (Entity arrow : realm.getEntities(net.minecraft.world.entity.EntityTypes.ARROW, e -> e.entityTags().contains(TRAP_ARROW)
                        && e.tickCount > 60)) {
                    arrow.discard();
                }
            }
        }
    }

    private static void run(ServerLevel realm, DungeonWorlds.Dungeon dungeon, Layout layout, long key, long now) {
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        boolean silent = dungeon.has(DungeonBane.SILENT_TRAPS);
        DungeonTheme theme = dungeon.theme();
        switch (layout.type()) {
            case SPIKE_FIELD, CORRIDOR -> {
                if (now % 2 != 0) {
                    break;
                }
                int step = (int) (now / 8);
                boolean any = false;
                for (BlockPos local : layout.spikes()) {
                    boolean out = layout.type() == Type.CORRIDOR ? now % 60 < 25 : Math.floorMod(local.getX() + local.getZ() - step, 6) < 2;
                    BlockPos pos = corner.offset(local);
                    BlockState state = realm.getBlockState(pos);
                    if (state.getBlock() instanceof DungeonSpikesBlock && state.getValue(DungeonSpikesBlock.EXTENDED) != out) {
                        realm.setBlock(pos, state.setValue(DungeonSpikesBlock.EXTENDED, out), Block.UPDATE_CLIENTS);
                        any |= out;
                    }
                }
                if (!silent && (layout.type() == Type.CORRIDOR ? now % 60 == 48 : now % 16 == 0)) {
                    // gleich kommen sie heraus: Es klickt dort, wo der nächste Dorn ist
                    warn(realm, corner, layout.type() == Type.CORRIDOR ? layout.spikes()
                            : layout.spikes().stream().filter(local -> Math.floorMod(local.getX() + local.getZ() - step - 1, 6) == 1).toList(), "trap_tick", 0.7f);
                }
                if (any && !silent && now % 8 == 0) {
                    BlockPos middle = corner.offset((layout.x0() + layout.x1()) / 2, layout.y0(), (layout.z0() + layout.z1()) / 2);
                    realm.playSound(null, middle, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.35f, 0.6f);
                }
            }
            case VENTS -> {
                long t = now % VENT_PERIOD;
                boolean aOn = t < 30;
                boolean bOn = t >= 40 && t < 70;
                boolean aWarn = t >= 70;
                boolean bWarn = t >= 30 && t < 40;
                if (!silent && (t == 68 || t == 28)) {
                    warn(realm, corner, t == 68 ? layout.ventsA() : layout.ventsB(), "trap_hiss", 0.9f);
                }
                if (now % 4 == 0 || aWarn || bWarn) {
                    for (BlockPos local : layout.ventsA()) {
                        if (aOn && now % 4 == 0 || aWarn && now % 3 == 0) {
                            vent(realm, corner.offset(local), theme, aWarn, silent);
                        }
                    }
                    for (BlockPos local : layout.ventsB()) {
                        if (bOn && now % 4 == 0 || bWarn && now % 3 == 0) {
                            vent(realm, corner.offset(local), theme, bWarn, silent);
                        }
                    }
                }
            }
            case PIT -> {
                if (!silent && now % 70 == 0) {
                    // unter den brüchigen Platten rieselt es schon
                    warn(realm, corner, List.copyOf(layout.crumble()), "cave_pebble", 0.5f);
                }
                for (ServerPlayer player : realm.players()) {
                    if (immune(player) || !player.onGround()) {
                        continue;
                    }
                    BlockPos below = player.blockPosition().below();
                    BlockPos local = below.subtract(corner);
                    if (local.getY() == layout.y0() - 1 && layout.crumble().contains(local) && !CRUMBLING.containsKey(below)) {
                        BlockState state = realm.getBlockState(below);
                        if (!state.isAir()) {
                            CRUMBLING.put(below.immutable(), new Crumble(realm.dimension(), now + CRUMBLE_DELAY, now + CRUMBLE_DELAY + CRUMBLE_BACK, state));
                            realm.levelEvent(2001, below, Block.getId(state));
                        }
                    }
                }
            }
            default -> { }
        }
        // Pfeile: reihum im Takt – und die Druckplatte löst eine Salve aus
        if (!layout.darts().isEmpty()) {
            boolean volley = false;
            if (layout.plate() != null) {
                BlockPos plate = corner.offset(layout.plate());
                for (ServerPlayer player : realm.players()) {
                    if (!immune(player) && player.blockPosition().equals(plate) && now - VOLLEY.getOrDefault(key, -100L) >= DART_PERIOD) {
                        VOLLEY.put(key, now);
                        volley = true;
                        if (!silent) {
                            realm.playSound(null, plate, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 0.6f);
                        }
                    }
                }
            }
            for (Dart dart : layout.darts()) {
                if (volley || (now + dart.phase()) % DART_PERIOD == 0) {
                    fire(realm, corner.offset(dart.pos()), dart.facing(), silent);
                }
            }
            if (!silent) {
                // es klickt nur der Schlitz, der einem am nächsten ist, kurz bevor er schießt
                List<BlockPos> tense = layout.darts().stream().filter(dart -> (now + dart.phase()) % DART_PERIOD == DART_PERIOD - WARNING).map(Dart::pos).toList();
                if (!tense.isEmpty()) {
                    warn(realm, corner, layout.darts().stream().map(Dart::pos).toList(), "trap_tick", 0.8f, tense::contains);
                }
            }
        }
    }

    /** Fallen hört man, bevor sie zuschlagen (seit 2.0): jeder in der Nähe die nächste, aus ihrer Richtung. Der Fluch der stummen Fallen nimmt einem auch das. */
    private static void warn(ServerLevel realm, BlockPos corner, List<BlockPos> spots, String sound, float volume) {
        warn(realm, corner, spots, sound, volume, spot -> true);
    }

    private static void warn(ServerLevel realm, BlockPos corner, List<BlockPos> spots, String sound, float volume, java.util.function.Predicate<BlockPos> soon) {
        for (ServerPlayer player : realm.players()) {
            BlockPos next = null;
            double least = 15.0 * 15.0;
            for (BlockPos local : spots) {
                double far = corner.offset(local).distToCenterSqr(player.getEyePosition());
                if (far < least) {
                    least = far;
                    next = local;
                }
            }
            if (next != null && soon.test(next) && player.connection != null) {
                BlockPos nearest = corner.offset(next);
                player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(AmbientSounds.spot(sound)), SoundSource.BLOCKS, nearest.getX() + 0.5,
                        nearest.getY() + 0.8, nearest.getZ() + 0.5, volume, 0.95f + realm.getRandom().nextFloat() * 0.1f, realm.getRandom().nextLong()));
            }
        }
    }

    /** Bröckelplatten brechen weg (ein Stück fällt) und kommen später wieder. */
    private static void crumbleTick(ServerLevel realm) {
        if (CRUMBLING.isEmpty()) {
            return;
        }
        long now = realm.getGameTime();
        Iterator<Map.Entry<BlockPos, Crumble>> it = CRUMBLING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Crumble> entry = it.next();
            Crumble crumble = entry.getValue();
            if (crumble.level() != realm.dimension()) {
                continue;
            }
            BlockPos pos = entry.getKey();
            if (now == crumble.fallAt() || now > crumble.fallAt() && now < crumble.backAt() && !realm.getBlockState(pos).isAir()) {
                realm.levelEvent(2001, pos, Block.getId(crumble.state()));
                realm.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            } else if (now >= crumble.backAt()) {
                if (realm.getBlockState(pos).isAir()) {
                    // (wer gerade in der Grube steht, wird nicht eingemauert – die Platte kommt etwas später)
                    if (!realm.getEntitiesOfClass(LivingEntity.class, new AABB(pos), Entity::isAlive).isEmpty()) {
                        continue;
                    }
                    realm.setBlock(pos, crumble.state(), Block.UPDATE_CLIENTS);
                }
                it.remove();
            }
        }
    }

    /**
     * Bevor die Welt schließt (seit 1.0 Beta 16): Alle weggebrochenen Platten kommen sofort wieder – sonst bliebe das Loch für immer. Wer
     * gerade darin steht, wird obenauf gesetzt.
     */
    @SubscribeEvent
    static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        for (Map.Entry<BlockPos, Crumble> entry : Map.copyOf(CRUMBLING).entrySet()) {
            ServerLevel realm = event.getServer().getLevel(entry.getValue().level());
            if (realm != null) {
                putBack(realm, entry.getKey(), entry.getValue().state());
            }
        }
        CRUMBLING.clear();
    }

    /** Setzt eine weggebrochene Platte wieder ein; Wesen in der Grube stehen danach auf ihr (auch für die Spieltests). */
    public static void putBack(ServerLevel realm, BlockPos pos, BlockState plate) {
        if (!realm.getBlockState(pos).isAir()) {
            return;
        }
        for (LivingEntity entity : realm.getEntitiesOfClass(LivingEntity.class, new AABB(pos), Entity::isAlive)) {
            entity.setPos(entity.getX(), Math.max(entity.getY(), pos.getY() + 1.0), entity.getZ());
        }
        realm.setBlock(pos, plate, Block.UPDATE_CLIENTS);
    }

    /** Für den Fluch „Bröckelnder Boden“: Diese Platte knirscht, bricht um {@code fallAt} weg und kommt um {@code backAt} wieder. */
    static void crumbleLater(ServerLevel realm, BlockPos pos, BlockState state, long fallAt, long backAt) {
        if (!CRUMBLING.containsKey(pos)) {
            CRUMBLING.put(pos.immutable(), new Crumble(realm.dimension(), fallAt, backAt, state));
            realm.levelEvent(2001, pos, Block.getId(state));
        }
    }

    /** Für die Vorführung und die Tests: die Fallen eines Raums (in der Welt) – oder {@code null}. */
    public static @Nullable Layout of(DungeonWorlds.Dungeon dungeon, Room room) {
        return layoutOf(dungeon, room);
    }

    /** Für die Spiele der Tests: alles vergessen. */
    public static void reset() {
        LAYOUTS.clear();
        VOLLEY.clear();
        CRUMBLING.clear();
    }

    /** Die Stacheln, Schlitze und Düsen eines Raums setzen (aus dem Bau, mit dem Stein der Art). */
    static BlockState spikeState() {
        return Dungeons.DUNGEON_SPIKES.get().defaultBlockState();
    }
}
