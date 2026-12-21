package danrp408.twilight_world_variations.command;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.config.WorldVariation;
import danrp408.twilight_world_variations.world.PresetBiomeManager;
import danrp408.twilight_world_variations.world.PresetOceanTransformer;
import danrp408.twilight_world_variations.world.SkylandsBiomeManager;
import danrp408.twilight_world_variations.world.VariationChunkProvider;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import twilightforest.TFFeature;
import twilightforest.TwilightForestMod;
import twilightforest.block.TFBlocks;
import twilightforest.biomes.TFBiomeBase;
import danrp408.twilight_world_variations.content.SpookyForestContent;
import danrp408.twilight_world_variations.world.GraveyardLootTable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;

/**
 * Diagnostic commands:
 * <ul>
 * <li>{@code /twv info} prints the effective configuration and the installed provider for the sender's world.</li>
 * <li>{@code /twv probe <chunkX> <chunkZ> [radius]} loads the Twilight Forest dimension, forces the given square
 * of chunks to generate and populate, and reports block statistics of the centre chunk. It exists so that
 * generation variants can be checked deterministically from a dedicated server console without a client.</li>
 * </ul>
 * Every chat line is also written to the log.
 */
public class CommandTwilightVariations extends CommandBase {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    @Override
    public String getCommandName() {
        return "twv";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return StatCollector.translateToLocal("commands.twv.usage");
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List getCommandAliases() {
        return Arrays.asList("twilightvariations");
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args == null || args.length == 0) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        if ("info".equalsIgnoreCase(args[0]) && args.length == 1) {
            info(sender);
            return;
        }
        if ("probe".equalsIgnoreCase(args[0])) {
            probe(sender, args);
            return;
        }
        if ("spooky".equalsIgnoreCase(args[0])) {
            spooky(sender, args);
            return;
        }
        if ("rising".equalsIgnoreCase(args[0])) {
            rising(sender);
            return;
        }
        if ("coast".equalsIgnoreCase(args[0])) {
            coast(sender, args);
            return;
        }
        if ("outerring".equalsIgnoreCase(args[0]) && args.length == 1) {
            outerring(sender);
            return;
        }
        if ("courtyard".equalsIgnoreCase(args[0]) && args.length == 1) {
            courtyard(sender);
            return;
        }
        if ("lake".equalsIgnoreCase(args[0]) && args.length == 1) {
            lake(sender);
            return;
        }
        if ("water".equalsIgnoreCase(args[0])) {
            water(sender, args);
            return;
        }
        if ("oak".equalsIgnoreCase(args[0])) {
            oak(sender, args);
            return;
        }
        if ("strip".equalsIgnoreCase(args[0])) {
            strip(sender, args);
            return;
        }
        if ("recipe".equalsIgnoreCase(args[0])) {
            recipe(sender);
            return;
        }
        if ("arrive".equalsIgnoreCase(args[0])) {
            arrive(sender);
            return;
        }
        if ("clearing".equalsIgnoreCase(args[0])) {
            clearing(sender);
            return;
        }
        if ("entrance".equalsIgnoreCase(args[0])) {
            entrance(sender);
            return;
        }
        if ("mapaudit".equalsIgnoreCase(args[0])) {
            mapaudit(sender);
            return;
        }
        if ("skylands".equalsIgnoreCase(args[0])) {
            skylands(sender, args);
            return;
        }
        if ("boss".equalsIgnoreCase(args[0])) {
            boss(sender, args);
            return;
        }
        if ("skyfloat".equalsIgnoreCase(args[0])) {
            skyfloat(sender, args);
            return;
        }
        if ("floatall".equalsIgnoreCase(args[0])) {
            floatall(sender, args);
            return;
        }
        if ("nagastun".equalsIgnoreCase(args[0])) {
            nagastun(sender, args);
            return;
        }
        throw new WrongUsageException(getCommandUsage(sender));
    }

    private void info(ICommandSender sender) {
        World world = sender.getEntityWorld();
        String dimId = "?";
        String dimName = "?";
        String active = t("commands.twv.info.active.none");
        boolean treeAttempted = false;
        boolean treeGenerated = false;
        boolean hasWrapper = false;
        boolean limitedMapActive = false;

        if (world != null) {
            dimId = String.valueOf(world.provider.dimensionId);
            dimName = world.provider.getDimensionName();
            if (world instanceof WorldServer) {
                IChunkProvider current = ((WorldServer) world).theChunkProviderServer.currentChunkProvider;
                if (current instanceof VariationChunkProvider) {
                    VariationChunkProvider wrapper = (VariationChunkProvider) current;
                    hasWrapper = true;
                    active = t("commands.twv.info.active.wrapped", wrapper.getVariation().name());
                    treeAttempted = wrapper.isWorldTreeAttempted();
                    treeGenerated = wrapper.isWorldTreeGenerated();
                    limitedMapActive = wrapper.getVariation() == danrp408.twilight_world_variations.config.WorldVariation.LIMITED_MAP;
                } else if (current != null && current.getClass().getName().contains("twilightforest")) {
                    active = t("commands.twv.info.active.normal");
                } else {
                    active = current == null ? "null" : current.getClass().getName();
                }
            }
        }

        say(sender, t("commands.twv.info.header", TwilightWorldVariations.VERSION));
        say(sender, t("commands.twv.info.dimension", dimId, dimName));
        say(sender, t("commands.twv.info.configured", ModConfig.variation.name()));
        say(sender, t("commands.twv.info.active", active));
        say(sender, t("commands.twv.info.worldtree", ModConfig.worldTreeEnabled, treeAttempted, treeGenerated,
                hasWrapper && limitedMapActive));
        int half = ModConfig.limitedMapSizeChunks / 2;
        say(sender, t("commands.twv.info.limitedmap", ModConfig.limitedMapSizeChunks, half));
        say(sender, t("commands.twv.info.skylands", ModConfig.skylandsCellChunks, ModConfig.skylandsChancePercent,
                ModConfig.skylandsRadiusMin, ModConfig.skylandsRadiusMax, ModConfig.skylandsIslandDepth));
        say(sender, t("commands.twv.info.debug", ModConfig.debugLogging));
    }

