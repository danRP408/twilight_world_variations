package danrp408.twilight_world_variations.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/** World Tree planks: a plain wooden building block. */
public class BlockWorldTreePlanks extends Block {
    public BlockWorldTreePlanks() {
        super(Material.wood);
        this.setHardness(2.0F);
        this.setResistance(5.0F);
        this.setStepSound(Block.soundTypeWood);
        this.setCreativeTab(CreativeTabs.tabBlock);
        this.setBlockName("worldTreePlanks");
    }
}
