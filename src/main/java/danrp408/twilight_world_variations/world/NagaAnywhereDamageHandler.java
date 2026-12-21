package danrp408.twilight_world_variations.world;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import danrp408.twilight_world_variations.config.ModConfig;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import twilightforest.entity.boss.EntityTFNaga;
import twilightforest.entity.boss.EntityTFNagaSegment;

/**
 * Optional config-gated handler for {@code nagaAnywhereDamage.enabled}.
 *
 * <p>Twilight Forest's {@code EntityTFNaga.attackEntityFrom} rejects all entity damage when the
 * attacker is outside the Naga's home box (home X/Z +-46, home Y +-7 around the spawner home
 * position). When {@code nagaAnywhereDamage.enabled} is true, this handler temporarily points the
 * Naga's home at the attacking player for the attack tick only, so the vanilla check accepts the
 * hit; the original home coordinates and radius are restored at the end of the same server tick.
 * The Naga's normal target-selection logic is not modified (it keeps receiving the original home
 * position on every subsequent tick). When the option is false this handler does nothing and the
 * vanilla Twilight Forest restriction applies unchanged.</p>
 *
 * <p>Melee attacks are handled through Forge's AttackEntityEvent (for both the Naga head and its
 * body segments). Player arrows and throwables are handled at the start of the server tick by
 * temporarily overriding nearby Nagas' home to the shooter's position for that tick.</p>
 */
public final class NagaAnywhereDamageHandler {
    public static final NagaAnywhereDamageHandler INSTANCE = new NagaAnywhereDamageHandler();

    private static final Map<EntityTFNaga, HomeSnapshot> SAVED_HOMES = new IdentityHashMap<EntityTFNaga, HomeSnapshot>();
    private static final Field SEGMENT_NAGA_FIELD = findSegmentField();

    private static final class HomeSnapshot {
        final int x;
        final int y;
        final int z;
        final int radius;

        HomeSnapshot(int x, int y, int z, int radius) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
        }
    }

    private NagaAnywhereDamageHandler() {
    }

    private static Field findSegmentField() {
        try {
            Field field = EntityTFNagaSegment.class.getDeclaredField("naga");
            field.setAccessible(true);
            return field;
        } catch (Throwable t) {
            return null;
        }
    }

    private static EntityTFNaga resolveNaga(Entity target) {
        if (target instanceof EntityTFNaga) {
            return (EntityTFNaga) target;
        }
        if (target instanceof EntityTFNagaSegment && SEGMENT_NAGA_FIELD != null) {
            try {
                Object value = SEGMENT_NAGA_FIELD.get(target);
                if (value instanceof EntityTFNaga) {
                    return (EntityTFNaga) value;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void overrideHomeForAttack(EntityTFNaga naga, EntityPlayer attacker) {
        if (naga == null || attacker == null || naga.worldObj == null || naga.worldObj.isRemote) {
            return;
        }
        if (!naga.hasHome()) {
            return; // already without a TF home restriction
        }
        if (!SAVED_HOMES.containsKey(naga)) {
            ChunkCoordinates home = naga.getHomePosition();
            float maxDistance = naga.getMaximumHomeDistance();
            SAVED_HOMES.put(naga, new HomeSnapshot(home.posX, home.posY, home.posZ,
                    maxDistance > 0.0F ? Math.round(maxDistance) : 46));
        }
        naga.setHomeArea(MathHelper.floor_double(attacker.posX), MathHelper.floor_double(attacker.posY),
                MathHelper.floor_double(attacker.posZ), 46);
    }

    /** Forge bus: player melee attack (left click), including Naga body segments. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttackEntity(AttackEntityEvent event) {
        if (!ModConfig.nagaAnywhereDamageEnabled || event == null) {
            return;
        }
        EntityPlayer player = event.entityPlayer;
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        EntityTFNaga naga = resolveNaga(event.target);
        if (naga == null) {
            return;
        }
        overrideHomeForAttack(naga, player);
    }

    /** FML bus: per server tick temporary overrides for player projectiles and restoration. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.END) {
            restoreHomes();
            return;
        }
        if (!ModConfig.nagaAnywhereDamageEnabled) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.worldServers == null) {
            return;
        }
        for (World world : server.worldServers) {
            if (world == null || world.isRemote) {
                continue;
            }
            Entity[] loaded;
            try {
                loaded = (Entity[]) world.loadedEntityList.toArray(new Entity[0]);
            } catch (Throwable ignored) {
                continue;
            }
            for (int i = 0; i < loaded.length; i++) {
                Entity projectile = loaded[i];
                Entity shooter = null;
                if (projectile instanceof EntityArrow) {
                    shooter = ((EntityArrow) projectile).shootingEntity;
                } else if (projectile instanceof EntityThrowable) {
                    shooter = ((EntityThrowable) projectile).getThrower();
                }
                if (!(shooter instanceof EntityPlayer) || shooter.worldObj != world || !shooter.isEntityAlive()) {
                    continue;
                }
                EntityPlayer player = (EntityPlayer) shooter;
                for (int j = 0; j < loaded.length; j++) {
                    if (!(loaded[j] instanceof EntityTFNaga)) {
                        continue;
                    }
                    EntityTFNaga naga = (EntityTFNaga) loaded[j];
                    if (naga.worldObj == world && naga.getDistanceSqToEntity(projectile) <= 4096.0D) {
                        overrideHomeForAttack(naga, player);
                    }
                }
            }
        }
    }

    private static void restoreHomes() {
        if (SAVED_HOMES.isEmpty()) {
            return;
        }
        ArrayList<Map.Entry<EntityTFNaga, HomeSnapshot>> entries =
                new ArrayList<Map.Entry<EntityTFNaga, HomeSnapshot>>(SAVED_HOMES.entrySet());
        SAVED_HOMES.clear();
        for (Map.Entry<EntityTFNaga, HomeSnapshot> entry : entries) {
            EntityTFNaga naga = entry.getKey();
            HomeSnapshot home = entry.getValue();
            if (naga == null || home == null) {
                continue;
            }
            try {
                naga.setHomeArea(home.x, home.y, home.z, home.radius);
            } catch (Throwable ignored) {
            }
        }
    }
}
