package danrp408.twilight_world_variations.entity;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.world.World;
import twilightforest.entity.EntityTFKobold;

/**
 * G2 placeholder "Final Boss": a kobold (狗头人) named "Final Boss" with 1024 health points.
 *
 * <p>It extends Twilight Forest's kobold so it uses the TF kobold model, AI and sounds, and is
 * spawned once by {@link danrp408.twilight_world_variations.world.FinalBossPlaceholder} inside the
 * purple force-field gazebo on top of the Final Castle when {@code finalBoss.enabled=true}.
 * This placeholder is also saved with the world so it does not respawn after being killed
 * (it is a one-time placeholder boss, not a final implementation).</p>
 */
public class EntityFinalBoss extends EntityTFKobold {
    public static final float MAX_HEALTH = 1024.0F;
    public static final String DISPLAY_NAME = "Final Boss";

    public EntityFinalBoss(World world) {
        super(world);
        // name tag "Final Boss" (always visible) and never despawn naturally
        this.setCustomNameTag(DISPLAY_NAME);
        this.setAlwaysRenderNameTag(true);
        this.func_110163_bv(); // persistenceRequired = true
        this.setHealth(MAX_HEALTH);
    }

    /** maxHealth attribute = 1024 (EntityLivingBase.getMaxHealth() is final and reads this attribute). */
    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue((double) MAX_HEALTH);
    }
}
