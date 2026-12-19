package danrp408.twilight_world_variations.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStairs;
import net.minecraft.creativetab.CreativeTabs;

/** World Tree planks stairs: used for the spiral staircase inside the World Tree trunk. */
public class BlockWorldTreeStairs extends BlockStairs {
    public BlockWorldTreeStairs(Block modelBlock, int modelBlockMeta) {
        super(modelBlock, modelBlockMeta);
        this.setBlockName("worldTreeStairs");
        this.setCreativeTab(CreativeTabs.tabBlock);
    }
}
