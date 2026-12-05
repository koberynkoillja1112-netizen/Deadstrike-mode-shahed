package com.example.deathstrike;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Звук, который летит вместе с дроном и слышен тем дальше, чем ближе взрыв. */
public class DroneSoundInstance extends AbstractTickableSoundInstance {
    private final DroneEntity drone;

    public DroneSoundInstance(DroneEntity drone) {
        super(ModSounds.SHAHED_ENGINE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.drone = drone;
        this.looping = false;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.volume = 3.0f; // громкость > 1 увеличивает радиус слышимости (3 → 48 блоков)
        this.pitch = 1.0f;
        this.x = drone.getX();
        this.y = drone.getY();
        this.z = drone.getZ();
    }

    @Override
    public void tick() {
        if (drone.isRemoved()) {
            this.stop();
            return;
        }
        this.x = drone.getX();
        this.y = drone.getY();
        this.z = drone.getZ();
        this.volume = 3.0f + 3.0f * drone.getProgress(); // к пике слышно ещё дальше
    }
}