    private VariationChunkProvider limitedMapWrapper(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv] Twilight Forest dimension is not available");
            return null;
        }
        IChunkProvider current = tf.theChunkProviderServer.currentChunkProvider;
        if (!(current instanceof VariationChunkProvider)) {
            say(sender, "[twv] active provider is not a variation wrapper");
            return null;
        }
        VariationChunkProvider wrapper = (VariationChunkProvider) current;
        if (wrapper.getVariation() != WorldVariation.LIMITED_MAP || wrapper.getPresetManager() == null) {
            say(sender, "[twv] this diagnostic needs worldVariation=LIMITED_MAP");
            return null;
        }
        return wrapper;
    }

    /**
     * G3 acceptance for the optional outer ocean ring: reports the continent/ring/outer zones,
     * verifies that the ring is an ocean column and the outer world is normal (non-ocean, boss-free
     * biome) terrain, and scans a 65x65-chunk area of the outer world for features/biomes. All
     * features found through the generation lookup path must belong to the boss-free whitelist and
     * no boss-bearing biome may be returned.
     */
    private void outerring(ICommandSender sender) {
        VariationChunkProvider wrapper = limitedMapWrapper(sender);
        if (wrapper == null) {
            return;
        }
        PresetBiomeManager manager = wrapper.getPresetManager();
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        int thickness = manager.getOuterRingThickness();
        boolean enabled = manager.isOuterRingEnabled();
        int z = 8;
        if (!enabled) {
            say(sender, String.format(Locale.ROOT,
                    "[twv outerring] enabled=false thickness=%d note=limited-map-ocean-everywhere manager=%s",
                    thickness, manager.getClass().getSimpleName()));
            return;
        }
        int ringX = -1;
        int outerX = -1;
        int coastX = -1;
        for (int x = 640; x <= 6000; x += 2) {
            double margin = manager.coastInlandMargin(x, z);
            if (coastX < 0 && margin < 0.0D) {
                coastX = x;
            }
            if (ringX < 0 && margin < -(thickness * 0.5D)) {
                ringX = x;
            }
            if (margin <= -(thickness + 640.0D)) {
                outerX = x;
                break;
            }
        }
        if (ringX < 0 || outerX < 0) {
            say(sender, String.format(Locale.ROOT,
                    "[twv outerring] enabled=true thickness=%d result=error reason=sample-not-found coastX=%d ringX=%d outerX=%d",
                    thickness, coastX, ringX, outerX));
            return;
        }
        int ringCx = ringX >> 4;
        int outerCx = outerX >> 4;
        Chunk ringChunk = tf.getChunkFromChunkCoords(ringCx, z >> 4);
        Chunk outerChunk = tf.getChunkFromChunkCoords(outerCx, z >> 4);
        int ringTopY = -1;
        Block ringTop = null;
        for (int y = 255; y >= 0; y--) {
            Block b = ringChunk.getBlock(ringX & 15, y, z & 15);
            if (b != null && b != Blocks.air) {
                ringTopY = y;
                ringTop = b;
                break;
            }
        }
        int outerTopY = -1;
        Block outerTop = null;
        for (int y = 255; y >= 0; y--) {
            Block b = outerChunk.getBlock(outerX & 15, y, z & 15);
            if (b != null && b != Blocks.air) {
                outerTopY = y;
                outerTop = b;
                break;
            }
        }
        int outerChunkLandColumns = 0;
        int outerChunkWaterColumns = 0;
        int outerChunkMinTop = 256;
        int outerChunkMaxTop = -1;
        int outerChunkNonAir = 0;
        int outerChunkWaterBlocks = 0;
        int outerChunkMinY = 256;
        int outerChunkMaxY = -1;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                boolean topFound = false;
                for (int y = 255; y >= 0; y--) {
                    Block b = outerChunk.getBlock(lx, y, lz);
                    if (b == null || b == Blocks.air) {
                        continue;
                    }
                    outerChunkNonAir++;
                    if (b.getMaterial() == Material.water) {
                        outerChunkWaterBlocks++;
                    }
                    if (y < outerChunkMinY) {
                        outerChunkMinY = y;
                    }
                    if (y > outerChunkMaxY) {
                        outerChunkMaxY = y;
                    }
                    if (topFound) {
                        continue;
                    }
                    topFound = true;
                    if (b.getMaterial() == Material.water) {
                        outerChunkWaterColumns++;
                    } else {
                        outerChunkLandColumns++;
                    }
                    if (y < outerChunkMinTop) {
                        outerChunkMinTop = y;
                    }
                    if (y > outerChunkMaxTop) {
                        outerChunkMaxTop = y;
                    }
                }
            }
        }
        // Biome scan in the outer world around the outer sample (17x17 samples, 16-block spacing).
        Map<String, Integer> outerBiomeCounts = new java.util.LinkedHashMap<String, Integer>();
        int bossBiomes = 0;
        int oceanBiomes = 0;
        int outerSamples = 0;
        for (int dx = -128; dx <= 128; dx += 16) {
            for (int dz = -128; dz <= 128; dz += 16) {
                int bx = outerX + dx;
                int bz = z + dz;
                outerSamples++;
                BiomeGenBase biome = manager.getBiomeAtBlock(bx, bz);
                if (PresetBiomeManager.isBossBiome(biome)) {
                    bossBiomes++;
                }
                if (biome == BiomeGenBase.ocean) {
                    oceanBiomes++;
                }
                String name = biome == null ? "null" : biome.biomeName;
                Integer prev = outerBiomeCounts.get(name);
                outerBiomeCounts.put(name, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
            }
        }
        // Feature scan through the generation lookup path (TFFeature.getFeatureDirectlyAt uses the
        // world's PresetBiomeManager). 65x65 chunks around the outer sample: entirely outside ring.
        Map<String, Integer> outerFeatureCounts = new java.util.LinkedHashMap<String, Integer>();
        int outerFeatureTotal = 0;
        int bossFeatures = 0;
        int chunksScanned = 0;
        for (int dcx = -32; dcx <= 32; dcx++) {
            for (int dcz = -32; dcz <= 32; dcz++) {
                int cx = outerCx + dcx;
                int cz = (z >> 4) + dcz;
                chunksScanned++;
                TFFeature f = TFFeature.getFeatureDirectlyAt(cx, cz, tf);
                if (f != null && f != TFFeature.nothing) {
                    outerFeatureTotal++;
                    if (PresetBiomeManager.isAllowedOuterFeature(f)) {
                        String name = f.name == null ? "?" : f.name;
                        Integer prev = outerFeatureCounts.get(name);
                        outerFeatureCounts.put(name, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
                    } else {
                        bossFeatures++;
                    }
                }
            }
        }
        int pureOuterChunks = 0;
        int ringOnlyChunks = 0;
        for (int dcx = -1; dcx <= 1; dcx++) {
            for (int dcz = -1; dcz <= 1; dcz++) {
                int cx = ringCx + dcx;
                int cz = (z >> 4) + dcz;
                if (manager.isPureOuterChunk(cx, cz)) {
                    pureOuterChunks++;
                } else if (!manager.hasLandInChunk(cx, cz)) {
                    ringOnlyChunks++;
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv outerring] enabled=true thickness=%d manager=%s coastX=%d ringSample=(%d,%d) ringMargin=%.1f ringInRing=%s ringOuter=%s ringBiome=%s ringTopBlock=%s ringTopY=%d outerSample=(%d,%d) outerMargin=%.1f outerWorld=%s outerBiome=%s outerTopBlock=%s outerTopY=%d outerChunkPureOuter=%s outerChunkHasOuter=%s outerChunkLandColumns=%d outerChunkWaterColumns=%d outerChunkTopRange=[%d..%d] outerChunkNonAir=%d outerChunkWaterBlocks=%d outerChunkYRange=[%d..%d] outerSamples=%d bossBiomes=%d oceanBiomes=%d outerBiomes=%s chunksScanned=%d outerFeatureTotal=%d bossFeatures=%d outerFeatures=%s ringPureOuterChunks=%d ringOnlyChunks=%d",
                thickness, manager.getClass().getSimpleName(), coastX, ringX, z,
                Double.valueOf(manager.coastInlandMargin(ringX, z)), Boolean.valueOf(manager.isInOuterOceanRing(ringX, z)),
                Boolean.valueOf(manager.isOuterWorld(ringX, z)), manager.getBiomeAtBlock(ringX, z).biomeName,
                ringTop == null ? "null" : ringTop.getUnlocalizedName(), ringTopY, outerX, z,
                Double.valueOf(manager.coastInlandMargin(outerX, z)), Boolean.valueOf(manager.isOuterWorld(outerX, z)),
                manager.getBiomeAtBlock(outerX, z).biomeName,
                outerTop == null ? "null" : outerTop.getUnlocalizedName(), outerTopY,
                Boolean.valueOf(manager.isPureOuterChunk(outerCx, z >> 4)),
                Boolean.valueOf(manager.hasOuterWorldColumn(outerCx, z >> 4)), outerChunkLandColumns,
                outerChunkWaterColumns, outerChunkMinTop, outerChunkMaxTop, outerChunkNonAir,
                outerChunkWaterBlocks, outerChunkMinY, outerChunkMaxY, outerSamples, bossBiomes,
                oceanBiomes, outerBiomeCounts.toString(), chunksScanned, outerFeatureTotal, bossFeatures,
                outerFeatureCounts.toString(), pureOuterChunks, ringOnlyChunks));
    }

    /**
     * Acceptance for the Naga Courtyard in any world variation: reports the actual courtyard
     * feature/SBB/protection predicate and compares underground air (caves/ravines) in a 5x5
     * courtyard area with a nearby 5x5 control area. Chunks are loaded through the real
     * ChunkProviderServer.loadChunk path so ChunkEvent.Load (cave cleaner) runs as in gameplay.
     */
    private void courtyard(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        IChunkProvider current = cps.currentChunkProvider;
        PresetBiomeManager manager = null;
        boolean presetMode = false;
        if (current instanceof VariationChunkProvider) {
            VariationChunkProvider wrapper = (VariationChunkProvider) current;
            if (wrapper.getVariation() == WorldVariation.LIMITED_MAP && wrapper.getPresetManager() != null) {
                manager = wrapper.getPresetManager();
                presetMode = true;
            }
        }
        int[] bounds = null;
        int centerX = 0;
        int centerZ = 0;
        if (presetMode) {
            bounds = manager.getNagaCourtyardBoundsBlocks();
            if (bounds != null) {
                centerX = bounds[0] + 52;
                centerZ = bounds[1] + 52;
            }
        } else {
            // NORMAL / SKYLANDS: probe nearby native 16-chunk feature-grid regions.
            outer:
            for (int rx = -16; rx <= 16; rx++) {
                for (int rz = -16; rz <= 16; rz++) {
                    net.minecraft.util.ChunkCoordinates center = TFFeature.getNearestCenterXYZ(rx * 16, rz * 16, tf);
                    int fcx = center.posX >> 4;
                    int fcz = center.posZ >> 4;
                    if (TFFeature.getFeatureDirectlyAt(fcx, fcz, tf) == TFFeature.nagaCourtyard) {
                        centerX = (fcx << 4) + 8;
                        centerZ = (fcz << 4) + 8;
                        bounds = danrp408.twilight_world_variations.world.NagaCourtyardCaveCleaner
                                .boundsAround(centerX, centerZ);
                        break outer;
                    }
                }
            }
        }
        if (bounds == null) {
            say(sender, "[twv courtyard] found=false note=no-naga-courtyard-in-search-range variation="
                    + (current instanceof VariationChunkProvider ? ((VariationChunkProvider) current).getVariation() : "UNWRAPPED"));
            return;
        }
        int centerCx = centerX >> 4;
        int centerCz = centerZ >> 4;
        int courtyardAir = 0;
        int courtyardChunks = 0;
        for (int dcx = -2; dcx <= 2; dcx++) {
            for (int dcz = -2; dcz <= 2; dcz++) {
                Chunk chunk = cps.loadChunk(centerCx + dcx, centerCz + dcz);
                courtyardChunks++;
                if (chunk != null) {
                    for (int lx = 0; lx < 16; lx++) {
                        for (int lz = 0; lz < 16; lz++) {
                            for (int y = 1; y <= 22; y++) {
                                if (chunk.getBlock(lx, y, lz) == Blocks.air) {
                                    courtyardAir++;
                                }
                            }
                        }
                    }
                }
            }
        }
        int controlCx = centerCx + 12;
        int controlCz = centerCz;
        int controlAir = 0;
        int controlChunks = 0;
        for (int dcx = -2; dcx <= 2; dcx++) {
            for (int dcz = -2; dcz <= 2; dcz++) {
                Chunk chunk = cps.loadChunk(controlCx + dcx, controlCz + dcz);
                controlChunks++;
                if (chunk != null) {
                    for (int lx = 0; lx < 16; lx++) {
                        for (int lz = 0; lz < 16; lz++) {
                            for (int y = 1; y <= 22; y++) {
                                if (chunk.getBlock(lx, y, lz) == Blocks.air) {
                                    controlAir++;
                                }
                            }
                        }
                    }
                }
            }
        }
        TFFeature actual = presetMode ? manager.getActualFeatureNear(centerX, centerZ)
                : TFFeature.getFeatureDirectlyAt(centerCx, centerCz, tf);
        String reqAch = "null";
        try {
            java.lang.reflect.Field f = TFFeature.class.getDeclaredField("requiredAchievement");
            f.setAccessible(true);
            Object val = actual == null ? null : f.get(actual);
            if (val instanceof net.minecraft.stats.Achievement) {
                reqAch = ((net.minecraft.stats.Achievement) val).statId;
            }
        } catch (Throwable ignored) {
        }
        twilightforest.world.ChunkProviderTwilightForest cp =
                ((twilightforest.world.WorldProviderTwilightForest) tf.provider).getChunkProvider();
        StructureBoundingBox sbb = cp == null ? null : cp.getFullSBBNear(centerX, centerZ, 100);
        boolean desiredProtect = false;
        String runtimeAura = "?";
        try {
            net.minecraft.entity.player.EntityPlayerMP probe = twvCreateTestPlayer(server, tf,
                    centerX + 0.5D, 64.0D, centerZ + 0.5D, 0.0F);
            if (presetMode) {
                desiredProtect = danrp408.twilight_world_variations.world.PresetStructureProtection
                        .isActualStructureProtected(manager, tf, probe);
            }
            Boolean vanillaWouldProtect = Boolean.valueOf(
                    actual != null && actual.hasProtectionAura && !actual.doesPlayerHaveRequiredAchievement(probe));
            runtimeAura = "vanillaWouldProtect=" + vanillaWouldProtect + ",correctedProtected=" + desiredProtect;
            tf.playerEntities.remove(probe);
            probe.setDead();
        } catch (Throwable t) {
            runtimeAura = "probe-error=" + t.toString();
        }
        say(sender, String.format(Locale.ROOT,
                "[twv courtyard] found=true variation=%s center=(%d,%d) centerChunk=(%d,%d) bounds=[%d,%d..%d,%d] actualFeature=%s hasProtectionAura=%s requiredAchievement=%s correctedProtection=%s %s sbb=%s courtyardChunks=%d courtyardCaveAirY1_22=%d controlOriginChunk=(%d,%d) controlChunks=%d controlCaveAirY1_22=%d carverSuppression=%s cleanerBounds=%s cleanedChunks=%d filledAirBlocks=%d",
                presetMode ? "LIMITED_MAP" : "NATIVE_GRID", centerX, centerZ, centerCx, centerCz, bounds[0], bounds[1],
                bounds[2], bounds[3], actual == null ? "null" : actual.name,
                actual != null && actual.hasProtectionAura, reqAch, Boolean.valueOf(desiredProtect), runtimeAura,
                sbb == null ? "null" : "[" + sbb.minX + "," + sbb.minY + "," + sbb.minZ + ".." + sbb.maxX + "," + sbb.maxY + "," + sbb.maxZ + "]",
                courtyardChunks, courtyardAir, controlCx, controlCz, controlChunks, controlAir,
                Boolean.valueOf(presetMode ? manager.isNagaCourtyardChunk(centerCx, centerCz) : true),
                java.util.Arrays.toString(danrp408.twilight_world_variations.world.NagaCourtyardCaveCleaner
                        .findCourtyardBounds(tf, centerCx, centerCz)),
                danrp408.twilight_world_variations.world.NagaCourtyardCaveCleaner.getCleanedChunks(),
                danrp408.twilight_world_variations.world.NagaCourtyardCaveCleaner.getFilledAirBlocks()));
    }


    /**
     * Column-by-column acceptance for the rebuilt coast and the normalised water table.
     * Ocean columns must have their highest block at the native sea surface
     * ({@link PresetOceanTransformer#OCEAN_SURFACE_Y}, Y=31) and it must be water; the outermost
     * shore land strip must have its natural terrain top exactly at the sea surface; every exposed
     * surface-water column inside the checked square must have its water top at the sea surface.
     */
    private void coast(ICommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        int centerChunkX = parseIntBounded(sender, args[1], -30000000, 30000000);
        int centerChunkZ = parseIntBounded(sender, args[2], -30000000, 30000000);
        int radius = args.length == 4 ? parseIntBounded(sender, args[3], 0, 4) : 0;
        VariationChunkProvider wrapper = limitedMapWrapper(sender);
        if (wrapper == null) {
            return;
        }
        PresetBiomeManager manager = wrapper.getPresetManager();
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        final int sea = PresetOceanTransformer.OCEAN_SURFACE_Y;
        int chunks = 0;
        int oceanColumns = 0;
        int oceanSurfaceOk = 0;
        int oceanSurfaceBad = 0;
        int oceanInnerAir = 0;
        int shoreColumns = 0;
        int shoreFlushOk = 0;
        int shoreFlushBad = 0;
        int landWaterColumns = 0;
        int landWaterAtSea = 0;
        int landWaterOffSea = 0;
        int minOceanTop = 256;
        int maxOceanTop = -1;
        StringBuilder badSamples = new StringBuilder();
        StringBuilder shoreSamples = new StringBuilder();
        StringBuilder waterSamples = new StringBuilder();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerChunkX + dx;
                int cz = centerChunkZ + dz;
                Chunk chunk = cps.provideChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                chunks++;
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        int wx = baseX + lx;
                        int wz = baseZ + lz;
                        double margin = manager.coastInlandMargin(wx, wz);
                        if (margin <= 0.0) {
                            oceanColumns++;
                            int top = topNonAirY(chunk, lx, lz);
                            if (top >= 0) {
                                if (top < minOceanTop) {
                                    minOceanTop = top;
                                }
                                if (top > maxOceanTop) {
                                    maxOceanTop = top;
                                }
                            }
                            Block topBlock = top >= 0 ? chunk.getBlock(lx, top, lz) : null;
                            if (top == sea && topBlock == Blocks.water) {
                                oceanSurfaceOk++;
                            } else {
                                oceanSurfaceBad++;
                                if (badSamples.length() < 400) {
                                    badSamples.append(" [ocean at ").append(wx).append(',').append(wz)
                                            .append(" top=").append(top).append(" block=").append(topBlock).append(']');
                                }
                            }
                            boolean air = false;
                            for (int y = 1; y <= top; y++) {
                                if (chunk.getBlock(lx, y, lz) == Blocks.air) {
                                    air = true;
                                    break;
                                }
                            }
                            if (air) {
                                oceanInnerAir++;
                            }
                            continue;
                        }
                        int waterTop = surfaceWaterTopY(chunk, lx, lz);
                        if (waterTop >= 0) {
                            landWaterColumns++;
                            if (waterTop == sea) {
                                landWaterAtSea++;
                            } else {
                                landWaterOffSea++;
                                if (waterSamples.length() < 500) {
                                    waterSamples.append(" [water at ").append(wx).append(',').append(wz)
                                            .append(" margin=").append(String.format(Locale.ROOT, "%.2f", margin))
                                            .append(" top=").append(waterTop).append(']');
                                }
                            }
                            continue;
                        }
                        if (margin <= PresetOceanTransformer.COAST_EDGE_WIDTH) {
                            shoreColumns++;
                            int ground = terrainGroundY(chunk, lx, lz);
                            if (ground == sea) {
                                shoreFlushOk++;
                            } else {
                                shoreFlushBad++;
                                if (shoreSamples.length() < 500) {
                                    shoreSamples.append(" [shore at ").append(wx).append(',').append(wz)
                                            .append(" margin=").append(String.format(Locale.ROOT, "%.2f", margin))
                                            .append(" ground=").append(ground).append(']');
                                }
                            }
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv coast] checked=%d chunks=%d oceanColumns=%d oceanTopOk=%d oceanTopBad=%d oceanTopRange=[%d..%d] oceanInnerAir=%d shoreColumns=%d shoreFlushOk=%d shoreFlushBad=%d landWaterColumns=%d landWaterAtSea=%d landWaterOffSea=%d seaLevel=%d%s%s%s",
                chunks, chunks, oceanColumns, oceanSurfaceOk, oceanSurfaceBad,
                minOceanTop == 256 ? -1 : minOceanTop, maxOceanTop, oceanInnerAir, shoreColumns, shoreFlushOk,
                shoreFlushBad, landWaterColumns, landWaterAtSea, landWaterOffSea, sea,
                oceanSurfaceBad > 0 ? badSamples.toString() : "", shoreSamples.toString(), waterSamples.toString()));
    }

    /**
     * Wide-area exposed-water audit: scans a square of chunks and checks every column whose topmost
     * non-vegetation block is water. All exposed water surfaces must be at the sea surface.
     */
    private void water(ICommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        int centerChunkX = parseIntBounded(sender, args[1], -30000000, 30000000);
        int centerChunkZ = parseIntBounded(sender, args[2], -30000000, 30000000);
        int radius = args.length == 4 ? parseIntBounded(sender, args[3], 0, 16) : 4;
        VariationChunkProvider wrapper = limitedMapWrapper(sender);
        if (wrapper == null) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        final int sea = PresetOceanTransformer.OCEAN_SURFACE_Y;
        int chunks = 0;
        int waterColumns = 0;
        int waterAtSea = 0;
        int waterOffSea = 0;
        int minTop = 256;
        int maxTop = -1;
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        StringBuilder samples = new StringBuilder();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerChunkX + dx;
                int cz = centerChunkZ + dz;
                Chunk chunk = cps.provideChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                chunks++;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        int top = surfaceWaterTopY(chunk, lx, lz);
                        if (top < 0) {
                            continue;
                        }
                        waterColumns++;
                        if (top < minTop) {
                            minTop = top;
                        }
                        if (top > maxTop) {
                            maxTop = top;
                        }
                        int wx = (cx << 4) + lx;
                        int wz = (cz << 4) + lz;
                        if (wx < minX) {
                            minX = wx;
                        }
                        if (wx > maxX) {
                            maxX = wx;
                        }
                        if (wz < minZ) {
                            minZ = wz;
                        }
                        if (wz > maxZ) {
                            maxZ = wz;
                        }
                        if (top == sea) {
                            waterAtSea++;
                        } else {
                            waterOffSea++;
                            if (samples.length() < 600) {
                                samples.append(" [water at ").append(wx).append(',').append(wz)
                                        .append(" top=").append(top).append(']');
                            }
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv water] checked=%d chunks=%d waterColumns=%d waterAtSea=%d waterOffSea=%d waterTopRange=[%d..%d] bounding=[x %d..%d, z %d..%d] seaLevel=%d%s",
                chunks, chunks, waterColumns, waterAtSea, waterOffSea, minTop == 256 ? -1 : minTop, maxTop,
                waterColumns == 0 ? 0 : minX, maxX, waterColumns == 0 ? 0 : minZ, maxZ, sea, samples.toString()));
    }

    /** True for blocks ignored when looking for the top terrain or water surface of a column. */
    private static boolean ignoredSurfaceBlock(Block block) {
        if (block == null || block == Blocks.air) {
            return true;
        }
        if (block == TFBlocks.thorns || block == TFBlocks.burntThorns || block == TFBlocks.thornRose) {
            return true;
        }
        Material material = block.getMaterial();
        return material == Material.air || material == Material.plants || material == Material.vine
                || material == Material.leaves || material == Material.wood || material == Material.snow
                || material == Material.craftedSnow || material == Material.fire || material == Material.web
                || material == Material.circuits || material == Material.portal || material == Material.cactus
                || material == Material.gourd || material == Material.cake;
    }

    /**
     * Top Y of exposed surface water of a column, or -1 when the topmost non-ignored block is not
     * water. Mirrors PresetOceanTransformer's surface probe.
     */
    private static int surfaceWaterTopY(Chunk chunk, int lx, int lz) {
        for (int y = 255; y >= 1; y--) {
            Block block = chunk.getBlock(lx, y, lz);
            if (ignoredSurfaceBlock(block)) {
                continue;
            }
            return block.getMaterial() == Material.water ? y : -1;
        }
        return -1;
    }

    /**
     * Sampled shape report for the randomised irregular Twilight Lake. Its position is chosen by
     * the seeded neutral-package shuffle, so the centre is read from the active PresetBiomeManager.
     */
    private void lake(ICommandSender sender) {
        VariationChunkProvider wrapper = limitedMapWrapper(sender);
        if (wrapper == null) {
            return;
        }
        PresetBiomeManager manager = wrapper.getPresetManager();
        int centerX = (int) Math.round(manager.getLakeCenterX());
        int centerZ = (int) Math.round(manager.getLakeCenterZ());
        int cellCenterX = manager.getLakeCellX() * 256;
        int cellCenterZ = manager.getLakeCellZ() * 256;
        int scanHalf = 140;
        int lakeColumns = 0;
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        double minRadius = Double.MAX_VALUE;
        double maxRadius = 0.0;
        // Largest lake radius in each of 24 angular sectors: shows how irregular the outline is.
        double[] edgeRadius = new double[24];
        for (int bx = centerX - scanHalf; bx <= centerX + scanHalf; bx++) {
            for (int bz = centerZ - scanHalf; bz <= centerZ + scanHalf; bz++) {
                BiomeGenBase biome = manager.getBiomeAtBlock(bx, bz);
                if (biome != TFBiomeBase.tfLake) {
                    continue;
                }
                lakeColumns++;
                if (bx < minX) {
                    minX = bx;
                }
                if (bx > maxX) {
                    maxX = bx;
                }
                if (bz < minZ) {
                    minZ = bz;
                }
                if (bz > maxZ) {
                    maxZ = bz;
                }
                double dx = bx + 0.5 - manager.getLakeCenterX();
                double dz = bz + 0.5 - manager.getLakeCenterZ();
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < minRadius) {
                    minRadius = r;
                }
                if (r > maxRadius) {
                    maxRadius = r;
                }
                int sector = (int) Math.round((Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2.0) * 24.0) % 24;
                if (sector < 0) {
                    sector += 24;
                }
                if (r > edgeRadius[sector]) {
                    edgeRadius[sector] = r;
                }
            }
        }
        double minEdge = Double.MAX_VALUE;
        double maxEdge = 0.0;
        for (int i = 0; i < 24; i++) {
            if (edgeRadius[i] > 0.0) {
                if (edgeRadius[i] < minEdge) {
                    minEdge = edgeRadius[i];
                }
                if (edgeRadius[i] > maxEdge) {
                    maxEdge = edgeRadius[i];
                }
            }
        }
        int centerBiome = manager.getBiomeAtBlock(centerX, centerZ).biomeID;
        int outsideCellSamples = 0;
        for (int a = 0; a < 360; a += 15) {
            double rad = Math.toRadians(a);
            int sx = cellCenterX + (int) Math.round(Math.cos(rad) * 128.0);
            int sz = cellCenterZ + (int) Math.round(Math.sin(rad) * 128.0);
            if (manager.getBiomeAtBlock(sx, sz) == TFBiomeBase.tfLake) {
                outsideCellSamples++;
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv lake] scanned=%dx%d cell=(%d,%d) cellCenter=(%d,%d) center=(%d,%d) baseRadius=%.0f centerBiome=%d lakeColumns=%d equivalentRadius=%.2f radiusRange=[%.2f..%.2f] bounding=[x %d..%d, z %d..%d] edgeRadiusRange24=[%.2f..%.2f] edgeSectionRatio=%.2f lakeOutsideCell128Samples=%d",
                scanHalf * 2 + 1, scanHalf * 2 + 1, manager.getLakeCellX(), manager.getLakeCellZ(), cellCenterX,
                cellCenterZ, centerX, centerZ, manager.getLakeBaseRadius(), centerBiome, lakeColumns,
                Math.sqrt(lakeColumns / Math.PI), lakeColumns == 0 ? -1.0 : minRadius, maxRadius, minX, maxX, minZ,
                maxZ, maxEdge == 0.0 ? -1.0 : minEdge, maxEdge, maxEdge == 0.0 ? 0.0 : minEdge / maxEdge,
                outsideCellSamples));
    }

    private static int topNonAirY(Chunk chunk, int lx, int lz) {
        for (int y = 255; y >= 0; y--) {
            if (chunk.getBlock(lx, y, lz) != Blocks.air) {
                return y;
            }
        }
        return -1;
    }

    private static int terrainGroundY(Chunk chunk, int lx, int lz) {
        for (int y = 255; y >= 1; y--) {
            Block block = chunk.getBlock(lx, y, lz);
            if (block == null || block == Blocks.air) {
                continue;
            }
            Material material = block.getMaterial();
            if (material == Material.air || material == Material.water || material == Material.lava
                    || material == Material.wood || material == Material.leaves || material == Material.plants
                    || material == Material.vine || material == Material.fire || material == Material.web
                    || material == Material.circuits || material == Material.portal || material == Material.cactus
                    || material == Material.gourd || material == Material.cake || material == Material.snow
                    || material == Material.craftedSnow) {
                continue;
            }
            if (block.isOpaqueCube()) {
                return y;
            }
        }
        return -1;
    }

    /**
     * G2 verification helper: finds the Spooky Forest biome in the Twilight
     * Forest dimension, force-generates and populates a square of chunks and
     * reports graveyard block/chest statistics. Console-only diagnostics, same
     * purpose as {@code /twv probe}.
     */
    private void spooky(ICommandSender sender, String[] args) {
        if (SpookyForestContent.biome == null) {
            say(sender, "[twv spooky] Spooky Forest biome is not registered");
            return;
        }
        int radiusChunks = args.length >= 2 ? parseIntBounded(sender, args[1], 1, 16) : 8;
        int searchChunks = args.length >= 3 ? parseIntBounded(sender, args[2], 8, 1024) : 512;
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv spooky] Twilight Forest dimension is not available");
            return;
        }
        int foundChunkX = Integer.MIN_VALUE;
        int foundChunkZ = Integer.MIN_VALUE;
        outer:
        for (int cz = -searchChunks; cz <= searchChunks; cz += 2) {
            for (int cx = -searchChunks; cx <= searchChunks; cx += 2) {
                if (tf.getBiomeGenForCoords((cx << 4) + 8, (cz << 4) + 8) == SpookyForestContent.biome) {
                    foundChunkX = cx;
                    foundChunkZ = cz;
                    break outer;
                }
            }
        }
        if (foundChunkX == Integer.MIN_VALUE) {
            say(sender, "[twv spooky] no Spooky Forest biome found within " + searchChunks + " chunks of origin");
            return;
        }
        // Move to an interior Spooky Forest chunk so that the TF chunk
        // provider's biome lookup at (chunkX*16+16, chunkZ*16+16) also lands
        // in this biome (its decorate() call uses that corner, not the centre).
        int interiorX = foundChunkX;
        int interiorZ = foundChunkZ;
        boolean foundInterior = false;
        for (int cz = foundChunkZ - 16; cz <= foundChunkZ + 16 && !foundInterior; cz++) {
            for (int cx = foundChunkX - 16; cx <= foundChunkX + 16 && !foundInterior; cx++) {
                boolean all = true;
                for (int ox = -1; ox <= 1 && all; ox++) {
                    for (int oz = -1; oz <= 1 && all; oz++) {
                        int px = ((cx + ox) << 4) + 8;
                        int pz = ((cz + oz) << 4) + 8;
                        if (tf.getBiomeGenForCoords(px, pz) != SpookyForestContent.biome) {
                            all = false;
                        }
                    }
                }
                if (all) {
                    interiorX = cx;
                    interiorZ = cz;
                    foundInterior = true;
                }
            }
        }
        int centreCount = 0;
        int cornerCount = 0;
        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                int cx = interiorX + dx;
                int cz = interiorZ + dz;
                if (tf.getBiomeGenForCoords((cx << 4) + 8, (cz << 4) + 8) == SpookyForestContent.biome) {
                    centreCount++;
                }
                if (tf.getBiomeGenForCoords((cx << 4) + 16, (cz << 4) + 16) == SpookyForestContent.biome) {
                    cornerCount++;
                }
            }
        }
        foundChunkX = interiorX;
        foundChunkZ = interiorZ;
        say(sender, String.format(Locale.ROOT,
                "[twv spooky] biome id=%d name=%s centre chunk (%d,%d) block (%d,%d) interior=%s centerSpooky=%d cornerSpooky=%d generating radius=%d chunks",
                SpookyForestContent.biome.biomeID, SpookyForestContent.biome.biomeName,
                foundChunkX, foundChunkZ, (foundChunkX << 4) + 8, (foundChunkZ << 4) + 8,
                foundInterior, centreCount, cornerCount, radiusChunks));
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int padding = 3;
        int failures = 0;
        for (int dx = -radiusChunks - padding; dx <= radiusChunks + padding; dx++) {
            for (int dz = -radiusChunks - padding; dz <= radiusChunks + padding; dz++) {
                try {
                    cps.provideChunk(foundChunkX + dx, foundChunkZ + dz);
                } catch (RuntimeException e) {
                    failures++;
                    LOGGER.error("[twv spooky] Pre-generation failed for chunk ({}, {})",
                            foundChunkX + dx, foundChunkZ + dz, e);
                }
            }
        }
        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                int x = foundChunkX + dx;
                int z = foundChunkZ + dz;
                try {
                    cps.provideChunk(x, z);
                    cps.populate(cps, x, z);
                } catch (RuntimeException e) {
                    failures++;
                    LOGGER.error("[twv spooky] Generation failed for chunk ({}, {})", x, z, e);
                }
            }
        }
        int trappedChests = 0;
        int spawners = 0;
        int tnt = 0;
        int webs = 0;
        int mossyWalls = 0;
        int slabs = 0;
        int chestItems = 0;
        StringBuilder foundChests = new StringBuilder();
        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                int cx = foundChunkX + dx;
                int cz = foundChunkZ + dz;
                Chunk chunk = cps.provideChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int y = 0; y < 256; y++) {
                            Block b = chunk.getBlock(lx, y, lz);
                            int meta = chunk.getBlockMetadata(lx, y, lz);
                            if (b == Blocks.trapped_chest) {
                                trappedChests++;
                                if (foundChests.length() < 600) {
                                    foundChests.append(" [chest ").append((cx << 4) + lx).append(',').append(y).append(',').append((cz << 4) + lz).append(':');
                                    TileEntity tile = tf.getTileEntity((cx << 4) + lx, y, (cz << 4) + lz);
                                    if (tile instanceof TileEntityChest) {
                                        TileEntityChest chest = (TileEntityChest) tile;
                                        for (int i = 0; i < chest.getSizeInventory(); i++) {
                                            ItemStack stack = chest.getStackInSlot(i);
                                            if (stack != null) {
                                                chestItems++;
                                                foundChests.append(' ')
                                                        .append(stack.getItem().getUnlocalizedName(stack))
                                                        .append('@')
                                                        .append(stack.getItemDamage())
                                                        .append('x')
                                                        .append(stack.stackSize);
                                            }
                                        }
                                    } else {
                                        foundChests.append(" <no chest tile>");
                                    }
                                    foundChests.append(']');
                                }
                            } else if (b == Blocks.mob_spawner) {
                                spawners++;
                            } else if (b == Blocks.tnt) {
                                tnt++;
                            } else if (b == Blocks.web) {
                                webs++;
                            } else if (b == Blocks.cobblestone_wall && meta == 1) {
                                mossyWalls++;
                            } else if (b == Blocks.stone_slab && meta == 0) {
                                slabs++;
                            }
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv spooky] failures=%d trappedChests=%d spawners=%d tnt=%d webs=%d mossyWalls=%d stoneSlabs=%d chestStacks=%d%s",
                failures, trappedChests, spawners, tnt, webs, mossyWalls, slabs, chestItems, foundChests.toString()));
    }

    /** Diagnostic helper for the G2 RisingZombie port: spawns one at the TF surface near (0,0). */
    private void rising(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv rising] Twilight Forest dimension is not available");
            return;
        }
        danrp408.twilight_world_variations.entity.EntityTFRisingZombie zombie =
                new danrp408.twilight_world_variations.entity.EntityTFRisingZombie(tf);
        int y = 250;
        while (y > 1 && (tf.getBlock(0, y, 0) == Blocks.air || tf.getBlock(0, y, 0).isLeaves(tf, 0, y, 0))) {
            y--;
        }
        zombie.setLocationAndAngles(0.5D, y + 1.0D, 0.5D, 0.0F, 0.0F);
        boolean spawned = tf.spawnEntityInWorld(zombie);
        say(sender, String.format(Locale.ROOT, "[twv rising] spawned=%s id=%s health=%.1f risingTicks=%d pos=(%.1f,%.1f,%.1f)",
                spawned, net.minecraft.entity.EntityList.getEntityString(zombie), zombie.getHealth(),
                zombie.getRisingTicks(), zombie.posX, zombie.posY, zombie.posZ));
    }

    private void probe(ICommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        int centerChunkX = parseIntBounded(sender, args[1], -30000000, 30000000);
        int centerChunkZ = parseIntBounded(sender, args[2], -30000000, 30000000);
        int radius = args.length == 4 ? parseIntBounded(sender, args[3], 0, 16) : 0;

        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv probe] Twilight Forest dimension is not available");
            return;
        }
        ChunkProviderServer cps = tf.theChunkProviderServer;
        IChunkProvider current = cps.currentChunkProvider;
        String variant = current instanceof VariationChunkProvider
                ? ((VariationChunkProvider) current).getVariation().name()
                : "UNWRAPPED";
        say(sender, String.format(Locale.ROOT,
                "[twv probe] dim=%d seed=%d provider=%s variant=%s target=(%d,%d) radius=%d",
                tf.provider.dimensionId, tf.getSeed(), current == null ? "null" : current.getClass().getName(),
                variant, centerChunkX, centerChunkZ, radius));

        long start = System.currentTimeMillis();
        int generated = 0;
        int populated = 0;
        int failures = 0;
        // Real Minecraft generates a neighbourhood of chunks before it populates one. TF's hollow
        // tree generator iterates its structure map while placing blocks, so populating a chunk
        // before its neighbours exist makes that iteration re-entrant (CME). Pre-generate a padding
        // ring first, exactly like the vanilla chunk pipeline does around the loaded area.
        int padding = 3;
        for (int dx = -radius - padding; dx <= radius + padding; dx++) {
            for (int dz = -radius - padding; dz <= radius + padding; dz++) {
                int x = centerChunkX + dx;
                int z = centerChunkZ + dz;
                try {
                    cps.provideChunk(x, z);
                } catch (RuntimeException e) {
                    failures++;
                    LOGGER.error("[twv probe] Pre-generation failed for chunk ({}, {})", x, z, e);
                    say(sender, String.format(Locale.ROOT, "[twv probe] FAILED pre-generation chunk (%d,%d): %s", x, z,
                            e.getClass().getName() + ": " + e.getMessage()));
                }
            }
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int x = centerChunkX + dx;
                int z = centerChunkZ + dz;
                try {
                    Chunk chunk = cps.provideChunk(x, z);
                    if (chunk != null) {
                        generated++;
                    }
                    cps.populate(cps, x, z);
                    populated++;
                } catch (RuntimeException e) {
                    failures++;
                    LOGGER.error("[twv probe] Generation failed for chunk ({}, {})", x, z, e);
                    say(sender, String.format(Locale.ROOT, "[twv probe] FAILED chunk (%d,%d): %s", x, z,
                            e.getClass().getName() + ": " + e.getMessage()));
                }
            }
        }

        try {
            Chunk center = cps.provideChunk(centerChunkX, centerChunkZ);
            if (center != null) {
                int nonAir = 0;
                int water = 0;
                int below32 = 0;
                int below8 = 0;
                int lowestNonAir = 256;
                int highestNonAir = -1;
                int bedrock = 0;
                int magicLogs = 0;
                int magicLeaves = 0;
                int glowstone = 0;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int y = 0; y <= 255; y++) {
                            Block b = center.getBlock(lx, y, lz);
                            if (b == Blocks.air) {
                                continue;
                            }
                            nonAir++;
                            if (y < lowestNonAir) {
                                lowestNonAir = y;
                            }
                            if (y > highestNonAir) {
                                highestNonAir = y;
                            }
                            if (y < 32) {
                                below32++;
                            }
                            if (y < 8) {
                                below8++;
                            }
                            if (b == Blocks.water) {
                                water++;
                            } else if (b == Blocks.bedrock) {
                                bedrock++;
                            } else if (b == TFBlocks.magicLog) {
                                magicLogs++;
                            } else if (b == TFBlocks.magicLeaves) {
                                magicLeaves++;
                            } else if (b == Blocks.glowstone) {
                                glowstone++;
                            }
                        }
                    }
                }
                int biomeId = tf.getBiomeGenForCoords((centerChunkX << 4) + 8, (centerChunkZ << 4) + 8).biomeID;
                int storedBiomeId = center.getBiomeArray()[0] & 0xFF;
                say(sender, String.format(Locale.ROOT,
                        "[twv probe] center chunk (%d,%d): nonAir=%d water=%d nonAirBelowY8=%d nonAirBelowY32=%d yRange=[%d..%d] bedrock=%d magicLog=%d magicLeaves=%d glowstone=%d biome=%d storedBiome=%d",
                        centerChunkX, centerChunkZ, nonAir, water, below8, below32, lowestNonAir, highestNonAir, bedrock,
                        magicLogs, magicLeaves, glowstone, biomeId, storedBiomeId));
                if (current instanceof VariationChunkProvider) {
                    VariationChunkProvider wrapper = (VariationChunkProvider) current;
                    say(sender, String.format(Locale.ROOT, "[twv probe] wrapper treeAttempted=%s treeGenerated=%s",
                            wrapper.isWorldTreeAttempted(), wrapper.isWorldTreeGenerated()));
                    StructureBoundingBox sbb = wrapper.getStructureBoxAt((centerChunkX << 4) + 8,
                            (centerChunkZ << 4) + 8);
                    if (sbb == null) {
                        say(sender, "[twv probe] structureSBB=none");
                    } else {
                        say(sender, String.format(Locale.ROOT,
                                "[twv probe] structureSBB=x[%d..%d] y[%d..%d] z[%d..%d]", sbb.minX, sbb.maxX,
                                sbb.minY, sbb.maxY, sbb.minZ, sbb.maxZ));
                    }
                }
            }
        } catch (RuntimeException e) {
            failures++;
            LOGGER.error("[twv probe] Statistics failed for chunk ({}, {})", centerChunkX, centerChunkZ, e);
            say(sender, String.format(Locale.ROOT, "[twv probe] FAILED statistics: %s: %s",
                    e.getClass().getName(), e.getMessage()));
        }
        try {
            scanLandmarks(sender, cps, centerChunkX, centerChunkZ, radius);
        } catch (RuntimeException e) {
            LOGGER.error("[twv probe] Landmark scan failed for chunk ({}, {})", centerChunkX, centerChunkZ, e);
            say(sender, String.format(Locale.ROOT, "[twv scan] FAILED: %s: %s", e.getClass().getName(),
                    e.getMessage()));
        }
        say(sender, String.format(Locale.ROOT,
                "[twv probe] generated=%d populated=%d failures=%d elapsedMs=%d", generated, populated, failures,
                System.currentTimeMillis() - start));
    }

    /**
     * Counts landmark-specific blocks over the whole generated square. Used by acceptance runs to
     * prove that a structure was placed completely (not just in the centre chunk).
     */
    private static void scanLandmarks(ICommandSender sender, ChunkProviderServer cps, int centerChunkX,
            int centerChunkZ, int radius) {
        int chunks = 0;
        int mazestone = 0;
        int towerWood = 0;
        int towerTranslucent = 0;
        int underBrick = 0;
        int fluffyCloud = 0;
        int giantCobble = 0;
        int giantLog = 0;
        int giantLeaves = 0;
        int spawner = 0;
        int chest = 0;
        int packedIce = 0;
        int ice = 0;
        int forceField = 0;
        int castleBlock = 0;
        int deadrock = 0;
        int thorns = 0;
        int wtLog = 0;
        int wtStripped = 0;
        int wtPlanks = 0;
        int wtLeaves = 0;
        int wtFruit = 0;
        int wtGlowLog = 0;
        int wtHang = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Chunk chunk = cps.provideChunk(centerChunkX + dx, centerChunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                chunks++;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int y = 0; y <= 255; y++) {
                            Block b = chunk.getBlock(lx, y, lz);
                            if (b == Blocks.air) {
                                continue;
                            }
                            if (b == TFBlocks.mazestone) {
                                mazestone++;
                            } else if (b == TFBlocks.towerWood) {
                                towerWood++;
                            } else if (b == TFBlocks.towerTranslucent) {
                                towerTranslucent++;
                            } else if (b == TFBlocks.underBrick) {
                                underBrick++;
                            } else if (b == TFBlocks.fluffyCloud) {
                                fluffyCloud++;
                            } else if (b == TFBlocks.giantCobble) {
                                giantCobble++;
                            } else if (b == TFBlocks.giantLog) {
                                giantLog++;
                            } else if (b == TFBlocks.giantLeaves) {
                                giantLeaves++;
                            } else if (b == Blocks.mob_spawner) {
                                spawner++;
                            } else if (b == Blocks.chest || b == Blocks.trapped_chest) {
                                chest++;
                            } else if (b == Blocks.packed_ice) {
                                packedIce++;
                            } else if (b == Blocks.ice) {
                                ice++;
                            } else if (b == TFBlocks.forceField) {
                                forceField++;
                            } else if (b == TFBlocks.castleBlock) {
                                castleBlock++;
                            } else if (b == TFBlocks.deadrock) {
                                deadrock++;
                            } else if (b == TFBlocks.thorns || b == TFBlocks.burntThorns) {
                                thorns++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLog) {
                                wtLog++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.strippedWorldTreeLog) {
                                wtStripped++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreePlanks) {
                                wtPlanks++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLeaves) {
                                wtLeaves++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeFruit) {
                                wtFruit++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeGlowLog) {
                                wtGlowLog++;
                            } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeHangingLeaves) {
                                wtHang++;
                            }
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv scan] radius=%d chunks=%d mazestone=%d towerWood=%d towerTranslucent=%d underBrick=%d fluffyCloud=%d giantCobble=%d giantLog=%d giantLeaves=%d spawner=%d chest=%d packedIce=%d ice=%d forceField=%d castleBlock=%d deadrock=%d thorns=%d worldTreeLog=%d strippedWorldTreeLog=%d worldTreePlanks=%d worldTreeLeaves=%d worldTreeFruit=%d worldTreeGlowLog=%d worldTreeHangingLeaves=%d",
                radius, chunks, mazestone, towerWood, towerTranslucent, underBrick, fluffyCloud, giantCobble, giantLog,
                giantLeaves, spawner, chest, packedIce, ice, forceField, castleBlock, deadrock, thorns, wtLog, wtStripped,
                wtPlanks, wtLeaves, wtFruit, wtGlowLog, wtHang));
    }

    /**
     * Audit of Twilight Oak canopy blocks against the lake and the preset Dark Forest cells.
     * Counts TFBlocks.log / TFBlocks.leaves with meta 1 (Twilight Oak canopy blocks) in a square of
     * chunks and classifies them by location.
     */
    private void oak(ICommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 4) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        int centerChunkX = parseIntBounded(sender, args[1], -30000000, 30000000);
        int centerChunkZ = parseIntBounded(sender, args[2], -30000000, 30000000);
        int radius = args.length == 4 ? parseIntBounded(sender, args[3], 0, 8) : 2;
        VariationChunkProvider wrapper = limitedMapWrapper(sender);
        if (wrapper == null) {
            return;
        }
        PresetBiomeManager manager = wrapper.getPresetManager();
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int chunks = 0;
        int oakLog = 0;
        int oakLeaves = 0;
        int logInLake = 0;
        int logNearLake = 0;
        int logDarkCell = 0;
        int logOther = 0;
        int leafInLake = 0;
        int leafNearLake = 0;
        int leafDarkCell = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerChunkX + dx;
                int cz = centerChunkZ + dz;
                Chunk chunk = cps.provideChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                chunks++;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        int wx = (cx << 4) + lx;
                        int wz = (cz << 4) + lz;
                        for (int y = 1; y < 250; y++) {
                            Block b = chunk.getBlock(lx, y, lz);
                            if (b != TFBlocks.log && b != TFBlocks.leaves) {
                                continue;
                            }
                            if (chunk.getBlockMetadata(lx, y, lz) != 1) {
                                continue;
                            }
                            boolean leaf = b == TFBlocks.leaves;
                            boolean inLake = manager.isLakeWaterAt(wx, wz);
                            boolean nearLake = inLake || manager.isNearLakeAt(wx, wz, 12.0);
                            BiomeGenBase raw = manager.getUnwarpedPresetBiome(wx, wz);
                            boolean darkCell = raw == TFBiomeBase.darkForest || raw == TFBiomeBase.darkForestCenter;
                            if (leaf) {
                                oakLeaves++;
                                if (inLake) {
                                    leafInLake++;
                                } else if (nearLake) {
                                    leafNearLake++;
                                } else if (darkCell) {
                                    leafDarkCell++;
                                }
                            } else {
                                oakLog++;
                                if (inLake) {
                                    logInLake++;
                                } else if (nearLake) {
                                    logNearLake++;
                                } else if (darkCell) {
                                    logDarkCell++;
                                } else {
                                    logOther++;
                                }
                            }
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv oak] checked=%d chunks=%d radius=%d oakLog=%d oakLeaves=%d logInLake=%d logNearLake12=%d logDarkForestCell=%d logOther=%d leafInLake=%d leafNearLake12=%d leafDarkForestCell=%d",
                chunks, chunks, radius, oakLog, oakLeaves, logInLake, logNearLake, logDarkCell, logOther,
                leafInLake, leafNearLake, leafDarkCell));
    }

    /**
     * Diagnostic for the World Tree axe stripping: runs the same {@code stripLog} logic that the
     * axe right-click uses at the given position and reports block names and bark drops.
     */
    private void strip(ICommandSender sender, String[] args) {
        if (args.length != 4) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        int x = parseIntBounded(sender, args[1], -30000000, 30000000);
        int y = parseIntBounded(sender, args[2], 0, 255);
        int z = parseIntBounded(sender, args[3], -30000000, 30000000);
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        cps.provideChunk(x >> 4, z >> 4);
        Block before = tf.getBlock(x, y, z);
        int dropped = danrp408.twilight_world_variations.block.BlockWorldTreeLog.stripLog(tf, x, y, z, tf.rand);
        Block after = tf.getBlock(x, y, z);
        int barkItems = 0;
        for (Object o : tf.loadedEntityList) {
            if (o instanceof net.minecraft.entity.item.EntityItem) {
                ItemStack stack = ((net.minecraft.entity.item.EntityItem) o).getEntityItem();
                if (stack != null && stack.getItem() == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeBark) {
                    barkItems += stack.stackSize;
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv strip] pos=(%d,%d,%d) before=%s after=%s droppedBark=%d barkItemsInWorld=%d",
                x, y, z, before == null ? "null" : before.getUnlocalizedName(),
                after == null ? "null" : after.getUnlocalizedName(), dropped, barkItems));
    }

    /** Counts the shapeless World Tree recipes (planks from logs, sticks from planks, paper from bark). */
    private void recipe(ICommandSender sender) {
        int planks = 0;
        int sticks = 0;
        int paper = 0;
        for (Object o : net.minecraft.item.crafting.CraftingManager.getInstance().getRecipeList()) {
            if (!(o instanceof net.minecraft.item.crafting.ShapelessRecipes)) {
                continue;
            }
            ItemStack out = ((net.minecraft.item.crafting.IRecipe) o).getRecipeOutput();
            if (out == null || out.getItem() == null) {
                continue;
            }
            if (out.getItem() == Item.getItemFromBlock(danrp408.twilight_world_variations.content.WorldTreeContent.worldTreePlanks)) {
                planks++;
            } else if (out.getItem() == Items.stick) {
                sticks++;
            } else if (out.getItem() == Items.paper) {
                paper++;
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv recipe] shapelessPlanksOutputs=%d shapelessStickOutputs=%d shapelessPaperOutputs=%d",
                planks, sticks, paper));
    }

    /** Diagnostic: where a player arriving in the Twilight Forest dimension would be placed. */
    private void arrive(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null || !(tf.provider.worldChunkMgr instanceof PresetBiomeManager)) {
            say(sender, "[twv arrive] target=none (not LIMITED_MAP in this world)");
            return;
        }
        int[] s = danrp408.twilight_world_variations.world.LimitedMapArrival.findCentreArrival(tf);
        if (s == null) {
            say(sender, "[twv arrive] target=none (no dry open natural ground found on the central continent)");
            return;
        }
        Block ground = tf.getBlock(s[0], s[1] - 1, s[2]);
        Block up = tf.getBlock(s[0], s[1], s[2]);
        double dist = Math.sqrt((s[0] - danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreX()) * (s[0] - danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreX())
                + (s[2] - danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreZ()) * (s[2] - danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreZ()));
        say(sender, String.format(Locale.ROOT,
                "[twv arrive] target=(%d,%d,%d) groundY=%d ground=%s above=%s distanceFromTreeCenter=%.1f",
                s[0], s[1], s[2], s[1] - 1, ground == null ? "null" : ground.getUnlocalizedName(),
                up == null ? "null" : up.getUnlocalizedName(), dist));
    }

    /** Diagnostic: audits the clearing around the World Tree (foreign trees / World Tree height). */
    private void clearing(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null || !(tf.provider.worldChunkMgr instanceof PresetBiomeManager)) {
            say(sender, "[twv clearing] radius=0 foreignTreeBlocks=0 (not LIMITED_MAP)");
            return;
        }
        int cx0 = danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreX();
        int cz0 = danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreZ();
        int r = (int) Math.ceil(danrp408.twilight_world_variations.world.WorldTreeGenerator.CLEARING_RADIUS);
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int chunks = 0;
        for (int cx = (cx0 - r) >> 4; cx <= (cx0 + r) >> 4; cx++) {
            for (int cz = (cz0 - r) >> 4; cz <= (cz0 + r) >> 4; cz++) {
                cps.provideChunk(cx, cz);
                chunks++;
            }
        }
        int foreign = 0;
        int foreignLog = 0;
        int wtLog = 0;
        int wtLeaves = 0;
        int wtFruit = 0;
        int wtGlowLog = 0;
        int wtHang = 0;
        int stairs = 0;
        int starBloom = 0;
        int glowGrass = 0;
        int moonLily = 0;
        int vanillaFlowers = 0;
        int glow = 0;
        int maxY = 0;
        for (int x = cx0 - r; x <= cx0 + r; x++) {
            for (int z = cz0 - r; z <= cz0 + r; z++) {
                if (!danrp408.twilight_world_variations.world.WorldTreeGenerator.isInsideClearing(x, z)) {
                    continue;
                }
                for (int y = 1; y <= 250; y++) {
                    Block b = tf.getBlock(x, y, z);
                    if (danrp408.twilight_world_variations.world.WorldTreeClearing.isForeignTreeBlock(b)) {
                        foreign++;
                        if (b == twilightforest.block.TFBlocks.log || b == Blocks.log || b == Blocks.log2) {
                            foreignLog++;
                        }
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLog) {
                        wtLog++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeLeaves) {
                        wtLeaves++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeFruit) {
                        wtFruit++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeGlowLog) {
                        wtGlowLog++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeHangingLeaves) {
                        wtHang++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeStairs) {
                        stairs++;
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.starBloom) {
                        starBloom++;
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.glowGrass) {
                        glowGrass++;
                    } else if (b == danrp408.twilight_world_variations.content.WorldTreeContent.moonLily) {
                        moonLily++;
                    } else if (b == Blocks.red_flower || b == Blocks.yellow_flower) {
                        vanillaFlowers++;
                    } else if (b == Blocks.glowstone) {
                        glow++;
                        if (y > maxY) {
                            maxY = y;
                        }
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv clearing] radius=%d centre=(%d,%d) chunks=%d foreignTreeBlocks=%d foreignLogs=%d worldTreeLog=%d worldTreeGlowLog=%d worldTreeLeaves=%d worldTreeFruit=%d worldTreeHangingLeaves=%d glowstone=%d maxY=%d worldTreeStairs=%d starBloom=%d glowGrass=%d moonLily=%d vanillaFlowers=%d",
                r, cx0, cz0, chunks, foreign, foreignLog, wtLog, wtGlowLog, wtLeaves, wtFruit, wtHang, glow, maxY,
                stairs, starBloom, glowGrass, moonLily, vanillaFlowers));
    }

    /** Diagnostic for the G14 World Tree entrance, spiral staircase in the trunk and first-limb tunnel. */
    private void entrance(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv entrance] centre=(0,0) baseY=0 no world");
            return;
        }
        int cx = danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreX();
        int cz = danrp408.twilight_world_variations.world.WorldTreeGenerator.getCentreZ();
        int baseY = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastBaseY();
        int ex = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastEntranceX();
        int ey = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastEntranceY();
        int ez = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastEntranceZ();
        int bx = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastBranchAirX();
        int by = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastBranchAirY();
        int bz = danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastBranchAirZ();
        ChunkProviderServer cps = tf.theChunkProviderServer;
        cps.provideChunk(cx >> 4, cz >> 4);
        Block e = tf.getBlock(ex, ey, ez);
        Block ef = tf.getBlock(ex, ey - 1, ez);
        Block b = tf.getBlock(bx, by, bz);
        Block bf = tf.getBlock(bx, by - 1, bz);
        int stairCount = 0;
        int stairYMin = 9999;
        int stairYMax = -1;
        int stairMetaMask = 0;
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = cz - 7; z <= cz + 7; z++) {
                for (int y = 1; y <= 250; y++) {
                    if (tf.getBlock(x, y, z) == danrp408.twilight_world_variations.content.WorldTreeContent.worldTreeStairs) {
                        stairCount++;
                        stairYMin = Math.min(stairYMin, y);
                        stairYMax = Math.max(stairYMax, y);
                        stairMetaMask |= (1 << (tf.getBlockMetadata(x, y, z) & 3));
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv entrance] centre=(%d,%d) baseY=%d entrance=(%d,%d,%d) entranceBlock=%s entranceFloor=%s branchTunnel=(%d,%d,%d) branchTunnelBlock=%s branchTunnelFloor=%s stairsFound=%d stairsRange=[%d..%d] stairsReported=%d stairsMetaMask=%d floraReported=%d",
                cx, cz, baseY, ex, ey, ez, e == null ? "null" : e.getUnlocalizedName(),
                ef == null ? "null" : ef.getUnlocalizedName(), bx, by, bz,
                b == null ? "null" : b.getUnlocalizedName(), bf == null ? "null" : bf.getUnlocalizedName(), stairCount,
                stairYMin, stairYMax, danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastStairsCount(),
                stairMetaMask, danrp408.twilight_world_variations.world.WorldTreeGenerator.getLastFloraPlaced()));
    }

    /** Diagnostic for the TF magic map icons in LIMITED_MAP: feature-chunk lookups and map data entries. */
    private void mapaudit(ICommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null || !(tf.provider.worldChunkMgr instanceof PresetBiomeManager)) {
            say(sender, "[twv mapaudit] manager=no featureChunks=0 added=0 mismatched=0 mapIcons=0 afterCheck=0");
            return;
        }
        PresetBiomeManager m = (PresetBiomeManager) tf.provider.worldChunkMgr;
        java.util.List<int[]> found = new java.util.ArrayList<int[]>();
        for (int cx = -48; cx <= 48; cx++) {
            for (int cz = -48; cz <= 48; cz++) {
                if (m.isInFeatureChunk(tf, cx << 4, cz << 4)) {
                    found.add(new int[] { cx, cz });
                }
            }
        }
        twilightforest.TFMagicMapData md = new twilightforest.TFMagicMapData("tvw_map_audit");
        md.scale = 4;
        md.xCenter = 0;
        md.zCenter = 0;
        md.dimension = (byte) TwilightForestMod.dimensionID;
        int added = 0;
        int mismatched = 0;
        int outOfRange = 0;
        StringBuilder mism = new StringBuilder();
        for (int[] c : found) {
            int cx = c[0];
            int cz = c[1];
            int bx = cx << 4;
            int bz = cz << 4;
            int relX = (bx - md.xCenter) >> md.scale;
            int relZ = (bz - md.zCenter) >> md.scale;
            if (relX < -64 || relX > 64 || relZ < -64 || relZ > 64) {
                outOfRange++;
            }
            twilightforest.TFFeature nearest = twilightforest.TFFeature.getNearestFeature(cx, cz, tf);
            twilightforest.TFFeature expected = m.getFeatureAt(bx, bz, tf);
            if (nearest != expected) {
                mismatched++;
                if (mism.length() < 200) {
                    mism.append("(").append(cx).append(",").append(cz).append(")exp=").append(expected.featureID)
                            .append("got=").append(nearest == null ? "null" : Integer.toString(nearest.featureID)).append(" ");
                }
            }
            md.addFeatureToMap(nearest, bx, bz, false);
            added++;
        }
        int mapIcons = md.featuresVisibleOnMap.size();
        int afterCheck = -1;
        String checkError = "none";
        try {
            md.checkExistingFeatures(tf);
            afterCheck = md.featuresVisibleOnMap.size();
        } catch (Throwable e) {
            checkError = e.toString();
        }
        say(sender, String.format(Locale.ROOT,
                "[twv mapaudit] manager=%s featureChunks=%d added=%d mismatched=%d outOfMapRange=%d mapIcons=%d afterCheck=%d checkError=%s",
                m.getClass().getSimpleName(), found.size(), added, mismatched, outOfRange, mapIcons, afterCheck,
                checkError));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < md.featuresVisibleOnMap.size() && i < 10; i++) {
            net.minecraft.world.storage.MapData.MapCoord mc = md.featuresVisibleOnMap.get(i);
            sb.append("[").append(mc.iconSize & 255).append("@").append((int) mc.centerX).append(",")
                    .append((int) mc.centerZ).append("] ");
        }
        say(sender, "[twv mapaudit] icons=" + sb.toString());
        if (mism.length() > 0) {
            say(sender, "[twv mapaudit] mismatches=" + mism.toString());
        }
        // Real TF updateMapData path with a fake player standing on the arrival spot near the centre.
        int realIcons = -1;
        String realErr = "none";
        StringBuilder realList = new StringBuilder();
        try {
            net.minecraftforge.common.util.FakePlayer fp = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(tf);
            fp.setPosition(3.0D, 33.0D, -10.0D);
            twilightforest.TFMagicMapData md2 = new twilightforest.TFMagicMapData("tvw_map_audit_real");
            md2.scale = 4;
            md2.xCenter = 0;
            md2.zCenter = 0;
            md2.dimension = (byte) TwilightForestMod.dimensionID;
            for (int tick = 0; tick < 96; tick++) {
                ((twilightforest.item.ItemTFMagicMap) twilightforest.item.TFItems.magicMap).updateMapData(tf, fp, md2);
            }
            realIcons = md2.featuresVisibleOnMap.size();
            for (int i = 0; i < md2.featuresVisibleOnMap.size() && i < 8; i++) {
                net.minecraft.world.storage.MapData.MapCoord mc = md2.featuresVisibleOnMap.get(i);
                realList.append("[").append(mc.iconSize & 255).append("@").append((int) mc.centerX).append(",")
                        .append((int) mc.centerZ).append("] ");
            }
        } catch (Throwable e) {
            realErr = e.toString();
        }
        say(sender, "[twv mapaudit] realUpdate icons=" + realIcons + " err=" + realErr + " list=" + realList.toString());
        // G16: simulate a magic map centred far away (2048, -2048), then apply the recentre fix.
        int farIcons = -1;
        int fixedIcons = -1;
        String farErr = "none";
        try {
            net.minecraftforge.common.util.FakePlayer fp = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(tf);
            fp.setPosition(3.0D, 33.0D, -10.0D);
            twilightforest.TFMagicMapData md3 = new twilightforest.TFMagicMapData("tvw_map_audit_far");
            md3.scale = 4;
            md3.xCenter = 2048;
            md3.zCenter = -2048;
            md3.dimension = (byte) TwilightForestMod.dimensionID;
            java.util.Arrays.fill(md3.colors, (byte) 1);
            for (int tick = 0; tick < 96; tick++) {
                ((twilightforest.item.ItemTFMagicMap) twilightforest.item.TFItems.magicMap).updateMapData(tf, fp, md3);
            }
            farIcons = md3.featuresVisibleOnMap.size();
            boolean changed = danrp408.twilight_world_variations.world.LimitedMapMagicMapFix.recenter(md3);
            int zeroColors = 0;
            for (int i = 0; i < md3.colors.length; i++) {
                if (md3.colors[i] != 0) zeroColors++;
            }
            for (int tick = 0; tick < 96; tick++) {
                ((twilightforest.item.ItemTFMagicMap) twilightforest.item.TFItems.magicMap).updateMapData(tf, fp, md3);
            }
            fixedIcons = md3.featuresVisibleOnMap.size();
            say(sender, "[twv mapaudit] recenterSim farIcons=" + farIcons + " changed=" + changed + " nonZeroColorsAfterClear=" + zeroColors + " centreAfter=(" + md3.xCenter + "," + md3.zCenter + ") fixedIcons=" + fixedIcons);
        } catch (Throwable e) {
            farErr = e.toString();
            say(sender, "[twv mapaudit] recenterSim error=" + farErr);
        }
    }

    /** G17 SKYLANDS audit: cell keep table, special cells with their guaranteed subsidiary spots, land/void samples and (optionally) structure generation checks. */
    private void skylands(ICommandSender sender, String[] args) {
        int searchRadius = args.length >= 2 ? parseIntBounded(sender, args[1], 0, 24) : 4;
        int verifyCount = args.length >= 3 ? parseIntBounded(sender, args[2], 0, 8) : 0;
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv skylands] cells=0 keptCells=0 vanishedCells=0 specialCells=0 specialSubsidiary=0 manager=no (Twilight Forest dimension unavailable)");
            return;
        }
        ChunkProviderServer cps = tf.theChunkProviderServer;
        IChunkProvider current = cps.currentChunkProvider;
        Object wm = tf.getWorldChunkManager();
        if (!(wm instanceof SkylandsBiomeManager)) {
            say(sender, String.format(Locale.ROOT,
                    "[tvw skylands] cells=0 keptCells=0 vanishedCells=0 specialCells=0 specialSubsidiary=0 manager=no wm=%s",
                    wm == null ? "null" : wm.getClass().getName()));
            return;
        }
        SkylandsBiomeManager m = (SkylandsBiomeManager) wm;
        int cells = 0;
        int keptCells = 0;
        int vanishedCells = 0;
        int specialCells = 0;
        int specialSubsidiary = 0;
        java.util.List<int[]> specials = new java.util.ArrayList<int[]>();
        int[] keptSampleCell = null;
        int[] vanishedSampleCell = null;
        for (int rx = -searchRadius; rx <= searchRadius; rx++) {
            for (int rz = -searchRadius; rz <= searchRadius; rz++) {
                SkylandsBiomeManager.CellInfo c = m.cellInfo(rx, rz);
                cells++;
                if (c.kept) {
                    keptCells++;
                } else {
                    vanishedCells++;
                }
                if (c.special) {
                    specialCells++;
                    if (c.subsidiaryFeatureId > 0) {
                        specialSubsidiary++;
                    }
                    specials.add(new int[] { rx, rz });
                } else if (c.kept && keptSampleCell == null) {
                    keptSampleCell = new int[] { rx, rz };
                } else if (!c.kept && vanishedSampleCell == null) {
                    vanishedSampleCell = new int[] { rx, rz };
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv skylands] cells=%d keptCells=%d vanishedCells=%d specialCells=%d specialSubsidiary=%d keepChance=%d%% searchRadius=%d manager=SkylandsBiomeManager",
                cells, keptCells, vanishedCells, specialCells, specialSubsidiary, m.getKeepChancePercent(), searchRadius));
        int shown = 0;
        for (int[] rc : specials) {
            if (shown++ >= 12) {
                break;
            }
            SkylandsBiomeManager.CellInfo c = m.cellInfo(rc[0], rc[1]);
            int mainLookup = TFFeature.getFeatureDirectlyAt(c.mainChunkX, c.mainChunkZ, tf).featureID;
            int subLookup = TFFeature.getFeatureDirectlyAt(c.subsidiaryChunkX, c.subsidiaryChunkZ, tf).featureID;
            say(sender, String.format(Locale.ROOT,
                    "[twv skylands] special cell=(%d,%d) mainFeature=%d mainLookup=%d mainChunk=(%d,%d) subsidiaryFeature=%d subsidiaryLookup=%d subsidiaryChunk=(%d,%d) kept=%s",
                    c.regionX, c.regionZ, c.originalFeatureId, mainLookup, c.mainChunkX, c.mainChunkZ,
                    c.subsidiaryFeatureId, subLookup, c.subsidiaryChunkX, c.subsidiaryChunkZ, c.kept));
        }
        if (keptSampleCell != null) {
            SkylandsBiomeManager.CellInfo c = m.cellInfo(keptSampleCell[0], keptSampleCell[1]);
            try {
                Chunk ch = cps.provideChunk(c.mainChunkX, c.mainChunkZ);
                if (ch != null) {
                    int[] st = scanChunkLand(ch);
                    say(sender, String.format(Locale.ROOT,
                            "[twv skylands] sample kind=kept cell=(%d,%d) feature=%d chunk=(%d,%d) nonAir=%d landColumns=%d minY=%d maxY=%d water=%d streamBiomeColumns=%d lakeBiomeColumns=%d",
                            c.regionX, c.regionZ, c.originalFeatureId, c.mainChunkX, c.mainChunkZ, st[0], st[1], st[2], st[3], st[4], st[5], st[6]));
                }
            } catch (RuntimeException e) {
                say(sender, "[twv skylands] sample kind=kept cell=(" + c.regionX + "," + c.regionZ + ") error="
                        + e.getClass().getName() + ": " + e.getMessage());
            }
        }
        if (vanishedSampleCell != null) {
            SkylandsBiomeManager.CellInfo c = m.cellInfo(vanishedSampleCell[0], vanishedSampleCell[1]);
            try {
                Chunk ch = cps.provideChunk(c.mainChunkX, c.mainChunkZ);
                if (ch != null) {
                    int[] st = scanChunkLand(ch);
                    int lookup = TFFeature.getFeatureDirectlyAt(c.mainChunkX, c.mainChunkZ, tf).featureID;
                    say(sender, String.format(Locale.ROOT,
                            "[twv skylands] sample kind=vanished cell=(%d,%d) feature=%d lookup=%d chunk=(%d,%d) nonAir=%d landColumns=%d minY=%d maxY=%d water=%d streamBiomeColumns=%d lakeBiomeColumns=%d",
                            c.regionX, c.regionZ, c.originalFeatureId, lookup, c.mainChunkX, c.mainChunkZ, st[0], st[1], st[2], st[3], st[4], st[5], st[6]));
                }
            } catch (RuntimeException e) {
                say(sender, "[twv skylands] sample kind=vanished cell=(" + c.regionX + "," + c.regionZ + ") error="
                        + e.getClass().getName() + ": " + e.getMessage());
            }
        }
        VariationChunkProvider wrapper = current instanceof VariationChunkProvider ? (VariationChunkProvider) current : null;
        if (verifyCount > 0 && wrapper != null) {
            int verified = 0;
            for (int[] rc : specials) {
                if (verified >= verifyCount) {
                    break;
                }
                verified++;
                SkylandsBiomeManager.CellInfo c = m.cellInfo(rc[0], rc[1]);
                String mainSbb = "none";
                String subSbb = "none";
                String err = "none";
                try {
                    populateForStructureCheck(cps, c.mainChunkX, c.mainChunkZ, wrapper);
                    StructureBoundingBox box = wrapper.getStructureBoxAt((c.mainChunkX << 4) + 8, (c.mainChunkZ << 4) + 8);
                    if (box != null) {
                        mainSbb = String.format(Locale.ROOT, "x[%d..%d]y[%d..%d]z[%d..%d]", box.minX, box.maxX, box.minY, box.maxY, box.minZ, box.maxZ);
                    }
                    populateForStructureCheck(cps, c.subsidiaryChunkX, c.subsidiaryChunkZ, wrapper);
                    StructureBoundingBox box2 = wrapper.getStructureBoxAt((c.subsidiaryChunkX << 4) + 8, (c.subsidiaryChunkZ << 4) + 8);
                    if (box2 != null) {
                        subSbb = String.format(Locale.ROOT, "x[%d..%d]y[%d..%d]z[%d..%d]", box2.minX, box2.maxX, box2.minY, box2.maxY, box2.minZ, box2.maxZ);
                    }
                } catch (RuntimeException e) {
                    err = e.getClass().getName() + ": " + e.getMessage();
                    LOGGER.error("[twv skylands] structure verification failed for special cell ({}, {})", rc[0], rc[1], e);
                }
                say(sender, String.format(Locale.ROOT,
                        "[twv skylands] verify cell=(%d,%d) mainFeature=%d mainChunk=(%d,%d) mainSBB=%s subsidiaryFeature=%d subsidiaryChunk=(%d,%d) subsidiarySBB=%s error=%s",
                        c.regionX, c.regionZ, c.originalFeatureId, c.mainChunkX, c.mainChunkZ, mainSbb,
                        c.subsidiaryFeatureId, c.subsidiaryChunkX, c.subsidiaryChunkZ, subSbb, err));
            }
        }
    }

    private static void populateForStructureCheck(ChunkProviderServer cps, int targetX, int targetZ, VariationChunkProvider wrapper) {
        int padding = 2;
        for (int dx = -padding; dx <= padding; dx++) {
            for (int dz = -padding; dz <= padding; dz++) {
                cps.provideChunk(targetX + dx, targetZ + dz);
            }
        }
        cps.populate(cps, targetX, targetZ);
        cps.provideChunk(targetX, targetZ);
    }

    /** Returns {nonAir, landColumns, minY, maxY, waterBlocks, streamBiomeColumns} for a chunk. */
    private static int[] scanChunkLand(Chunk ch) {
        int nonAir = 0;
        int landColumns = 0;
        int minY = 256;
        int maxY = -1;
        int water = 0;
        int streamBiomeColumns = 0;
        int lakeBiomeColumns = 0;
        byte streamId = (byte) TFBiomeBase.stream.biomeID;
        byte lakeId = (byte) TFBiomeBase.tfLake.biomeID;
        byte[] biomes = ch.getBiomeArray();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                boolean column = false;
                for (int y = 0; y <= 255; y++) {
                    Block b = ch.getBlock(lx, y, lz);
                    if (b == Blocks.air) {
                        continue;
                    }
                    nonAir++;
                    column = true;
                    if (b == Blocks.water) {
                        water++;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                    if (y > maxY) {
                        maxY = y;
                    }
                }
                if (column) {
                    landColumns++;
                }
                if (biomes != null && lz * 16 + lx < biomes.length) {
                    byte biomeId = biomes[lz * 16 + lx];
                    if (biomeId == streamId) {
                        streamBiomeColumns++;
                    } else if (biomeId == lakeId) {
                        lakeBiomeColumns++;
                    }
                }
            }
        }
        return new int[] { nonAir, landColumns, minY, maxY, water, streamBiomeColumns, lakeBiomeColumns };
    }

    /** Final Boss placeholder audit: /twv boss [gen|pregen|simulate|ticktest]. */
    private void boss(ICommandSender sender, String[] args) {
        String mode = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv boss] enabled=" + ModConfig.finalBossEnabled
                    + " gazeboFound=false gazebo=none reason=no-twilight-world");
            return;
        }
        if ("simulate".equals(mode)) {
            bossSimulate(sender, tf);
            return;
        }
        if ("pregen".equals(mode)) {
            String info = ModConfig.finalBossEnabled ? pregenFinalCastle(tf) : "skipped-disabled";
            say(sender, "[twv boss-pregen] enabled=" + ModConfig.finalBossEnabled + " gen=[" + info + "]");
            return;
        }
        if ("ticktest".equals(mode)) {
            bossTickTest(sender, tf);
            return;
        }
        String genInfo = "skipped";
        if ("gen".equals(mode) && ModConfig.finalBossEnabled) {
            genInfo = pregenFinalCastle(tf);
        }
        danrp408.twilight_world_variations.world.FinalBossPlaceholder.Result r =
                danrp408.twilight_world_variations.world.FinalBossPlaceholder.ensureFinalBoss(tf);
        String box = danrp408.twilight_world_variations.world.FinalBossPlaceholder.boxString(r.gazeboBox);
        String bossInfo = "none";
        if (r.bossEntity != null) {
            bossInfo = String.format(Locale.ROOT,
                    "bossEntityPos=(%.2f,%.2f,%.2f) bossName=\"%s\" bossHealth=%.1f bossMaxHealth=%.1f bossInsideGazebo=%s",
                    r.bossEntity.posX, r.bossEntity.posY, r.bossEntity.posZ, r.bossEntity.getCustomNameTag(),
                    r.bossEntity.getHealth(), r.bossEntity.getMaxHealth(), r.bossEntityInsideGazebo);
        }
        say(sender, String.format(Locale.ROOT,
                "[twv boss] enabled=%s gazeboFound=%s gazebo=%s signFound=%s sign=(%d,%d,%d) spawnerPos=(%d,%d,%d) spawnerBlock=%s tileEntity=%s tileEntityOk=%s placedNow=%s alreadyPlaced=%s bossEntityFound=%s %s reason=%s gen=[%s]",
                ModConfig.finalBossEnabled, r.gazeboFound, box, r.signFound, r.signX, r.signY, r.signZ, r.spawnerX,
                r.spawnerY, r.spawnerZ, r.spawnerBlock, r.tileEntityClass, r.tileEntityOk, r.placedNow, r.alreadyPlaced,
                r.bossEntityFound, bossInfo, r.reason, genInfo));
    }

    /** Force-generates the Final Castle area around its purple gazebo for LIMITED_MAP or SKYLANDS. Does not place anything itself. */
    private String pregenFinalCastle(WorldServer tf) {
        Object wm = tf.getWorldChunkManager();
        int castleX;
        int castleZ;
        String source;
        if (wm instanceof PresetBiomeManager) {
            net.minecraft.util.ChunkCoordinates cc = ((PresetBiomeManager) wm).getFinalCastleCentreBlock();
            if (cc == null) {
                return "no-final-castle-in-preset";
            }
            castleX = ((cc.posX + 127) >> 8) << 8;
            castleZ = ((cc.posZ + 127) >> 8) << 8;
            source = "LIMITED_MAP-preset";
        } else if (wm instanceof SkylandsBiomeManager) {
            SkylandsBiomeManager sky = (SkylandsBiomeManager) wm;
            SkylandsBiomeManager.CellInfo finalCell = null;
            for (int rx = -32; rx <= 32 && finalCell == null; rx++) {
                for (int rz = -32; rz <= 32; rz++) {
                    SkylandsBiomeManager.CellInfo c = sky.cellInfo(rx, rz);
                    if (c.special && c.originalFeatureId == 19) {
                        finalCell = c;
                        break;
                    }
                }
            }
            if (finalCell == null) {
                return "no-final-castle-special-cell-near-origin";
            }
            castleX = ((((finalCell.mainChunkX << 4) + 8) + 127) >> 8) << 8;
            castleZ = ((((finalCell.mainChunkZ << 4) + 8) + 127) >> 8) << 8;
            source = "SKYLANDS-special-cell(" + finalCell.regionX + "," + finalCell.regionZ + ")";
        } else {
            return "pregen-only-for-LIMITED_MAP-or-SKYLANDS";
        }
        int gcx = castleX >> 4;
        int gcz = castleZ >> 4;
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int pad = 3;
        int preFail = 0;
        int popFail = 0;
        for (int dx = -pad; dx <= pad; dx++) {
            for (int dz = -pad; dz <= pad; dz++) {
                try {
                    cps.provideChunk(gcx + dx, gcz + dz);
                } catch (RuntimeException e) {
                    preFail++;
                    LOGGER.error("[twv boss] pre-generation failed for chunk ({},{})", gcx + dx, gcz + dz, e);
                }
            }
        }
        for (int dx = -1; dx <= 0; dx++) {
            for (int dz = -1; dz <= 0; dz++) {
                try {
                    cps.populate(cps, gcx + dx, gcz + dz);
                } catch (RuntimeException e) {
                    popFail++;
                    LOGGER.error("[twv boss] populate failed for chunk ({},{})", gcx + dx, gcz + dz, e);
                }
            }
        }
        return String.format(Locale.ROOT,
                "source=%s castleCentre=(%d,%d) gazeboChunk=(%d,%d) preFailures=%d populateFailures=%d", source,
                castleX, castleZ, gcx, gcz, preFail, popFail);
    }

    /** Posts 40 FML ServerTickEvent END events with a temporary fake player in the Twilight dimension; reports whether the tick handler placed the spawner. */
    private void bossTickTest(ICommandSender sender, WorldServer tf) {
        if (!ModConfig.finalBossEnabled) {
            say(sender, "[twv boss-tick] enabled=false bus=FMLCommonHandler eventsPosted=0 spawnerPlacedByTick=false");
            return;
        }
        int posts = 40;
        net.minecraftforge.common.util.FakePlayer fake = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(tf);
        fake.dimension = TwilightForestMod.dimensionID;
        fake.setPosition(0.5D, 64.0D, 0.5D);
        MinecraftServer server = MinecraftServer.getServer();
        java.util.List playerList = server.getConfigurationManager().playerEntityList;
        boolean added = false;
        if (!playerList.contains(fake)) {
            playerList.add(fake);
            added = true;
        }
        try {
            for (int i = 0; i < posts; i++) {
                cpw.mods.fml.common.FMLCommonHandler.instance().bus().post(
                        new cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent(
                                cpw.mods.fml.common.gameevent.TickEvent.Phase.END));
            }
        } finally {
            if (added) {
                playerList.remove(fake);
            }
        }
        boolean placed = danrp408.twilight_world_variations.world.FinalBossWorldData.get(tf).spawnerPlaced;
        say(sender, "[twv boss-tick] enabled=true bus=FMLCommonHandler eventsPosted=" + posts
                + " spawnerPlacedByTick=" + placed);
    }

    /**
     * Test helper for the spawner's proximity trigger: puts a temporary fake player next to the
     * placed spawner block and lets the tile entity tick once. When the boss spawns, the spawner
     * block removes itself (like TF's other boss spawners). No fake player is left in the world.
     */
    private void bossSimulate(ICommandSender sender, WorldServer tf) {
        danrp408.twilight_world_variations.world.FinalBossPlaceholder.Result r =
                danrp408.twilight_world_variations.world.FinalBossPlaceholder.ensureFinalBoss(tf);
        int sx = r.spawnerX;
        int sy = r.spawnerY;
        int sz = r.spawnerZ;
        double approachX = sx + 0.5D;
        double approachY = sy - 1.0D;
        double approachZ = sz + 0.5D;
        boolean tileOk = r.tileEntityOk;
        boolean spawnerConsumed = false;
        boolean spawnedEntity = false;
        String reason;
        if (!ModConfig.finalBossEnabled) {
            reason = "disabled";
        } else if (!tileOk) {
            reason = "no-spawner-tile";
        } else {
            net.minecraftforge.common.util.FakePlayer fake = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(tf);
            fake.setPosition(approachX, approachY, approachZ);
            boolean added = false;
            try {
                java.util.List players = tf.playerEntities;
                if (!players.contains(fake)) {
                    players.add(fake);
                    added = true;
                }
                net.minecraft.tileentity.TileEntity te = tf.getTileEntity(sx, sy, sz);
                if (te instanceof danrp408.twilight_world_variations.tileentity.TileEntityFinalBossSpawner) {
                    ((danrp408.twilight_world_variations.tileentity.TileEntityFinalBossSpawner) te).updateEntity();
                }
            } finally {
                if (added) {
                    tf.playerEntities.remove(fake);
                }
            }
            spawnerConsumed = tf.getBlock(sx, sy, sz) == Blocks.air;
            spawnedEntity = danrp408.twilight_world_variations.world.FinalBossPlaceholder.findBoss(tf) != null;
            reason = spawnedEntity ? "approached-and-spawned" : (spawnerConsumed ? "spawner-consumed-but-no-boss" : "no-spawn");
        }
        danrp408.twilight_world_variations.entity.EntityFinalBoss boss =
                danrp408.twilight_world_variations.world.FinalBossPlaceholder.findBoss(tf);
        String bossInfo = "none";
        if (boss != null) {
            boolean inside = r.gazeboBox != null && boss.posX >= r.gazeboBox.minX && boss.posX <= r.gazeboBox.maxX + 1
                    && boss.posY >= r.gazeboBox.minY && boss.posY <= r.gazeboBox.maxY + 1
                    && boss.posZ >= r.gazeboBox.minZ && boss.posZ <= r.gazeboBox.maxZ + 1;
            bossInfo = String.format(Locale.ROOT,
                    "entityPos=(%.2f,%.2f,%.2f) entityName=\"%s\" health=%.1f maxHealth=%.1f insideGazebo=%s",
                    boss.posX, boss.posY, boss.posZ, boss.getCustomNameTag(), boss.getHealth(), boss.getMaxHealth(),
                    inside);
        }
        say(sender, String.format(Locale.ROOT,
                "[twv boss-sim] enabled=%s placed=%s tileEntityOk=%s spawnerPos=(%d,%d,%d) approachPos=(%.1f,%.1f,%.1f) spawnerConsumed=%s spawnedEntity=%s %s reason=%s",
                ModConfig.finalBossEnabled, r.placedNow || r.alreadyPlaced, tileOk, sx, sy, sz, approachX, approachY,
                approachZ, spawnerConsumed, spawnedEntity, bossInfo, reason));
    }

    /**
     * Audit helper for SKYLANDS: generates/populates chunks around a center chunk and reports
     * wood (log) connected components that have no solid non-wood neighbour anywhere (floating
     * tree parts / trees whose trunk lost its ground). Params: centerChunkX centerChunkZ radiusChunks.
     */
    private void skyfloat(ICommandSender sender, String[] args) {
        int centerX = args.length >= 2 ? parseIntBounded(sender, args[1], -30000, 30000) : 0;
        int centerZ = args.length >= 3 ? parseIntBounded(sender, args[2], -30000, 30000) : 0;
        int radius = args.length >= 4 ? parseIntBounded(sender, args[3], 0, 6) : 2;
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv skyfloat] centerChunk=(0,0) radius=0 woodBlocks=0 floatingComponents=0 floatingBlocks=0 error=no-twilight-world");
            return;
        }
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int popRadius = radius + 1;
        int popFailures = 0;
        for (int dx = -popRadius; dx <= popRadius; dx++) {
            for (int dz = -popRadius; dz <= popRadius; dz++) {
                try {
                    cps.provideChunk(centerX + dx, centerZ + dz);
                } catch (RuntimeException e) {
                    popFailures++;
                    LOGGER.error("[twv skyfloat] provide failed ({},{})", centerX + dx, centerZ + dz, e);
                }
            }
        }
        for (int dx = -popRadius; dx <= popRadius; dx++) {
            for (int dz = -popRadius; dz <= popRadius; dz++) {
                try {
                    cps.populate(cps, centerX + dx, centerZ + dz);
                } catch (RuntimeException e) {
                    popFailures++;
                    LOGGER.error("[twv skyfloat] populate failed ({},{})", centerX + dx, centerZ + dz, e);
                }
            }
        }
        int minX = (centerX - radius) << 4;
        int maxX = ((centerX + radius + 1) << 4) - 1;
        int minZ = (centerZ - radius) << 4;
        int maxZ = ((centerZ + radius + 1) << 4) - 1;
        java.util.HashSet<Long> wood = new java.util.HashSet<Long>();
        int outsideIslandWoodBlocks = 0;
        boolean skylandsManager = tf.getWorldChunkManager() instanceof SkylandsBiomeManager;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!tf.blockExists(x, 64, z)) {
                    continue;
                }
                boolean columnOnIsland = !skylandsManager || danrp408.twilight_world_variations.world.SkylandsTransformer.isColumnOnIsland(tf,
                        (SkylandsBiomeManager) tf.getWorldChunkManager(), x, z);
                for (int y = 0; y <= 255; y++) {
                    net.minecraft.block.Block b = tf.getBlock(x, y, z);
                    if (b != null && b.getMaterial() == net.minecraft.block.material.Material.wood) {
                        wood.add(encodePos(x, y, z));
                        if (!columnOnIsland) {
                            outsideIslandWoodBlocks++;
                        }
                    }
                }
            }
        }
        java.util.HashSet<Long> visited = new java.util.HashSet<Long>();
        int components = 0;
        int floatingComponents = 0;
        int floatingBlocks = 0;
        int boundaryComponents = 0;
        String sample = "";
        int[][] dirs = new int[26][3];
        int dirCount = 0;
        for (int ox = -1; ox <= 1; ox++) {
            for (int oy = -1; oy <= 1; oy++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (ox != 0 || oy != 0 || oz != 0) {
                        dirs[dirCount][0] = ox;
                        dirs[dirCount][1] = oy;
                        dirs[dirCount][2] = oz;
                        dirCount++;
                    }
                }
            }
        }
        for (Long start : wood) {
            if (visited.contains(start)) {
                continue;
            }
            components++;
            java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<Long>();
            java.util.ArrayList<Long> comp = new java.util.ArrayList<Long>();
            queue.add(start);
            visited.add(start);
            boolean grounded = false;
            boolean touchesBoundary = false;
            while (!queue.isEmpty()) {
                long key = queue.poll().longValue();
                comp.add(key);
                int x = decodeX(key);
                int y = decodeY(key);
                int z = decodeZ(key);
                if (x <= minX || x >= maxX || z <= minZ || z >= maxZ) {
                    touchesBoundary = true;
                }
                for (int[] d : dirs) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    int nz = z + d[2];
                    if (ny < 0 || ny > 255) {
                        continue;
                    }
                    net.minecraft.block.Block nb = tf.getBlock(nx, ny, nz);
                    if (nb != null && nb != Blocks.air && nb.getMaterial() != net.minecraft.block.material.Material.wood
                            && nb.isOpaqueCube()) {
                        grounded = true;
                    }
                    long nk = encodePos(nx, ny, nz);
                    if (wood.contains(nk) && visited.add(nk)) {
                        queue.add(nk);
                    }
                }
            }
            if (!grounded) {
                if (touchesBoundary) {
                    boundaryComponents++;
                } else {
                    floatingComponents++;
                    floatingBlocks += comp.size();
                    if (sample.length() < 520) {
                        long k = comp.get(0);
                        int kx = decodeX(k);
                        int ky = decodeY(k);
                        int kz = decodeZ(k);
                        net.minecraft.block.Block kb = tf.getBlock(kx, ky, kz);
                        String below = "?";
                        if (ky > 0) {
                            net.minecraft.block.Block bb = tf.getBlock(kx, ky - 1, kz);
                            below = bb == null ? "null" : bb.getUnlocalizedName();
                        }
                        sample += (sample.isEmpty() ? "" : "; ") + String.format(Locale.ROOT, "(%d,%d,%d)x%d[%s:%d below=%s]",
                                kx, ky, kz, comp.size(), kb == null ? "null" : kb.getUnlocalizedName(), tf.getBlockMetadata(kx, ky, kz), below);
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv skyfloat] centerChunk=(%d,%d) radius=%d popRadius=%d woodBlocks=%d outsideIslandWoodBlocks=%d woodComponents=%d floatingComponents=%d floatingBlocks=%d boundaryUnchecked=%d popFailures=%d sample=[%s]",
                centerX, centerZ, radius, popRadius, wood.size(), outsideIslandWoodBlocks, components, floatingComponents, floatingBlocks,
                boundaryComponents, popFailures, sample));
    }

    private static long encodePos(int x, int y, int z) {
        return ((long) (x + 30000000) << 34) | ((long) (z + 30000000) << 8) | (long) y;
    }

    private static int decodeX(long k) {
        return (int) (k >> 34) - 30000000;
    }

    private static int decodeZ(long k) {
        return (int) ((k >> 8) & 0x3FFFFFFL) - 30000000;
    }

    private static int decodeY(long k) {
        return (int) (k & 0xFFL);
    }

    /**
     * Audit helper for SKYLANDS: generates/populates chunks and reports small solid components
     * (<= 250 blocks, 26-connected over all non-air blocks) that do not touch the scan boundary,
     * e.g. floating stone/cobblestone ruin parts or stray decoration blocks below an island.
     * Params: centerChunkX centerChunkZ radiusChunks.
     */
    private void floatall(ICommandSender sender, String[] args) {
        int centerX = args.length >= 2 ? parseIntBounded(sender, args[1], -30000, 30000) : 0;
        int centerZ = args.length >= 3 ? parseIntBounded(sender, args[2], -30000, 30000) : 0;
        int radius = args.length >= 4 ? parseIntBounded(sender, args[3], 0, 4) : 2;
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv floatall] centerChunk=(0,0) radius=0 error=no-twilight-world");
            return;
        }
        ChunkProviderServer cps = tf.theChunkProviderServer;
        int popRadius = radius + 1;
        int popFailures = 0;
        for (int dx = -popRadius; dx <= popRadius; dx++) {
            for (int dz = -popRadius; dz <= popRadius; dz++) {
                try {
                    cps.provideChunk(centerX + dx, centerZ + dz);
                } catch (RuntimeException e) {
                    popFailures++;
                    LOGGER.error("[twv floatall] provide failed ({},{})", centerX + dx, centerZ + dz, e);
                }
            }
        }
        for (int dx = -popRadius; dx <= popRadius; dx++) {
            for (int dz = -popRadius; dz <= popRadius; dz++) {
                try {
                    cps.populate(cps, centerX + dx, centerZ + dz);
                } catch (RuntimeException e) {
                    popFailures++;
                    LOGGER.error("[twv floatall] populate failed ({},{})", centerX + dx, centerZ + dz, e);
                }
            }
        }
        int minX = (centerX - radius) << 4;
        int maxX = ((centerX + radius + 1) << 4) - 1;
        int minZ = (centerZ - radius) << 4;
        int maxZ = ((centerZ + radius + 1) << 4) - 1;
        java.util.HashSet<Long> blocks = new java.util.HashSet<Long>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!tf.blockExists(x, 64, z)) {
                    continue;
                }
                for (int y = 1; y <= 255; y++) {
                    net.minecraft.block.Block b = tf.getBlock(x, y, z);
                    if (b != null && b != Blocks.air) {
                        blocks.add(encodePos(x, y, z));
                    }
                }
            }
        }
        int[][] dirs = new int[26][3];
        int dirCount = 0;
        for (int ox = -1; ox <= 1; ox++) {
            for (int oy = -1; oy <= 1; oy++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (ox != 0 || oy != 0 || oz != 0) {
                        dirs[dirCount][0] = ox;
                        dirs[dirCount][1] = oy;
                        dirs[dirCount][2] = oz;
                        dirCount++;
                    }
                }
            }
        }
        java.util.HashSet<Long> visited = new java.util.HashSet<Long>();
        int components = 0;
        int smallDetached = 0;
        int smallDetachedBlocks = 0;
        int largest = 0;
        String sample = "";
        for (Long start : blocks) {
            if (visited.contains(start)) {
                continue;
            }
            components++;
            java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<Long>();
            java.util.ArrayList<Long> comp = new java.util.ArrayList<Long>();
            queue.add(start);
            visited.add(start);
            boolean touchesBoundary = false;
            while (!queue.isEmpty()) {
                long key = queue.poll().longValue();
                comp.add(key);
                int x = decodeX(key);
                int y = decodeY(key);
                int z = decodeZ(key);
                if (x <= minX || x >= maxX || z <= minZ || z >= maxZ) {
                    touchesBoundary = true;
                }
                for (int d = 0; d < dirCount; d++) {
                    int nx = x + dirs[d][0];
                    int ny = y + dirs[d][1];
                    int nz = z + dirs[d][2];
                    if (ny < 1 || ny > 255) {
                        continue;
                    }
                    long nk = encodePos(nx, ny, nz);
                    if (blocks.contains(nk) && visited.add(nk)) {
                        queue.add(nk);
                    }
                }
            }
            if (!touchesBoundary) {
                if (comp.size() > largest) {
                    largest = comp.size();
                }
                if (comp.size() <= 250) {
                    smallDetached++;
                    smallDetachedBlocks += comp.size();
                    if (sample.length() < 1400 && smallDetached <= 8) {
                        long k0 = comp.get(0);
                        // count block types of this component
                        java.util.HashMap<String, Integer> types = new java.util.HashMap<String, Integer>();
                        for (Long ck : comp) {
                            int bx = decodeX(ck);
                            int by = decodeY(ck);
                            int bz = decodeZ(ck);
                            net.minecraft.block.Block bb = tf.getBlock(bx, by, bz);
                            String name = (bb == null ? "null" : bb.getUnlocalizedName());
                            Integer oldCount = types.get(name);
                            types.put(name, oldCount == null ? 1 : oldCount + 1);
                        }
                        String tl = types.toString();
                        if (tl.length() > 140) {
                            tl = tl.substring(0, 140) + "...";
                        }
                        long low = k0;
                        for (Long ck : comp) {
                            if (decodeY(ck) < decodeY(low)) {
                                low = ck;
                            }
                        }
                        StringBuilder col = new StringBuilder();
                        int lx0 = decodeX(low);
                        int lz0 = decodeZ(low);
                        for (int yy = decodeY(low); yy >= 0 && yy >= decodeY(low) - 14; yy--) {
                            net.minecraft.block.Block cb = tf.getBlock(lx0, yy, lz0);
                            col.append(lx0 == lx0 ? (yy + ":" + (cb == null ? "null" : cb.getUnlocalizedName()) + " ") : "");
                        }
                        sample += (sample.isEmpty() ? "" : "; ") + String.format(Locale.ROOT, "(%d,%d,%d)x%d%s lowest=(%d,%d,%d) column=[%s]",
                                decodeX(k0), decodeY(k0), decodeZ(k0), comp.size(), tl, lx0, decodeY(low), lz0, col.toString().trim());
                    }
                }
            }
        }
        say(sender, String.format(Locale.ROOT,
                "[twv floatall] centerChunk=(%d,%d) radius=%d blocks=%d components=%d smallDetached=%d smallDetachedBlocks=%d largestDetached=%d popFailures=%d sample=[%s]",
                centerX, centerZ, radius, blocks.size(), components, smallDetached, smallDetachedBlocks, largest,
                popFailures, sample));
    }

    // ---------------------------------------------------------------------
    // High-version Naga skills test helper (/twv nagastun <mode>)
    // ---------------------------------------------------------------------
    private static net.minecraft.entity.player.EntityPlayer twvNagaTestPlayer;
    private static twilightforest.entity.boss.EntityTFNaga twvNagaTestNaga;
    private static double twvNagaStartX;
    private static double twvNagaStartY;
    private static double twvNagaStartZ;
    private static float twvNagaStartHealth;
    private static String twvNagaTestMode = "none";

    private static String twvFmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String twvFmt3(double x, double y, double z) {
        return String.format(Locale.ROOT, "(%.3f,%.3f,%.3f)", x, y, z);
    }

    private static String twvNagaStateName(twilightforest.entity.boss.EntityTFNaga naga) {
        danrp408.twilight_world_variations.world.NagaSkillHandler.NagaState st =
                danrp408.twilight_world_variations.world.NagaSkillHandler.getState(naga);
        return st == null ? "ORIGINAL" : st.state.name();
    }

    /**
     * Server-side integration test helper for the Naga skills. Modes:
     *   setup / setupcharge : normal charge into a Tinkers' Defense shield block
     *   setupangry          : angry charge into a Tinkers' Defense shield block
     *   setupgaze           : player standing on a stone platform high above the Naga, gaze/crumble
     *   setupregen          : Naga at 83 health with 600 ticks since damage, regeneration + segment regrowth
     *   chance              : prints the high-version angry-charge probability at several health ratios
     *   status / cleanup
     */
    private void nagastun(ICommandSender sender, String[] args) {
        String mode = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "status";
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer tf = server.worldServerForDimension(TwilightForestMod.dimensionID);
        if (tf == null) {
            say(sender, "[twv nagastun-status] found=false error=no-twilight-world");
            return;
        }
        if ("dmghead".equals(mode) || "dmgbody".equals(mode)) {
            if (twvNagaTestNaga == null || twvNagaTestPlayer == null) {
                say(sender, "[twv nagastun-dmg] result=no-test-entities");
                return;
            }
            net.minecraft.entity.player.EntityPlayer dmgPlayer = twvNagaTestPlayer;
            dmgPlayer.setHealth(dmgPlayer.getMaxHealth());
            dmgPlayer.hurtResistantTime = 0;
            dmgPlayer.setAbsorptionAmount(0.0F);
            float before = dmgPlayer.getHealth();
            boolean hit = "dmghead".equals(mode)
                    ? danrp408.twilight_world_variations.world.NagaSkillHandler.debugHeadAttackForTest(twvNagaTestNaga, dmgPlayer)
                    : danrp408.twilight_world_variations.world.NagaSkillHandler.debugBodyAttackForTest(twvNagaTestNaga, dmgPlayer);
            float after = dmgPlayer.getHealth();
            say(sender, String.format(Locale.ROOT,
                    "[twv nagastun-dmg] kind=%s difficulty=%s result=%s healthBefore=%.1f healthAfter=%.1f loss=%.1f source=mob",
                    "dmghead".equals(mode) ? "head" : "body", tf.difficultySetting.name(),
                    Boolean.valueOf(hit), before, after, before - after));
            return;
        }
        if ("hit".equals(mode)) {
            if (twvNagaTestNaga == null || twvNagaTestPlayer == null) {
                say(sender, "[twv nagastun-hit] result=no-test-entities");
                return;
            }
            float before = twvNagaTestNaga.getHealth();
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new net.minecraftforge.event.entity.player.AttackEntityEvent(twvNagaTestPlayer, twvNagaTestNaga));
            boolean hit = twvNagaTestNaga.attackEntityFrom(
                    net.minecraft.util.DamageSource.causePlayerDamage(twvNagaTestPlayer), 10.0F);
            float after = twvNagaTestNaga.getHealth();
            say(sender, String.format(Locale.ROOT,
                    "[twv nagastun-hit] result=%s healthBefore=%.1f healthAfter=%.1f nagaHasHome=%s nagaHomeY=%d playerY=%.1f nagaAnywhereDamageConfig=%s",
                    Boolean.valueOf(hit), before, after, Boolean.valueOf(twvNagaTestNaga.hasHome()),
                    twvNagaTestNaga.getHomePosition().posY,
                    twvNagaTestPlayer.posY, Boolean.valueOf(ModConfig.nagaAnywhereDamageEnabled)));
            return;
        }
        if ("tfruleoff".equals(mode) || "tfruleon".equals(mode)) {
            tf.getGameRules().setOrCreateGameRule("mobGriefing", "tfruleon".equals(mode) ? "true" : "false");
            WorldServer overworld = server.worldServerForDimension(0);
            say(sender, String.format(Locale.ROOT,
                    "[twv nagastun-rule] tfMobGriefing=%s owMobGriefing=%s nagaGriefingConfig=%s",
                    Boolean.valueOf(tf.getGameRules().getGameRuleBooleanValue("mobGriefing")),
                    Boolean.valueOf(overworld != null && overworld.getGameRules().getGameRuleBooleanValue("mobGriefing")),
                    Boolean.valueOf(ModConfig.nagaGriefingEnabled)));
            return;
        }
        if ("cleanup".equals(mode)) {
            boolean removedNaga = false;
            boolean removedPlayer = false;
            try {
                if (twvNagaTestNaga != null) {
                    twvNagaTestNaga.setDead();
                    removedNaga = true;
                }
            } catch (Throwable t) {
                LOGGER.warn("[twv nagastun] cleanup naga: {}", t.toString());
            }
            try {
                if (twvNagaTestPlayer != null) {
                    danrp408.twilight_world_variations.world.NagaSkillHandler
                            .clearShieldLockoutForTest(twvNagaTestPlayer);
                    tf.playerEntities.remove(twvNagaTestPlayer);
                    twvNagaTestPlayer.setDead();
                    removedPlayer = true;
                }
            } catch (Throwable t) {
                LOGGER.warn("[twv nagastun] cleanup player: {}", t.toString());
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (tf.getBlock(dx, 111, dz) == Blocks.stone) {
                        tf.setBlock(dx, 111, dz, Blocks.air, 0, 2);
                    }
                }
            }
            // Remove the auto-threshold test platform at y=99.
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 4; dz++) {
                    if (tf.getBlock(dx, 99, dz) == Blocks.stone) {
                        tf.setBlock(dx, 99, dz, Blocks.air, 0, 2);
                    }
                }
            }
            // Remove the charge-breaking test wall at z=8 (if any blocks remain).
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 100; dy <= 102; dy++) {
                    net.minecraft.block.Block b = tf.getBlock(dx, dy, 8);
                    if (b == Blocks.stone || b == Blocks.obsidian) {
                        tf.setBlock(dx, dy, 8, Blocks.air, 0, 2);
                    }
                }
            }
            twvNagaTestNaga = null;
            twvNagaTestPlayer = null;
            twvNagaTestMode = "none";
            say(sender, "[twv nagastun-cleanup] removedNaga=" + removedNaga + " removedTestPlayer=" + removedPlayer);
            return;
        }
        if ("status".equals(mode)) {
            twilightforest.entity.boss.EntityTFNaga naga = twvNagaTestNaga;
            net.minecraft.entity.player.EntityPlayer player = twvNagaTestPlayer;
            if (naga == null || player == null) {
                say(sender, "[twv nagastun-status] found=false");
                say(sender, "[twv nagastun-status] found=false");
                return;
            }
            danrp408.twilight_world_variations.world.NagaSkillHandler.NagaState st =
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getState(naga);
            ItemStack offhand = danrp408.twilight_world_variations.world.NagaSkillHandler.getOffhandItem(player);
            int footX = (int) Math.floor(player.posX);
            int footY = (int) Math.floor(player.boundingBox.minY - 0.01D);
            int footZ = (int) Math.floor(player.posZ);
            net.minecraft.block.Block footBlock = tf.getBlock(footX, footY, footZ);
            net.minecraft.block.Block wallProbe100 = tf.getBlock(0, 100, 8);
            net.minecraft.block.Block wallProbe101 = tf.getBlock(0, 101, 8);
            net.minecraft.block.Block wallProbe102 = tf.getBlock(0, 102, 8);
            say(sender, String.format(Locale.ROOT,
                    "[twv nagastun-status] found=true mode=%s enabled=[charge=%s,gaze=%s,regen=%s,angry=%s] nagaGriefingConfig=%s state=%s stateCounter=%d angryChosen=%s stunned=%s stunTicks=%d nagaHealth=%.1f nagaStartHealth=%.1f nagaDisplacement=%s nagaPos=%s nagaBB=%s nagaNoClip=%s nagaYaw=%.1f nagaTicksExisted=%d nagaSegments=%d nagaLoaded=%s nagaIsDead=%s worldTime=%d critRings=%d angryBursts=%d blocksDestroyed=%d mobGriefingTF=%s mobGriefingOW=%s chargeShieldStuns=%d angryShieldBreaks=%d playerHealth=%.1f shieldRawDamage=%d shieldRawTotal=%d shieldLockoutTicks=%d shieldBlocking=%s playerVelocity=%s playerPos=%s footBlock=%s wallProbe=%s/%s/%s nagaHome=(%d,%d,%d) nagaAnywhereDamageConfig=%s target=%s",
                    twvNagaTestMode, ModConfig.nagaChargeEnabled, ModConfig.nagaGazeEnabled,
                    ModConfig.nagaRegenerationEnabled, ModConfig.nagaAngryChargeEnabled,
                    ModConfig.nagaGriefingEnabled,
                    twvNagaStateName(naga), st == null ? -1 : st.stateCounter,
                    st != null && st.angryChosen, danrp408.twilight_world_variations.world.NagaSkillHandler.isStunned(naga),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getStunTicks(naga),
                    naga.getHealth(), twvNagaStartHealth,
                    twvFmt3(naga.posX - twvNagaStartX, naga.posY - twvNagaStartY, naga.posZ - twvNagaStartZ),
                    twvFmt3(naga.posX, naga.posY, naga.posZ),
                    String.format(Locale.ROOT, "(%.2f,%.2f,%.2f..%.2f,%.2f,%.2f)", naga.boundingBox.minX,
                            naga.boundingBox.minY, naga.boundingBox.minZ, naga.boundingBox.maxX,
                            naga.boundingBox.maxY, naga.boundingBox.maxZ), naga.noClip,
                    naga.rotationYaw, naga.ticksExisted,
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getSegmentCount(naga),
                    naga.worldObj.loadedEntityList.contains(naga), naga.isDead, tf.getTotalWorldTime(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getCritRingsSpawned(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getAngryParticleBursts(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getBlocksDestroyed(),
                    Boolean.valueOf(tf.getGameRules().getGameRuleBooleanValue("mobGriefing")),
                    Boolean.valueOf(server.worldServers[0].getGameRules().getGameRuleBooleanValue("mobGriefing")),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getChargeShieldStuns(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getAngryShieldBreaks(),
                    player.getHealth(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getToolRawDamage(offhand),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getToolTotalDurability(offhand),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getShieldLockoutTicks(player),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.isBlockingWithTinkersShield(player),
                    twvFmt3(player.motionX, player.motionY, player.motionZ),
                    twvFmt3(player.posX, player.posY, player.posZ),
                    footBlock == null ? "null" : footBlock.getUnlocalizedName(),
                    wallProbe100 == null ? "null" : wallProbe100.getUnlocalizedName(),
                    wallProbe101 == null ? "null" : wallProbe101.getUnlocalizedName(),
                    wallProbe102 == null ? "null" : wallProbe102.getUnlocalizedName(),
                    naga.getHomePosition().posX, naga.getHomePosition().posY, naga.getHomePosition().posZ,
                    Boolean.valueOf(ModConfig.nagaAnywhereDamageEnabled),
                    st == null || st.target == null ? "none" : st.target.getCommandSenderName()));
            return;
        }
        if ("chance".equals(mode)) {
            try {
                twilightforest.entity.boss.EntityTFNaga temp = new twilightforest.entity.boss.EntityTFNaga(tf);
                StringBuilder sb = new StringBuilder();
                float max = temp.getMaxHealth();
                float[] ratios = new float[] { 1.0F, 0.8F, 0.75F, 0.6F, 0.5F, 0.3F, 0.1F };
                for (float ratio : ratios) {
                    temp.setHealth(max * ratio);
                    sb.append(String.format(Locale.ROOT, " %.2f->%.3f", ratio,
                            danrp408.twilight_world_variations.world.NagaSkillHandler.getAngryChargeChance(temp)));
                }
                say(sender, "[twv nagastun-chance] maxHealth=" + twvFmt(max) + " difficulty="
                        + tf.difficultySetting + " chances(healthRatio->chance)=" + sb.toString().trim());
            } catch (Throwable t) {
                say(sender, "[twv nagastun-chance] error=" + t.toString());
            }
            return;
        }
        try {
            // clean previous test entities
            if (twvNagaTestNaga != null) {
                twvNagaTestNaga.setDead();
                twvNagaTestNaga = null;
            }
            if (twvNagaTestPlayer != null) {
                tf.playerEntities.remove(twvNagaTestPlayer);
                twvNagaTestPlayer.setDead();
                twvNagaTestPlayer = null;
            }
            if (!ModConfig.nagaChargeEnabled && !ModConfig.nagaGazeEnabled && !ModConfig.nagaRegenerationEnabled
                    && !ModConfig.nagaAngryChargeEnabled) {
                say(sender, "[twv nagastun-setup] result=unavailable reason=all-naga-skills-disabled");
                return;
            }
            tf.getChunkFromChunkCoords(0, 0);
            for (int ccx = -2; ccx <= 2; ccx++) {
                for (int ccz = -2; ccz <= 2; ccz++) {
                    try {
                        tf.theChunkProviderServer.provideChunk(ccx, ccz);
                    } catch (RuntimeException t) {
                        LOGGER.warn("[tvw nagastun] could not load chunk ({},{}): {}", ccx, ccz, t.toString());
                    }
                }
            }
            boolean shieldMode = "setup".equals(mode) || "setupcharge".equals(mode) || "setupangry".equals(mode)
                    || "setupmelee".equals(mode) || "setupautolow".equals(mode) || "setupautohigh".equals(mode);
            net.minecraft.entity.player.EntityPlayerMP player;
            twilightforest.entity.boss.EntityTFNaga naga;
            if ("setupgaze".equals(mode)) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        tf.setBlock(dx, 111, dz, Blocks.stone, 0, 2);
                    }
                }
                player = twvCreateTestPlayer(server, tf, 0.5D, 112.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 2.5D, 100.0D, 0.5D);
                twvNagaTestMode = "gaze";
                NagaSkillHandlerDebugProxy.debugForceGaze(naga, player);
            } else if ("setupregen".equals(mode)) {
                player = twvCreateTestPlayer(server, tf, 6.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 0.5D);
                naga.setHealth(83.0F);
                naga.ticksSinceDamaged = 600;
                twvNagaTestMode = "regen";
            } else if ("setupnature".equals(mode)) {
                // Natural AI cycle on the ground near the test arena floor: CIRCLE -> INTIMIDATE -> CHARGE.
                player = twvCreateTestPlayer(server, tf, 0.5D, 37.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 37.0D, 8.5D);
                naga.rotationYaw = 180.0F;
                naga.renderYawOffset = 180.0F;
                twvNagaTestMode = "nature";
            } else if ("setupmelee".equals(mode)) {
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 2.5D);
                twvNagaTestMode = "melee";
            } else if ("setupbreak".equals(mode)) {
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 10.5D);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = 100; dy <= 102; dy++) {
                        tf.setBlock(dx, dy, 8, (dx == 0 && dy == 100) ? Blocks.obsidian : Blocks.stone, 0, 2);
                    }
                }
                twvNagaTestMode = "break";
                danrp408.twilight_world_variations.world.NagaSkillHandler.debugForceCharge(naga, false);
            } else if ("setupautolow".equals(mode) || "setupautohigh".equals(mode)) {
                // Let the real health-threshold rule choose the charge type after the intimidate pause:
                // autolow = 74% health (below 75%) -> must be angry; autohigh = exactly 75% -> normal.
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 3.5D);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 4; dz++) {
                        tf.setBlock(dx, 99, dz, Blocks.stone, 0, 2);
                    }
                }
                float healthFraction = "setupautolow".equals(mode) ? 0.74F : 0.75F;
                naga.setHealth(naga.getMaxHealth() * healthFraction);
                twvNagaTestMode = "setupautolow".equals(mode) ? "autolow" : "autohigh";
            } else if ("setuphome".equals(mode)) {
                // Reproduce a natural courtyard Naga whose TF home is above the arena floor:
                // the Naga/player stand on a platform at y=100 while home is set to y=110.
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 3.5D);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 4; dz++) {
                        tf.setBlock(dx, 99, dz, Blocks.stone, 0, 2);
                    }
                }
                naga.setHomeArea(0, 110, 0, 46);
                twvNagaTestMode = "home";
            } else if ("setuphit".equals(mode)) {
                // No shield, no nearby Naga AI: used with dmghead/dmgbody to verify damage types/values.
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 20.5D);
                twvNagaTestMode = "hitdmg";
            } else {
                player = twvCreateTestPlayer(server, tf, 0.5D, 100.0D, 0.5D, 0.0F);
                naga = twvSpawnTestNaga(tf, 0.5D, 100.0D, 3.5D);
                twvNagaTestMode = "setupangry".equals(mode) ? "angry" : "charge";
            }
            twvNagaTestPlayer = player;
            twvNagaTestNaga = naga;
            twvNagaStartX = naga.posX;
            twvNagaStartY = naga.posY;
            twvNagaStartZ = naga.posZ;
            twvNagaStartHealth = naga.getHealth();
            if (shieldMode) {
                ItemStack shield = danrp408.twilight_world_variations.world.NagaSkillHandler.createTestTinkersShield();
                if (shield == null) {
                    say(sender, "[twv nagastun-setup] result=unavailable reason=tinkers-defense-not-loaded");
                    return;
                }
                boolean offhandSet = danrp408.twilight_world_variations.world.NagaSkillHandler.setPlayerOffhandForTest(player, shield);
                boolean blockingSet = danrp408.twilight_world_variations.world.NagaSkillHandler.setPlayerShieldBlockingForTest(player, true);
                if (!offhandSet || !blockingSet) {
                    say(sender, "[twv nagastun-setup] result=unavailable reason=battlegear2-backhand-not-ready offhandSet="
                            + offhandSet + " blockingSet=" + blockingSet);
                    return;
                }
                if ("setupautolow".equals(mode) || "setupautohigh".equals(mode)) {
                    danrp408.twilight_world_variations.world.NagaSkillHandler.debugForceIntimidateAuto(naga, player);
                } else if (!"setupmelee".equals(mode)) {
                    boolean angry = "setupangry".equals(mode);
                    danrp408.twilight_world_variations.world.NagaSkillHandler.debugForceCharge(naga, angry);
                }
            }
            danrp408.twilight_world_variations.world.NagaSkillHandler.NagaState st =
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getState(naga);
            say(sender, String.format(Locale.ROOT,
                    "[twv nagastun-setup] result=ran mode=%s spawned=%s state=%s nagaHealthBefore=%.1f playerHealthBefore=%.1f shieldRawDamageBefore=%d nagaPos=%s playerPos=%s",
                    twvNagaTestMode, naga != null, st == null ? "none" : st.state.name(), twvNagaStartHealth,
                    player.getHealth(),
                    danrp408.twilight_world_variations.world.NagaSkillHandler.getToolRawDamage(
                            danrp408.twilight_world_variations.world.NagaSkillHandler.getOffhandItem(player)),
                    twvFmt3(naga.posX, naga.posY, naga.posZ), twvFmt3(player.posX, player.posY, player.posZ)));
        } catch (Throwable t) {
            LOGGER.error("[tvw nagastun] setup failed", t);
            say(sender, "[twv nagastun-setup] result=error error=" + t.getClass().getName() + ": " + t.getMessage());
        }
    }

    /** Thin proxy to keep the command code readable when calling the new Naga controller hooks. */
    private static final class NagaSkillHandlerDebugProxy {
        static void debugForceGaze(twilightforest.entity.boss.EntityTFNaga naga,
                net.minecraft.entity.player.EntityPlayer player) {
            danrp408.twilight_world_variations.world.NagaSkillHandler.debugForceGaze(naga, player);
        }
    }

    private static net.minecraft.entity.player.EntityPlayerMP twvCreateTestPlayer(MinecraftServer server, WorldServer tf,
            double x, double y, double z, float yaw) {
        net.minecraft.entity.player.EntityPlayerMP player = new net.minecraft.entity.player.EntityPlayerMP(server, tf,
                new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-0000000003a3"), "twvNagaTest"),
                new net.minecraft.server.management.ItemInWorldManager(tf));
        player.dimension = TwilightForestMod.dimensionID;
        player.setLocationAndAngles(x, y, z, yaw, 0.0F);
        player.rotationYawHead = yaw;
        player.renderYawOffset = yaw;
        player.setHealth(player.getMaxHealth());
        try {
            for (java.lang.reflect.Field field : player.getClass().getDeclaredFields()) {
                if (field.getType() == int.class
                        && (field.getName().equals("field_147101_bU")
                                || field.getName().toLowerCase(Locale.ROOT).contains("invulnerabledimension"))) {
                    field.setAccessible(true);
                    field.setInt(player, 0);
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("[tvw nagastun] could not clear player spawn invulnerability: {}", t.toString());
        }
        if (!tf.playerEntities.contains(player)) {
            tf.playerEntities.add(player);
        }
        return player;
    }

    private static twilightforest.entity.boss.EntityTFNaga twvSpawnTestNaga(WorldServer tf, double x, double y, double z) {
        twilightforest.entity.boss.EntityTFNaga naga = new twilightforest.entity.boss.EntityTFNaga(tf);
        naga.setLocationAndAngles(x, y, z, 180.0F, 0.0F);
        naga.setHomeArea(0, 100, 0, 46);
        tf.spawnEntityInWorld(naga);
        return naga;
    }

    private static String t(String key, Object... args) {
        String pattern = StatCollector.translateToLocal(key);
        return args.length == 0 ? pattern : String.format(Locale.ROOT, pattern, args);
    }

    private static void say(ICommandSender sender, String line) {
        sender.addChatMessage(new ChatComponentText(line));
        LOGGER.info("[twv] {}", line);
    }
}
