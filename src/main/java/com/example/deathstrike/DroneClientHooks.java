package com.example.deathstrike;

import net.minecraft.client.Minecraft;

/** Клиентский код отдельно, чтобы выделенный сервер не пытался загрузить клиентские классы. */
public class DroneClientHooks {
    public static void startFlightSound(DroneEntity drone) {
        Minecraft.getInstance().getSoundManager().play(new DroneSoundInstance(drone));
    }
}
