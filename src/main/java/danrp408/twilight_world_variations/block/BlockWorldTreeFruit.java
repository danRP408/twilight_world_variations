package danrp408.twilight_world_variations.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/**
 * The World Tree's glowing fruit: a full-size cube block (16x16x16, like a pumpkin / melon), hung
 * at the tips of drooping World Tree twigs and scattered among the leaf clouds where glowstone
 * used to be. It emits light level 13 and drops itself when broken.
 */
public class BlockWorldTreeFruit extends Block {
    /** Light level 13 (setLightLevel takes a 0..1 fraction; lightValue = (int)(15 * level)). */
    public static final float LIGHT_LEVEL = 13.0F / 15.0F;

    public BlockWorldTreeFruit() {
        super(Material.gourd);
        this.setHardness(1.0F);
        this.setResistance(3.0F);
        this.setStepSound(Block.soundTypeWood);
        this.setLightLevel(LIGHT_LEVEL);
        this.setCreativeTab(CreativeTabs.tabBlock);
        this.setBlockName("worldTreeFruit");
    }
}
