package danrp408.twilight_world_variations.world;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import twilightforest.TwilightForestMod;
import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * LIMITED_MAP arrival redirection.
 *
 * <p>Whenever a player arrives in the Twilight Forest dimension from any other dimension (the
 * Twilight Forest portal lit in the overworld, a portal used from the Nether / the End, a command
 * or another mod's portal), the player is moved to a dry, open spot on the central continent
 * around the World Tree instead of staying at whatever scaled portal coordinate the vanilla
 * teleporter chose. Other variations (NORMAL, SKYLANDS) are untouched.</p>
 */
public final class LimitedMapArrival {
    public static final LimitedMapArrival INSTANCE = new LimitedMapArrival();

    private LimitedMapArrival() {
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.toDim != TwilightForestMod.dimensionID) {
            return;
        }
        if (!(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) {
            return;
        }
        WorldServer target = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (target == null || !(target.provider.worldChunkMgr instanceof PresetBiomeManager)) {
            return;
        }
        int[] spot = findCentreArrival(target);
        if (spot == null) {
            TwilightWorldVariations.LOGGER.warn(
                    "[TwilightWorldVariations] LIMITED_MAP arrival: no landing spot found on the central continent for {}; keeping the portal position",
                    player.getCommandSenderName());
            return;
        }
        player.setPositionAndUpdate(spot[0] + 0.5D, spot[1], spot[2] + 0.5D);
        player.fallDistance = 0.0F;
        TwilightWorldVariations.LOGGER.info(
                "[TwilightWorldVariations] LIMITED_MAP arrival: {} from dimension {} -> central continent ({}, {}, {})",
                player.getCommandSenderName(), event.fromDim, spot[0], spot[1], spot[2]);
    }

    /** Sends the current World Tree centre to a logging-in player (for the client aurora renderer). */
    @SubscribeEvent
    public void onPlayerLoggedIn(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            danrp408.twilight_world_variations.network.TwvNetwork.sendCentre((EntityPlayerMP) event.player,
                    WorldTreeGenerator.getCentreX(), WorldTreeGenerator.getCentreZ());
        }
    }

    /**
     * Finds a dry, open standing spot on natural ground on the central continent, 36-120 blocks
     * from the World Tree centre (outside the trunk and its buttress roots), preferring the
     * closest ring that offers a spot. Returns {x, feetY, z} or null.
     */
    public static int[] findCentreArrival(WorldServer world) {
        int cx = WorldTreeGenerator.getCentreX();
        int cz = WorldTreeGenerator.getCentreZ();
        for (int r = 36; r <= 120; r += 3) {
            for (int i = 0; i < 24; i++) {
                double angle = (i + 0.37D) * (Math.PI * 2.0D / 24.0D) + r * 0.137D;
                int x = cx + (int) Math.round(Math.cos(angle) * r);
                int z = cz + (int) Math.round(Math.sin(angle) * r);
                int surface = surfaceGroundY(world, x, z);
                if (surface < 4) {
                    continue;
                }
                int[] spot = validateSpot(world, x, surface, z);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }

    /**
     * Highest opaque natural ground block of the column, or -1 when open water or no opaque
     * ground is found. Logs, leaves, plants and snow are skipped so that the ground below the
     * World Tree canopy is found; the caller then checks that the two blocks above it are clear.
     */
    private static int surfaceGroundY(WorldServer world, int x, int z) {
        for (int y = 250; y >= 1; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == null || block == Blocks.air) {
                continue;
            }
            Material material = block.getMaterial();
            if (material == Material.water || material == Material.lava) {
                return -1;
            }
            if (material == Material.leaves || material == Material.wood || material == Material.plants
                    || material == Material.vine || material == Material.snow) {
                continue;
            }
            if (block.isOpaqueCube()) {
                return y;
            }
        }
        return -1;
    }

    private static int[] validateSpot(WorldServer world, int x, int surfaceY, int z) {
        Block ground = world.getBlock(x, surfaceY, z);
        if (ground == null || !ground.isOpaqueCube()) {
            return null;
        }
        Material groundMaterial = ground.getMaterial();
        if (groundMaterial == Material.water || groundMaterial == Material.lava) {
            return null;
        }
        Block up1 = world.getBlock(x, surfaceY + 1, z);
        Block up2 = world.getBlock(x, surfaceY + 2, z);
        if (!passable(up1) || !passable(up2)) {
            return null;
        }
        // Never land inside the World Tree's own wood / leaves.
        if (up1 == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLog
                || up1 == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLeaves
                || up2 == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLog
                || up2 == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLeaves) {
            return null;
        }
        return new int[] { x, surfaceY + 1, z };
    }

    private static boolean passable(Block block) {
        if (block == Blocks.air) {
            return true;
        }
        Material material = block.getMaterial();
        return !material.blocksMovement() && material != Material.water && material != Material.lava;
    }
}
