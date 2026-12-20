package danrp408.twilight_world_variations.world;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.entity.EntityFinalBoss;
import danrp408.twilight_world_variations.tileentity.TileEntityFinalBossSpawner;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import twilightforest.TwilightForestMod;
import twilightforest.block.TFBlocks;
import twilightforest.world.ChunkProviderTwilightForest;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Places the "Final Boss Spawner": Twilight Forest's boss spawner block
 * ({@code TFBlocks.bossSpawner}, shown as {@code tile.TFBossSpawner:9}) one block above the
 * "Final Boss Here" sign inside the purple force-field gazebo on top of the Final Castle, with
 * a {@link TileEntityFinalBossSpawner} attached to it.
 *
 * <p>The gazebo is TF's own structure component {@code ComponentTFFinalCastleBossGazebo}: a
 * 21x21x12 force-field chamber (metadata 10 % 5 == 0 -> purple) built on the Final Castle keep,
 * containing a standing sign at the centre. As with TF's other boss spawners (Naga, Lich, Hydra,
 * Snow Queen, ...), the spawner itself is passive: its tile entity ticks and only when a player
 * comes near (9 blocks, not more than 4 blocks below) on a non-Peaceful difficulty does it spawn
 * the boss and remove itself.</p>
 *
 * <p>Placement is one-time per world (flag in {@link FinalBossWorldData}); the tick handler is
 * throttled to about once every 32 ticks, only runs while a player is in the Twilight Forest
 * dimension and never force-loads chunks. {@code /twv boss gen} can force-generate the
 * LIMITED_MAP Final Castle area for testing.</p>
 */
