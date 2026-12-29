package com.qitb.qitbcommand.entity;

import com.mojang.math.Transformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A BlockDisplay that is never written to disk, so a crash or chunk unload cannot orphan it. */
public class RiftDisplayPart extends Display.BlockDisplay {
    private Transformation lastTransform;

    private RiftDisplayPart(Level level) {
        super(EntityType.BLOCK_DISPLAY, level);
    }

    static RiftDisplayPart spawn(ServerLevel level, BlockState state, Vec3 pos, Transformation initial,
                                 boolean glow, int moveLerpTicks) {
        RiftDisplayPart part = new RiftDisplayPart(level);
        part.setPos(pos.x, pos.y, pos.z);
        part.setBlockState(state);
        part.setViewRange(2.0F);
        if (glow) {
            part.setBrightnessOverride(new Brightness(15, 15));
        }
        part.setTransformationInterpolationDuration(2);
        part.setTransformationInterpolationDelay(0);
        part.setPosRotInterpolationDuration(moveLerpTicks);
        part.setTransformation(initial);
        part.lastTransform = initial;
        return level.addFreshEntity(part) ? part : null;
    }

    void morph(Transformation next) {
        if (!next.equals(this.lastTransform)) {
            this.setTransformationInterpolationDelay(0);
            this.setTransformation(next);
            this.lastTransform = next;
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** Transform for a block of the given size whose CENTRE sits at {@code center}. */
    static Transformation box(Vector3f center, Quaternionf rotation, Vector3f size) {
        Vector3f half = rotation.transform(new Vector3f(size).mul(0.5F));
        return new Transformation(new Vector3f(center).sub(half), new Quaternionf(rotation),
                new Vector3f(size), new Quaternionf());
    }
}
