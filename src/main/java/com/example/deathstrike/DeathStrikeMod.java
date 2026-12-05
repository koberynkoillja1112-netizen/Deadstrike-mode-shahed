package com.example.deathstrike;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(DeathStrikeMod.MOD_ID)
public class DeathStrikeMod {
    public static final String MOD_ID = "deathstrike";

    /** Дрон появляется позади цели и выше неё: sqrt(24² + 18²) = 30 блоков по прямой. */
    public static final double START_BEHIND = 24.0;
    public static final double START_HEIGHT = 18.0;

    public DeathStrikeMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(bus);
        ModSounds.SOUNDS.register(bus);
        // обработчики событий (DoomedMobs) подключаются сами через @Mod.EventBusSubscriber
    }

    /**
     * Дрон появляется сзади-сверху (≈30 блоков от цели), кружит и влетает в жертву.
     * «Сзади» = с противоположной от убийцы стороны (моб как раз повёрнут лицом к убийце);
     * если убийцы нет — позади жертвы по направлению её взгляда.
     */
    public static DroneEntity spawnDrone(ServerLevel level, LivingEntity victim, DamageSource source) {
        Vec3 target = victim.position();

        double dx = 0.0, dz = 0.0;
        Entity attacker = source == null ? null : source.getEntity();
        if (attacker != null) {
            dx = target.x - attacker.getX(); // от убийцы через жертву и дальше
            dz = target.z - attacker.getZ();
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-3) {
            double yaw = Math.toRadians(victim.getYRot());
            dx = Math.sin(yaw); // обратное направлению взгляда
            dz = -Math.cos(yaw);
            len = 1.0;
        }
        dx /= len;
        dz /= len;

        DroneEntity drone = ModEntities.DRONE.get().create(level);
        drone.launch(target, (float) Math.atan2(dz, dx));
        level.addFreshEntity(drone);
        return drone;
    }
}