public final class FinalBossPlaceholder {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);
    public static final FinalBossPlaceholder INSTANCE = new FinalBossPlaceholder();
    private static final String GAZEBO_SIMPLE_NAME = "ComponentTFFinalCastleBossGazebo";

    private int tickCounter = 0;

    private FinalBossPlaceholder() {
    }

    /** Outcome / evidence of one ensureFinalBoss attempt. */
    public static final class Result {
        public boolean gazeboFound;
        public StructureBoundingBox gazeboBox;
        public boolean signFound;
        public int signX;
        public int signY;
        public int signZ;
        public int spawnerX;
        public int spawnerY;
        public int spawnerZ;
        public boolean placedNow;
        public boolean alreadyPlaced;
        public boolean tileEntityOk;
        public String spawnerBlock = "none";
        public String tileEntityClass = "none";
        public EntityFinalBoss bossEntity;
        public boolean bossEntityFound;
        public boolean bossEntityInsideGazebo;
        public String reason = "ok";
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ModConfig.finalBossEnabled) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.worldServers == null) {
            return;
        }
        WorldServer tf;
        try {
            tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        } catch (RuntimeException e) {
            return;
        }
        if (tf == null) {
            return;
        }
        tickCounter++;
        if (tickCounter < 32) {
            return;
        }
        tickCounter = 0;
        boolean playerInTwilight = false;
        if (server.getConfigurationManager() != null) {
            for (Object o : server.getConfigurationManager().playerEntityList) {
                if (o instanceof EntityPlayerMP && ((EntityPlayerMP) o).dimension == TwilightForestMod.dimensionID) {
                    playerInTwilight = true;
                    break;
                }
            }
        }
        if (!playerInTwilight) {
            return;
        }
        try {
            Result result = ensureFinalBoss(tf);
            if (result.placedNow) {
                LOGGER.info("[TwilightWorldVariations] Final Boss Spawner placed at ({}, {}, {}) above the sign ({}, {}, {}) inside gazebo {} (block={}, tileEntity={}); it will spawn Final Boss when a player approaches",
                        result.spawnerX, result.spawnerY, result.spawnerZ, result.signX, result.signY, result.signZ,
                        boxString(result.gazeboBox), result.spawnerBlock, result.tileEntityClass);
            }
        } catch (RuntimeException e) {
            LOGGER.error("[TwilightWorldVariations] Final Boss Spawner tick failed", e);
        }
    }

    private static ChunkProviderTwilightForest delegateOf(World world) {
        if (world == null || world.isRemote || !(world.provider instanceof WorldProviderTwilightForest)) {
            return null;
        }
        return ((WorldProviderTwilightForest) world.provider).getChunkProvider();
    }

    /** Finds the TF Final Castle Boss Gazebo component bounding box among registered structure starts. */
    private static StructureBoundingBox findGazeboBox(ChunkProviderTwilightForest delegate) {
        List<StructureStart> starts = SkylandsStructureSupport.allStructureStarts(delegate);
        for (StructureStart start : starts) {
            if (start == null) {
                continue;
            }
            List<?> components = start.getComponents();
            if (components == null) {
                continue;
            }
            for (Object o : components) {
                if (!(o instanceof StructureComponent)) {
                    continue;
                }
                String simple = o.getClass().getSimpleName();
                if (GAZEBO_SIMPLE_NAME.equals(simple)) {
                    StructureBoundingBox box = ((StructureComponent) o).getBoundingBox();
                    if (box != null) {
                        return box;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Locates the standing sign inside the gazebo (placed by ComponentTFFinalCastleBossGazebo at
     * local (10, 0, 10)). Only already-loaded chunks are searched. Returns {x, y, z} or null.
     */
    private static int[] findSignPosition(World world, StructureBoundingBox g) {
        int centerX = (g.minX + g.maxX) / 2;
        int centerZ = (g.minZ + g.maxZ) / 2;
        int bestX = 0;
        int bestY = 0;
        int bestZ = 0;
        double bestScore = Double.MAX_VALUE;
        boolean found = false;
        int minY = Math.max(0, g.minY);
        int maxY = Math.min(g.maxY, 255);
        for (int x = g.minX; x <= g.maxX; x++) {
            for (int z = g.minZ; z <= g.maxZ; z++) {
                if (!world.blockExists(x, minY, z)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    Block b = world.getBlock(x, y, z);
                    if (b == Blocks.standing_sign || b == Blocks.wall_sign) {
                        double score = (x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ);
                        if (score < bestScore) {
                            bestScore = score;
                            bestX = x;
                            bestY = y;
                            bestZ = z;
                            found = true;
                        }
                        break;
                    }
                }
            }
        }
        return found ? new int[] { bestX, bestY, bestZ } : null;
    }

    /** First loaded Final Boss entity in the world, or null. */
    public static EntityFinalBoss findBoss(World world) {
        if (world == null || world.loadedEntityList == null) {
            return null;
        }
        for (Object o : world.loadedEntityList) {
            if (o instanceof EntityFinalBoss) {
                return (EntityFinalBoss) o;
            }
        }
        return null;
    }

    private static boolean inside(StructureBoundingBox box, Entity entity) {
        return inside(box, (int) Math.floor(entity.posX), (int) Math.floor(entity.posY),
                (int) Math.floor(entity.posZ));
    }

    private static boolean inside(StructureBoundingBox box, int x, int y, int z) {
        return x >= box.minX && x <= box.maxX && y >= box.minY && y <= box.maxY && z >= box.minZ
                && z <= box.maxZ;
    }

    private static void inspectSpawner(Result r, World world) {
        r.spawnerBlock = "none";
        r.tileEntityClass = "none";
        r.tileEntityOk = false;
        if (world.blockExists(r.spawnerX, r.spawnerY, r.spawnerZ)) {
            Block block = world.getBlock(r.spawnerX, r.spawnerY, r.spawnerZ);
            int meta = world.getBlockMetadata(r.spawnerX, r.spawnerY, r.spawnerZ);
            if (block != null) {
                r.spawnerBlock = block.getUnlocalizedName() + ":" + meta;
            }
            TileEntity te = world.getTileEntity(r.spawnerX, r.spawnerY, r.spawnerZ);
            if (te != null) {
                r.tileEntityClass = te.getClass().getSimpleName();
                r.tileEntityOk = te instanceof TileEntityFinalBossSpawner;
            }
        }
    }

    /**
     * Ensures the Final Boss Spawner is placed above the gazebo sign when enabled. Does not
     * spawn the boss itself - the tile entity does that when a player approaches. Never
     * force-loads chunks.
     */
    public static Result ensureFinalBoss(World world) {
        Result r = new Result();
        r.bossEntity = findBoss(world);
        r.bossEntityFound = r.bossEntity != null;
        if (!ModConfig.finalBossEnabled) {
            r.reason = "disabled";
            return r;
        }
        ChunkProviderTwilightForest delegate = delegateOf(world);
        if (delegate == null) {
            r.reason = "not-twilight-dimension";
            return r;
        }
        FinalBossWorldData data = FinalBossWorldData.get(world);
        StructureBoundingBox gazebo = findGazeboBox(delegate);
        if (gazebo == null) {
            r.reason = "final-castle-gazebo-not-generated-yet";
            return r;
        }
        r.gazeboFound = true;
        r.gazeboBox = gazebo;
        int[] sign = findSignPosition(world, gazebo);
        if (sign != null) {
            r.signFound = true;
            r.signX = sign[0];
            r.signY = sign[1];
            r.signZ = sign[2];
            r.spawnerX = sign[0];
            r.spawnerY = sign[1] + 1;
            r.spawnerZ = sign[2];
        }
        if (data.spawnerPlaced) {
            r.alreadyPlaced = true;
            if (r.signFound) {
                inspectSpawner(r, world);
            }
            if (r.bossEntity != null) {
                r.bossEntityInsideGazebo = inside(gazebo, r.bossEntity);
            }
            r.reason = "already-placed";
            return r;
        }
        if (sign == null) {
            r.reason = "gazebo-not-loaded-or-sign-not-found";
            return r;
        }
        int sx = sign[0];
        int sy = sign[1] + 1;
        int sz = sign[2];
        r.spawnerX = sx;
        r.spawnerY = sy;
        r.spawnerZ = sz;
        if (sy > 254 || !inside(gazebo, sx, sy, sz)) {
            r.reason = "spawner-position-outside-gazebo";
            return r;
        }
        if (!world.blockExists(sx, sy, sz)) {
            r.reason = "gazebo-not-loaded";
            return r;
        }
        Block existing = world.getBlock(sx, sy, sz);
        if (existing != Blocks.air && !(existing == TFBlocks.bossSpawner
                && world.getBlockMetadata(sx, sy, sz) == TileEntityFinalBossSpawner.SPAWNER_META)) {
            r.reason = "spawner-position-occupied";
            return r;
        }
        if (existing == Blocks.air) {
            if (!world.setBlock(sx, sy, sz, TFBlocks.bossSpawner, TileEntityFinalBossSpawner.SPAWNER_META, 2)) {
                r.reason = "setBlock-failed";
                return r;
            }
            world.setTileEntity(sx, sy, sz, new TileEntityFinalBossSpawner());
            data.spawnerPlaced = true;
            data.markDirty();
            r.placedNow = true;
            r.reason = "placed";
        } else {
            // an orphaned spawner block from an interrupted run: adopt it and make sure a tile exists
            if (world.getTileEntity(sx, sy, sz) == null) {
                world.setTileEntity(sx, sy, sz, new TileEntityFinalBossSpawner());
            }
            data.spawnerPlaced = true;
            data.markDirty();
            r.reason = "adopted-existing-spawner";
        }
        inspectSpawner(r, world);
        r.bossEntity = findBoss(world);
        r.bossEntityFound = r.bossEntity != null;
        if (r.bossEntity != null) {
            r.bossEntityInsideGazebo = inside(gazebo, r.bossEntity);
        }
        return r;
    }

    public static String boxString(StructureBoundingBox box) {
        if (box == null) {
            return "none";
        }
        return String.format(java.util.Locale.ROOT, "x[%d..%d] y[%d..%d] z[%d..%d]", box.minX, box.maxX,
                box.minY, box.maxY, box.minZ, box.maxZ);
    }
}
