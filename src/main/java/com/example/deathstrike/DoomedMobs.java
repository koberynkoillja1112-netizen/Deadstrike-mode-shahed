package com.example.deathstrike;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Смерть врага «с шахедом»: смерть отменяется, моб замирает и провожает взглядом
 * дрон, который кружит над ним и пикирует. В момент взрыва моб умирает по-настоящему
 * (с тем же источником урона, поэтому дроп и опыт достаются убийце).
 * Эффект только если убил игрок.
 */
@Mod.EventBusSubscriber(modid = DeathStrikeMod.MOD_ID)
public class DoomedMobs {
    /** Боссов (дракон, иссушитель, варден) не трогаем. */
    public static final float MAX_HEALTH_LIMIT = 100.0f;

    private static final Map<UUID, Doomed> DOOMED = new HashMap<>();
    private static final Set<UUID> FINISHING = new HashSet<>();

    private static class Doomed {
        final LivingEntity mob;
        final DamageSource source;
        final DroneEntity drone;
        int ticksLeft = DroneEntity.FLIGHT_TICKS;

        Doomed(LivingEntity mob, DamageSource source, DroneEntity drone) {
            this.mob = mob;
            this.source = source;
            this.drone = drone;
        }
    }

    /** Смерть отменяется, запускается анимация. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        DamageSource source = event.getSource();
        if (!(entity instanceof Enemy)) return;
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (!(source.getEntity() instanceof Player)) return; // эффект только когда убил игрок
        UUID id = entity.getUUID();
        if (FINISHING.contains(id) || DOOMED.containsKey(id)) return; // умирает по-настоящему
        if (entity.getMaxHealth() >= MAX_HEALTH_LIMIT) return;

        event.setCanceled(true);
        entity.setHealth(1.0f);
        entity.setInvulnerable(true);
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
            mob.getNavigation().stop();
        }

        DroneEntity drone = DeathStrikeMod.spawnDrone(level, entity, source);
        DOOMED.put(id, new Doomed(entity, source, drone));
    }

    /** Игроки и боссы: смерть не откладывается, дрон прилетает сразу (тоже только если убил игрок). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeathFinal(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        DamageSource source = event.getSource();
        UUID id = entity.getUUID();
        if (FINISHING.contains(id) || DOOMED.containsKey(id)) return; // дрон для этого моба уже был
        if (!(source.getEntity() instanceof Player)) return;
        if (!(entity instanceof Player) && !(entity instanceof Enemy)) return;
        if (!(entity.level() instanceof ServerLevel level)) return;

        DeathStrikeMod.spawnDrone(level, entity, source);
    }

    /** Пока над мобом шахед, ударить его нельзя (ни рукой, ни луком, ни из креатива). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        UUID id = event.getEntity().getUUID();
        if (FINISHING.contains(id)) return; // добивающий удар самого мода
        if (DOOMED.containsKey(id) && !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tick();
    }

    /** Если сервер закрывают посреди анимации, возвращаем мобам обычное состояние. */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (Doomed d : DOOMED.values()) {
            d.mob.setInvulnerable(false);
            if (d.mob instanceof Mob m) m.setNoAi(false);
        }
        DOOMED.clear();
        FINISHING.clear();
    }

    private static void tick() {
        if (DOOMED.isEmpty()) return;

        List<Doomed> finished = new ArrayList<>();
        Iterator<Doomed> it = DOOMED.values().iterator();
        while (it.hasNext()) {
            Doomed d = it.next();
            LivingEntity mob = d.mob;
            if (mob.isRemoved() || !mob.isAlive()) {
                it.remove();
                continue;
            }

            // провожает взглядом летящий дрон (пока он не слишком близко, чтобы голова не дёргалась)
            if (!d.drone.isRemoved()) {
                Vec3 eye = mob.getEyePosition();
                Vec3 dronePos = d.drone.pathPosition(); // сервер сам дрона не двигает, берём расчётную точку
                double dx = dronePos.x - eye.x;
                double dy = dronePos.y - eye.y;
                double dz = dronePos.z - eye.z;
                double horizontal = Math.sqrt(dx * dx + dz * dz);
                if (horizontal > 2.0) {
                    float targetYaw = (float) (Mth.atan2(-dx, dz) * 180.0 / Math.PI);
                    float targetPitch = (float) (-(Mth.atan2(dy, horizontal) * 180.0 / Math.PI));
                    float yaw = Mth.rotLerp(0.3f, mob.getYRot(), targetYaw);
                    mob.setYRot(yaw);
                    mob.setYBodyRot(yaw);
                    mob.setYHeadRot(yaw);
                    mob.setXRot(Mth.lerp(0.3f, mob.getXRot(), targetPitch));
                }
            }
            // стоит на месте, пока летит дрон
            mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);

            if (--d.ticksLeft <= 0) {
                it.remove();
                finished.add(d);
            }
        }

        for (Doomed d : finished) finish(d);
    }

    private static void finish(Doomed d) {
        LivingEntity mob = d.mob;
        UUID id = mob.getUUID();
        FINISHING.add(id);
        mob.setInvulnerable(false);
        if (mob instanceof Mob m) m.setNoAi(false);
        mob.hurt(d.source, 1000.0f);
        if (mob.isAlive()) mob.kill();
        FINISHING.remove(id);
    }
}
