package danrp408.twilight_world_variations.world;

import java.util.Random;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.content.WorldTreeContent;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;
import twilightforest.TFFeature;
import twilightforest.block.TFBlocks;

/**
 * Generates the World Tree at the centre of the LIMITED_MAP continent.
 *
 * <p>This is a small, self-contained procedural builder in the spirit of the World Tree from
 * Twilight Forest's old {@code BigTrees} sources: a thick magic-log trunk, several rising branches
 * and a wide multi-coloured magic-leaf crown with a few glowstone lights. It does not copy
 * BigTrees code, so it is easy to iterate on visually later.</p>
 */
public final class WorldTreeGenerator {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    /** Highest block coordinate the generator may touch (leaves a few blocks below y=256). */
    private static final int MAX_BUILD_Y = 250;
    /** Trunk height above the natural ground: with the crown clouds this puts the tree top near Y=230. */
    private static final int TRUNK_HEIGHT = 166;
    private static final int BRANCH_COUNT = 10;

    /** Preferred World Tree centre (block coordinates at chunk (0,0) centre). */
    public static final int CENTRE_X = 8;
    public static final int CENTRE_Z = 8;
    /** Horizontal radius around the World Tree in which no other trees are generated. */
    public static final double CLEARING_RADIUS = 80.0;

    // G14 audit information for /twv entrance (written on the server thread when a tree is built).
    private static volatile int lastBaseY = 0;
    private static volatile int lastEntranceX = 0;
    private static volatile int lastEntranceY = 0;
    private static volatile int lastEntranceZ = 0;
    private static volatile int lastBranchAirX = 0;
    private static volatile int lastBranchAirY = 0;
    private static volatile int lastBranchAirZ = 0;
    private static volatile int lastStairsCount = 0;
    private static volatile int lastStairsMinY = 0;
    private static volatile int lastStairsMaxY = 0;
    private static volatile int lastFloraPlaced = 0;

    public static int getLastBaseY() { return lastBaseY; }
    public static int getLastEntranceX() { return lastEntranceX; }
    public static int getLastEntranceY() { return lastEntranceY; }
    public static int getLastEntranceZ() { return lastEntranceZ; }
    public static int getLastBranchAirX() { return lastBranchAirX; }
    public static int getLastBranchAirY() { return lastBranchAirY; }
    public static int getLastBranchAirZ() { return lastBranchAirZ; }
    public static int getLastStairsCount() { return lastStairsCount; }
    public static int getLastStairsMinY() { return lastStairsMinY; }
    public static int getLastStairsMaxY() { return lastStairsMaxY; }
    public static int getLastFloraPlaced() { return lastFloraPlaced; }

    /**
     * Actual centre of the generated World Tree (block coordinates). The generator may move to a
     * nearby natural site when the preferred centre (8, 8) is occupied by trees or water; clearing
     * guards, arrival search and the aurora renderer all use this active centre. It is reset to
     * the preferred centre on every world load and synced to clients through MessageTreeCentre.
     */
    private static volatile int activeCentreX = CENTRE_X;
    private static volatile int activeCentreZ = CENTRE_Z;

    public static int getCentreX() {
        return activeCentreX;
    }

    public static int getCentreZ() {
        return activeCentreZ;
    }

    public static void resetCentre() {
        activeCentreX = CENTRE_X;
        activeCentreZ = CENTRE_Z;
    }

    public static void setActiveCentre(int x, int z) {
        activeCentreX = x;
        activeCentreZ = z;
    }

    /** True when the column (block x, z) lies inside the open clearing around the World Tree. */
    public static boolean isInsideClearing(int x, int z) {
        double dx = x + 0.5 - activeCentreX;
        double dz = z + 0.5 - activeCentreZ;
        return dx * dx + dz * dz <= CLEARING_RADIUS * CLEARING_RADIUS;
    }

    private WorldTreeGenerator() {
    }

