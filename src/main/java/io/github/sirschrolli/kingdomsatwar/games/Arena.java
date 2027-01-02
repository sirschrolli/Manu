package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Große Arena, solange jemand in ihrer Nähe ist (seit 2.0): die Menge auf den Rängen, der Arenameister vor dem Tor, der Gong, die beiden Gittertore – und was gerade gespielt wird
 * ({@link Bout}). Nichts davon wird gespeichert; gemerkt wird nur, was in {@link ArenaBook} steht.
 */
public final class Arena {
    /** Hier steht der Meister (auf dem Platz vor dem Tor), hier hängt der Gong (auf dem unteren Umgang neben dem Tor). */
    public static final Vec3 MASTER = new Vec3(-3.3, 0.0, -26.2);
    private static final Vec3 GONG = new Vec3(6.2, 3.0, -11.6);
    /** Aus dem Zwinger kommen die Gegner, bis hierher gehen sie, und hier stehen die Herausforderer. */
    static final Vec3 DEN = new Vec3(0.0, 0.0, 15.0);
    static final Vec3 RIVAL = new Vec3(0.0, 0.0, 4.6);
    static final Vec3 CHALLENGER = new Vec3(0.0, 0.0, -5.4);
    /** In diesem Ring stehen die Gitter. */
    private static final int BARS = 11;

    final UUID id;
    final ServerLevel level;
    final Town.Building building;
    private @Nullable CrowdEntity crowd;
    private @Nullable GladiatorEntity master;
    private @Nullable ArenaPropEntity gong;
    private @Nullable ArenaPropEntity den;
    private @Nullable ArenaPropEntity gate;
    private @Nullable Bout bout;
    /** Die Gitter: Der Zwinger ist zu, das Tor der Kämpfer ist auf. */
    private boolean denOpen;
    private boolean gateOpen = true;
    private boolean tidied;
    int lonely;

    Arena(UUID id, ServerLevel level, Town.Building building) {
        this.id = id;
        this.level = level;
        this.building = building;
    }

    // =====================================================================================
    // Wo etwas ist
    // =====================================================================================

    public Vec3 at(Vec3 local) {
        return ArenaPlan.at(this.building, local.x, local.y, local.z);
    }

    /** Eine Stelle der Welt, von der Mitte des Kampfplatzes aus. */
    public Vec3 local(Vec3 world) {
        return ArenaPlan.from(this.building, world);
    }

    public float yaw(float local) {
        return ArenaPlan.yaw(this.building, local);
    }

    /** Steht er auf dem Sand? */
    public boolean onSand(Entity who) {
        Vec3 at = this.local(who.position());
        return ArenaPlan.inside(at.x, at.z) > 0.0 && at.y > -1.5 && at.y < 9.0;
    }

    /** Ist er irgendwo in der Arena oder auf dem Platz davor? */
    public boolean around(Entity who) {
        Vec3 at = this.local(who.position());
        return who.level() == this.level && Math.abs(at.x) < 31.0 && at.z > -34.0 && at.z < 28.0 && at.y > -6.0 && at.y < 26.0;
    }

    // =====================================================================================
    // Jeden Augenblick
    // =====================================================================================

    void tick() {
        if (this.level.getGameTime() % 20L == 0L || this.crowd == null) {
            this.furnish();
        }
        if (this.bout != null) {
            this.bout.tick();
            if (this.bout.over()) {
                this.bout.close();
                this.bout = null;
                this.crowd().favour(-1);
                this.crowd().watch(null);
                this.den(false);
                this.gate(true);
            }
        } else if (this.level.getGameTime() % 40L == 0L) {
            this.crowd().fill(this.idlers());
        }
    }

    private void furnish() {
        if (!this.tidied) {
            this.tidied = true;                                                                // (ein Absturz mitten im Spiel lässt keine Gitter stehen)
            this.bars(ArenaPropEntity.Piece.DEN, true);
            this.bars(ArenaPropEntity.Piece.GATE, false);
        }
        if (gone(this.crowd)) {
            this.crowd = CrowdEntity.gather(this.level, ArenaPlan.block(this.building, 0, 0, 0), this.building.rotation(), this.bout == null ? this.idlers() : this.audience());
        }
        if (gone(this.master)) {
            this.master = GladiatorEntity.call(this.level, Fighter.MASTER, this.at(MASTER), this.yaw(180.0f), this.id);
        }
        if (gone(this.gong)) {
            this.gong = ArenaPropEntity.place(this.level, ArenaPropEntity.Piece.GONG, this.at(GONG), this.yaw(-28.0f), false);
        }
        if (gone(this.den)) {
            this.den = ArenaPropEntity.place(this.level, ArenaPropEntity.Piece.DEN, this.at(new Vec3(0.0, 0.0, BARS)), this.yaw(0.0f), this.denOpen);
        }
        if (gone(this.gate)) {
            this.gate = ArenaPropEntity.place(this.level, ArenaPropEntity.Piece.GATE, this.at(new Vec3(0.0, 0.0, -BARS)), this.yaw(180.0f), this.gateOpen);
        }
    }

    private static boolean gone(@Nullable Entity entity) {
        return entity == null || entity.isRemoved();
    }

