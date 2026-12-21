package danrp408.twilight_world_variations.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraft.world.gen.feature.WorldGenTallGrass;
import net.minecraft.world.gen.feature.WorldGenerator;
import twilightforest.block.BlockTFPlant;
import twilightforest.block.TFBlocks;
import twilightforest.biomes.TFBiomeBase;
import twilightforest.biomes.TFBiomeDecorator;
import twilightforest.entity.EntityTFSkeletonDruid;
import twilightforest.world.TFGenSmallTwilightOak;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

/**
 * G2 Spooky Forest biome for Twilight Forest 1.7.10.
 *
 * <p>Recreates the high-version biome identity: purple fog/sky tone, rust
 * orange grass and fiery foliage, bat/ambient and skeleton/spider/druid
 * spawns, twilight oak + large twilight oak + dark/dead canopy trees,
 * mayapple/tall grass ground cover, pumpkin lampposts, spider webs and the
 * graveyard surface feature.</p>
 */
public class TFBiomeSpookyForest extends TFBiomeBase {
    public TFBiomeSpookyForest(int id) {
        super(id);
        this.setTemperatureRainfall(0.5F, 1.0F);
        this.setHeight(height_LowPlains);
        this.waterColorMultiplier = 0xbc8857;

        // High-version spawners: spider 50 (1-2), skeleton 20 (1-2),
        // skeleton druid 5 (1); no passive creature spawns.
        this.spawnableCreatureList.clear();
        this.spawnableMonsterList.clear();
        this.spawnableMonsterList.add(new SpawnListEntry(EntitySpider.class, 50, 1, 2));
        this.spawnableMonsterList.add(new SpawnListEntry(EntitySkeleton.class, 20, 1, 2));
        this.spawnableMonsterList.add(new SpawnListEntry(EntityTFSkeletonDruid.class, 5, 1, 1));

        TFBiomeDecorator decorator = getTFBiomeDecorator();
        // Use the tree generator directly rather than the generic giant-canopy
        // layer; the high-version spooky forest uses twilight oak, large
        // twilight oak and dead/dark canopy trees.
        decorator.canopyPerChunk = 0.0F;
        // High-version Spooky Forest has roughly 1-2 twilight oaks, 1-2 large
        // twilight oaks and ~2 dead canopy trees per chunk. The initial port
        // used 8 trees/chunk, which produced an overly dense wall of foliage.
        decorator.setTreesPerChunk(3);
        decorator.setGrassPerChunk(18);
        decorator.flowersPerChunk = 0;
        decorator.mushroomsPerChunk = 0;
        decorator.waterlilyPerChunk = 0;
        decorator.reedsPerChunk = 8;
        decorator.deadBushPerChunk = 4;
        decorator.cactiPerChunk = 0;
        decorator.sandPerChunk = 2;
        decorator.sandPerChunk2 = 2;
    }

    @Override
    public WorldGenAbstractTree func_150567_a(Random random) {
        int roll = random.nextInt(10);
        if (roll < 3) {
            return new TFGenSmallTwilightOak(false);
        }
        if (roll < 6) {
            return new WorldGenSpookyLargeTwilightOak();
        }
        return new WorldGenSpookyDeadCanopyTree();
    }

    @Override
    public WorldGenerator getRandomWorldGenForGrass(Random random) {
        if (random.nextInt(8) == 0) {
            return new WorldGenTallGrass(TFBlocks.plant, BlockTFPlant.META_MAYAPPLE);
        }
        if (random.nextInt(6) == 0) {
            return new WorldGenTallGrass(Blocks.tallgrass, 2);
        }
        return new WorldGenTallGrass(Blocks.tallgrass, 1);
    }

    private static double spookyNoise(int x, int z) {
        // Smooth deterministic noise in [0,1], approximating the high-version
        // temperature-noise driven grass/foliage blend.
        double n = 0.5D + 0.5D * Math.sin(x * 0.0225D + 1.7D * Math.cos(z * 0.027D));
        return Math.max(0.0D, Math.min(1.0D, n));
    }

    private static int blend(int a, int b, double ratio) {
        int mask1 = 0x00FF00FF;
        int mask2 = 0xFF00FF00;
        int f2 = (int) (256.0D * ratio);
        int f1 = 256 - f2;
        return (((((a & mask1) * f1) + ((b & mask1) * f2)) >> 8) & mask1)
                | (((((a & mask2) * f1) + ((b & mask2) * f2)) >> 8) & mask2);
    }

    @Override
    public int getBiomeGrassColor(int x, int y, int z) {
        double noise = spookyNoise(x, z);
        return blend(0xc43323, 0x5BC423, noise > 0.6D ? noise * 0.1D : noise);
    }

    @Override
    public int getBiomeFoliageColor(int x, int y, int z) {
        double noise = spookyNoise(x, z);
        return blend(0xFF0101, 0x49FF01, noise > 0.6D ? noise * 0.2D : noise);
    }

    @Override
    public int getSkyColorByTemp(float temperature) {
        return 0x20224A;
    }

    @Override
    public void decorate(World world, Random random, int mapX, int mapZ) {
        super.decorate(world, random, mapX, mapZ);

        generateWebs(world, random, mapX, mapZ);
        if (random.nextInt(10) == 0) {
            generateLamppost(world, random, mapX + random.nextInt(16), mapZ + random.nextInt(16));
        }
        if (random.nextInt(70) == 0) {
            WorldGenSpookyGraveyard.generate(world, random, mapX, mapZ);
        }
    }

    private static void generateLamppost(World world, Random random, int x, int z) {
        int y = world.getHeightValue(x, z);
        while (y > 1 && world.getBlock(x, y - 1, z) == Blocks.air) {
            y--;
        }
        if (world.getBlock(x, y - 1, z) != Blocks.grass) {
            return;
        }
        int height = 1 + random.nextInt(4);
        for (int dy = 0; dy <= height; dy++) {
            Block block = world.getBlock(x, y + dy, z);
            if (block != Blocks.air && !block.isReplaceable(world, x, y + dy, z)) {
                return;
            }
        }
        // The high-version post is canopy_fence; TF wooden fence products
        // are intentionally not ported, so the 1.7.10 port uses vanilla oak
        // fence posts and a vanilla jack-o'-lantern as the lamp.
        for (int dy = 0; dy < height; dy++) {
            world.setBlock(x, y + dy, z, Blocks.fence, 0, 2);
        }
        world.setBlock(x, y + height, z, Blocks.lit_pumpkin, random.nextInt(4), 2);
    }

    private static void generateWebs(World world, Random random, int mapX, int mapZ) {
        for (int attempt = 0; attempt < 60; attempt++) {
            int x = mapX + random.nextInt(16);
            int z = mapZ + random.nextInt(16);
            // getHeightValue is the heightmap above the terrain, which can sit
            // above the tree canopy; search a generous vertical band around it.
            int top = Math.min(world.getHeight() - 1, world.getHeightValue(x, z) + 10);
            int bottom = Math.max(1, top - 42);
            for (int yy = top; yy > bottom; yy--) {
                Block block = world.getBlock(x, yy, z);
                if (!world.isAirBlock(x, yy - 1, z)) {
                    continue;
                }
                boolean leaves = block.isLeaves(world, x, yy, z);
                boolean wood = block == TFBlocks.log || block == TFBlocks.darkleaves
                        || block == TFBlocks.leaves || block == Blocks.log || block == Blocks.log2;
                if (leaves || wood) {
                    int targetY = leaves && random.nextBoolean() ? yy : yy - 1;
                    world.setBlock(x, targetY, z, Blocks.web, 0, 2);
                    break;
                }
            }
        }
    }
}
