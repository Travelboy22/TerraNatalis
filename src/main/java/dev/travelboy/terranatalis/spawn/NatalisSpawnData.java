package dev.travelboy.terranatalis.spawn;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** What Terra Natalis chose for this world, kept in data/terranatalis_spawn.dat of the overworld. */
public final class NatalisSpawnData extends SavedData {
    public static final String NAME = "terranatalis_spawn";

    public String optionId = "";
    /** found, tfc_default (left to TFC), not_found (fell back to TFC), not_tfc */
    public String outcome = "";
    @Nullable public BlockPos pos;
    public float averageTemp, rainfall;

    public static NatalisSpawnData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(NatalisSpawnData::new, NatalisSpawnData::load, null), NAME);
    }

    private static NatalisSpawnData load(CompoundTag tag, HolderLookup.Provider registries) {
        NatalisSpawnData d = new NatalisSpawnData();
        d.optionId = tag.getString("option");
        d.outcome = tag.getString("outcome");
        d.pos = NbtUtils.readBlockPos(tag, "pos").orElse(null);
        d.averageTemp = tag.getFloat("average_temperature");
        d.rainfall = tag.getFloat("rainfall");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("option", optionId);
        tag.putString("outcome", outcome);
        if (pos != null) tag.put("pos", NbtUtils.writeBlockPos(pos));
        tag.putFloat("average_temperature", averageTemp);
        tag.putFloat("rainfall", rainfall);
        return tag;
    }

    public void record(String optionId, String outcome, @Nullable SpawnSearch.Result result) {
        this.optionId = optionId;
        this.outcome = outcome;
        if (result != null) {
            this.pos = result.pos();
            this.averageTemp = result.averageTemp();
            this.rainfall = result.rainfall();
        }
        setDirty();
    }
}
