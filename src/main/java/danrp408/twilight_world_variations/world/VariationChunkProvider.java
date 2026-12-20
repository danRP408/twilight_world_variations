package danrp408.twilight_world_variations.world;

import java.lang.reflect.Field;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.config.WorldVariation;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.block.Block;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import twilightforest.world.ChunkProviderTwilightForest;
import twilightforest.world.TFGenCaves;
import twilightforest.world.TFGenRavine;

/**
 * Wraps GTNH Twilight Forest's own {@link ChunkProviderTwilightForest} and post-processes newly
 * generated chunks according to the configured {@link WorldVariation}.
 *
 * <p>The wrapper delegates every vanilla generation step (terrain, biomes, caves, TF structures,
 * decoration) and only transforms the finished chunk. This keeps the add-on small while still
 * allowing the classic Twilight Forest content to generate.</p>
 */
public final class VariationChunkProvider implements IChunkProvider {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);
    /** Largest horizontal reach (in chunks) of Twilight Forest decorations that cross chunk borders. */
    private static final int COAST_CLEANUP_RADIUS_CHUNKS = 2;
    /** No-op carvers temporarily installed in the TF delegate while a Naga Courtyard chunk generates. */
    private static final TFGenCaves NOOP_CAVES = new NoopCaves();
    private static final TFGenRavine NOOP_RAVINES = new NoopRavines();
    private static final Field CAVE_GENERATOR_FIELD = findCarverField("caveGenerator");
    private static final Field RAVINE_GENERATOR_FIELD = findCarverField("ravineGenerator");
    private static boolean carverReflectionWarned = false;

    private final World world;
    private final ChunkProviderTwilightForest delegate;
    private final WorldVariation variation;
    private final ModConfig.Settings settings;
    private final PresetBiomeManager presetManager;
    private final SkylandsBiomeManager skylandsManager;
    private final java.util.Set<Long> skylandsLandChunks = new java.util.HashSet<Long>();

    private long chunksProvided = 0L;
    private long populatedChunks = 0L;
    private boolean worldTreeAttempted = false;
    private boolean worldTreeGenerated = false;

    private static final class NoopCaves extends TFGenCaves {
        @Override
        public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
            // Intentionally empty: no caves are carved in Naga Courtyard chunks.
        }
    }

    private static final class NoopRavines extends TFGenRavine {
        @Override
        public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
            // Intentionally empty: no ravines are carved in Naga Courtyard chunks.
        }
    }

    private static Field findCarverField(String name) {
        try {
            Field field = ChunkProviderTwilightForest.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Could not access TF carver field {}; Naga Courtyard cave suppression may be unavailable: {}",
                    name, t.toString());
            return null;
        }
    }

    public VariationChunkProvider(World world, ChunkProviderTwilightForest delegate, WorldVariation variation,
            ModConfig.Settings settings, PresetBiomeManager presetManager, SkylandsBiomeManager skylandsManager) {
        this.world = world;
        this.delegate = delegate;
        this.variation = variation;
        this.settings = settings;
        this.presetManager = presetManager;
        this.skylandsManager = skylandsManager;
    }

    /** SKYLANDS feature-cell manager, or null for other variations. */
    public SkylandsBiomeManager getSkylandsManager() {
        return skylandsManager;
    }

    private static long skylandsChunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ ((long) chunkZ & 0xFFFFFFFFL);
    }

    public WorldVariation getVariation() {
        return variation;
    }

    public boolean isWorldTreeAttempted() {
        return worldTreeAttempted;
    }

    public boolean isWorldTreeGenerated() {
        return worldTreeGenerated;
    }

    /** Preset biome/structure manager, or null for variations that do not use one. */
    public PresetBiomeManager getPresetManager() {
        return presetManager;
    }

    /** Full bounding box of the major TF structure registered at the given block coordinates, or null. */
    public StructureBoundingBox getStructureBoxAt(int blockX, int blockZ) {
        return delegate.getFullSBBAt(blockX, blockZ);
    }

    @Override
    public Chunk provideChunk(int chunkX, int chunkZ) {
        Object oldCaves = null;
        Object oldRavines = null;
        boolean suppressCarvers = variation == WorldVariation.LIMITED_MAP && presetManager != null
                && presetManager.isNagaCourtyardChunk(chunkX, chunkZ);
        if (suppressCarvers) {
            // G3 follow-up: do not generate caves (and ravines) inside the preset Naga Courtyard.
            // TF's chunk generator owns the two carver instances; temporarily swap in no-op
            // subclasses for this chunk and restore the originals immediately afterwards.
            try {
                if (CAVE_GENERATOR_FIELD != null) {
                    oldCaves = CAVE_GENERATOR_FIELD.get(delegate);
                    CAVE_GENERATOR_FIELD.set(delegate, NOOP_CAVES);
                }
                if (RAVINE_GENERATOR_FIELD != null) {
                    oldRavines = RAVINE_GENERATOR_FIELD.get(delegate);
                    RAVINE_GENERATOR_FIELD.set(delegate, NOOP_RAVINES);
                }
            } catch (Throwable t) {
                if (!carverReflectionWarned) {
                    carverReflectionWarned = true;
                    LOGGER.warn("[TwilightWorldVariations] Could not install Naga Courtyard no-op carvers: {}", t.toString());
                }
            }
        }
        Chunk chunk;
        try {
            chunk = delegate.provideChunk(chunkX, chunkZ);
        } finally {
            if (oldCaves != null || oldRavines != null) {
                try {
                    if (oldCaves != null && CAVE_GENERATOR_FIELD != null) {
                        CAVE_GENERATOR_FIELD.set(delegate, oldCaves);
                    }
                    if (oldRavines != null && RAVINE_GENERATOR_FIELD != null) {
                        RAVINE_GENERATOR_FIELD.set(delegate, oldRavines);
                    }
                } catch (Throwable t) {
                    LOGGER.error("[TwilightWorldVariations] Failed to restore TF cave/ravine generators", t);
                }
            }
        }
        if (chunk == null) {
            return null;
        }
        try {
            if (variation == WorldVariation.SKYLANDS && skylandsManager != null) {
                boolean land = SkylandsTransformer.transform(world, delegate, skylandsManager, chunk, chunkX,
                        chunkZ, settings);
                Long key = Long.valueOf(skylandsChunkKey(chunkX, chunkZ));
                if (land) {
                    skylandsLandChunks.add(key);
                } else {
                    skylandsLandChunks.remove(key);
                }
            } else if (variation == WorldVariation.LIMITED_MAP && presetManager != null) {
                PresetOceanTransformer.transform(world, chunk, chunkX, chunkZ, presetManager);
            }
        } catch (RuntimeException e) {
            LOGGER.error("[TwilightWorldVariations] Failed to apply {} to chunk ({}, {}) in dimension {}; the chunk is returned in its partially transformed state",
                    variation, chunkX, chunkZ, world.provider.dimensionId, e);
        }
        if (settings.debugLogging && (chunksProvided % 64L) == 0L) {
            LOGGER.info("[TwilightWorldVariations] provideChunk dim={} chunk=({}, {}) variation={} totalProvided={}",
                    world.provider.dimensionId, chunkX, chunkZ, variation, chunksProvided);
        }
        chunksProvided++;
        return chunk;
    }

    @Override
    public Chunk loadChunk(int chunkX, int chunkZ) {
        // Must go through our own provideChunk so that the transformation is never bypassed.
        return provideChunk(chunkX, chunkZ);
    }

    @Override
    public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
        if (variation == WorldVariation.LIMITED_MAP && presetManager != null) {
            if (!presetManager.hasLandInChunk(chunkX, chunkZ)) {
                boolean pureOuter = presetManager.isPureOuterChunk(chunkX, chunkZ);
                boolean outerCentre = presetManager.isOuterWorld((chunkX << 4) + 8, (chunkZ << 4) + 8);
                if (pureOuter || outerCentre) {
                    // G3 outer world: beyond the ocean ring the genuine Twilight Forest generator
                    // populates again (biomes/structures come from the filtered outer lookups in
                    // PresetBiomeManager: no boss biomes and no boss structures).
                    delegate.populate(provider, chunkX, chunkZ);
                    populatedChunks++;
                    return;
                }
                // Pure ocean-ring chunks: skip TF structures and decoration entirely so nothing
                // spawns or generates out at sea. Coast chunks with even one land column still
                // populate normally.
                if (settings.debugLogging && (populatedChunks % 256L) == 0L) {
                    LOGGER.info("[TwilightWorldVariations] Skipping TF populate in ocean chunk ({}, {})", chunkX, chunkZ);
                }
                populatedChunks++;
                return;
            }
        }

        if (variation == WorldVariation.SKYLANDS && skylandsManager != null
                && !skylandsLandChunks.contains(Long.valueOf(skylandsChunkKey(chunkX, chunkZ)))) {
            // G17 SKYLANDS: completely void chunks (vanished cells or void gaps) are never
            // populated, so TF decorations and structures cannot spawn floating in the void.
            if (settings.debugLogging && (populatedChunks % 256L) == 0L) {
                LOGGER.info("[TwilightWorldVariations] Skipping TF populate in void SKYLANDS chunk ({}, {})",
                        chunkX, chunkZ);
            }
            populatedChunks++;
            return;
        }

        if (variation == WorldVariation.LIMITED_MAP && presetManager != null) {
            decorateLimitedMapChunk(provider, chunkX, chunkZ);
        } else {
            delegate.populate(provider, chunkX, chunkZ);
        }
        if (variation == WorldVariation.SKYLANDS && skylandsManager != null) {
            // G19: decorations, giant hollow trees and structure blocks are written during populate
            // (after the initial trim). Trim the populated chunk and its loaded neighbours again so
            // nothing hangs below an island or remains in the void.
            try {
                SkylandsTransformer.reapplyAround(world, delegate, skylandsManager, chunkX, chunkZ, settings);
            } catch (RuntimeException e) {
                LOGGER.error("[TwilightWorldVariations] SKYLANDS post-populate trim failed around chunk ({}, {})",
                        chunkX, chunkZ, e);
            }
            try {
                SkylandsTransformer.removeFloatingTreeParts(world, chunkX, chunkZ);
            } catch (RuntimeException e) {
                LOGGER.error("[TwilightWorldVariations] SKYLANDS floating tree cleanup failed around chunk ({}, {})",
                        chunkX, chunkZ, e);
            }
        }
        if (variation == WorldVariation.LIMITED_MAP && presetManager != null) {
            try {
                finishCoastAround(chunkX, chunkZ);
            } catch (RuntimeException e) {
                LOGGER.error("[TwilightWorldVariations] Failed to finish the coast around chunk ({}, {}) after populate",
                        chunkX, chunkZ, e);
            }
        }

        boolean treeJustGrew = false;
        if (variation == WorldVariation.LIMITED_MAP && settings.worldTreeEnabled && !worldTreeAttempted
                && chunkX == 0 && chunkZ == 0) {
            worldTreeAttempted = true;
            try {
                worldTreeGenerated = WorldTreeGenerator.generateNear(world, chunkX, chunkZ, settings);
                treeJustGrew = worldTreeGenerated;
            } catch (RuntimeException e) {
                worldTreeGenerated = false;
                LOGGER.error("[TwilightWorldVariations] World Tree generation failed at the centre of the LIMITED_MAP continent",
                        e);
            }
        }
        if (variation == WorldVariation.LIMITED_MAP && worldTreeGenerated) {
            try {
                WorldTreeClearing.clearAfterPopulate(world, chunkX, chunkZ, treeJustGrew);
            } catch (RuntimeException e) {
                LOGGER.error("[TwilightWorldVariations] World Tree clearing failed around chunk ({}, {})", chunkX, chunkZ, e);
            }
        }
        populatedChunks++;
    }

    /**
     * Runs TF's populate for one chunk with the biome lookup used for decoration redirected to the
     * chunk's own centre biome. TF reads {@code getBiomeGenForCoords(blockX + 16, blockZ + 16)}
     * there, which is the south-east corner of the chunk; on our 16x16-chunk preset cells that
     * corner often belongs to the next cell, so a Dark Forest or lake-cell chunk could be
     * decorated with ordinary forest trees (Twilight Oaks). The neighbouring chunk's stored biome
     * at that corner is temporarily replaced and restored afterwards, and the manager's direct
     * lookup is redirected as well for the path where the neighbour chunk is not loaded.
     */
    private void decorateLimitedMapChunk(IChunkProvider provider, int chunkX, int chunkZ) {
        presetManager.beginChunkDecoration(chunkX, chunkZ);
        Chunk nextChunk = null;
        byte savedBiome = 0;
        boolean patched = false;
        try {
            if (world instanceof net.minecraft.world.WorldServer) {
                net.minecraft.world.gen.ChunkProviderServer cps = ((net.minecraft.world.WorldServer) world).theChunkProviderServer;
                if (cps != null && cps.chunkExists(chunkX + 1, chunkZ + 1)) {
                    nextChunk = cps.provideChunk(chunkX + 1, chunkZ + 1);
                    if (nextChunk != null) {
                        byte[] biomeArray = nextChunk.getBiomeArray();
                        savedBiome = biomeArray[0];
                        byte wanted = (byte) presetManager.getDecorationBiome().biomeID;
                        if (savedBiome != wanted) {
                            biomeArray[0] = wanted;
                            patched = true;
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            LOGGER.warn("[TwilightWorldVariations] Could not prepare the decoration biome for chunk ({}, {}): {}",
                    chunkX, chunkZ, e.toString());
        }
        try {
            delegate.populate(provider, chunkX, chunkZ);
        } finally {
            if (patched && nextChunk != null) {
                nextChunk.getBiomeArray()[0] = savedBiome;
            }
            presetManager.endChunkDecoration();
        }
    }

    /**
     * Re-applies the coast rebuild to every already-loaded chunk around a populated chunk.
     * Twilight Forest decorations (trees, ponds and similar features) may legitimately write
     * blocks across chunk borders while a chunk populates. Those writes can land in a neighbour
     * that was already returned by {@link #provideChunk} and had its coast finished, putting a
     * tree above the ocean surface or carving a hole into the finished rim. Running the
     * idempotent rebuild over the small neighbourhood after each populate leaves all of those
     * columns clean; pure ocean neighbours are included because they are loaded as well.
     *
     * <p>Only ocean columns and the outermost shore strip are touched here. Inland water placed by
     * decoration (small random ponds) keeps its natural level and is not drained or flooded.</p>
     */
    private void finishCoastAround(int centreX, int centreZ) {
        if (!(world instanceof net.minecraft.world.WorldServer)) {
            return;
        }
        net.minecraft.world.gen.ChunkProviderServer cps = ((net.minecraft.world.WorldServer) world).theChunkProviderServer;
        if (cps == null) {
            return;
        }
        for (int dx = -COAST_CLEANUP_RADIUS_CHUNKS; dx <= COAST_CLEANUP_RADIUS_CHUNKS; dx++) {
            for (int dz = -COAST_CLEANUP_RADIUS_CHUNKS; dz <= COAST_CLEANUP_RADIUS_CHUNKS; dz++) {
                int cx = centreX + dx;
                int cz = centreZ + dz;
                if (!cps.chunkExists(cx, cz)) {
                    continue;
                }
                Object value = cps.loadedChunkHashMap.getValueByKey(net.minecraft.world.ChunkCoordIntPair.chunkXZ2Int(cx, cz));
                if (value instanceof Chunk) {
                    PresetOceanTransformer.finishCoast(world, (Chunk) value, cx, cz, presetManager);
                }
            }
        }
    }

    @Override
    public boolean chunkExists(int chunkX, int chunkZ) {
        return delegate.chunkExists(chunkX, chunkZ);
    }

    @Override
    public boolean saveChunks(boolean flag, IProgressUpdate update) {
        return delegate.saveChunks(flag, update);
    }

    @Override
    public boolean unloadQueuedChunks() {
        return delegate.unloadQueuedChunks();
    }

    @Override
    public boolean canSave() {
        return delegate.canSave();
    }

    @Override
    public String makeString() {
        return "TwilightWorldVariations[" + variation + "] -> " + delegate.makeString();
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
        return delegate.getPossibleCreatures(type, x, y, z);
    }

    @Override
    public ChunkPosition func_147416_a(World worldIn, String structureName, int x, int y, int z) {
        return delegate.func_147416_a(worldIn, structureName, x, y, z);
    }

    @Override
    public int getLoadedChunkCount() {
        return delegate.getLoadedChunkCount();
    }

    @Override
    public void recreateStructures(int chunkX, int chunkZ) {
        delegate.recreateStructures(chunkX, chunkZ);
    }

    @Override
    public void saveExtraData() {
        delegate.saveExtraData();
    }
}
