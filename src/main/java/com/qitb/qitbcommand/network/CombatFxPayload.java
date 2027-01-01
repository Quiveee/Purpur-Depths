package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CombatFxPayload(
        // 0 slash arc, 1 shockwave ring, 2 camera shake, 3 rift, 4 sabre cut, 5 implosion, 6 dash pose,
        // 7 dash streak, 9 rift backhand, 10 rift collapse
        // Sent to the wielder only: 8 = HUD meter (scale = combo hits cast, intensity = charge,
        // durationTicks = combo window left), 11 = rift pose (scale = combo step)
        // 12-16 Tidebreaker / rift world effects, 15 crescent ribbon, 20-27 Abyssal Slasher (field meanings in SlasherCombat)
        int fxType,
        double x, double y, double z,
        float yaw,
        int color,       // 0xRRGGBB
        float scale,     // arc width / ring radius / unused for shake
        float intensity, // camera shake strength / unused for visuals
        int durationTicks
) implements CustomPacketPayload {
    public static final Type<CombatFxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "combat_fx"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CombatFxPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.fxType);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.yaw);
                buf.writeInt(p.color);
                buf.writeFloat(p.scale);
                buf.writeFloat(p.intensity);
                buf.writeVarInt(p.durationTicks);
            },
            buf -> new CombatFxPayload(
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
