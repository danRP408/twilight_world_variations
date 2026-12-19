package danrp408.twilight_world_variations.world;

/**
 * Small deterministic value-noise helper used by the LIMITED_MAP coastline and biome warping.
 *
 * <p>It is stateless and depends only on the world seed, so client and server (or a regenerated
 * chunk) always agree on whether a column is land. Values are in [-1, 1].</p>
 */
final class CoastNoise {
    private CoastNoise() {
    }

    /** Fractal noise with wavelengths of roughly 128, 37 and 11 blocks. Result in [-1, 1]. */
    static double fbm(long seed, int blockX, int blockZ) {
        double value = 0.55 * noise(seed ^ 0x0A17C0DE1L, blockX, blockZ, 128);
        value += 0.30 * noise(seed ^ 0x0B27C0DE2L, blockX, blockZ, 37);
        value += 0.15 * noise(seed ^ 0x0C37C0DE3L, blockX, blockZ, 11);
        return value;
    }

    /** Smooth value noise with the given feature size in blocks. Result in [-1, 1]. */
    static double noise(long seed, int blockX, int blockZ, int cellSize) {
        double gx = (double) blockX / (double) cellSize;
        double gz = (double) blockZ / (double) cellSize;
        int x0 = (int) Math.floor(gx);
        int z0 = (int) Math.floor(gz);
        double tx = fade(gx - x0);
        double tz = fade(gz - z0);
        double n00 = lattice(seed, x0, z0);
        double n10 = lattice(seed, x0 + 1, z0);
        double n01 = lattice(seed, x0, z0 + 1);
        double n11 = lattice(seed, x0 + 1, z0 + 1);
        double a = n00 + (n10 - n00) * tx;
        double b = n01 + (n11 - n01) * tx;
        return a + (b - a) * tz;
    }

    private static double fade(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lattice(long seed, int x, int z) {
        long h = seed;
        h ^= (long) x * 0x9E3779B97F4A7C15L;
        h ^= (long) z * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }
}
