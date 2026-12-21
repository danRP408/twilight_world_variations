package danrp408.twilight_world_variations.content;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraftforge.common.BiomeDictionary;
import cpw.mods.fml.common.registry.GameRegistry;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.item.ItemMoonDial;
import danrp408.twilight_world_variations.world.TFBiomeSpookyForest;
import twilightforest.world.TFWorldChunkManager;
import twilightforest.world.layer.GenLayerTFBiomes1Point7;

/**
 * G2 Spooky Forest / Moon Dial registration and TF random-forest biome layer
 * injection.
 */
public final class SpookyForestContent {
    public static TFBiomeSpookyForest biome;
    public static Item moonDial;

    private SpookyForestContent() {
    }

    public static void register() {
        if (biome == null) {
            int id = findFreeBiomeId();
            if (id < 0) {
                throw new IllegalStateException("No free biome id for Spooky Forest");
            }
            biome = new TFBiomeSpookyForest(id);
            biome.setColor(0x7700FF).setBiomeName("Spooky Forest");
            try {
                BiomeDictionary.registerBiomeType(biome, BiomeDictionary.Type.FOREST);
            } catch (Throwable t) {
                TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] Could not register Spooky Forest biome dictionary types: {}", t.toString());
            }
            TwilightWorldVariations.LOGGER.info("[TwilightWorldVariations] Registered Spooky Forest biome id {} ({})", id, biome.biomeName);
        }
        if (moonDial == null) {
            moonDial = new ItemMoonDial();
            GameRegistry.registerItem(moonDial, "moonDial");
            TwilightWorldVariations.LOGGER.info("[TwilightWorldVariations] Registered Moon Dial item");
        }
    }

    private static int findFreeBiomeId() {
        BiomeGenBase[] array = BiomeGenBase.getBiomeGenArray();
        for (int id = Math.min(250, array.length - 1); id >= 120; id--) {
            if (array[id] == null) {
                return id;
            }
        }
        return -1;
    }

    /**
     * Appends Spooky Forest to every TF random-forest biome layer in the given
     * manager. In high-version TF Spooky Forest is one of the five rare
     * random-forest biomes (same tier as lake/dense mushroom/enchanted/
     * clearing).
     */
    public static void injectBiomeInto(TFWorldChunkManager manager) {
        if (manager == null || biome == null) {
            return;
        }
        try {
            Set<GenLayer> visited = Collections.newSetFromMap(new IdentityHashMap<GenLayer, Boolean>());
            GenLayer unzoomed = getLayerField(manager, "unzoomedBiomes");
            GenLayer zoomed = getLayerField(manager, "zoomedBiomes");
            int[] stats = new int[3];
            traverseLayers(unzoomed, visited, stats);
            traverseLayers(zoomed, visited, stats);
            TwilightWorldVariations.LOGGER.info("[TwilightWorldVariations] Spooky Forest layer injection on {}: unzoomed={} zoomed={} layersVisited={} biomeLayersFound={} appended={}",
                    manager.getClass().getName(), unzoomed == null ? "null" : unzoomed.getClass().getSimpleName(),
                    zoomed == null ? "null" : zoomed.getClass().getSimpleName(), stats[0], stats[1], stats[2]);
        } catch (Throwable t) {
            TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] Could not inject Spooky Forest into TF biome layers: {}", t.toString());
        }
    }

    private static GenLayer getLayerField(TFWorldChunkManager manager, String name) throws Exception {
        // Name lookup first (MCP name), then fall back to type-based lookup so
        // the injection survives differing SRG/srg field names in production.
        try {
            Field f = TFWorldChunkManager.class.getDeclaredField(name);
            f.setAccessible(true);
            return (GenLayer) f.get(manager);
        } catch (NoSuchFieldException ignored) {
            for (Field f : TFWorldChunkManager.class.getDeclaredFields()) {
                if (GenLayer.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object value = f.get(manager);
                    if (value instanceof GenLayer && f.getName().equals(name)) {
                        return (GenLayer) value;
                    }
                }
            }
            return null;
        }
    }

    private static void traverseLayers(GenLayer start, Set<GenLayer> visited, int[] stats) {
        GenLayer layer = start;
        while (layer != null && visited.add(layer)) {
            stats[0]++;
            if (layer instanceof GenLayerTFBiomes1Point7) {
                stats[1]++;
                if (addRareBiome((GenLayerTFBiomes1Point7) layer)) {
                    stats[2]++;
                }
            }
            try {
                GenLayer parent = null;
                Class<?> cls = layer.getClass();
                while (cls != null && parent == null) {
                    for (Field f : cls.getDeclaredFields()) {
                        if (GenLayer.class.isAssignableFrom(f.getType())
                                && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                            f.setAccessible(true);
                            Object value = f.get(layer);
                            if (value instanceof GenLayer) {
                                parent = (GenLayer) value;
                                break;
                            }
                        }
                    }
                    cls = cls.getSuperclass();
                }
                layer = parent;
            } catch (Throwable t) {
                return;
            }
        }
    }

    private static boolean addRareBiome(GenLayerTFBiomes1Point7 layer) {
        try {
            Field field = null;
            for (Field f : GenLayerTFBiomes1Point7.class.getDeclaredFields()) {
                if (f.getType() == BiomeGenBase[].class && f.getName().equals("rareBiomes")) {
                    field = f;
                    break;
                }
            }
            if (field == null) {
                for (Field f : GenLayerTFBiomes1Point7.class.getDeclaredFields()) {
                    if (f.getType() == BiomeGenBase[].class) {
                        f.setAccessible(true);
                        BiomeGenBase[] candidate = (BiomeGenBase[]) f.get(layer);
                        for (BiomeGenBase b : candidate) {
                            if (b == twilightforest.biomes.TFBiomeBase.clearing) {
                                field = f;
                                break;
                            }
                        }
                        if (field != null) {
                            break;
                        }
                    }
                }
            }
            if (field == null) {
                return false;
            }
            field.setAccessible(true);
            BiomeGenBase[] current = (BiomeGenBase[]) field.get(layer);
            if (current == null) {
                return false;
            }
            for (BiomeGenBase existing : current) {
                if (existing == biome) {
                    return false;
                }
            }
            BiomeGenBase[] updated = Arrays.copyOf(current, current.length + 1);
            updated[current.length] = biome;
            field.set(layer, updated);
            return true;
        } catch (Throwable t) {
            TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] Could not extend GenLayerTFBiomes1Point7.rareBiomes: {}", t.toString());
            return false;
        }
    }
}
