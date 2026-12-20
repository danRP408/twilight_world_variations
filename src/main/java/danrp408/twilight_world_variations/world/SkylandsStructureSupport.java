package danrp408.twilight_world_variations.world;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import twilightforest.world.ChunkProviderTwilightForest;
import twilightforest.world.MapGenTFMajorFeature;
import twilightforest.world.TFGenRavine;

/**
 * G18 SKYLANDS support: disables TF's ravine (canyon) generator and gives consistent access to
 * all TF major-structure bounding boxes around a chunk.
 *
 * <p>Problems this solves:</p>
 * <ul>
 *   <li>TF's {@code ChunkProviderTwilightForest} calls a private final {@link TFGenRavine}
 *       ({@code ravineGenerator}) in {@code provideChunk}. G18 replaces that field on the
 *       SKYLANDS delegate with a no-op subclass, so ravines/canyons are never carved on
 *       SKYLANDS islands. The cave generator is left untouched.</li>
 *   <li>TF's public {@code getFullSBBNear} returns only the first structure box it finds and only
 *       within the requested range. Structure island geometry built from that per-chunk view was
 *       inconsistent between neighbouring chunks (main + subsidiary structures, big boxes
 *       registered only within MapGenBase's +/-8 chunk range), producing terrain cut faces
 *       aligned with chunk borders. G18 reads every {@link StructureStart} box from TF's
 *       {@code majorFeatureGenerator} structure map, and before the transform of a chunk it
 *       asks the major-feature generator to register starts for feature centres up to +/-24
 *       chunks around that chunk. Start creation here only computes bounding boxes and adds them
 *       to the structure map (TF passes a dummy block array, exactly as its own provideChunk
 *       does); block placement still happens later in TF's normal populate.</li>
 * </ul>
 */
