package danrp408.twilight_world_variations.world;

import java.lang.reflect.Field;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Raw chunk storage writer used by the post-processing transformers.
 *
 * <p>{@link Chunk#func_150807_a} runs {@code Block.onBlockAdded} and neighbor notifications. When
 * water is placed there while the chunk is still being loaded, vanilla fluid code calls
 * {@code World.getBlock} on neighbouring columns, which recursively asks the chunk provider for
 * other chunks and can re-enter the provider mid-generation. Writing straight into the
 * {@link ExtendedBlockStorage} arrays avoids those callbacks. The height map and lighting are
 * rebuilt once afterwards with {@link Chunk#generateSkylightMap()}.</p>
 */
public final class ChunkBlockStorage {
    private static final Field STORAGE_ARRAYS = findStorageArraysField();

    private ChunkBlockStorage() {
    }

    private static Field findStorageArraysField() {
        try {
            Field field = Chunk.class.getDeclaredField("storageArrays");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException primary) {
            try {
                Field field = Chunk.class.getDeclaredField("field_76652_q");
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException secondary) {
                throw new IllegalStateException("Cannot find Chunk.storageArrays; raw chunk writes are unavailable", secondary);
            }
        }
    }

    /**
     * Writes a block into a chunk's internal 16x16x16 sections without firing block or lighting
     * callbacks. Coordinates are chunk-local (0..15, 0..255, 0..15).
     */
    public static void setBlockRaw(World world, Chunk chunk, int localX, int y, int localZ, Block block, int meta) {
        if (y < 0 || y > 255) {
            return;
        }
        int sectionIndex = y >> 4;
        ExtendedBlockStorage[] storageArrays;
        try {
            storageArrays = (ExtendedBlockStorage[]) STORAGE_ARRAYS.get(chunk);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot access Chunk.storageArrays", e);
        }
        ExtendedBlockStorage section = storageArrays[sectionIndex];
        if (section == null) {
            section = new ExtendedBlockStorage(sectionIndex << 4, !world.provider.hasNoSky);
            storageArrays[sectionIndex] = section;
        }
        section.func_150818_a(localX, y & 15, localZ, block);
        section.setExtBlockMetadata(localX, y & 15, localZ, meta);
    }
}