    /**
     * Finds a safe site near the requested chunk and builds the World Tree there.
     *
     * <p>The centre of the LIMITED_MAP preset is deliberately kept free of major structures, so
     * the preferred site is chunk (0, 0). If that area is unsuitable (for example because another
     * feature occupies it in a modified world), nearby chunk centres within two chunks are tried.
     * The generator never starts on top of a structure or in water: it requires natural soil and
     * open sky at the centre, and natural ground within the trunk pad.</p>
     */
    public static boolean generateNear(World world, int chunkX, int chunkZ, ModConfig.Settings settings) {
        final int maxRadiusChunks = 2;
        for (int radius = 0; radius <= maxRadiusChunks; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    int cx = chunkX + dx;
                    int cz = chunkZ + dz;
                    if (!isFreeOfMajorFeatures(world, cx, cz)) {
                        continue;
                    }
                    int centerX = (cx << 4) + 8;
                    int centerZ = (cz << 4) + 8;
                    int groundY = findGroundY(world, centerX, centerZ);
                    // No earthen mound any more: the tree stands on the natural terrain and its own
                    // thick trunk / buttress roots form the base.
                    if (!isNaturalSite(world, centerX, centerZ, groundY)) {
                        continue;
                    }
                    if (generate(world, centerX, centerZ, settings)) {
                        LOGGER.info("[TwilightWorldVariations] World Tree site selected: chunk ({}, {}) offset ({}, {}) from preferred centre",
                                cx, cz, dx, dz);
                        return true;
                    }
                }
            }
        }
        LOGGER.warn("[TwilightWorldVariations] World Tree skipped: no natural, structure-free site within {} chunks of ({}, {})",
                maxRadiusChunks, chunkX, chunkZ);
        return false;
    }

    /** Rejects candidate chunks whose crown footprint could touch a major Twilight Forest feature. */
    private static boolean isFreeOfMajorFeatures(World world, int chunkX, int chunkZ) {
        for (int ox = -3; ox <= 3; ox++) {
            for (int oz = -3; oz <= 3; oz++) {
                TFFeature feature = TFFeature.getNearestFeature(chunkX + ox, chunkZ + oz, world);
                if (feature != null && feature != TFFeature.nothing) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Natural site check: the centre must be soil (not a roof or a constructed floor), the block
     * directly above it must not be a liquid, and the top solid block of every column in the trunk
     * pad must be a natural surface material rather than planks, bricks or other construction.
     */
    private static boolean isNaturalSite(World world, int centerX, int centerZ, int groundY) {
        if (groundY < 4 || groundY > MAX_BUILD_Y - 30) {
            return false;
        }
        if (!isNaturalSoil(world.getBlock(centerX, groundY, centerZ))) {
            return false;
        }
        Block above = world.getBlock(centerX, groundY + 1, centerZ);
        if (above != Blocks.air && above.getMaterial() != Material.plants && above.getMaterial() != Material.vine) {
            return false;
        }
        int radius = 7;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                int y = findGroundY(world, x, z);
                if (y < 1 || !isNaturalSurface(world.getBlock(x, y, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isNaturalSoil(Block block) {
        return block == Blocks.grass || block == Blocks.dirt || block == Blocks.mycelium;
    }

    private static boolean isNaturalSurface(Block block) {
        if (block == null) {
            return false;
        }
        if (isNaturalSoil(block) || block == Blocks.sand || block == Blocks.gravel || block == Blocks.clay) {
            return true;
        }
        Material material = block.getMaterial();
        // Existing natural trees, plants, snow or exposed natural rock are acceptable; crafted
        // blocks (planks, bricks, wool, ...) are not.
        return material == Material.plants || material == Material.vine || material == Material.leaves
                || block == Blocks.log || block == Blocks.log2 || material == Material.snow
                || material == Material.craftedSnow;
    }

    /**
     * Builds the formal World Tree with the mod's own World Tree log and leaf blocks.
     *
     * <p>The layout follows the great-oak approach of BigTrees' {@code KWorldGenBigTree}
     * (MIT-licensed reference in {@code _ref/BigTrees}): first the leaf-node list is planned as
     * branch tips and crown clouds, then the leaf clouds are filled, then the tapered trunk and
     * finally the branch tubes that carry the leaf nodes. This implementation is written for the
     * Twilight World Tree: a root-flared giant trunk, thick buttress roots, nine curved main limbs
     * with two forked secondary limbs each, and a broad domed crown.</p>
     *
     * @return true only if the tree was actually generated
     */
    public static boolean generate(World world, int centerX, int centerZ, ModConfig.Settings settings) {
        int baseY = findGroundY(world, centerX, centerZ);
        if (baseY < 4) {
            LOGGER.warn("[TwilightWorldVariations] World Tree skipped: no solid ground at ({}, {})", centerX, centerZ);
            return false;
        }
        int trunkHeight = TRUNK_HEIGHT;
        int headroom = MAX_BUILD_Y - baseY - 40;
        if (trunkHeight > headroom) {
            trunkHeight = Math.max(24, headroom);
        }
        int topY = baseY + trunkHeight;
        long treeSeed = world.getSeed() * 341873128712L + 0x5EEDBEEFL;
        Random rand = new Random(treeSeed);

        Block log = WorldTreeContent.worldTreeLog;
        Block leaves = WorldTreeContent.worldTreeLeaves;
        Block fruit = WorldTreeContent.worldTreeFruit;
        Block hangingLeaves = WorldTreeContent.worldTreeHangingLeaves;

        // 1. No earthen mound or artificial pad: the trunk itself is the base and reaches three
        //    blocks into the natural ground so the flare is rooted in the terrain.

        // 2. Trunk: massive, root-flared at the bottom and tapering towards the crown.
        for (int y = baseY - 3; y <= topY; y++) {
            double f = y < baseY ? 0.0 : (double) (y - baseY) / (double) trunkHeight;
            double radius = 4.8 + 9.2 * Math.pow(1.0 - f, 0.9);
            int swayX = (int) Math.round(Math.sin((y - baseY) * 0.045) * 2.2 * f);
            int swayZ = (int) Math.round(Math.cos((y - baseY) * 0.041) * 2.2 * f);
            fillTrunkCylinder(world, centerX + swayX, y, centerZ + swayZ, radius, log);
        }

        // 3. Buttress roots: thick tapering tubes that leave the trunk just above the mound and
        //    creep outward over the grass.
        int rootCount = 14;
        final int rootSteps = 22;
        for (int i = 0; i < rootCount; i++) {
            double angle = i * (Math.PI * 2.0 / rootCount) + 0.17;
            double length = 26.0 + rand.nextInt(8);
            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);
            int rootMeta = Math.abs(dirX) > Math.abs(dirZ) ? 4 : 8;
            // G13: pre-sample the real terrain height along the whole root before placing blocks.
            int[] rxs = new int[rootSteps + 1];
            int[] rzs = new int[rootSteps + 1];
            int[] gys = new int[rootSteps + 1];
            for (int step = 0; step <= rootSteps; step++) {
                double t = step / (double) rootSteps;
                double dist = 8.0 + (length - 8.0) * t;
                rxs[step] = centerX + (int) Math.round(dirX * dist);
                rzs[step] = centerZ + (int) Math.round(dirZ * dist);
                gys[step] = findGroundY(world, rxs[step], rzs[step]);
            }
            for (int step = 0; step <= rootSteps; step++) {
                if (gys[step] < 4) {
                    continue;
                }
                double t = step / (double) rootSteps;
                // Roots follow the actual ground, arch out of the trunk base and then genuinely dive
                // into the earth: rise(t) crosses zero around t=0.6 and the last quarter of each root
                // is completely buried below the surface.
                double rise = 2.6 * Math.pow(1.0 - t, 1.3) - 4.8 * Math.pow(t, 3.0);
                int y = gys[step] + (int) Math.round(rise);
                fillRootSphere(world, rxs[step], y, rzs[step], 3.2 * (1.0 - t) + 0.6, log, rootMeta);
            }
        }

        // 4. Main limbs. Each limb is a tapered, slightly curved tube leaving the upper trunk and
        //    carrying two forked secondary limbs; every tip gets a leaf cloud.
        int branchCount = BRANCH_COUNT;
        double angleOffset = rand.nextDouble() * Math.PI * 2.0;
        double firstBranchAngle = 0.0D;
        int firstBranchStartY = baseY;
        for (int i = 0; i < branchCount; i++) {
            double fraction = 0.40 + 0.52 * ((double) i / (double) (branchCount - 1));
            int startY = baseY + (int) (fraction * trunkHeight);
            double angle = angleOffset + i * (Math.PI * 2.0 / branchCount) + (rand.nextDouble() - 0.5) * 0.35;
            // G12: longer main limbs with a shallower rise: the branches reach further sideways.
            double length = 36.0 + rand.nextInt(10) + (i % 2 == 0 ? 4 : 0);
            double rise = 6.0 + rand.nextDouble() * 5.0;
            if (i == 0) {
                firstBranchAngle = angle;
                firstBranchStartY = startY;
            }
            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);
            double startX = centerX + dirX * 2.0;
            double startZ = centerZ + dirZ * 2.0;
            int branchMeta = Math.abs(dirX) > Math.abs(dirZ) ? 4 : 8;
            double curve = (rand.nextDouble() - 0.5) * 0.9;

            for (int step = 0; step <= (int) length; step++) {
                double t = step / length;
                double a = angle + curve * t;
                double px = startX + Math.cos(a) * length * t;
                double pz = startZ + Math.sin(a) * length * t;
                double py = startY + rise * Math.pow(t, 1.3) + 2.0 * Math.sin(t * Math.PI) - 2.5 * t * t;
                double radius = 3.8 * (1.0 - t) + 0.9;
                fillLogSphere(world, (int) Math.round(px), (int) Math.round(py), (int) Math.round(pz), radius,
                        log, branchMeta);
            }

            double tipX = startX + Math.cos(angle + curve) * length;
            double tipZ = startZ + Math.sin(angle + curve) * length;
            double tipY = startY + rise - 2.5;
            addLeafCluster(world, (int) Math.round(tipX), (int) Math.round(tipY) + 5, (int) Math.round(tipZ),
                    10.5 + rand.nextDouble() * 2.5, rand, leaves);

            for (int fork = 0; fork < 2; fork++) {
                double ft = fork == 0 ? 0.45 : 0.68;
                double forkAngle = angle + (fork == 0 ? 0.75 : -0.9) + (rand.nextDouble() - 0.5) * 0.35;
                double fxA = angle + curve * ft;
                double fx = startX + Math.cos(fxA) * length * ft;
                double fz = startZ + Math.sin(fxA) * length * ft;
                double fy = startY + rise * Math.pow(ft, 1.3) + 2.0 * Math.sin(ft * Math.PI) - 2.5 * ft * ft;
                double flen = 13.0 + rand.nextInt(8) + (fork == 1 ? 3 : 0);
                double frise = 4.0 + rand.nextDouble() * 3.0;
                int forkMeta = Math.abs(Math.cos(forkAngle)) > Math.abs(Math.sin(forkAngle)) ? 4 : 8;
                for (int step = 0; step <= (int) flen; step++) {
                    double u = step / flen;
                    double px = fx + Math.cos(forkAngle) * flen * u;
                    double pz = fz + Math.sin(forkAngle) * flen * u;
                    double py = fy + frise * Math.pow(u, 1.2) + 1.2 * Math.sin(u * Math.PI);
                    fillLogSphere(world, (int) Math.round(px), (int) Math.round(py), (int) Math.round(pz),
                            2.3 * (1.0 - u) + 0.6, log, forkMeta);
                }
                double ftipX = fx + Math.cos(forkAngle) * flen;
                double ftipZ = fz + Math.sin(forkAngle) * flen;
                double ftipY = fy + frise;
                addLeafCluster(world, (int) Math.round(ftipX), (int) Math.round(ftipY) + 4, (int) Math.round(ftipZ),
                        7.5 + rand.nextDouble() * 2.0, rand, leaves);
            }
        }

        // 5. Crown: a large rounded dome over the trunk top plus a ring of outflowing leaf clouds
        //    and a few extra high clouds that close the dome.
        addLeafCluster(world, centerX, topY + 9, centerZ, 22.0, rand, leaves);
        for (int i = 0; i < 10; i++) {
            double angle = angleOffset + i * (Math.PI * 2.0 / 10.0) + rand.nextDouble() * 0.3;
            double distance = 14.0 + rand.nextDouble() * 10.0;
            int x = centerX + (int) Math.round(Math.cos(angle) * distance);
            int z = centerZ + (int) Math.round(Math.sin(angle) * distance);
            int y = topY + 2 + rand.nextInt(12);
            addLeafCluster(world, x, y, z, 9.0 + rand.nextDouble() * 4.0, rand, leaves);
        }
        for (int i = 0; i < 5; i++) {
            double angle = rand.nextDouble() * Math.PI * 2.0;
            double distance = 4.0 + rand.nextDouble() * 8.0;
            int x = centerX + (int) Math.round(Math.cos(angle) * distance);
            int z = centerZ + (int) Math.round(Math.sin(angle) * distance);
            addLeafCluster(world, x, topY + 18 + rand.nextInt(6), z, 10.0 + rand.nextDouble() * 3.0, rand, leaves);
        }

        // 6. Drooping curtains of cross-rendered hanging leaves below the canopy, each ending in a
        //    full-block glowing fruit (G13; was 1x1 log twigs before).
        int hangingTarget = 40;
        int hangingPlaced = 0;
        for (int attempt = 0; attempt < hangingTarget * 4 && hangingPlaced < hangingTarget; attempt++) {
            double theta = rand.nextDouble() * Math.PI * 2.0;
            double dist = 10.0 + rand.nextDouble() * 52.0;
            int hx = centerX + (int) Math.round(Math.cos(theta) * dist);
            int hz = centerZ + (int) Math.round(Math.sin(theta) * dist);
            if (addHangingLeafCurtain(world, baseY, hx, hz, topY, rand, hangingLeaves, fruit)) {
                hangingPlaced++;
            }
        }

        // 7. G14: entrance opening at the trunk base, spiral staircase inside the trunk up to the
        //    first main limb, and the ground flora (vanilla flowers + glowing magical plants).
        int stairsPlaced = carveStaircase(world, centerX, centerZ, baseY, firstBranchStartY, firstBranchAngle);
        int floraPlaced = placeFlora(world, centerX, centerZ, baseY, rand, settings);

        activeCentreX = centerX;
        activeCentreZ = centerZ;
        LOGGER.info("[TwilightWorldVariations] World Tree generated at ({}, {}, {}) baseY={} topY={} trunkHeight={} seed={} hangingFruits={} stairs={} flora={} blocks=worldTreeLog/worldTreeGlowLog/worldTreeLeaves/worldTreeFruit/worldTreeHangingLeaves/worldTreeStairs",
                centerX, baseY, centerZ, baseY, topY, trunkHeight, treeSeed, hangingPlaced, stairsPlaced, floraPlaced);
        danrp408.twilight_world_variations.network.TwvNetwork.notifyPlayers(world);
        return true;
    }

    /** The 24-cell, 4-connected square ring (max(|dx|,|dz|)=3) used by the spiral staircase. */
    private static final int[][] STAIR_RING = {
            { 3, -3 }, { 2, -3 }, { 1, -3 }, { 0, -3 }, { -1, -3 }, { -2, -3 }, { -3, -3 },
            { -3, -2 }, { -3, -1 }, { -3, 0 }, { -3, 1 }, { -3, 2 }, { -3, 3 },
            { -2, 3 }, { -1, 3 }, { 0, 3 }, { 1, 3 }, { 2, 3 }, { 3, 3 },
            { 3, 2 }, { 3, 1 }, { 3, 0 }, { 3, -1 }, { 3, -2 }
    };

    /**
     * G15: entrance at the north side, hollow trunk cavity around a central core, a spiral
     * staircase of World Tree stairs on the 24-cell square ring (every step orthogonally adjacent
     * to the previous one, exactly one block higher, each stair facing its next higher step)
     * from the cavity floor up to the height of the TOP surface of the first main limb, plus a
     * planks walkway from the top stair out through the trunk wall and across the top of that
     * first limb. Returns the number of stair blocks placed.
     */
    private static int carveStaircase(World world, int centerX, int centerZ, int baseY, int branchStartY,
            double branchAngle) {
        Block planks = WorldTreeContent.worldTreePlanks;
        Block stairs = WorldTreeContent.worldTreeStairs;
        double dirX = Math.cos(branchAngle);
        double dirZ = Math.sin(branchAngle);
        boolean alongX = Math.abs(dirX) > Math.abs(dirZ);

        // 0) G15: the staircase now climbs to the TOP of the first main limb. Sample the topmost log
        //    in columns s = 11..15 along the limb centre line (outside the trunk wall).
        int branchTopY = branchStartY + 4;
        for (int s = 11; s <= 15; s++) {
            int bx = centerX + (int) Math.round(dirX * s);
            int bz = centerZ + (int) Math.round(dirZ * s);
            int scanTop = Math.min(MAX_BUILD_Y, branchStartY + 40);
            for (int y = scanTop; y >= branchStartY - 2; y--) {
                Block b = world.getBlock(bx, y, bz);
                if (b == WorldTreeContent.worldTreeLog || b == WorldTreeContent.worldTreeGlowLog) {
                    if (y > branchTopY) {
                        branchTopY = y;
                    }
                    break;
                }
            }
        }
        int yTop = branchTopY; // walkway floor layer == top of the first limb; standing height yTop+1
        int yBottom = baseY + 1;
        int steps = yTop - yBottom + 1;
        int cavityTop = yTop + 3;

        // 1) hollow the trunk interior: keep the central core column (r <= 1.6) and the outer wall
        final double inner = 1.6D;
        final double outer = 5.0D;
        for (int y = baseY + 1; y <= cavityTop; y++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double r = Math.sqrt((double) (dx * dx + dz * dz));
                    if (r > inner && r <= outer) {
                        int x = centerX + dx;
                        int z = centerZ + dz;
                        Block b = world.getBlock(x, y, z);
                        if (b == WorldTreeContent.worldTreeLog || b == WorldTreeContent.worldTreeGlowLog) {
                            world.setBlockToAir(x, y, z);
                        }
                    }
                }
            }
        }

        // 2) G15 spiral staircase on the square ring: steps are orthogonally adjacent (no rounding,
        //    no diagonal jumps, no stacked duplicates) and rise exactly one block each.
        int ringLen = STAIR_RING.length;
        int s0 = 0;
        double best = -Double.MAX_VALUE;
        for (int i = 0; i < ringLen; i++) {
            double dot = STAIR_RING[i][0] * dirX + STAIR_RING[i][1] * dirZ;
            if (dot > best) {
                best = dot;
                s0 = i;
            }
        }
        int stairsPlaced = 0;
        for (int k = 0; k < steps; k++) {
            int idx = (s0 + k) % ringLen;
            int x = centerX + STAIR_RING[idx][0];
            int z = centerZ + STAIR_RING[idx][1];
            int y = yTop - k;
            int meta;
            if (k == 0) {
                meta = stairMeta(dirX, dirZ); // top step faces outward toward the walkway
            } else {
                int prevIdx = (s0 + k - 1) % ringLen;
                meta = stairMeta(STAIR_RING[prevIdx][0] - STAIR_RING[idx][0],
                        STAIR_RING[prevIdx][1] - STAIR_RING[idx][1]);
            }
            world.setBlock(x, y, z, stairs, meta, 2);
            stairsPlaced++;
        }

        // 3) level planks walkway from the top stair, through the trunk wall and across the top of
        //    the first main limb (s = 4..16 from the centre, 3 blocks wide, headroom 3).
        for (int s = 4; s <= 16; s++) {
            int tx = centerX + (int) Math.round(dirX * s);
            int tz = centerZ + (int) Math.round(dirZ * s);
            for (int side = -1; side <= 1; side++) {
                int wx = tx + (alongX ? 0 : side);
                int wz = tz + (alongX ? side : 0);
                Block here = world.getBlock(wx, yTop, wz);
                Block below = world.getBlock(wx, yTop - 1, wz);
                if (here != stairs && below != stairs) {
                    world.setBlock(wx, yTop, wz, planks, 0, 2); // walkway floor at limb-top height
                }
                for (int h = 1; h <= 3; h++) {
                    int fy = yTop + h;
                    Block cur = world.getBlock(wx, fy, wz);
                    if (cur == WorldTreeContent.worldTreeLog || cur == WorldTreeContent.worldTreeGlowLog) {
                        world.setBlockToAir(wx, fy, wz);
                    }
                }
            }
        }

        // 4) entrance opening on the north (-Z) side of the trunk just above the ground:
        //    3 wide (x -1..+1), 4 high, corridor from z = centerZ-16 to centerZ-5
        for (int dz = -16; dz <= -5; dz++) {
            int wz = centerZ + dz;
            for (int dx = -1; dx <= 1; dx++) {
                int wx = centerX + dx;
                for (int h = 1; h <= 4; h++) {
                    int wy = baseY + h;
                    Block cur = world.getBlock(wx, wy, wz);
                    if (cur == WorldTreeContent.worldTreeLog || cur == WorldTreeContent.worldTreeGlowLog) {
                        world.setBlockToAir(wx, wy, wz);
                    }
                }
                if (dz >= -15) {
                    Block floorHere = world.getBlock(wx, baseY, wz);
                    if (floorHere == WorldTreeContent.worldTreeLog || floorHere == WorldTreeContent.worldTreeGlowLog
                            || floorHere == Blocks.grass || floorHere == Blocks.dirt) {
                        world.setBlock(wx, baseY, wz, planks, 0, 2);
                    }
                }
            }
        }

        // 5) audit information
        lastBaseY = baseY;
        lastEntranceX = centerX;
        lastEntranceY = baseY + 1;
        lastEntranceZ = centerZ - 11;
        lastBranchAirX = centerX + (int) Math.round(dirX * 11.0D);
        lastBranchAirY = yTop + 1;
        lastBranchAirZ = centerZ + (int) Math.round(dirZ * 11.0D);
        lastStairsCount = stairsPlaced;
        lastStairsMinY = yBottom;
        lastStairsMaxY = yTop;
        LOGGER.info("[TwilightWorldVariations] World Tree staircase: entrance=({}, {}, {}) cavityRadius={}..{} stairs={} yRange=[{}..{}] stairRing=perimeter24 firstBranchAngle={} firstBranchStartY={} branchTopY={} walkwayY={}",
                centerX, baseY + 1, centerZ - 11, inner, outer, stairsPlaced, yBottom, yTop, branchAngle,
                branchStartY, branchTopY, yTop);
        return stairsPlaced;
    }

    /** 1.7.10 BlockStairs facing metadata: 0 = east (ascends +X), 1 = west, 2 = south (+Z), 3 = north. */
    private static int stairMeta(double dx, double dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0.0D ? 0 : 1;
        }
        return dz >= 0.0D ? 2 : 3;
    }

    /**
     * G14 ground flora: scatters vanilla flowers and the mod's glowing magical plants on free
     * natural soil columns around the World Tree (radius 8..70). The mix is driven entirely by the
     * {@code worldTreeFlora} configuration weights; {@code enabled=false}, all weights zero or
     * plantsPerTree=0 disable it. Returns the number of plants placed.
     */
    private static int placeFlora(World world, int centerX, int centerZ, int baseY, Random rand,
            ModConfig.Settings settings) {
        int weightVanilla = settings.floraVanillaFlowerWeight;
        int weightStar = settings.floraStarBloomWeight;
        int weightGrass = settings.floraGlowGrassWeight;
        int weightLily = settings.floraMoonLilyWeight;
        int total = weightVanilla + weightStar + weightGrass + weightLily;
        if (!settings.worldTreeFloraEnabled || total <= 0 || settings.floraPlantsPerTree <= 0) {
            lastFloraPlaced = 0;
            return 0;
        }
        Block star = WorldTreeContent.starBloom;
        Block grass = WorldTreeContent.glowGrass;
        Block lily = WorldTreeContent.moonLily;
        int target = settings.floraPlantsPerTree;
        int placed = 0;
        int attempts = 0;
        int vanillaPlaced = 0;
        int starPlaced = 0;
        int grassPlaced = 0;
        int lilyPlaced = 0;
        int[] redMetas = { 0, 1, 2, 3, 4, 5, 6, 7, 8 };
        while (placed < target && attempts < target * 8) {
            attempts++;
            double angle = rand.nextDouble() * Math.PI * 2.0D;
            double dist = 8.0D + rand.nextDouble() * 62.0D;
            int x = centerX + (int) Math.round(Math.cos(angle) * dist);
            int z = centerZ + (int) Math.round(Math.sin(angle) * dist);
            int gy = findGroundY(world, x, z);
            if (gy < 4 || gy > MAX_BUILD_Y - 4) {
                continue;
            }
            Block ground = world.getBlock(x, gy, z);
            if (ground != Blocks.grass && ground != Blocks.dirt && ground != Blocks.mycelium) {
                continue;
            }
            if (world.getBlock(x, gy + 1, z) != Blocks.air) {
                continue;
            }
            int pick = rand.nextInt(total);
            if (pick < weightVanilla) {
                if (rand.nextInt(3) == 0) {
                    world.setBlock(x, gy + 1, z, Blocks.yellow_flower, 0, 2);
                } else {
                    world.setBlock(x, gy + 1, z, Blocks.red_flower, redMetas[rand.nextInt(redMetas.length)], 2);
                }
                vanillaPlaced++;
                placed++;
            } else if (pick < weightVanilla + weightStar) {
                world.setBlock(x, gy + 1, z, star, 0, 2);
                starPlaced++;
                placed++;
            } else if (pick < weightVanilla + weightStar + weightGrass) {
                world.setBlock(x, gy + 1, z, grass, 0, 2);
                grassPlaced++;
                placed++;
            } else if (world.getBlock(x, gy + 2, z) == Blocks.air) {
                world.setBlock(x, gy + 1, z, lily, 0, 2);
                world.setBlock(x, gy + 2, z, lily, 1, 2);
                lilyPlaced++;
                placed++;
            }
        }
        lastFloraPlaced = placed;
        LOGGER.info("[TwilightWorldVariations] World Tree flora: placed={} attempts={} vanilla={} starBloom={} glowGrass={} moonLily={} (weights {}/{}/{}/{}, target {})",
                placed, attempts, vanillaPlaced, starPlaced, grassPlaced, lilyPlaced, weightVanilla, weightStar,
                weightGrass, weightLily, target);
        return placed;
    }

    private static int findGroundY(World world, int x, int z) {
        for (int y = MAX_BUILD_Y; y >= 1; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == null || block == Blocks.air) {
                continue;
            }
            Material material = block.getMaterial();
            if (material == Material.leaves || material == Material.wood || material == Material.plants
                    || material == Material.vine || material == Material.water || material == Material.lava) {
                continue;
            }
            if (block.isOpaqueCube()) {
                return y;
            }
        }
        return -1;
    }

    /** Draws a vertical log cylinder with a gently irregular bark outline. */
    private static void fillTrunkCylinder(World world, int centerX, int y, int centerZ, double radius, Block log) {
        if (y < 1 || y > MAX_BUILD_Y) {
            return;
        }
        int r = (int) Math.ceil(radius * 1.2) + 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double distSq = dx * dx + dz * dz;
                double angle = Math.atan2(dz, dx);
                double wobble = 1.0 + 0.12 * Math.sin(angle * 3.0 + y * 0.21) + 0.07 * Math.sin(angle * 5.0 - y * 0.17);
                double limit = radius * wobble;
                if (distSq <= limit * limit) {
                    int wx = centerX + dx;
                    int wz = centerZ + dz;
                    Block current = world.getBlock(wx, y, wz);
                    if (current != Blocks.bedrock) {
                        Block placed = (log == WorldTreeContent.worldTreeLog && isGlowSpot(wx, y, wz))
                                ? WorldTreeContent.worldTreeGlowLog : log;
                        world.setBlock(wx, y, wz, placed, 0, 2);
                    }
                }
            }
        }
    }

    private static void fillLogSphere(World world, int centerX, int centerY, int centerZ, double radius, Block log,
            int meta) {
        int r = (int) Math.ceil(radius);
        double rSq = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) {
                        continue;
                    }
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int z = centerZ + dz;
                    if (y < 1 || y > MAX_BUILD_Y) {
                        continue;
                    }
                    Block current = world.getBlock(x, y, z);
                    Material material = current.getMaterial();
                    boolean replaceable = current == Blocks.air || material == Material.leaves || material == Material.wood
                            || material == Material.plants || material == Material.vine || material == Material.water;
                    if (replaceable) {
                        Block placed = (log == WorldTreeContent.worldTreeLog && isGlowSpot(x, y, z))
                                ? WorldTreeContent.worldTreeGlowLog : log;
                        world.setBlock(x, y, z, placed, meta, 2);
                    }
                }
            }
        }
    }

    /**
     * Drops one curtain of cross-rendered World Tree hanging leaves from the underside of the
     * canopy in column (x, z) and hangs a full-block glowing fruit below its tip. Returns true when
     * placed.
     */
    private static boolean addHangingLeafCurtain(World world, int baseY, int x, int z, int topY, Random rand,
            Block hangingLeaves, Block fruit) {
        int foundY = -1;
        for (int y = baseY + 20; y <= topY + 34 && y <= MAX_BUILD_Y; y++) {
            Block b = world.getBlock(x, y, z);
            if (b == WorldTreeContent.worldTreeLeaves || b == WorldTreeContent.worldTreeLog
                    || b == WorldTreeContent.worldTreeGlowLog) {
                foundY = y;
                break;
            }
        }
        if (foundY < 0) {
            return false;
        }
        int startY = foundY - 1;
        int maxLen = 6 + rand.nextInt(13); // 6..18 hanging leaf blocks
        int placed = 0;
        for (int i = 0; i < maxLen; i++) {
            int y = startY - i;
            if (y <= baseY + 8) {
                break;
            }
            Block cur = world.getBlock(x, y, z);
            Material m = cur.getMaterial();
            if (!(cur == Blocks.air || cur == WorldTreeContent.worldTreeHangingLeaves || m == Material.vine
                    || m == Material.plants)) {
                break;
            }
            world.setBlock(x, y, z, hangingLeaves, 0, 2);
            placed++;
        }
        if (placed < 4) {
            for (int i = 0; i < placed; i++) {
                world.setBlockToAir(x, startY - i, z);
            }
            return false;
        }
        int fruitY = startY - placed;
        Block below = world.getBlock(x, fruitY, z);
        Material bm = below.getMaterial();
        if (!(below == Blocks.air || bm == Material.vine || bm == Material.plants)) {
            for (int i = 0; i < placed; i++) {
                world.setBlockToAir(x, startY - i, z);
            }
            return false;
        }
        world.setBlock(x, fruitY, z, fruit, 0, 2);
        return true;
    }

    /**
     * Deterministic pseudo-random "glowing spot" selector for log blocks (G13): clusters on a
     * 2x2x2 block grid, about 2.3% of the clusters become glowing World Tree logs embedded
     * randomly in the trunk and the branches (the selected clusters are 2x2x2 glowing spots).
     */
    private static boolean isGlowSpot(int x, int y, int z) {
        long h = ((long) (x >> 1) * 0x9E3779B97F4A7C15L) ^ ((long) (y >> 1) * 0xC2B2AE3D27D4EB4FL)
                ^ ((long) (z >> 1) * 0x165667B19E3779F9L);
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= (h >>> 33);
        return (h & 0xFFFFL) < 0x0600L;
    }

    /** Draws a root tube through air or natural terrain; only unbreakable blocks survive. */
    private static void fillRootSphere(World world, int centerX, int centerY, int centerZ, double radius, Block log,
            int meta) {
        int r = (int) Math.ceil(radius);
        double rSq = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) {
                        continue;
                    }
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int z = centerZ + dz;
                    if (y < 1 || y > MAX_BUILD_Y) {
                        continue;
                    }
                    if (world.getBlock(x, y, z) != Blocks.bedrock) {
                        world.setBlock(x, y, z, log, meta, 2);
                    }
                }
            }
        }
    }

    /** Adds a rounded leaf blob; edges are made ragged and a few glowstone lights are mixed in. */
    private static void addLeafCluster(World world, int centerX, int centerY, int centerZ, double radius, Random rand,
            Block leaves) {
        int r = (int) Math.ceil(radius);
        double verticalRadius = radius * 0.72;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -(int) Math.ceil(verticalRadius); dy <= (int) Math.ceil(verticalRadius); dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double nx = dx / radius;
                    double ny = dy / verticalRadius;
                    double nz = dz / radius;
                    double normSq = nx * nx + ny * ny + nz * nz;
                    if (normSq > 1.0) {
                        continue;
                    }
                    if (normSq > 0.55 && rand.nextInt(100) < 30) {
                        continue; // ragged outer shell
                    }
                    if (normSq < 0.45 && rand.nextInt(100) < 6) {
                        continue; // a few gaps inside for a natural canopy
                    }
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int z = centerZ + dz;
                    if (y < 1 || y > MAX_BUILD_Y) {
                        continue;
                    }
                    Block current = world.getBlock(x, y, z);
                    Material material = current.getMaterial();
                    if (!(current == Blocks.air || material == Material.leaves || material == Material.plants
                            || material == Material.vine)) {
                        continue;
                    }
                    if (rand.nextInt(220) == 0) {
                        world.setBlock(x, y, z, WorldTreeContent.worldTreeFruit, 0, 2);
                    } else {
                        world.setBlock(x, y, z, leaves, 0, 2);
                    }
                }
            }
        }
    }

    private static int leafMeta(Random rand) {
        int roll = rand.nextInt(100);
        if (roll < 70) {
            return 0; // META_TIME: green
        }
        if (roll < 84) {
            return 1; // META_TRANS
        }
        if (roll < 93) {
            return 2; // META_MINE
        }
        return 3; // META_SORT
    }
}
