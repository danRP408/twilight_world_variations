package danrp408.twilight_world_variations.world;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.network.NagaShieldLockMessage;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import twilightforest.TwilightForestMod;
import twilightforest.entity.boss.EntityTFNaga;
import twilightforest.entity.boss.EntityTFNagaSegment;

/**
 * High-version-inspired Naga skill controller for Minecraft 1.7.10 Twilight Forest.
 *
 * <p>The original 1.7.10 Naga only has a weak "intimidate + accelerated pathfinding" routine and
 * none of the modern skills. This handler takes over server-side updates of every
 * {@link EntityTFNaga} (via the cancelable LivingUpdateEvent fired at the start of
 * EntityLivingBase.onUpdate) and runs a high-version-style movement/state machine:</p>
 * <ul>
 *   <li><b>Charge</b> ({@code nagaCharge.enabled}): circle the player, briefly stop and turn the
 *       face towards the player, then dash quickly in a straight line, smashing any destroyable
 *       block in the path. A Tinkers' Defense shield blocking the charge (Battlegear2 shield
 *       hook cancels the damage event) knocks the Naga back, deals 4 damage to it, stuns it for
 *       3 seconds with a ring of critical-hit particles above its head, knocks the player away
 *       without damage and costs the shield exactly 5 durability.</li>
 *   <li><b>Gaze</b> ({@code nagaGaze.enabled}): when the player is above the Naga at the end of
 *       the intimidate pause, the Naga stays in place and destroys blocks around and under the
 *       player's feet from a distance before charging.</li>
 *   <li><b>Regeneration</b> ({@code nagaRegeneration.enabled}): after 30 seconds without damage
 *       (600 ticks) the Naga heals 1 health every 20 ticks and its body segments regrow with its
 *       health, mirroring the high-version Naga.</li>
 *   <li><b>Angry charge</b> ({@code nagaAngryCharge.enabled}): rolled during the intimidate
 *       pause; chance is 0 at/above 75% health, then grows as health drops (and with difficulty,
 *       clamped to 0.5, random roll * 0.75 as in the high-version NagaMovementPattern). The
 *       Naga glows red with angry-villager particles; shields cannot block the charge. If the
 *       player blocks anyway, they still take 4 damage, the shield breaks and cannot be used
 *       for 10 seconds (200 ticks).</li>
 * </ul>
 *
 * <p>All Tinkers' Defense / Battlegear2 / Backhand references are reflective and optional; the
 * mod still loads without them. The original Naga class is not modified: death/despawn/peaceful
 * behaviour is handed back to the original update when health reaches 0, the entity is dead, or
 * the difficulty is Peaceful; body segment count/follow logic is invoked from the original class
 * via reflection so the snake body shrinks and regrows with health.</p>
 */
