package danrp408.twilight_world_variations.world;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import twilightforest.TwilightForestMod;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Optional "spawn in the Twilight Forest" behaviour (config
 * {@code general.spawnInTwilightForest}, default false).
 *
 * <p>GTNH Twilight Forest 1.7.10 has no option that sends the player to the
 * Twilight Forest at spawn: its config only controls the dimension IDs,
 * portals, seed, uncrafting, biome IDs and feature toggles. This mod adds the
 * option itself. A newly spawned player is moved once (tracked in Forge's
 * persisted player NBT, so relogging does not send them back again) to a safe
 * dry ground spot in the Twilight Forest. When a player respawns without a
 * bed in either the Overworld or the Twilight Forest, the same option makes
 * their respawn land in the Twilight Forest as well.</p>
 */
public final class TwilightSpawnHandler {
    public static final TwilightSpawnHandler INSTANCE = new TwilightSpawnHandler();

    private static final String PERSISTED_BIRTH_TAG = "twvSpawnedInTwilightForest";
    private final Set<EntityPlayerMP> pending = Collections.newSetFromMap(new IdentityHashMap<EntityPlayerMP, Boolean>());

    private TwilightSpawnHandler() {
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!ModConfig.spawnInTwilightForest || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (hasBirthTag(player)) {
            return;
        }
        if (player.worldObj != null && player.worldObj.provider instanceof WorldProviderTwilightForest) {
            markBirthTag(player);
            return;
        }
        pending.add(player);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!ModConfig.spawnInTwilightForest || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.worldObj == null || player.worldObj.provider instanceof WorldProviderTwilightForest) {
            return;
        }
        // Respect a real bed either in the Twilight Forest or in the Overworld;
        // only bed-less respawns are redirected to the configured spawn dimension.
        if (player.getBedLocation(TwilightForestMod.dimensionID) != null || player.getBedLocation(0) != null) {
            return;
        }
        pending.add(player);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending.isEmpty()) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) {
            pending.clear();
            return;
        }
        Iterator<EntityPlayerMP> iterator = pending.iterator();
        while (iterator.hasNext()) {
            EntityPlayerMP player = iterator.next();
            iterator.remove();
            if (player == null || !server.getConfigurationManager().playerEntityList.contains(player)) {
                continue;
            }
            teleportToTwilight(server, player);
        }
    }

    private static boolean hasBirthTag(EntityPlayerMP player) {
        NBTTagCompound data = player.getEntityData();
        if (data == null || !data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) {
            return false;
        }
        return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getBoolean(PERSISTED_BIRTH_TAG);
    }

    private static void markBirthTag(EntityPlayerMP player) {
        NBTTagCompound data = player.getEntityData();
        if (data == null) {
            return;
        }
        NBTTagCompound persisted;
        if (data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) {
            persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        } else {
            persisted = new NBTTagCompound();
            data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
        persisted.setBoolean(PERSISTED_BIRTH_TAG, true);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static boolean teleportToTwilight(MinecraftServer server, EntityPlayerMP player) {
        if (player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }
        if (player.worldObj.provider instanceof WorldProviderTwilightForest) {
            markBirthTag(player);
            return true;
        }
        WorldServer target = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (target == null) {
            TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] spawnInTwilightForest: Twilight Forest dimension {} is not loaded; {} stays in the current dimension",
                    TwilightForestMod.dimensionID, player.getCommandSenderName());
            return false;
        }
        try {
            int startX = MathHelper.floor_double(player.posX);
            int startZ = MathHelper.floor_double(player.posZ);
            int[] spot = findLandingSpot(target, startX, startZ);
            if (spot == null) {
                TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] spawnInTwilightForest: no safe dry landing spot found near ({}, {}) for {}",
                        startX, startZ, player.getCommandSenderName());
                return false;
            }
            TwilightSpawnTeleporter teleporter = new TwilightSpawnTeleporter(target, spot[0], spot[1], spot[2]);
            server.getConfigurationManager().transferPlayerToDimension(
                    player, TwilightForestMod.dimensionID, teleporter);
            markBirthTag(player);
            TwilightWorldVariations.LOGGER.info("[TwilightWorldVariations] spawnInTwilightForest: sent {} to Twilight Forest at ({}, {}, {})",
                    player.getCommandSenderName(), spot[0], spot[1], spot[2]);
            return true;
        } catch (Throwable t) {
            TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] spawnInTwilightForest: could not teleport {} to Twilight Forest: {}",
                    player.getCommandSenderName(), t.toString());
            return false;
        }
    }

    /**
     * Finds a safe dry ground spot near the requested block coordinates.
     * Trees/leaves are ignored while scanning down for the ground; the two
     * blocks above the ground must be air/replaceable.
     */
    private static int[] findLandingSpot(WorldServer world, int startX, int startZ) {
        int[] radii = { 0, 8, 16, 32, 48, 64, 96, 128, 160, 192 };
        for (int r : radii) {
            int points = r == 0 ? 1 : 16;
            for (int p = 0; p < points; p++) {
                double angle = (Math.PI * 2.0D * p) / points;
                int x = startX + (int) Math.round(Math.cos(angle) * r);
                int z = startZ + (int) Math.round(Math.sin(angle) * r);
                int y = findGroundY(world, x, z);
                if (y > 0) {
                    return new int[] { x, y, z };
                }
            }
        }
        return null;
    }

    private static int findGroundY(WorldServer world, int x, int z) {
        int maxY = Math.min(world.getHeight() - 1, 250);
        for (int y = maxY; y > 2; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.grass || block == Blocks.dirt || block == Blocks.stone
                    || block == Blocks.sand || block == Blocks.gravel || block == Blocks.clay
                    || block == Blocks.mycelium) {
                Block feet = world.getBlock(x, y + 1, z);
                Block head = world.getBlock(x, y + 2, z);
                if (isFreeSpot(feet) && isFreeSpot(head)) {
                    return y + 1;
                }
            }
        }
        return -1;
    }

    private static boolean isFreeSpot(Block block) {
        return block == Blocks.air || block == Blocks.tallgrass || block == Blocks.deadbush
                || block == Blocks.yellow_flower || block == Blocks.red_flower
                || block == Blocks.double_plant;
    }

    /** Teleporter that places the player directly on the chosen dry spot instead of building a portal. */
    private static final class TwilightSpawnTeleporter extends Teleporter {
        private final WorldServer target;
        private final int spotX;
        private final int spotY;
        private final int spotZ;

        TwilightSpawnTeleporter(WorldServer target, int spotX, int spotY, int spotZ) {
            super(target);
            this.target = target;
            this.spotX = spotX;
            this.spotY = spotY;
            this.spotZ = spotZ;
        }

        @Override
        public void placeInPortal(Entity entity, double x, double y, double z, float facing) {
            entity.setLocationAndAngles(this.spotX + 0.5D, this.spotY, this.spotZ + 0.5D, facing, 0.0F);
            entity.motionX = 0.0D;
            entity.motionY = 0.0D;
            entity.motionZ = 0.0D;
        }
    }
}
