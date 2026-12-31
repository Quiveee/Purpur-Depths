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

    /** Slots stay index-stable (null if a spawn was refused). */
    void add(ServerLevel level, BlockState state, Vec3 pos, Vector3f offset, Quaternionf rotation,
             Vector3f size, boolean glow) {
        this.parts.add(RiftDisplayPart.spawn(level, state, pos,
                RiftDisplayPart.box(offset, rotation, size), glow, 1));
    }

    void move(int index, Vec3 pos) {
        RiftDisplayPart part = this.get(index);
        if (part != null) {
            part.setPos(pos.x, pos.y, pos.z);
        }
    }

    void morph(int index, Vector3f offset, Quaternionf rotation, Vector3f size) {
        RiftDisplayPart part = this.get(index);
        if (part != null) {
            part.morph(RiftDisplayPart.box(offset, rotation, size));
        }
    }

    private RiftDisplayPart get(int index) {
        return index < this.parts.size() ? this.parts.get(index) : null;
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
