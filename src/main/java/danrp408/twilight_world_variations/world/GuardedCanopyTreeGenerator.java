package danrp408.twilight_world_variations.world;

import java.util.Random;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import twilightforest.biomes.TFBiomeBase;
import twilightforest.world.TFGenCanopyTree;
import danrp408.twilight_world_variations.config.ModConfig;

/**
 * Wraps Twilight Forest's canopy-tree generator (the tall "Twilight Oak" trees of the forest
 * biomes) for LIMITED_MAP worlds.
 *
 * <p>In LIMITED_MAP the actual biomes come from {@link PresetBiomeManager}, while Twilight
 * Forest's decorator decides where to place canopy trees from whatever biome it was handed for a
 * chunk. With a lake or a dark-forest patch next door this let ordinary Twilight Oaks sprout inside
 * the randomised lake and inside Dark Forest patches. This wrapper keeps the original tree shape
 * and only refuses placements that fall inside the lake (or its shore belt) or inside a cell whose
 * preset biome is Dark Forest / Dark Forest Center. Other worlds and other variations are
 * untouched.</p>
 */
public final class GuardedCanopyTreeGenerator extends TFGenCanopyTree {
    /** No Twilight Oak within this many blocks of the lake outline. */
    private static final double LAKE_SHORE_CLEARANCE = 12.0;

    private final TFGenCanopyTree delegate;

    public GuardedCanopyTreeGenerator(TFGenCanopyTree delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean generate(World world, Random random, int x, int y, int z) {
        if (world != null && world.provider != null
                && world.provider.worldChunkMgr instanceof PresetBiomeManager) {
            // (LIMITED_MAP handling below)
            PresetBiomeManager manager = (PresetBiomeManager) world.provider.worldChunkMgr;
            if (ModConfig.worldTreeEnabled && WorldTreeGenerator.isInsideClearing(x, z)) {
                // Open clearing around the World Tree: no other trees grow here.
                return false;
            }
            if (manager.isNearLakeAt(x, z, LAKE_SHORE_CLEARANCE)) {
                return false;
            }
            BiomeGenBase biome = manager.getBiomeAtBlock(x, z);
            if (biome == TFBiomeBase.tfLake || biome == TFBiomeBase.darkForest
                    || biome == TFBiomeBase.darkForestCenter) {
                return false;
            }
            BiomeGenBase preset = manager.getUnwarpedPresetBiome(x, z);
            if (preset == TFBiomeBase.darkForest || preset == TFBiomeBase.darkForestCenter) {
                return false;
            }
        }
        if (world != null && world.provider != null
                && world.provider.worldChunkMgr instanceof SkylandsBiomeManager) {
            // SKYLANDS: a canopy tree grown on the island rim would be cut apart by the island
            // trimming (its trunk/branches outside the outline would hang in the void). Only grow
            // it when its whole footprint lies on island land.
            if (!SkylandsTransformer.isFootprintOnIsland(world, (SkylandsBiomeManager) world.provider.worldChunkMgr,
                    x, z, SkylandsTransformer.CANOPY_TREE_FOOTPRINT_RADIUS)) {
                return false;
            }
        }
        return delegate.generate(world, random, x, y, z);
    }
}