final class SkylandsStructureSupport {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);
    private static final Block[] NO_BLOCKS = new Block[0];

    private SkylandsStructureSupport() {
    }

    /** No-op replacement for TFGenRavine: the whole ravine entry point does nothing. */
    public static final class NoopRavineGenerator extends TFGenRavine {
        @Override
        public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
            // G18 SKYLANDS: ravines/canyons disabled.
        }
    }

    private static Field findField(Class<?> start, String name) {
        Class<?> c = start;
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    private static Field findFieldByType(Class<?> start, Class<?> type) {
        Class<?> c = start;
        while (c != null && c != Object.class) {
            for (Field f : c.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && type.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        return f;
                    } catch (RuntimeException e) {
                        return null;
                    }
                }
            }
            c = c.getSuperclass();
        }
        return null;
    }

    /**
     * Installs the no-op ravine generator on a freshly wrapped TF chunk provider. Returns true
     * when the swap is verified by reading the field back.
     */
    static boolean installRavineDisabler(ChunkProviderTwilightForest delegate) {
        Field ravineField = findField(delegate.getClass(), "ravineGenerator");
        if (ravineField == null) {
            LOGGER.error("[TwilightWorldVariations] SKYLANDS: could not find TF ravineGenerator field; ravines stay enabled");
            return false;
        }
        NoopRavineGenerator noop = new NoopRavineGenerator();
        try {
            ravineField.set(delegate, noop);
        } catch (IllegalAccessException e) {
            try {
                Field modifiers = Field.class.getDeclaredField("modifiers");
                modifiers.setAccessible(true);
                modifiers.setInt(ravineField, ravineField.getModifiers() & ~Modifier.FINAL);
                ravineField.set(delegate, noop);
            } catch (Throwable t) {
                LOGGER.error("[TwilightWorldVariations] SKYLANDS: could not replace TF ravineGenerator: {}", t.toString());
                return false;
            }
        } catch (RuntimeException e) {
            LOGGER.error("[TwilightWorldVariations] SKYLANDS: could not replace TF ravineGenerator: {}", e.toString());
            return false;
        }
        try {
            Object now = ravineField.get(delegate);
            boolean ok = now instanceof NoopRavineGenerator;
            LOGGER.info("[TwilightWorldVariations] SKYLANDS: TF ravine (canyon) generation disabled={} (ravineGenerator={})", ok,
                    now == null ? "null" : now.getClass().getSimpleName());
            return ok;
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    private static MapGenTFMajorFeature majorGenerator(ChunkProviderTwilightForest delegate) {
        Field majorField = findField(delegate.getClass(), "majorFeatureGenerator");
        if (majorField == null) {
            return null;
        }
        try {
            Object major = majorField.get(delegate);
            return major instanceof MapGenTFMajorFeature ? (MapGenTFMajorFeature) major : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    /**
     * Registers TF major-feature structure starts for all feature centres up to +/-24 chunks
     * around the given chunk (TF's own provideChunk call only covers +/-8 chunks). Only start
     * bounding boxes are computed here; blocks are placed later by TF's normal populate.
     */
    static void ensureStarts(World world, ChunkProviderTwilightForest delegate, int chunkX, int chunkZ) {
        MapGenTFMajorFeature major = majorGenerator(delegate);
        if (major == null) {
            return;
        }
        final int[] offsets = { -16, 0, 16 };
        for (int ox : offsets) {
            for (int oz : offsets) {
                if (ox == 0 && oz == 0) {
                    continue; // already done by TF's provideChunk for +/-8 chunks
                }
                try {
                    major.func_151539_a(delegate, world, chunkX + ox, chunkZ + oz, NO_BLOCKS);
                } catch (RuntimeException e) {
                    LOGGER.warn("[TwilightWorldVariations] SKYLANDS: could not pre-register TF structure starts near chunk ({}, {}): {}",
                            chunkX + ox, chunkZ + oz, e.toString());
                }
            }
        }
    }

    /** All currently registered TF major-structure bounding boxes (every start, not only the first near a point). */
    static List<StructureBoundingBox> allStructureBoxes(ChunkProviderTwilightForest delegate) {
        List<StructureBoundingBox> boxes = new ArrayList<StructureBoundingBox>();
        MapGenTFMajorFeature major = majorGenerator(delegate);
        if (major == null) {
            return boxes;
        }
        Field structureMapField = findFieldByType(major.getClass(), Map.class);
        if (structureMapField == null) {
            return boxes;
        }
        try {
            Object map = structureMapField.get(major);
            if (!(map instanceof Map)) {
                return boxes;
            }
            for (Object value : ((Map<?, ?>) map).values()) {
                if (value instanceof StructureStart) {
                    StructureBoundingBox box = ((StructureStart) value).getBoundingBox();
                    if (box != null) {
                        boxes.add(box);
                    }
                }
            }
        } catch (IllegalAccessException e) {
            LOGGER.warn("[TwilightWorldVariations] SKYLANDS: could not read TF structure map: {}", e.toString());
        }
        return boxes;
    }

    /** G2: every registered TF major-feature StructureStart (for component lookup, e.g. the Final Castle boss gazebo). */
    static List<StructureStart> allStructureStarts(ChunkProviderTwilightForest delegate) {
        List<StructureStart> starts = new ArrayList<StructureStart>();
        MapGenTFMajorFeature major = majorGenerator(delegate);
        if (major == null) {
            return starts;
        }
        Field structureMapField = findFieldByType(major.getClass(), Map.class);
        if (structureMapField == null) {
            return starts;
        }
        try {
            Object map = structureMapField.get(major);
            if (map instanceof Map) {
                for (Object value : ((Map<?, ?>) map).values()) {
                    if (value instanceof StructureStart) {
                        starts.add((StructureStart) value);
                    }
                }
            }
        } catch (IllegalAccessException e) {
            LOGGER.warn("[TwilightWorldVariations] could not read TF structure starts: {}", e.toString());
        }
        return starts;
    }

    /** G19: TF hollow/giant tree generator's own structure map (MapGenTFHollowTree.structureMap). */
    static Map<?, ?> hollowTreeMap(ChunkProviderTwilightForest delegate) {
        Field hollowField = findField(delegate.getClass(), "hollowTreeGenerator");
        if (hollowField == null) {
            return null;
        }
        try {
            Object gen = hollowField.get(delegate);
            if (gen == null) {
                return null;
            }
            Field mapField = findFieldByType(gen.getClass(), Map.class);
            if (mapField == null) {
                return null;
            }
            Object map = mapField.get(gen);
            return map instanceof Map ? (Map<?, ?>) map : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }
}
