package com.qitb.qitbcommand;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, QitBCommandMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SABRE_SWING = register("item.void_sabre.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SABRE_UNDERWATER_HIT = register("item.void_sabre.underwater_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIPHON_RIFT = register("item.void_sabre.siphon_rift");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRENCH_DASH = register("item.void_sabre.trench_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOID_EXECUTION = register("item.void_sabre.void_execution");

    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_COLLAPSE = register("item.void_sabre.rift_collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE_READY = register("item.void_sabre.charge_ready");

    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_ROAR = register("kraken.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_TENTACLE_SLAM = register("kraken.tentacle_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_MAELSTROM = register("kraken.maelstrom");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_ENRAGE = register("kraken.enrage");

    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_QUAKE = register("event.rift_quake");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_SWARM = register("event.rift_swarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_VOID_PULSE = register("event.rift_void_pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRAKEN_BOSS_MUSIC = register("music.kraken_boss");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, name)));
    }

    private ModSounds() {
    }
}
