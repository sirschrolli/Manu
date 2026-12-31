package io.github.sirschrolli.kingdomsatwar.war.feud;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.registry.Warfields;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Wer hier liegt: wie viele aus welchem Reich, wann sie fielen – oder der Name eines eigenen Soldaten. */
public class WarGraveBlockEntity extends BlockEntity {
    private String realm = "";
    private int count;
    private long day;
    private List<String> names = List.of();

    public WarGraveBlockEntity(BlockPos pos, BlockState state) {
        super(Warfields.WAR_GRAVE_ENTITY.get(), pos, state);
    }

    public void inscribe(Realm realm, int count, long day) {
        this.realm = realm.id();
        this.count = count;
        this.day = day;
        this.setChanged();
    }

    public void inscribe(List<String> names, long day) {
        this.names = List.copyOf(names);
        this.day = day;
        this.setChanged();
    }

    public List<Component> lines() {
        List<Component> out = new ArrayList<>();
        if (!this.names.isEmpty()) {
            out.add(Component.translatable(this.names.size() == 1 ? "feud.kingdomsatwar.grave.own" : "feud.kingdomsatwar.grave.owns", String.join(", ", this.names)));
        } else {
            Realm of = Realm.byId(this.realm);
            out.add(of == null ? Component.translatable("feud.kingdomsatwar.grave.unknown") : Component.translatable("feud.kingdomsatwar.grave.men", this.count, of.shortName()));
        }
        out.add(Component.translatable("feud.kingdomsatwar.grave.day", this.day));
        return out;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Realm", this.realm);
        output.putInt("Count", this.count);
        output.putLong("Day", this.day);
        if (!this.names.isEmpty()) {
            output.store("Names", Codec.STRING.listOf(), this.names);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.realm = input.getStringOr("Realm", "");
        this.count = input.getIntOr("Count", 0);
        this.day = input.getLongOr("Day", 0L);
        this.names = input.read("Names", Codec.STRING.listOf()).orElse(List.of());
    }
}
