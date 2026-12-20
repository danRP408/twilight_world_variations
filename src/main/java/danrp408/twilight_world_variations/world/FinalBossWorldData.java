package danrp408.twilight_world_variations.world;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

/**
 * Per-dimension saved flag for the Final Boss spawner: remembers whether the
 * "Final Boss Spawner" block was already placed, so it is placed once per world and is not
 * re-created after it spawned the boss and removed itself.
 */
public final class FinalBossWorldData extends WorldSavedData {
    public static final String DATA_NAME = "twilight_world_variations_final_boss";
    public boolean spawnerPlaced;

    public FinalBossWorldData(String name) {
        super(name);
    }

    public FinalBossWorldData() {
        super(DATA_NAME);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.spawnerPlaced = nbt.getBoolean("spawner_placed");
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        nbt.setBoolean("spawner_placed", this.spawnerPlaced);
    }

    public static FinalBossWorldData get(World world) {
        MapStorage storage = world.perWorldStorage;
        FinalBossWorldData data = (FinalBossWorldData) storage.loadData(FinalBossWorldData.class, DATA_NAME);
        if (data == null) {
            data = new FinalBossWorldData(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }
}
