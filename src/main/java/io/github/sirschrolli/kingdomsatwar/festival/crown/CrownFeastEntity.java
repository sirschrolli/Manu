package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Das Fest nach dem Krönungszug (seit 2.0): Rund um das Banner wird getanzt und gespielt wie auf einem Dorffest, bis es dunkel wird – dann schauen alle in den Himmel. */
public class CrownFeastEntity extends FestivalEntity {
    public CrownFeastEntity(EntityType<? extends CrownFeastEntity> type, Level level) {
        super(type, level);
    }

    static CrownFeastEntity spread(ServerLevel level, Town town) {
        return settle(new CrownFeastEntity(Crowning.FEAST.get(), level), level, town.banner().below(), Festival.of(Seasons.of(Festivals.day(level))), town.name());
    }

    @Override
    public boolean over(ServerLevel level) {
        return !this.stillToday(level) || Festivals.time(level) >= Crownings.DUSK - 60L;
    }

    /** (Das große Feuerwerk kommt später.) */
    @Override
    protected boolean rockets() {
        return false;
    }
}
