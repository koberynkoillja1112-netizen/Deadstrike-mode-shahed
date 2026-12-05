package com.example.deathstrike;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Файл: assets/deathstrike/sounds/shahed_engine.ogg (описан в sounds.json). */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DeathStrikeMod.MOD_ID);

    public static final RegistryObject<SoundEvent> SHAHED_ENGINE = SOUNDS.register("shahed_engine",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(DeathStrikeMod.MOD_ID, "shahed_engine")));
}