    /** Alles fort (niemand mehr da, oder die Arena gibt es nicht mehr). */
    void close() {
        if (this.bout != null) {
            this.bout.close();
            this.bout = null;
        }
        for (Entity entity : new Entity[] {this.crowd, this.master, this.gong, this.den, this.gate}) {
            if (entity != null) {
                entity.discard();
            }
        }
        this.bars(ArenaPropEntity.Piece.DEN, true);
        this.bars(ArenaPropEntity.Piece.GATE, false);
    }

    // =====================================================================================
    // Die Ränge
    // =====================================================================================

    public CrowdEntity crowd() {
        if (this.crowd == null) {
            this.furnish();
        }
        return this.crowd;
    }

    public @Nullable GladiatorEntity master() {
        return this.master;
    }

    /** So viele sitzen auch dann da, wenn nichts los ist: Bei Tag ein paar, bei Nacht niemand. */
    private int idlers() {
        long time = Math.floorMod(this.level.getOverworldClockTime(), 24_000L);
        return time > 1_500L && time < 12_200L ? 9 + Math.floorMod(this.id.hashCode(), 9) : 0;
    }

    /** So viele kommen, wenn gekämpft wird: die halbe Siedlung, und je berühmter die Arena, desto mehr von weither. */
    public int audience() {
        Town town = Towns.of(this.level.getServer()).byId(this.id);
        int people = town == null ? 22 : town.residents().size();
        return Math.min(CrowdEntity.MOST, 90 + people * 5 + Math.round(ArenaBook.of(this.level.getServer()).fame(this.id) * 1.8f));
    }

    public void gong() {
        if (this.gong != null) {
            this.gong.ring();
        }
    }

    // =====================================================================================
    // Die Tore
    // =====================================================================================

    boolean denOpen() {
        return this.denOpen;
    }

    void den(boolean open) {
        if (this.denOpen != open) {
            this.denOpen = open;
            this.turn(this.den, ArenaPropEntity.Piece.DEN, open);
        }
    }

    void gate(boolean open) {
        if (this.gateOpen != open) {
            this.gateOpen = open;
            this.turn(this.gate, ArenaPropEntity.Piece.GATE, open);
        }
    }

    private void turn(@Nullable ArenaPropEntity prop, ArenaPropEntity.Piece piece, boolean open) {
        this.bars(piece, !open);
        if (prop != null) {
            prop.open(open);
            SoundEvent sound = open ? ArenaGames.GATE_UP.get() : ArenaGames.GATE_DOWN.get();
            this.level.playSound(null, prop.getX(), prop.getY() + 1.5, prop.getZ(), sound, SoundSource.BLOCKS, 1.8f, 1.0f);
        }
    }

    /** Hinter den Flügeln kommt niemand hindurch: im Zwinger Eisenstäbe (so ist er gezeichnet), im Tor etwas, das man nicht sieht (sonst stünden zwei Gitter hintereinander). */
    private void bars(ArenaPropEntity.Piece piece, boolean shut) {
        boolean along = this.building.rotation() == Rotation.NONE || this.building.rotation() == Rotation.CLOCKWISE_180;
        BlockState bar = piece == ArenaPropEntity.Piece.GATE ? Blocks.BARRIER.defaultBlockState()
                : Blocks.IRON_BARS.defaultBlockState().setValue(along ? CrossCollisionBlock.EAST : CrossCollisionBlock.NORTH, true)
                .setValue(along ? CrossCollisionBlock.WEST : CrossCollisionBlock.SOUTH, true);
        int wide = piece == ArenaPropEntity.Piece.DEN ? 1 : 2;
        int high = piece == ArenaPropEntity.Piece.DEN ? 3 : 4;
        int z = piece == ArenaPropEntity.Piece.DEN ? BARS : -BARS;
        for (int x = -wide; x <= wide; x++) {
            for (int y = 0; y < high; y++) {
                BlockPos pos = ArenaPlan.block(this.building, x, y, z);
                BlockState now = this.level.getBlockState(pos);
                if (shut ? now.isAir() : now.is(Blocks.IRON_BARS) || now.is(Blocks.BARRIER)) {
                    this.level.setBlock(pos, shut ? bar : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    // =====================================================================================
    // Was gespielt wird
    // =====================================================================================

    public @Nullable Bout bout() {
        return this.bout;
    }

    /** Ein Spiel beginnt. {@code false}: Es läuft schon eines. */
    boolean start(Bout bout) {
        if (this.bout != null) {
            return false;
        }
        this.bout = bout;
        this.crowd().fill(this.audience());
        this.gong();
        bout.opens();
        return true;
    }

    /** Sofort Schluss (Vorführungen und Prüfungen). */
    void stop() {
        if (this.bout != null) {
            this.bout.close();
            this.bout = null;
        }
    }

    boolean gateOpen() {
        return this.gateOpen;
    }

    /** Für die Ränge: Die Menge tut etwas (nicht öfter als alle paar Augenblicke, außer es ist {@code loud}). */
    void react(CrowdEntity.Mood mood, float loud) {
        CrowdEntity crowd = this.crowd();
        if (loud < 1.0f && crowd.stirred()) {
            return;
        }
        crowd.react(mood, loud);
    }
}
