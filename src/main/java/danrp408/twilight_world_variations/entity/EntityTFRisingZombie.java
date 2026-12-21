package danrp408.twilight_world_variations.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * G2 Rising Zombie (高版本 rising_zombie 的 1.7.10 移植).
 *
 * <p>Dormant underground ambusher: it stays hidden and immobile until a player
 * looks at its position, then slowly rises out of the ground over 130 ticks
 * (with block-breaking sounds / particles), before converting into a vanilla
 * zombie that keeps the same health and facing. It cannot be knocked back,
 * pushed or affected by fluids while rising.</p>
 */
public class EntityTFRisingZombie extends EntityMob {
    private static final int RISING_TICKS_WATCHER = 20;
    private static final int RISING_DURATION = 130;
    private int lastSizeTicks = -1;

    public EntityTFRisingZombie(World world) {
        super(world);
        this.experienceValue = 5;
        this.setSize(0.6F, 1.8F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(RISING_TICKS_WATCHER, Integer.valueOf(0));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(20.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.23D);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(3.0D);
        this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(35.0D);
    }

    public int getRisingTicks() {
        return this.dataWatcher.getWatchableObjectInt(RISING_TICKS_WATCHER);
    }

    private void setRisingTicks(int ticks) {
        this.dataWatcher.updateObject(RISING_TICKS_WATCHER, Integer.valueOf(Math.max(0, Math.min(RISING_DURATION, ticks))));
    }

    @Override
    public boolean isInvisible() {
        return this.getRisingTicks() == 0 || super.isInvisible();
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public void knockBack(Entity attacker, float strength, double xRatio, double zRatio) {
        // Immovable while rising (high-version knockback override is a no-op).
    }

    @Override
    public void onUpdate() {
        int ticks = this.getRisingTicks();
        if (ticks != this.lastSizeTicks) {
            this.lastSizeTicks = ticks;
            float scale = Math.max(0.06F, ticks / (float) RISING_DURATION);
            this.setSize(0.6F, 1.8F * scale);
        }
        super.onUpdate();
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        // The entity never walks, falls or gets pushed during the rise.
        this.motionX = 0.0D;
        this.motionZ = 0.0D;
        this.fallDistance = 0.0F;
        if (this.worldObj == null) {
            return;
        }

        int ticks = this.getRisingTicks();
        if (this.worldObj.isRemote) {
            if (ticks > 0 && ticks < RISING_DURATION) {
                this.spawnRisingParticles();
            }
            return;
        }

        if (ticks > 0) {
            if (ticks < RISING_DURATION) {
                ticks++;
                this.setRisingTicks(ticks);
                if (ticks % 10 == 0 && ticks < RISING_DURATION) {
                    this.playRisingSound();
                }
            }
            if (this.getRisingTicks() >= RISING_DURATION) {
                this.convertToZombie();
            }
        } else if (this.ticksExisted % 10 == 0) {
            EntityPlayer player = this.worldObj.getClosestPlayerToEntity(this, 16.0D);
            if (player != null && isPlayerLookingAt(player)) {
                this.setRisingTicks(1);
            }
        }
    }

    private void playRisingSound() {
        int bx = MathHelper.floor_double(this.posX);
        int by = MathHelper.floor_double(this.boundingBox.minY) - 1;
        int bz = MathHelper.floor_double(this.posZ);
        Block below = this.worldObj.getBlock(bx, by, bz);
        String sound = below != null && below.stepSound != null ? below.stepSound.getBreakSound() : "dig.gravel";
        this.worldObj.playSoundEffect(
                this.posX, this.posY, this.posZ, sound, 1.0F, this.rand.nextFloat() * 0.15F + 0.7F);
    }

    private void spawnRisingParticles() {
        int bx = MathHelper.floor_double(this.posX);
        int by = MathHelper.floor_double(this.boundingBox.minY) - 1;
        int bz = MathHelper.floor_double(this.posZ);
        Block below = this.worldObj.getBlock(bx, by, bz);
        if (below == null || below.isAir(this.worldObj, bx, by, bz)) {
            return;
        }
        int amount = this.rand.nextInt(6) + 3;
        for (int i = 0; i < amount; i++) {
            double px = this.posX + this.rand.nextDouble() - 0.5D;
            double py = this.posY + this.rand.nextDouble() * 0.2D + 0.075D;
            double pz = this.posZ + this.rand.nextDouble() - 0.5D;
            this.worldObj.spawnParticle(
                    "depthsuspend", px, py, pz,
                    this.rand.nextDouble() * 0.2D - 0.1D,
                    this.rand.nextDouble() * 0.25D + 0.1D,
                    this.rand.nextDouble() * 0.2D - 0.1D);
        }
    }

    private boolean isPlayerLookingAt(EntityPlayer player) {
        // Check a point at the middle of the (even tiny) hitbox.
        double targetY = this.posY + 0.5D + this.height * 0.5D;
        Vec3 look = player.getLook(1.0F);
        double dx = this.posX - player.posX;
        double dz = this.posZ - player.posZ;
        double horz = Math.sqrt(dx * dx + dz * dz);
        if (horz > 16.0D) {
            return false;
        }
        Vec3 toEntity = Vec3.createVectorHelper(dx, targetY - (player.posY + player.getEyeHeight()), dz);
        double length = toEntity.lengthVector();
        if (length < 0.001D) {
            return true;
        }
        toEntity = toEntity.normalize();
        double dot = look.dotProduct(toEntity);
        return dot > 0.55D;
    }

    private void convertToZombie() {
        if (this.worldObj.isRemote || this.isDead) {
            return;
        }
        EntityZombie zombie = new EntityZombie(this.worldObj);
        zombie.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
        zombie.rotationYawHead = this.rotationYawHead;
        zombie.renderYawOffset = this.renderYawOffset;
        zombie.setHealth(this.getHealth());
        this.worldObj.spawnEntityInWorld(zombie);
        this.setDead();
    }

    @Override
    protected String getHurtSound() {
        return "mob.zombie.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "mob.zombie.death";
    }
}
