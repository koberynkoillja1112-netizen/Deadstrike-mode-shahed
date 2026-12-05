package com.example.deathstrike;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/**
 * Чисто визуальная сущность: без коллизии, без хитбокса для ударов, без урона.
 *
 * Путь (3 секунды): сначала дрон кружит над целью (сзади-сверху, ~30 блоков), а когда звук
 * мотора нарастает, закладывает пике по спирали и влетает в цель.
 * Позицию считает КЛИЕНТ сам по формуле offsetAt(); сервер свою позицию не двигает
 * (так нет рывков от пакетов синхронизации) и только считает тики до взрыва.
 */
public class DroneEntity extends Entity {
    public static final int FLIGHT_TICKS = 60;      // 3 секунды
    /** Доля полёта, пока дрон кружит; после неё — пике (подгоняется под нарастание звука). */
    private static final double ORBIT_SHARE = 0.5;

    private static final EntityDataAccessor<Float> START_ANGLE =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.FLOAT);

    private int flightTicks = 0;
    private boolean ready = false;     // знаем ли цель и стартовый угол
    private Vec3 target = Vec3.ZERO;
    private float startAngle = 0.0f;
    private Vec3 motion = Vec3.ZERO;   // смещение за последний тик (для носа и дымного следа)

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    /** Вызывать до addFreshEntity. angle — направление «сзади» цели в радианах (atan2(dz, dx)). */
    public void launch(Vec3 target, float angle) {
        this.target = target;
        this.startAngle = angle;
        this.ready = true;
        this.entityData.set(START_ANGLE, angle); // клиент по нему восстановит путь
        Vec3 start = target.add(offsetAt(angle, 0));
        this.setPos(start.x, start.y, start.z);
    }

    /** Смещение дрона относительно цели на тике t. */
    private static Vec3 offsetAt(double angle0, int t) {
        double u = Math.min(1.0, t / (double) FLIGHT_TICKS);

        // w: 0 → 1 — насколько дрон «схлопнулся» к цели
        double w;
        if (u < ORBIT_SHARE) {
            w = 0.2 * (u / ORBIT_SHARE);                      // кружит, чуть снижаясь
        } else {
            double s = (u - ORBIT_SHARE) / (1.0 - ORBIT_SHARE);
            w = 0.2 + 0.8 * (0.15 * s + 0.85 * s * s * s);    // пике: всё быстрее к концу
        }

        double r = DeathStrikeMod.START_BEHIND * (1.0 - w);
        double h = DeathStrikeMod.START_HEIGHT * (1.0 - w);
        double angle = angle0 + 2.0 * Math.PI * u;            // один полный оборот за полёт
        return new Vec3(Math.cos(angle) * r, h, Math.sin(angle) * r);
    }

    /** Где дрон должен быть сейчас (на сервере сама сущность не двигается). */
    public Vec3 pathPosition() {
        return ready ? target.add(offsetAt(startAngle, flightTicks)) : this.position();
    }

    /** 0 → 1 от старта до взрыва. */
    public float getProgress() {
        return Math.min(1.0f, flightTicks / (float) FLIGHT_TICKS);
    }

    private void updateRotation(Vec3 v) {
        double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
        this.setYRot((float) (Mth.atan2(-v.x, v.z) * 180.0 / Math.PI));
        this.setXRot((float) (-(Mth.atan2(v.y, horizontal) * 180.0 / Math.PI)));
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (!ready) {
                float a = this.entityData.get(START_ANGLE);
                if (Float.isNaN(a)) return; // данные от сервера ещё не пришли
                this.startAngle = a;
                this.target = this.position().subtract(offsetAt(a, 0)); // сейчас дрон ещё в стартовой точке
                this.ready = true;
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DroneClientHooks.startFlightSound(this));
            }
            if (flightTicks < FLIGHT_TICKS) {
                flightTicks++;
                Vec3 next = pathPosition();
                motion = next.subtract(this.position());
                this.setPos(next.x, next.y, next.z);
                if (motion.lengthSqr() > 1.0E-6) {
                    updateRotation(motion);
                    spawnTrail(motion);
                }
            }
        } else {
            flightTicks++;
            if (flightTicks >= FLIGHT_TICKS) explode();
        }
    }

    private void spawnTrail(Vec3 velocity) {
        Vec3 dir = velocity.normalize();
        Vec3 tail = this.position().subtract(dir.scale(1.5)); // хвост модели
        for (int i = 0; i < 4; i++) {
            Vec3 p = tail.subtract(velocity.scale(i / 4.0));
            this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y, p.z, 0.0, 0.01, 0.0);
        }
    }

    private void explode() {
        ServerLevel level = (ServerLevel) this.level();
        level.playSound(null, target.x, target.y, target.z, SoundEvents.GENERIC_EXPLODE,
                SoundSource.BLOCKS, 4.0f,
                (1.0f + (level.random.nextFloat() - level.random.nextFloat()) * 0.2f) * 0.7f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, target.x, target.y, target.z, 1, 0, 0, 0, 0);
        spawnEarthBurst(level);
        this.discard(); // урона и разрушения блоков нет: Level.explode не вызывается
    }

    /** Вместо кратера: частички блока, на котором стоял моб, разлетаются в стороны и вверх. */
    private void spawnEarthBurst(ServerLevel level) {
        BlockState ground = null;
        BlockPos pos = BlockPos.containing(target.x, target.y - 0.2, target.z);
        for (int i = 0; i < 4 && ground == null; i++, pos = pos.below()) {
            BlockState s = level.getBlockState(pos);
            if (!s.isAir() && s.getFluidState().isEmpty()) ground = s;
        }
        if (ground == null) return; // моб над водой/пустотой — частичек нет

        BlockParticleOption effect = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int i = 0; i < 150; i++) {
            double a = level.random.nextDouble() * Math.PI * 2.0;
            double side = 0.10 + level.random.nextDouble() * 0.25;
            double up = 0.20 + level.random.nextDouble() * 0.30;
            // count = 0: «смещение» (vx, vy, vz) × speed становится скоростью частицы
            level.sendParticles(effect,
                    target.x + Math.cos(a) * 0.5, target.y + 0.1, target.z + Math.sin(a) * 0.5,
                    0, Math.cos(a) * side, up, Math.sin(a) * side, 1.0);
        }
    }

    @Override public boolean shouldRenderAtSqrtDistance(double distance) { return true; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override protected void defineSynchedData() { this.entityData.define(START_ANGLE, Float.NaN); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
