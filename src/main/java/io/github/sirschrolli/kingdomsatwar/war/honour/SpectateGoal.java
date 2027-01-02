package io.github.sirschrolli.kingdomsatwar.war.honour;

import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;

import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kommt ein Triumphzug durch die Siedlung, läuft ein Bürger an den Straßenrand und jubelt auf seine Weise: Er hüpft, klatscht, winkt oder wirft Blumen (siehe {@link Triumph}). */
public class SpectateGoal extends Goal {
    /** So lange (Ticks) dauert ein Wurf, und in seinem wievielten Tick fliegen die Blumen. */
    private static final int THROW = 30;
    private static final int FLIES = 12;
    private static final List<Item> PETALS = List.of(Items.POPPY, Items.DANDELION, Items.PINK_TULIP, Items.OXEYE_DAISY, Items.CORNFLOWER);

    private final CitizenEntity citizen;
    private int repath;
    private int cheers;

    public SpectateGoal(CitizenEntity citizen) {
        this.citizen = citizen;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return Triumph.spot(this.citizen) != null && !this.citizen.isSleeping();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.citizen.setWorking(false);
        this.citizen.stopRiding();
        this.repath = 0;
        this.cheers = 0;
    }

    @Override
    public void tick() {
        Vec3 spot = Triumph.spot(this.citizen);
        if (spot == null || !(this.citizen.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer hero = Triumph.hero(this.citizen);
        if (this.citizen.position().distanceToSqr(spot) > 1.4 * 1.4) {
            this.cheer(0);
            if (--this.repath <= 0 || this.citizen.getNavigation().isDone()) {
                this.repath = 12;
                var path = this.citizen.getNavigation().createPath(net.minecraft.core.BlockPos.containing(spot), 0);
                if (path != null) {
                    this.citizen.getNavigation().moveTo(path, 1.25);                               // (etwas schneller als der Zug, sonst käme er nie nach vorn)
                }
            }
            return;
        }
        this.citizen.getNavigation().stop();
        if (hero != null) {
            // (wohin die Parade zieht, dorthin schauen alle)
            this.citizen.getLookControl().setLookAt(hero, 30.0f, 30.0f);
            float yaw = (float) Math.toDegrees(Math.atan2(hero.getZ() - this.citizen.getZ(), hero.getX() - this.citizen.getX())) - 90.0f;
            this.citizen.setYBodyRot(net.minecraft.util.Mth.approachDegrees(this.citizen.yBodyRot, yaw, 12.0f));
        }
        int turn = Math.floorMod(this.citizen.getUUID().hashCode() + (this.cheers++ / 180), CitizenEntity.CHEERS * 3);
        int kind = 1 + turn % CitizenEntity.CHEERS;
        if (hero == null) {
            // abends am Banner: Alle schauen hinauf, und nur manchmal klatscht oder winkt einer
            Vec3 sky = Triumph.sky(this.citizen);
            Vec3 at = sky != null ? sky : this.citizen.town() != null ? Vec3.atCenterOf(this.citizen.town().banner()) : spot;
            this.citizen.getLookControl().setLookAt(at.x, at.y, at.z, 30.0f, 60.0f);
            float yaw = (float) Math.toDegrees(Math.atan2(at.z - this.citizen.getZ(), at.x - this.citizen.getX())) - 90.0f;
            this.citizen.setYBodyRot(net.minecraft.util.Mth.approachDegrees(this.citizen.yBodyRot, yaw, 12.0f));
            this.cheer(sky == null || turn >= CitizenEntity.CHEERS || kind == CitizenEntity.THROWS ? 0 : kind);
            return;
        }
        this.cheer(kind);
        if (kind == CitizenEntity.THROWS && this.citizen.tickCount % THROW == FLIES) {
            this.toss(level, hero);
        }
        if (this.citizen.getRandom().nextInt(140) == 0) {
            this.citizen.playSound(ModSounds.humanYes(this.citizen.isFeminine()), 0.7f, this.citizen.getVoicePitch());
        }
    }

    private void cheer(int kind) {
        if (this.citizen.festive() != kind) {
            this.citizen.festive(kind);
        }
    }

    /** Eine Handvoll Blüten in hohem Bogen zur Straße. */
    private void toss(ServerLevel level, ServerPlayer hero) {
        Vec3 to = hero.position().subtract(this.citizen.position());
        double far = Math.max(1.0, Math.hypot(to.x, to.z));
        Item petal = PETALS.get(this.citizen.getRandom().nextInt(PETALS.size()));
        for (int i = 0; i < 7; i++) {
            double speed = 0.10 + this.citizen.getRandom().nextDouble() * 0.12;
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, petal), this.citizen.getX(), this.citizen.getY() + 2.0, this.citizen.getZ(), 0,
                    to.x / far * speed + (this.citizen.getRandom().nextDouble() - 0.5) * 0.06, 0.26 + this.citizen.getRandom().nextDouble() * 0.1,
                    to.z / far * speed + (this.citizen.getRandom().nextDouble() - 0.5) * 0.06, 1.0);
        }
    }

    @Override
    public void stop() {
        this.citizen.festive(0);
        this.citizen.getNavigation().stop();
    }
}