public final class NagaSkillHandler {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);
    public static final NagaSkillHandler INSTANCE = new NagaSkillHandler();

    public static final int STUN_TICKS = 60;
    public static final float CHARGE_STUN_DAMAGE = 4.0F;
    public static final float HEAD_DAMAGE_EASY = 4.0F;
    public static final float HEAD_DAMAGE_NORMAL = 6.0F;
    public static final float HEAD_DAMAGE_HARD = 9.0F;
    public static final float BODY_DAMAGE_EASY = 2.0F;
    public static final float BODY_DAMAGE_NORMAL = 3.0F;
    public static final float BODY_DAMAGE_HARD = 4.0F;
    private static final float HEAD_ATTACK_BASE = 6.0F;
    public static final int CHARGE_SHIELD_DURABILITY = 5;
    public static final int ANGRY_SHIELD_LOCKOUT_TICKS = 200;
    public static final int REGEN_WAIT_TICKS = 600;

    private static final double CIRCLE_SPEED = 0.235D;
    private static final double CHARGE_SPEED = 0.85D;
    private static final double ANGRY_CHARGE_SPEED = 0.95D;
    private static final double NAGA_STUN_KNOCK_START = 0.95D;
    private static final double NAGA_STUN_KNOCK_DRAG = 0.55D;
    private static final int NAGA_STUN_KNOCK_TICKS = 7;
    private static final double PLAYER_KNOCKBACK = 0.8D;
    private static final double PLAYER_KNOCKBACK_Y = 0.22D;
    private static final double CRIT_RING_RADIUS = 1.2D;
    private static final int CRIT_RING_POINTS = 16;
    private static final double CHARGE_PAST_TARGET = 5.0D;
    private static final int CHARGE_MAX_TICKS = 80;
    /**
     * Block destruction rule:
     *   - nagaGriefing.enabled=false -> the Naga never destroys blocks;
     *   - otherwise the overworld GameRules mobGriefing value (the value edited and queried by
     *     the vanilla /gamerule command) is authoritative: false disables every form of block
     *     destruction, true restores normal destruction.
     * 1.7.10 dimensions can keep independent GameRules copies, and the Twilight Forest copy can
     * remain stale (e.g. false after the overworld was switched back to true). Reading the
     * overworld copy makes "/gamerule mobGriefing true" work for the Naga in the Twilight Forest
     * too, while "/gamerule mobGriefing false" disables all Naga destruction. The dimension's own
     * GameRules are only used as a fallback when no server overworld is available.
     */
    private static boolean nagaMayDestroyBlocks(World world) {
        if (!ModConfig.nagaGriefingEnabled) {
            return false; // config switch off: the Naga never destroys blocks
        }
        try {
            MinecraftServer server = MinecraftServer.getServer();
            if (server != null && server.worldServers != null && server.worldServers.length > 0
                    && server.worldServers[0] != null && server.worldServers[0].getGameRules() != null) {
                return server.worldServers[0].getGameRules().getGameRuleBooleanValue("mobGriefing");
            }
        } catch (Throwable ignored) {
        }
        return world != null && world.getGameRules() != null
                && world.getGameRules().getGameRuleBooleanValue("mobGriefing");
    }

    public enum State {
        CIRCLE,
        INTIMIDATE,
        GAZE,
        CHARGE,
        ANGRY_CHARGE,
        STUNNED
    }

    public static final class NagaState {
        public EntityPlayer target;
        public State state = State.CIRCLE;
        public int stateCounter = 15;
        public boolean clockwise = false;
        public boolean angryCalculated = false;
        public boolean angryChosen = false;
        public double chargeDirX;
        public double chargeDirZ;
        public double chargeRemaining;
        public int chargeTicks;
        public int stunTicks;
        public int knockTicks;
        public double knockVx;
        public double knockVz;
        public int attackCooldown;
        public int circlePointTicks;
        public double circleAngle;
        public boolean circlePointValid = false;
        public double circleTargetX;
        public double circleTargetZ;
        public int visualTicks;
        /** True only while our own charge attack call is posting the LivingHurtEvent. */
        public boolean chargeHitPending = false;
        /** True only while one of the Naga's head attacks is posting the LivingHurtEvent. */
        public boolean headDamagePending = false;
    }

    private static final Map<EntityTFNaga, NagaState> STATES = new WeakHashMap<EntityTFNaga, NagaState>();
    private static final Map<EntityPlayer, Integer> PRE_HIT_SHIELD_RAW = new WeakHashMap<EntityPlayer, Integer>();
    private static final Map<UUID, Long> SHIELD_LOCKOUT_UNTIL = new HashMap<UUID, Long>();
    private static int critRingsSpawned = 0;
    private static int angryParticleBursts = 0;
    private static int blocksDestroyed = 0;
    private static int chargeShieldStuns = 0;
    private static int angryShieldBreaks = 0;

    private static Method methodSetSegments;
    private static Method methodEnsureSegments;
    private static Method methodMoveSegments;
    private static Field fieldBody;
    private static Field fieldCurrentSegments;

    static {
        try {
            methodSetSegments = EntityTFNaga.class.getDeclaredMethod("setSegmentsPerHealth");
            methodSetSegments.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Naga: setSegmentsPerHealth reflection unavailable: {}", t.toString());
        }
        try {
            methodEnsureSegments = EntityTFNaga.class.getDeclaredMethod("ensureBodySegments");
            methodEnsureSegments.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Naga: ensureBodySegments reflection unavailable: {}", t.toString());
        }
        try {
            methodMoveSegments = EntityTFNaga.class.getDeclaredMethod("moveSegments");
            methodMoveSegments.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Naga: moveSegments reflection unavailable: {}", t.toString());
        }
        try {
            fieldBody = EntityTFNaga.class.getDeclaredField("body");
            fieldBody.setAccessible(true);
            fieldCurrentSegments = EntityTFNaga.class.getDeclaredField("currentSegments");
            fieldCurrentSegments.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Naga: body field reflection unavailable: {}", t.toString());
        }
    }

    private NagaSkillHandler() {
    }

    // ------------------------------------------------------------------
    // Public status/getters used by the audit command and diagnostics
    // ------------------------------------------------------------------
    public static NagaState getState(EntityTFNaga naga) {
        return naga == null ? null : STATES.get(naga);
    }

    public static boolean isStunned(EntityTFNaga naga) {
        NagaState st = getState(naga);
        return st != null && st.state == State.STUNNED;
    }

    public static int getStunTicks(EntityTFNaga naga) {
        NagaState st = getState(naga);
        return st == null ? 0 : st.stunTicks;
    }

    public static int getSegmentCount(EntityTFNaga naga) {
        try {
            if (fieldCurrentSegments != null) {
                return fieldCurrentSegments.getInt(naga);
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    public static int getCritRingsSpawned() {
        return critRingsSpawned;
    }

    public static int getAngryParticleBursts() {
        return angryParticleBursts;
    }

    public static int getBlocksDestroyed() {
        return blocksDestroyed;
    }

    public static int getChargeShieldStuns() {
        return chargeShieldStuns;
    }

    public static int getAngryShieldBreaks() {
        return angryShieldBreaks;
    }

    public static int getShieldLockoutTicks(EntityPlayer player) {
        if (player == null || player.worldObj == null) {
            return 0;
        }
        Long until = SHIELD_LOCKOUT_UNTIL.get(player.getUniqueID());
        if (until == null) {
            return 0;
        }
        long left = until.longValue() - player.worldObj.getTotalWorldTime();
        if (left <= 0L) {
            SHIELD_LOCKOUT_UNTIL.remove(player.getUniqueID());
            return 0;
        }
        return (int) left;
    }

    /** Test hook: clear the temporary shield lockout of a test player. */
    public static void clearShieldLockoutForTest(EntityPlayer player) {
        if (player != null) {
            SHIELD_LOCKOUT_UNTIL.remove(player.getUniqueID());
        }
    }

    /**
     * Deterministic angry-charge rule: 1.0 below 75% health (the charge must be an angry charge),
     * 0.0 at or above 75% health (only the normal charge is used).
     */
    public static float getAngryChargeChance(EntityTFNaga naga) {
        if (naga == null || naga.getMaxHealth() <= 0.0F) {
            return 0.0F;
        }
        float healthFraction = naga.getHealth() / naga.getMaxHealth();
        return healthFraction < 0.75F ? 1.0F : 0.0F;
    }

    /** True strictly below 75% of max health. */
    private static boolean isBelowAngryThreshold(EntityTFNaga naga) {
        return naga != null && naga.getMaxHealth() > 0.0F
                && naga.getHealth() / naga.getMaxHealth() < 0.75F;
    }

    /** Debug/test hook: force a Naga to begin a charge at its current target (normal or angry). */
    public static void debugForceCharge(EntityTFNaga naga, boolean angry) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.angryChosen = angry;
        st.angryCalculated = true;
        st.stunTicks = 0;
        st.attackCooldown = 0;
        INSTANCE.beginCharge(naga, st, angry);
    }

    /** Debug/test hook: force the intimidate (pause + turn) state. */
    public static void debugForceIntimidate(EntityTFNaga naga, EntityPlayer target, boolean angry) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.target = target;
        st.angryChosen = angry;
        st.angryCalculated = true;
        st.stunTicks = 0;
        INSTANCE.beginIntimidate(naga, st);
    }

    /**
     * Debug/test hook: begin the intimidate pause and let the real health-threshold rule choose
     * the charge type (<75% angry charge, >=75% normal charge) at the end of the pause.
     */
    public static void debugForceIntimidateAuto(EntityTFNaga naga, EntityPlayer target) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.target = target;
        st.angryChosen = false;
        st.angryCalculated = false;
        st.stunTicks = 0;
        INSTANCE.beginIntimidate(naga, st);
    }

    /** Debug/test hook: force the gaze/crumble state. */
    public static void debugForceGaze(EntityTFNaga naga, EntityPlayer target) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.target = target;
        st.stunTicks = 0;
        INSTANCE.beginGaze(naga, st);
    }

    // ------------------------------------------------------------------
    // Event entry points
    // ------------------------------------------------------------------
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingUpdate(LivingUpdateEvent event) {
        EntityLivingBase living = event.entityLiving;
        if (living == null || living.worldObj == null || living.worldObj.isRemote) {
            return;
        }
        if (living instanceof EntityTFNaga) {
            handleNagaUpdate(event, (EntityTFNaga) living);
        } else if (living instanceof EntityPlayer) {
            enforceShieldLockout((EntityPlayer) living);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingHurtHigh(LivingHurtEvent event) {
        Entity victim = event.entity;
        if (victim == null || victim.worldObj == null || victim.worldObj.isRemote || event.source == null) {
            return;
        }
        Entity attacker = event.source.getEntity();
        if (attacker instanceof EntityTFNaga) {
            EntityTFNaga naga = (EntityTFNaga) attacker;
            NagaState st = STATES.get(naga);
            if (st != null && st.state == State.STUNNED) {
                // A stunned Naga cannot hurt or knock back the player.
                event.setCanceled(true);
                return;
            }
            if (st != null) {
                // All Naga damage is ordinary physical mob damage. The attack power is the
                // difficulty table: head 4/6/9, body 2/3/4 (Easy/Normal/Hard). Apply it here
                // before armour/resistance calculations; everything else stays the vanilla
                // physical damage pipeline (armour, enchantments, resistance, shields, i-frames).
                float tableDamage = physicalDamageForDifficulty(event.entityLiving == null ? null
                        : event.entityLiving.worldObj, st.headDamagePending);
                if (tableDamage > 0.0F) {
                    event.ammount = tableDamage;
                }
            }
            if (victim instanceof EntityPlayer && st != null && st.state == State.CHARGE && st.chargeHitPending
                    && ModConfig.nagaChargeEnabled) {
                ItemStack offhand = getOffhandItem((EntityPlayer) victim);
                if (isTinkersDefenseShield(offhand)) {
                    int raw = getToolRawDamage(offhand);
                    if (raw >= 0) {
                        PRE_HIT_SHIELD_RAW.put((EntityPlayer) victim, Integer.valueOf(raw));
                    }
                }
            }
        }
        if (victim instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) victim;
            if (getShieldLockoutTicks(player) > 0) {
                // While the shield is broken/locked out, Battlegear2 must not block with it.
                setBattlegearBlocking(player, false);
            }
        }
    }

    /**
     * Battlegear2's shieldHook runs at NORMAL priority and cancels the LivingHurtEvent when a
     * shield blocks. This LOWEST + receiveCanceled listener runs afterwards. The stun is applied
     * ONLY when the Naga is in the normal CHARGE state: ordinary melee attacks do not stun.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onLivingHurtBlocked(LivingHurtEvent event) {
        if (!ModConfig.nagaChargeEnabled || event == null || event.entityLiving == null) {
            return;
        }
        if (!(event.entityLiving instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) event.entityLiving;
        if (player.worldObj == null || player.worldObj.isRemote || !event.isCanceled() || event.source == null) {
            return;
        }
        if (!(event.source.getEntity() instanceof EntityTFNaga)) {
            return;
        }
        EntityTFNaga naga = (EntityTFNaga) event.source.getEntity();
        NagaState st = STATES.get(naga);
        if (st == null || st.state != State.CHARGE || st.stunTicks > 0 || !st.chargeHitPending) {
            return; // only the head's charge hit may trigger the stun (not body-segment hits / melee)
        }
        ItemStack shield = getOffhandItem(player);
        if (!isTinkersDefenseShield(shield)) {
            return;
        }
        applyChargeShieldStun(player, naga, st, shield);
    }

    // ------------------------------------------------------------------
    // Main Naga controller
    // ------------------------------------------------------------------
    private void handleNagaUpdate(LivingUpdateEvent event, EntityTFNaga naga) {
        if (naga.worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
            STATES.remove(naga);
            return; // let the original update despawn/restore its spawner
        }
        if (naga.isDead || naga.getHealth() <= 0.0F) {
            STATES.remove(naga);
            return; // let the original update run the death animation/drops
        }
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        // The whole original update is replaced by our state machine.
        event.setCanceled(true);

        // EntityLivingBase.onUpdate normally copies prev-positions in Entity.onUpdate; do it
        // manually so rendering interpolation, particles and body segment calculations work.
        naga.prevPosX = naga.posX;
        naga.prevPosY = naga.posY;
        naga.prevPosZ = naga.posZ;
        naga.prevRotationYaw = naga.rotationYaw;
        naga.prevRotationPitch = naga.rotationPitch;

        tickTimers(naga, st);

        if (st.state == State.STUNNED) {
            tickStun(naga, st);
            tickRegeneration(naga, st);
            updateSegments(naga);
            return;
        }

        tickRegeneration(naga, st);
        EntityPlayer target = findTarget(naga, st);
        if (target == null) {
            st.angryChosen = false;
            st.angryCalculated = false;
            halt(naga);
            st.state = State.CIRCLE;
            st.stateCounter = 10 + naga.getRNG().nextInt(10);
            updateSegments(naga);
            return;
        }
        st.target = target;
        st.visualTicks++;

        if (st.stateCounter-- <= 0) {
            transitionState(naga, st, target);
        } else {
            switch (st.state) {
                case CIRCLE:
                    tickCircle(naga, st, target);
                    break;
                case INTIMIDATE:
                    tickIntimidate(naga, st, target);
                    break;
                case GAZE:
                    tickGaze(naga, st, target);
                    break;
                case CHARGE:
                case ANGRY_CHARGE:
                    tickCharge(naga, st, target);
                    break;
                default:
                    break;
            }
        }
        tickAngryVisual(naga, st);
        updateSegments(naga);
    }

    private void tickTimers(EntityTFNaga naga, NagaState st) {
        if (naga.hurtResistantTime > 0) {
            naga.hurtResistantTime--;
        }
        if (naga.hurtTime > 0) {
            naga.hurtTime--;
        }
        if (naga.attackTime > 0) {
            naga.attackTime--;
        }
        if (st.attackCooldown > 0) {
            st.attackCooldown--;
        }
        if (naga.fallDistance > 0.0F) {
            naga.fallDistance = 0.0F;
        }
    }

    private void tickRegeneration(EntityTFNaga naga, NagaState st) {
        if (!ModConfig.nagaRegenerationEnabled) {
            naga.ticksSinceDamaged = 0;
            return;
        }
        naga.ticksSinceDamaged++;
        if (naga.ticksSinceDamaged > REGEN_WAIT_TICKS && naga.ticksSinceDamaged % 20 == 0
                && naga.getHealth() > 0.0F && naga.getHealth() < naga.getMaxHealth()) {
            naga.heal(1.0F);
        }
    }

    private EntityPlayer findTarget(EntityTFNaga naga, NagaState st) {
        if (st.target != null && isValidTarget(naga, st.target)) {
            return st.target;
        }
        EntityPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        World world = naga.worldObj;
        for (Object o : world.playerEntities) {
            if (!(o instanceof EntityPlayer)) {
                continue;
            }
            EntityPlayer player = (EntityPlayer) o;
            if (!isValidTarget(naga, player)) {
                continue;
            }
            double dist = naga.getDistanceSqToEntity(player);
            if (dist < bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    private boolean isValidTarget(EntityTFNaga naga, EntityPlayer player) {
        if (player == null || !player.isEntityAlive() || player.capabilities.disableDamage
                || player.capabilities.isCreativeMode) {
            return false;
        }
        if (player.worldObj != naga.worldObj) {
            return false;
        }
        double dx = Math.abs(player.posX - naga.posX);
        double dz = Math.abs(player.posZ - naga.posZ);
        if (naga.hasHome()) {
            ChunkCoordinates home = naga.getHomePosition();
            // Horizontal home bounds (46 blocks as in TF); allow a larger vertical reach so the
            // gaze skill can reach a player standing high above the courtyard.
            if (Math.abs(player.posX - home.posX) > 46.5D || Math.abs(player.posZ - home.posZ) > 46.5D) {
                return false;
            }
            double dy = player.posY - naga.posY;
            if (dy < -16.0D || dy > 64.0D) {
                return false;
            }
        } else if (dx > 32.0D || dz > 32.0D || Math.abs(player.posY - naga.posY) > 64.0D) {
            return false;
        }
        return dx <= 64.0D && dz <= 64.0D;
    }

    private void transitionState(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        switch (st.state) {
            case CIRCLE:
                INSTANCE.beginIntimidate(naga, st);
                break;
            case INTIMIDATE:
                st.clockwise = !st.clockwise;
                if (target != null && ModConfig.nagaGazeEnabled
                        && target.boundingBox.minY > naga.boundingBox.maxY + 0.1D) {
                    INSTANCE.beginGaze(naga, st);
                } else {
                    startChargeAccordingToHealth(naga, st);
                }
                break;
            case GAZE:
                startChargeAccordingToHealth(naga, st);
                break;
            case CHARGE:
            case ANGRY_CHARGE:
                beginCircle(naga, st);
                break;
            default:
                beginCircle(naga, st);
                break;
        }
    }

    /**
     * Charge selection is deterministic by current health:
     *   - below 75%: only ANGRY_CHARGE is allowed (if angry charge or charge is disabled, no charge);
     *   - at or above 75%: only the normal CHARGE is allowed.
     */
    private void startChargeAccordingToHealth(EntityTFNaga naga, NagaState st) {
        if (!ModConfig.nagaChargeEnabled) {
            beginCircle(naga, st);
            return;
        }
        if (isBelowAngryThreshold(naga)) {
            if (ModConfig.nagaAngryChargeEnabled) {
                beginCharge(naga, st, true);
            } else {
                beginCircle(naga, st); // never fall back to a normal charge below 75%
            }
            return;
        }
        beginCharge(naga, st, false);
    }

    private void beginCircle(EntityTFNaga naga, NagaState st) {
        st.state = State.CIRCLE;
        st.stateCounter = 10 + naga.getRNG().nextInt(10);
        st.angryChosen = false;
        st.angryCalculated = false;
        st.circlePointValid = false;
        st.circlePointTicks = 0;
        st.chargeTicks = 0;
    }

    private void beginIntimidate(EntityTFNaga naga, NagaState st) {
        st.state = State.INTIMIDATE;
        st.stateCounter = 15 + naga.getRNG().nextInt(10);
        st.angryCalculated = false;
        st.angryChosen = false;
        st.circlePointValid = false;
        halt(naga);
        try {
            naga.worldObj.playSoundAtEntity(naga, TwilightForestMod.ID + ":mob.naga.rattle", 4.0F,
                    (naga.getRNG().nextFloat() - naga.getRNG().nextFloat()) * 0.2F + 1.0F);
        } catch (Throwable ignored) {
        }
    }

    private void beginGaze(EntityTFNaga naga, NagaState st) {
        st.state = State.GAZE;
        st.stateCounter = 20 + naga.getRNG().nextInt(20);
        halt(naga);
    }

    private void beginCharge(EntityTFNaga naga, NagaState st, boolean angry) {
        st.state = angry ? State.ANGRY_CHARGE : State.CHARGE;
        st.stateCounter = CHARGE_MAX_TICKS;
        st.chargeTicks = 0;
        st.attackCooldown = 0;
        st.angryChosen = angry;
        st.angryCalculated = true;
        double dx;
        double dz;
        EntityPlayer target = st.target;
        if (target != null) {
            dx = target.posX - naga.posX;
            dz = target.posZ - naga.posZ;
        } else {
            dx = -MathHelper.sin(naga.rotationYaw * (float) Math.PI / 180.0F);
            dz = MathHelper.cos(naga.rotationYaw * (float) Math.PI / 180.0F);
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.0001D) {
            float yawRad = naga.rotationYaw * (float) Math.PI / 180.0F;
            dx = -MathHelper.sin(yawRad);
            dz = MathHelper.cos(yawRad);
            len = 1.0D;
        }
        st.chargeDirX = dx / len;
        st.chargeDirZ = dz / len;
        st.chargeRemaining = len + CHARGE_PAST_TARGET;
        setYaw(naga, (float) (Math.atan2(st.chargeDirZ, st.chargeDirX) * 180.0D / Math.PI) - 90.0F);
        naga.motionX = 0.0D;
        naga.motionY = 0.0D;
        naga.motionZ = 0.0D;
    }

    private void halt(EntityTFNaga naga) {
        naga.motionX = 0.0D;
        naga.motionZ = 0.0D;
        naga.moveForward = 0.0F;
        naga.moveStrafing = 0.0F;
        naga.setAIMoveSpeed(0.0F);
    }

    private void setYaw(EntityTFNaga naga, float yaw) {
        naga.rotationYaw = yaw;
        naga.rotationYawHead = yaw;
        naga.renderYawOffset = yaw;
    }

    private void faceTarget(EntityTFNaga naga, EntityPlayer target, float maxYawPerTick) {
        double dx = target.posX - naga.posX;
        double dz = target.posZ - naga.posZ;
        float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        float diff = targetYaw - naga.rotationYaw;
        while (diff < -180.0F) {
            diff += 360.0F;
        }
        while (diff >= 180.0F) {
            diff -= 360.0F;
        }
        if (diff > maxYawPerTick) {
            diff = maxYawPerTick;
        }
        if (diff < -maxYawPerTick) {
            diff = -maxYawPerTick;
        }
        setYaw(naga, naga.rotationYaw + diff);
    }

    private void tickCircle(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        st.chargeTicks = 0;
        // Recompute a destination point on a circle around the player when the old one is
        // reached or after a short interval, like the high-version movement pattern.
        double nx = naga.posX - target.posX;
        double nz = naga.posZ - target.posZ;
        double dist = Math.sqrt(nx * nx + nz * nz);
        if (st.circlePointTicks > 0) {
            st.circlePointTicks--;
        }
        if (!st.circlePointValid || st.circlePointTicks <= 0 || dist < 2.0D) {
            double radius = (st.stateCounter % 2 == 0) ? 12.0D : 14.0D;
            if (st.stateCounter == 2) {
                radius = 16.0D;
            }
            double rotation = st.stateCounter == 1 ? 0.1D : 1.0D;
            double baseAngle = Math.atan2(nz, nx);
            double angle = baseAngle + (st.clockwise ? rotation : -rotation);
            st.circleTargetX = target.posX + Math.cos(angle) * radius;
            st.circleTargetZ = target.posZ + Math.sin(angle) * radius;
            st.circlePointTicks = 10;
            st.circlePointValid = true;
        }
        double dx = st.circleTargetX - naga.posX;
        double dz = st.circleTargetZ - naga.posZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 0.01D) {
            double vx = dx / len * CIRCLE_SPEED;
            double vz = dz / len * CIRCLE_SPEED;
            moveNagaWithGravity(naga, vx, vz, dist < 12.0D ? 0.0D : 0.0D);
            faceTarget(naga, target, 20.0F);
            // Do not rotate all the way to the destination path; keep the face on the player like
            // the circling Naga does in the high-version movement control.
        }
        // Smashing leaves when running into them while circling (as NagaSmashGoal does).
        if (naga.isCollidedHorizontally) {
            breakBlocksInNagaBox(naga, 0.0D, 0.0D, true);
        }
        // Ordinary melee bite outside the charge skill. Blocking it with a Tinkers' Defense
        // shield lets Battlegear2 cancel/damage the shield as usual, but does NOT stun the Naga:
        // only the charge state triggers the stun in onLivingHurtBlocked.
        meleeAttackIfInRange(naga, st, target, false);
    }

    private boolean meleeAttackIfInRange(EntityTFNaga naga, NagaState st, EntityPlayer target, boolean chargeKnock) {
        if (target == null || st.attackCooldown > 0) {
            return false;
        }
        double dx = target.posX - naga.posX;
        double dz = target.posZ - naga.posZ;
        double hdist = Math.sqrt(dx * dx + dz * dz);
        boolean vertical = target.boundingBox.maxY > naga.boundingBox.minY - 0.5D
                && target.boundingBox.minY < naga.boundingBox.maxY + 0.5D;
        if (hdist > 3.3D || !vertical) {
            return false;
        }
        if (isShieldLockedOut(target)) {
            setBattlegearBlocking(target, false);
        }
        boolean hit = dealHeadPhysicalDamage(naga, target);
        st.attackCooldown = 20;
        if (hit && chargeKnock) {
            double len = Math.max(0.0001D, hdist);
            target.addVelocity(dx / len * 1.2D, 0.3D, dz / len * 1.2D);
            target.velocityChanged = true;
        }
        return hit;
    }

    private void tickIntimidate(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        if (!st.angryCalculated) {
            st.angryCalculated = true;
            // Deterministic threshold: below 75% the next charge is always the angry charge;
            // at or above 75% it is always the normal charge. No probability roll.
            st.angryChosen = ModConfig.nagaChargeEnabled && ModConfig.nagaAngryChargeEnabled
                    && isBelowAngryThreshold(naga);
        }
        halt(naga);
        applyGravityOnly(naga);
        faceTarget(naga, target, 30.0F);
    }

    private void tickGaze(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        if (!ModConfig.nagaGazeEnabled) {
            halt(naga);
            applyGravityOnly(naga);
            return;
        }
        halt(naga);
        applyGravityOnly(naga);
        faceTarget(naga, target, 20.0F);
        crumbleBelowTarget(naga, target, 2);
        crumbleBelowTarget(naga, target, 3);
    }

    private void tickCharge(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        if (st.state == State.CHARGE) {
            if (!ModConfig.nagaChargeEnabled) {
                beginCircle(naga, st);
                return;
            }
            if (isBelowAngryThreshold(naga)) {
                // Health dropped below 75% while a normal charge was underway: never keep using
                // the normal charge below the threshold. Upgrade to angry if enabled, otherwise
                // abort the charge entirely.
                if (ModConfig.nagaAngryChargeEnabled) {
                    beginCharge(naga, st, true);
                } else {
                    beginCircle(naga, st);
                }
                return;
            }
        }
        if (st.state == State.ANGRY_CHARGE && (!ModConfig.nagaChargeEnabled || !ModConfig.nagaAngryChargeEnabled)) {
            if (ModConfig.nagaChargeEnabled && !isBelowAngryThreshold(naga)) {
                beginCharge(naga, st, false); // above the threshold a normal charge is allowed
            } else {
                beginCircle(naga, st);
            }
            return;
        }
        // Destroy blocks in the swept volume before moving, so the Naga can charge through any
        // destroyable material (including obsidian, castle bricks, etc.).
        double speed = st.state == State.ANGRY_CHARGE ? ANGRY_CHARGE_SPEED : CHARGE_SPEED;
        breakBlocksInNagaBox(naga, st.chargeDirX * speed, st.chargeDirZ * speed, false);
        double vx = st.chargeDirX * speed;
        double vz = st.chargeDirZ * speed;
        double beforeX = naga.posX;
        double beforeZ = naga.posZ;
        moveNagaWithGravity(naga, vx, vz, 0.0D);
        setYaw(naga, (float) (Math.atan2(st.chargeDirZ, st.chargeDirX) * 180.0D / Math.PI) - 90.0F);
        double moved = Math.sqrt((naga.posX - beforeX) * (naga.posX - beforeX)
                + (naga.posZ - beforeZ) * (naga.posZ - beforeZ));
        st.chargeTicks++;
        st.chargeRemaining -= moved;
        // Try to hit the player.
        if (target != null && st.attackCooldown <= 0) {
            double dx = target.posX - naga.posX;
            double dz = target.posZ - naga.posZ;
            double hdist = Math.sqrt(dx * dx + dz * dz);
            boolean vertical = target.boundingBox.maxY > naga.boundingBox.minY - 0.5D
                    && target.boundingBox.minY < naga.boundingBox.maxY + 0.5D;
            if (hdist < 3.3D && vertical) {
                chargeHitPlayer(naga, st, target);
                st.attackCooldown = 20;
            }
        }
        if (st.state == State.STUNNED) {
            return;
        }
        if (st.chargeRemaining <= 0.6D || st.chargeTicks >= CHARGE_MAX_TICKS) {
            beginCircle(naga, st);
        }
    }

    private void chargeHitPlayer(EntityTFNaga naga, NagaState st, EntityPlayer target) {
        boolean angry = st.state == State.ANGRY_CHARGE;
        if (angry) {
            // Angry charge cannot be blocked by a shield.
            if (isBlockingWithTinkersShield(target)) {
                breakShieldAndHurtPlayer(target, naga);
            } else {
                target.hurtResistantTime = 0;
                dealHeadPhysicalDamage(naga, target);
                target.addVelocity(st.chargeDirX * 1.2D, 0.3D, st.chargeDirZ * 1.2D);
                target.velocityChanged = true;
            }
            // Like the high-version stunless charge, the Naga returns to circling afterwards.
            beginCircle(naga, st);
            return;
        }
        if (isShieldLockedOut(target)) {
            setBattlegearBlocking(target, false);
        }
        // Normal charge attack. If the player blocks it with a Tinkers' Defense shield,
        // Battlegear2 cancels the LivingHurtEvent and our LOWEST listener applies the charge
        // stun. Otherwise the player takes normal Naga attack damage.
        boolean hurtApplied;
        st.chargeHitPending = true;
        try {
            hurtApplied = dealHeadPhysicalDamage(naga, target);
        } finally {
            st.chargeHitPending = false;
        }
        if (st.state == State.STUNNED) {
            return; // handled by the shield-block listener
        }
        if (hurtApplied) {
            target.addVelocity(st.chargeDirX * 1.2D, 0.3D, st.chargeDirZ * 1.2D);
            target.velocityChanged = true;
        }
    }

    private void breakShieldAndHurtPlayer(EntityPlayer player, EntityTFNaga naga) {
        ItemStack shield = getOffhandItem(player);
        // Stop blocking immediately so the hit cannot be cancelled by Battlegear2.
        setBattlegearBlocking(player, false);
        if (isTinkersDefenseShield(shield)) {
            int raw = getToolRawDamage(shield);
            if (raw >= 0) {
                int total = getToolTotalDurability(shield);
                int newRaw = raw + 10;
                if (total > 0 && newRaw > total) {
                    newRaw = total;
                }
                setToolRawDamage(shield, newRaw);
            }
        }
        long until = player.worldObj.getTotalWorldTime() + ANGRY_SHIELD_LOCKOUT_TICKS;
        SHIELD_LOCKOUT_UNTIL.put(player.getUniqueID(), Long.valueOf(until));
        angryShieldBreaks++;
        // Play the shield-break feedback and spawn break particles around the player.
        World world = player.worldObj;
        world.playSoundEffect(player.posX, player.posY, player.posZ, "random.break", 1.0F, 0.8F);
        sendParticles(world, "crit", player.posX, player.posY + 1.0D, player.posZ, 12, 0.5D, 0.5D, 0.5D, 0.15D);
        sendParticles(world, "smoke", player.posX, player.posY + 1.0D, player.posZ, 8, 0.4D, 0.4D, 0.4D, 0.05D);
        // HUD-only notice (action bar above the hotbar): no chat message is sent.
        sendShieldLockUpdate(player, ANGRY_SHIELD_LOCKOUT_TICKS);
        // Ordinary physical mob damage with the head difficulty table; the shield is already
        // disabled above, while armour/resistance/enchantments apply normally.
        player.hurtResistantTime = 0;
        dealHeadPhysicalDamage(naga, player);
        LOGGER.info("[TwilightWorldVariations] Naga angry charge broke {}'s shield and dealt {} damage; shield locked for {} ticks",
                player.getCommandSenderName(), physicalDamageForDifficulty(player.worldObj, true), ANGRY_SHIELD_LOCKOUT_TICKS);
    }

    /** Standard physical mob attack damage for the Naga's head; its event amount is set by the difficulty table. */
    private static boolean dealHeadPhysicalDamage(EntityTFNaga naga, EntityPlayer target) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.headDamagePending = true;
        try {
            return target.attackEntityFrom(DamageSource.causeMobDamage(naga), HEAD_ATTACK_BASE);
        } finally {
            st.headDamagePending = false;
        }
    }

    /** The Naga's attack power table: head 4/6/9, body 2/3/4 for Easy/Normal/Hard. */
    private static float physicalDamageForDifficulty(World world, boolean head) {
        int difficulty = world == null || world.difficultySetting == null ? 2
                : world.difficultySetting.getDifficultyId();
        if (difficulty == 0) {
            return 0.0F; // peaceful
        }
        if (head) {
            return difficulty == 1 ? HEAD_DAMAGE_EASY : (difficulty == 3 ? HEAD_DAMAGE_HARD : HEAD_DAMAGE_NORMAL);
        }
        return difficulty == 1 ? BODY_DAMAGE_EASY : (difficulty == 3 ? BODY_DAMAGE_HARD : BODY_DAMAGE_NORMAL);
    }

    /** Test hook: apply one head physical attack from the Naga to a test player. */
    public static boolean debugHeadAttackForTest(EntityTFNaga naga, EntityPlayer player) {
        return dealHeadPhysicalDamage(naga, player);
    }

    /** Test hook: apply one body physical attack from the Naga to a test player. */
    public static boolean debugBodyAttackForTest(EntityTFNaga naga, EntityPlayer player) {
        NagaState st = STATES.get(naga);
        if (st == null) {
            st = new NagaState();
            STATES.put(naga, st);
        }
        st.headDamagePending = false;
        return player.attackEntityFrom(DamageSource.causeMobDamage(naga), 2.0F);
    }

    private void applyChargeShieldStun(EntityPlayer player, EntityTFNaga naga, NagaState st, ItemStack shield) {
        double dx = naga.posX - player.posX;
        double dz = naga.posZ - player.posZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.0001D) {
            float yawRad = player.rotationYaw * (float) Math.PI / 180.0F;
            dx = -MathHelper.sin(yawRad);
            dz = MathHelper.cos(yawRad);
            len = 1.0D;
        }
        dx /= len;
        dz /= len;
        st.state = State.STUNNED;
        st.stunTicks = STUN_TICKS;
        st.knockTicks = NAGA_STUN_KNOCK_TICKS;
        st.knockVx = dx * NAGA_STUN_KNOCK_START;
        st.knockVz = dz * NAGA_STUN_KNOCK_START;
        st.angryChosen = false;
        st.angryCalculated = false;
        st.chargeTicks = 0;
        naga.attackTime = 0;

        naga.hurtResistantTime = 0;
        naga.hurtTime = 0;
        boolean hurtApplied = naga.attackEntityFrom(DamageSource.causePlayerDamage(player), CHARGE_STUN_DAMAGE);
        naga.motionX = 0.0D;
        naga.motionY = 0.0D;
        naga.motionZ = 0.0D;

        // Knock the player away from the Naga without damaging them (the original hit was cancelled).
        player.addVelocity(-dx * PLAYER_KNOCKBACK, PLAYER_KNOCKBACK_Y, -dz * PLAYER_KNOCKBACK);
        player.velocityChanged = true;

        // Normalise the shield wear of this blocked charge hit to exactly 5 durability in survival.
        Integer preHitRaw = PRE_HIT_SHIELD_RAW.remove(player);
        if (!player.capabilities.isCreativeMode && preHitRaw != null && getToolRawDamage(shield) >= 0) {
            int targetRaw = preHitRaw.intValue() + CHARGE_SHIELD_DURABILITY;
            if (getToolRawDamage(shield) != targetRaw) {
                setToolRawDamage(shield, targetRaw);
            }
        }
        chargeShieldStuns++;
        spawnCritRing(naga);
        LOGGER.info("[TwilightWorldVariations] Naga charge blocked by {}: stun={} ticks, nagaDamage={} (applied={}), nagaHealth={}, shield={}",
                player.getCommandSenderName(), STUN_TICKS, CHARGE_STUN_DAMAGE, hurtApplied,
                String.format(Locale.ROOT, "%.1f", naga.getHealth()),
                shield == null || shield.getItem() == null ? "null" : shield.getItem().getClass().getName());
    }

    private void tickStun(EntityTFNaga naga, NagaState st) {
        if (st.knockTicks > 0) {
            naga.moveEntity(st.knockVx, 0.0D, st.knockVz);
            st.knockVx *= NAGA_STUN_KNOCK_DRAG;
            st.knockVz *= NAGA_STUN_KNOCK_DRAG;
            st.knockTicks--;
            naga.motionX = 0.0D;
            naga.motionY = 0.0D;
            naga.motionZ = 0.0D;
            naga.velocityChanged = true;
        }
        if (naga.hurtResistantTime > 0) {
            naga.hurtResistantTime--;
        }
        if (naga.hurtTime > 0) {
            naga.hurtTime--;
        }
        if ((st.stunTicks & 1) == 0) {
            spawnCritRing(naga);
        }
        st.stunTicks--;
        if (st.stunTicks <= 0) {
            beginCircle(naga, st);
        }
    }

    private void tickAngryVisual(EntityTFNaga naga, NagaState st) {
        boolean angryVisual = st.angryChosen
                && (st.state == State.INTIMIDATE || st.state == State.GAZE || st.state == State.ANGRY_CHARGE);
        if (!angryVisual) {
            return;
        }
        // Red-hot head/body: hold a small hurtTime value so the vanilla red damage overlay stays
        // visible on the Naga (including its head) for as long as the angry state lasts.
        if (naga.hurtTime < 6) {
            naga.hurtTime = 6;
        }
        if ((st.visualTicks & 1) == 0) {
            double py = naga.posY + naga.height + 0.25D;
            sendParticles(naga.worldObj, "angryVillager", naga.posX, py, naga.posZ, 3, 0.75D, 0.25D, 0.75D, 0.0D);
            angryParticleBursts++;
        }
    }

    // ------------------------------------------------------------------
    // Movement, gravity, block destruction, gaze and particles
    // ------------------------------------------------------------------
    private void moveNagaWithGravity(EntityTFNaga naga, double vx, double vz, double unused) {
        naga.motionY -= 0.08D;
        naga.motionY *= 0.98D;
        naga.moveEntity(vx, naga.motionY, vz);
        if (naga.onGround) {
            naga.motionY = 0.0D;
        }
    }

    private void applyGravityOnly(EntityTFNaga naga) {
        naga.motionX *= 0.5D;
        naga.motionZ *= 0.5D;
        if (Math.abs(naga.motionX) < 0.005D) {
            naga.motionX = 0.0D;
        }
        if (Math.abs(naga.motionZ) < 0.005D) {
            naga.motionZ = 0.0D;
        }
        naga.motionY -= 0.08D;
        naga.motionY *= 0.98D;
        naga.moveEntity(naga.motionX, naga.motionY, naga.motionZ);
        if (naga.onGround) {
            naga.motionY = 0.0D;
        }
    }

    private void breakBlocksInNagaBox(EntityTFNaga naga, double forwardX, double forwardZ, boolean leavesOnly) {
        if (!nagaMayDestroyBlocks(naga.worldObj)) {
            return;
        }
        World world = naga.worldObj;
        if (world == null || world.isRemote) {
            return;
        }
        AxisAlignedBB bb = naga.boundingBox;
        double minX = Math.floor(bb.minX - 0.75D + Math.min(0.0D, forwardX));
        double maxX = Math.floor(bb.maxX + 0.75D + Math.max(0.0D, forwardX));
        double minZ = Math.floor(bb.minZ - 0.75D + Math.min(0.0D, forwardZ));
        double maxZ = Math.floor(bb.maxZ + 0.75D + Math.max(0.0D, forwardZ));
        int minY = MathHelper.floor_double(bb.minY + 1.01D);
        int maxY = MathHelper.floor_double(bb.maxY);
        for (int x = (int) minX; x <= (int) maxX; x++) {
            for (int z = (int) minZ; z <= (int) maxZ; z++) {
                for (int y = Math.max(1, minY); y <= Math.min(254, maxY); y++) {
                    Block block = world.getBlock(x, y, z);
                    if (block == null || block == Blocks.air) {
                        continue;
                    }
                    if (leavesOnly && block.getMaterial() != net.minecraft.block.material.Material.leaves) {
                        continue;
                    }
                    destroyBlockForNaga(world, x, y, z, block);
                }
            }
        }
    }

    private void crumbleBelowTarget(EntityTFNaga naga, EntityPlayer target, int range) {
        if (!nagaMayDestroyBlocks(naga.worldObj)) {
            return;
        }
        World world = naga.worldObj;
        if (world == null || world.isRemote || target == null) {
            return;
        }
        int floor = (int) naga.boundingBox.minY;
        int targetY = (int) target.boundingBox.minY;
        if (targetY <= floor) {
            return;
        }
        // High-version crumbleBelowTarget: random blocks around the target's feet/height.
        int dx = (int) target.posX + naga.getRNG().nextInt(range) - naga.getRNG().nextInt(range);
        int dz = (int) target.posZ + naga.getRNG().nextInt(range) - naga.getRNG().nextInt(range);
        int dy = targetY - naga.getRNG().nextInt(range)
                + naga.getRNG().nextInt(range > 1 ? range - 1 : range);
        if (dy <= floor) {
            dy = targetY;
        }
        boolean broke = false;
        Block block = world.getBlock(dx, dy, dz);
        if (block != null && block != Blocks.air) {
            broke = destroyBlockForNaga(world, dx, dy, dz, block);
        }
        // Also target the block directly under the player's feet so a player standing on a
        // pillar/tower is actually undermined (the requirement's "destroy the block under the
        // player's feet from afar").
        int fx = MathHelper.floor_double(target.posX);
        int fz = MathHelper.floor_double(target.posZ);
        int fy = MathHelper.floor_double(target.boundingBox.minY - 0.01D);
        if (fy > floor) {
            Block foot = world.getBlock(fx, fy, fz);
            if (foot != null && foot != Blocks.air) {
                broke |= destroyBlockForNaga(world, fx, fy, fz, foot);
            }
        }
        if (broke) {
            spawnCrumbleCritParticles(naga);
        }
    }

    private boolean destroyBlockForNaga(World world, int x, int y, int z, Block block) {
        if (!nagaMayDestroyBlocks(world)) {
            return false;
        }
        if (block == null || block == Blocks.air) {
            return false;
        }
        net.minecraft.block.material.Material material = block.getMaterial();
        if (material == null || material.isLiquid() || material == net.minecraft.block.material.Material.air
                || material == net.minecraft.block.material.Material.fire || material == net.minecraft.block.material.Material.portal) {
            return false;
        }
        float hardness = block.getBlockHardness(world, x, y, z);
        if (hardness < 0.0F) {
            return false; // unbreakable (bedrock, end portal frame, ...)
        }
        int meta = world.getBlockMetadata(x, y, z);
        // Drop items like a player/destroyBlock would (leaves drop normally too).
        block.dropBlockAsItem(world, x, y, z, meta, 0);
        world.setBlock(x, y, z, Blocks.air, 0, 2);
        world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta << 12));
        blocksDestroyed++;
        return true;
    }

    /**
     * Safely sends an S2A particle packet to real players near the point. WorldServer's helper
     * naively casts every entry of playerEntities and dereferences playerNetServerHandler, which
     * crashes for offline/test EntityPlayerMPs without a network handler; this variant only sends
     * to players that actually have a net handler and mirrors the same 16-block range.
     */
    private static void sendParticles(World world, String name, double x, double y, double z,
            int count, double dx, double dy, double dz, double speed) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        S2APacketParticles packet = new S2APacketParticles(name, (float) x, (float) y, (float) z,
                (float) dx, (float) dy, (float) dz, (float) speed, count);
        for (Object o : world.playerEntities) {
            if (!(o instanceof EntityPlayerMP)) {
                continue;
            }
            EntityPlayerMP player = (EntityPlayerMP) o;
            if (player.playerNetServerHandler == null) {
                continue;
            }
            ChunkCoordinates coords = player.getPlayerCoordinates();
            double ddx = x - coords.posX;
            double ddy = y - coords.posY;
            double ddz = z - coords.posZ;
            if (ddx * ddx + ddy * ddy + ddz * ddz <= 256.0D) {
                player.playerNetServerHandler.sendPacket(packet);
            }
        }
    }

    private void spawnCritRing(EntityTFNaga naga) {
        critRingsSpawned++;
        double centerY = naga.posY + naga.height + 0.35D;
        for (int i = 0; i < CRIT_RING_POINTS; i++) {
            double angle = (Math.PI * 2.0D * i) / CRIT_RING_POINTS;
            double px = naga.posX + Math.cos(angle) * CRIT_RING_RADIUS;
            double pz = naga.posZ + Math.sin(angle) * CRIT_RING_RADIUS;
            sendParticles(naga.worldObj, "crit", px, centerY, pz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private void spawnCrumbleCritParticles(EntityTFNaga naga) {
        // High-version crumbleBelowTarget sparkle: 20 crit particles around the Naga.
        sendParticles(naga.worldObj, "crit", naga.posX, naga.posY + naga.height * 0.5D, naga.posZ, 20,
                naga.width, naga.height * 0.5D, naga.width, 0.12D);
    }

    // ------------------------------------------------------------------
    // Body segments (shrink/grow with health) via the original Naga methods
    // ------------------------------------------------------------------
    private void updateSegments(EntityTFNaga naga) {
        try {
            if (methodSetSegments != null) {
                methodSetSegments.invoke(naga);
            }
            if (methodEnsureSegments != null) {
                methodEnsureSegments.invoke(naga);
            }
            if (methodMoveSegments != null) {
                methodMoveSegments.invoke(naga);
            }
            if (fieldBody != null && fieldCurrentSegments != null) {
                Object[] body = (Object[]) fieldBody.get(naga);
                int count = fieldCurrentSegments.getInt(naga);
                if (body != null) {
                    for (int i = 0; i < count && i < body.length; i++) {
                        Object segment = body[i];
                        if (segment instanceof EntityTFNagaSegment) {
                            EntityTFNagaSegment seg = (EntityTFNagaSegment) segment;
                            if (!seg.isDead && !seg.addedToChunk) {
                                naga.worldObj.spawnEntityInWorld(seg);
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            // Never let segment reflection break the Naga tick; log once per class issue is noisy,
            // so just log the first occurrence with stack trace.
            LOGGER.error("[TwilightWorldVariations] Naga body segment update failed", t);
        }
    }

    // ------------------------------------------------------------------
    // Tinkers' Defense / Battlegear2 / Backhand reflection helpers
    // ------------------------------------------------------------------
    public static ItemStack getOffhandItem(EntityPlayer player) {
        if (player == null) {
            return null;
        }
        try {
            Class<?> backhand = Class.forName("xonin.backhand.api.core.BackhandUtils");
            Method getter = backhand.getMethod("getOffhandItem", EntityPlayer.class);
            Object result = getter.invoke(null, player);
            if (result instanceof ItemStack) {
                return (ItemStack) result;
            }
        } catch (Throwable ignored) {
        }
        try {
            Object inventory = player.inventory;
            if (inventory != null) {
                for (Method method : inventory.getClass().getMethods()) {
                    if (method.getParameterTypes().length == 0 && ItemStack.class.isAssignableFrom(method.getReturnType())) {
                        String name = method.getName().toLowerCase(Locale.ROOT);
                        if (name.contains("offhand")) {
                            Object result = method.invoke(inventory);
                            if (result instanceof ItemStack) {
                                return (ItemStack) result;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean isTinkersDefenseShield(ItemStack stack) {
        if (stack == null || stack.getItem() == null) {
            return false;
        }
        String className = stack.getItem().getClass().getName();
        return className.startsWith("gmail.Lance5057.") && className.toLowerCase(Locale.ROOT).contains("shield");
    }

    private static boolean isBattlegearBlocking(EntityPlayer player) {
        try {
            Method m = player.getClass().getMethod("battlegear2$isBlockingWithShield");
            Object r = m.invoke(player);
            return Boolean.TRUE.equals(r);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void setBattlegearBlocking(EntityPlayer player, boolean blocking) {
        try {
            Method m = player.getClass().getMethod("battlegear2$setBlockingWithShield", boolean.class);
            m.invoke(player, Boolean.valueOf(blocking));
        } catch (Throwable ignored) {
        }
    }

    public static boolean isBlockingWithTinkersShield(EntityPlayer player) {
        if (player == null) {
            return false;
        }
        if (isBattlegearBlocking(player)) {
            ItemStack shield = getOffhandItem(player);
            if (isTinkersDefenseShield(shield)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isShieldLockedOut(EntityPlayer player) {
        return getShieldLockoutTicks(player) > 0;
    }

    private void enforceShieldLockout(EntityPlayer player) {
        int remaining = getShieldLockoutTicks(player);
        if (remaining > 0) {
            if (isBattlegearBlocking(player)) {
                setBattlegearBlocking(player, false);
            }
            // Keep the client-side action-bar countdown authoritative (every 5 ticks = 0.25s).
            if (player.worldObj != null && player.worldObj.getTotalWorldTime() % 5L == 0L) {
                sendShieldLockUpdate(player, remaining);
            }
        }
    }

    /** Sends the shield-break HUD notice/countdown to a real connected player (never chat). */
    private static void sendShieldLockUpdate(EntityPlayer player, int ticks) {
        if (!(player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP mp = (EntityPlayerMP) player;
        if (mp.playerNetServerHandler == null || TwilightWorldVariations.NETWORK == null) {
            return; // offline test player or channel not ready
        }
        try {
            TwilightWorldVariations.NETWORK.sendTo(new NagaShieldLockMessage(ticks), mp);
        } catch (Throwable t) {
            LOGGER.debug("[TwilightWorldVariations] could not send shield HUD message: {}", t.toString());
        }
    }

    public static boolean setPlayerShieldBlockingForTest(EntityPlayer player, boolean blocking) {
        try {
            Method m = player.getClass().getMethod("battlegear2$setBlockingWithShield", boolean.class);
            m.invoke(player, Boolean.valueOf(blocking));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean setPlayerOffhandForTest(EntityPlayer player, ItemStack stack) {
        try {
            Class<?> backhand = Class.forName("xonin.backhand.api.core.BackhandUtils");
            Method setter = backhand.getMethod("setPlayerOffhandItem", EntityPlayer.class, ItemStack.class);
            setter.invoke(null, player, stack);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static ItemStack createTestTinkersShield() {
        try {
            Class<?> defense = Class.forName("gmail.Lance5057.TinkersDefense");
            Field field = defense.getField("tool_heaterShield");
            Object item = field.get(null);
            if (!(item instanceof net.minecraft.item.Item)) {
                return null;
            }
            ItemStack stack = new ItemStack((net.minecraft.item.Item) item, 1, 0);
            NBTTagCompound tag = new NBTTagCompound();
            NBTTagCompound tool = new NBTTagCompound();
            tool.setInteger("Damage", 0);
            tool.setInteger("TotalDurability", 500);
            tool.setInteger("MiningSpeed", 200);
            tool.setInteger("Attack", 0);
            tool.setInteger("BaseDamage", 0);
            tag.setTag("InfiTool", tool);
            stack.setTagCompound(tag);
            return stack;
        } catch (Throwable t) {
            return null;
        }
    }

    public static int getToolRawDamage(ItemStack stack) {
        if (stack == null || stack.getTagCompound() == null || !stack.getTagCompound().hasKey("InfiTool")) {
            return -1;
        }
        return stack.getTagCompound().getCompoundTag("InfiTool").getInteger("Damage");
    }

    public static int getToolTotalDurability(ItemStack stack) {
        if (stack == null || stack.getTagCompound() == null || !stack.getTagCompound().hasKey("InfiTool")) {
            return -1;
        }
        return stack.getTagCompound().getCompoundTag("InfiTool").getInteger("TotalDurability");
    }

    public static void setToolRawDamage(ItemStack stack, int rawDamage) {
        if (stack == null || rawDamage < 0) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        NBTTagCompound tool = tag.getCompoundTag("InfiTool");
        tool.setInteger("Damage", rawDamage);
        tag.setTag("InfiTool", tool);
    }
}
