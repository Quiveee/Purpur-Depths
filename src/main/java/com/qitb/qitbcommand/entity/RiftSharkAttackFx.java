package com.qitb.qitbcommand.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Server-safe display-rig cues only; intentionally free of client FX and vanilla smoke/dark particle spam. */
final class RiftSharkAttackFx {
    private final List<RiftDisplayPart> parts = new ArrayList<>();

    /** BlockDisplay ability visuals are disabled; RiftSharkEntity now sends CombatFxPayload effects. */
    void add(ServerLevel level, BlockState state, Vec3 pos, Vector3f offset, Quaternionf rotation,
             Vector3f size, boolean glow) {
    }

    void move(int index, Vec3 pos) {
    }

    void morph(int index, Vector3f offset, Quaternionf rotation, Vector3f size) {
    }

    void clear() {
        for (RiftDisplayPart part : this.parts) {
            if (part != null) {
                part.discard();
            }
        }
        this.parts.clear();
    }
}
