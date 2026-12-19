package danrp408.twilight_world_variations.content;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.common.registry.GameRegistry;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.block.BlockWorldTreeLeaves;
import danrp408.twilight_world_variations.block.BlockWorldTreeFruit;
import danrp408.twilight_world_variations.block.BlockWorldTreeHangingLeaves;
import danrp408.twilight_world_variations.block.BlockWorldTreeLog;
import danrp408.twilight_world_variations.block.BlockWorldTreePlanks;
import danrp408.twilight_world_variations.block.BlockWorldTreeFlower;
import danrp408.twilight_world_variations.block.BlockWorldTreeStairs;
import danrp408.twilight_world_variations.block.BlockWorldTreeTallFlower;

/**
 * Registers the World Tree block and item family:
 * <ul>
 *   <li>World Tree log (bark-covered) and stripped World Tree log, six-sided rotated pillars;</li>
 *   <li>World Tree planks;</li>
 *   <li>World Tree leaves;</li>
 *   <li>World Tree bark (item, obtained by stripping a log with an axe);</li>
 * </ul>
 * and the crafting recipes: logs/stripped logs to planks, planks to sticks, bark to paper.
 */
public final class WorldTreeContent {
    public static Block worldTreeLog;
    public static Block worldTreeGlowLog;
    public static Block strippedWorldTreeLog;
    public static Block worldTreePlanks;
    public static Block worldTreeLeaves;
    public static Block worldTreeFruit;
    public static Block worldTreeHangingLeaves;
    public static Block worldTreeStairs;
    public static Block starBloom;
    public static Block glowGrass;
    public static Block moonLily;
    public static Item worldTreeBark;

    private static boolean registered = false;

    private WorldTreeContent() {
    }

    /** Called from preInit: creates and registers every World Tree block and item. */
    public static void register() {
        if (registered) {
            return;
        }
        worldTreeLog = new BlockWorldTreeLog(false).setBlockName("worldTreeLog");
        worldTreeGlowLog = new BlockWorldTreeLog(false, true).setBlockName("worldTreeGlowLog");
        strippedWorldTreeLog = new BlockWorldTreeLog(true).setBlockName("strippedWorldTreeLog");
        worldTreePlanks = new BlockWorldTreePlanks()
                .setBlockTextureName(TwilightWorldVariations.MODID + ":worldtree_planks");
        worldTreeLeaves = new BlockWorldTreeLeaves().setBlockName("worldTreeLeaves");
        worldTreeFruit = new BlockWorldTreeFruit().setBlockTextureName(TwilightWorldVariations.MODID + ":worldtree_fruit");
        worldTreeHangingLeaves = new BlockWorldTreeHangingLeaves()
                .setBlockTextureName(TwilightWorldVariations.MODID + ":worldtree_hanging_leaves");
        worldTreeStairs = new BlockWorldTreeStairs(worldTreePlanks, 0);
        starBloom = new BlockWorldTreeFlower("starBloom", 9.0F / 15.0F)
                .setBlockTextureName(TwilightWorldVariations.MODID + ":star_bloom");
        glowGrass = new BlockWorldTreeFlower("glowGrass", 6.0F / 15.0F)
                .setBlockTextureName(TwilightWorldVariations.MODID + ":glow_grass");
        moonLily = new BlockWorldTreeTallFlower("moonLily", 9.0F / 15.0F);

        GameRegistry.registerBlock(worldTreeLog, "worldTreeLog");
        GameRegistry.registerBlock(worldTreeGlowLog, "worldTreeGlowLog");
        GameRegistry.registerBlock(strippedWorldTreeLog, "strippedWorldTreeLog");
        GameRegistry.registerBlock(worldTreePlanks, "worldTreePlanks");
        GameRegistry.registerBlock(worldTreeLeaves, "worldTreeLeaves");
        GameRegistry.registerBlock(worldTreeFruit, "worldTreeFruit");
        GameRegistry.registerBlock(worldTreeHangingLeaves, "worldTreeHangingLeaves");
        GameRegistry.registerBlock(worldTreeStairs, "worldTreeStairs");
        GameRegistry.registerBlock(starBloom, "starBloom");
        GameRegistry.registerBlock(glowGrass, "glowGrass");
        GameRegistry.registerBlock(moonLily, "moonLily");

        worldTreeBark = new Item()
                .setUnlocalizedName("worldTreeBark")
                .setTextureName(TwilightWorldVariations.MODID + ":worldtree_bark")
                .setCreativeTab(CreativeTabs.tabMaterials);
        GameRegistry.registerItem(worldTreeBark, "worldTreeBark");

        registered = true;
        TwilightWorldVariations.LOGGER.info(
                "[TwilightWorldVariations] Registered World Tree content: worldTreeLog, worldTreeGlowLog, strippedWorldTreeLog, worldTreePlanks, worldTreeLeaves, worldTreeFruit, worldTreeHangingLeaves, worldTreeStairs, starBloom, glowGrass, moonLily, worldTreeBark");
    }

    /** Called from init: registers the crafting recipes of the World Tree material family. */
    public static void registerRecipes() {
        if (!registered) {
            throw new IllegalStateException("World Tree content must be registered before recipes");
        }
        // 1 log (plain or stripped) -> 4 planks
        GameRegistry.addShapelessRecipe(new ItemStack(worldTreePlanks, 4),
                new Object[] { new ItemStack(worldTreeLog, 1, 0) });
        GameRegistry.addShapelessRecipe(new ItemStack(worldTreePlanks, 4),
                new Object[] { new ItemStack(strippedWorldTreeLog, 1, 0) });
        // 2 planks -> 4 sticks (same as any other wood)
        GameRegistry.addShapelessRecipe(new ItemStack(Items.stick, 4),
                new Object[] { new ItemStack(worldTreePlanks), new ItemStack(worldTreePlanks) });
        // bark -> paper: 2 bark -> 1 paper, 4 bark -> 2 paper
        ItemStack bark = new ItemStack(worldTreeBark);
        GameRegistry.addShapelessRecipe(new ItemStack(Items.paper, 1), new Object[] { bark, bark });
        GameRegistry.addShapelessRecipe(new ItemStack(Items.paper, 2), new Object[] { bark, bark, bark, bark });
        // 6 planks -> 4 World Tree stairs (standard stair pattern)
        GameRegistry.addRecipe(new ItemStack(worldTreeStairs, 4), new Object[] {
                "P  ", "PP ", "PPP", 'P', new ItemStack(worldTreePlanks) });
        TwilightWorldVariations.LOGGER.info(
                "[TwilightWorldVariations] Registered World Tree recipes: log/stripped log -> 4 planks, planks -> sticks, 2 bark -> paper, 6 planks -> 4 stairs");
    }
}
