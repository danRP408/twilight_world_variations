package danrp408.twilight_world_variations.tileentity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import twilightforest.tileentity.TileEntityTFBossSpawner;
import danrp408.twilight_world_variations.entity.EntityFinalBoss;

/**
 * "Final Boss Spawner": tile entity attached to Twilight Forest's boss spawner block
 * ({@code twilightforest.block.TFBlocks.bossSpawner}) with metadata 9, which displays as
 * {@code tile.TFBossSpawner:9}.
 *
 * <p>It follows the behaviour of Twilight Forest's other boss spawners
 * ({@code twilightforest.tileentity.TileEntityTFBossSpawner} subclasses):</p>
 * <ul>
 *   <li>every tick the base class checks {@link #anyPlayerInRange()}; while a living player is
 *       within range (9 blocks horizontally/3D and not more than 4 blocks below the spawner) the
 *       client shows smoke/flame particles;</li>
 *   <li>on the server, when the difficulty is not Peaceful, the base class calls
 *       {@code spawnMyBoss()}: our {@link #makeMyCreature()} creates a fresh
 *       {@link EntityFinalBoss} (a kobold named "Final Boss" with 1024 health), the base places it
 *       at the spawner block centre and calls {@link #initializeCreature(EntityLiving)} (home area
 *       46 blocks); if spawning succeeds the base removes the spawner block
 *       ({@code setBlock(..., air)});</li>
 *   <li>if the difficulty is Peaceful nothing spawns and the spawner stays.</li>
 * </ul>
 *
 * <p>The class deliberately does not call the {@code isPlayerInRange} helper added in newer GTNH
 * Twilight Forest builds; the range check is implemented here directly so the same class works
 * with Twilight Forest 2.8.8 and 2.8.9.</p>
 */
public class TileEntityFinalBossSpawner extends TileEntityTFBossSpawner {
    /** Metadata of TFBlocks.bossSpawner used for our spawner (TF itself only uses 0..7). */
    public static final int SPAWNER_META = 9;
    /** Same trigger style as the Lich / Snow Queen / Tower boss spawners: 9 blocks, at most 4 below. */
    public static final double TRIGGER_RANGE = 9.0D;
    public static final int MAX_PLAYER_BELOW = 4;

    public TileEntityFinalBossSpawner() {
        // mobID is not used for spawning (makeMyCreature is overridden) but keep it descriptive for
        // any code that reads the base field.
        this.mobID = "FinalBoss";
    }

    @Override
    public boolean anyPlayerInRange() {
        if (worldObj == null || worldObj.playerEntities == null) {
            return false;
        }
        double rangeSq = TRIGGER_RANGE * TRIGGER_RANGE;
        for (Object entry : worldObj.playerEntities) {
            if (!(entry instanceof EntityPlayer)) {
                continue;
            }
            EntityPlayer player = (EntityPlayer) entry;
            if (player.isEntityAlive() && player.posY > (double) yCoord - MAX_PLAYER_BELOW
                    && player.getDistanceSq(xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D) < rangeSq) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected EntityLiving makeMyCreature() {
        // create a fresh, fully initialised Final Boss (name, 1024 HP, persistence) directly
        return new EntityFinalBoss(worldObj);
    }

    @Override
    protected void initializeCreature(EntityLiving myCreature) {
        super.initializeCreature(myCreature); // home area 46 blocks for EntityCreature
        if (myCreature instanceof EntityFinalBoss) {
            ((EntityFinalBoss) myCreature).func_110163_bv(); // persistenceRequired
        }
    }
}
