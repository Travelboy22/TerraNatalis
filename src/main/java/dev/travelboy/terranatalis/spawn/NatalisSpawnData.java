package dev.travelboy.terranatalis.spawn;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What Terra Natalis chose for this world, kept in {@code data/terranatalis_spawn.dat} of the overworld.
 * Read by {@code /terranatalis info} and the API; written once, when the world is created.
 */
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

    public void record(String optionId, String outcome) {
        this.optionId = optionId;
        this.outcome = outcome;
        setDirty();
    }

    /** The final spawn and its climate (NaN climate values are stored as 0 for a world without TFC's generator). */
    public void recordSpawn(BlockPos pos, float averageTemp, float rainfall) {
        this.pos = pos.immutable();
        this.averageTemp = Float.isNaN(averageTemp) ? 0 : averageTemp;
        this.rainfall = Float.isNaN(rainfall) ? 0 : rainfall;
        setDirty();
    }
}
