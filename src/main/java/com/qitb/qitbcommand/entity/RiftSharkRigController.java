package com.qitb.qitbcommand.entity;

import com.mojang.math.Transformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Local rig space: +Z forward, +Y up, X sideways. Sizes are in blocks at SCALE 2.65. */
final class RiftSharkRigController {
    private static final int PART_COUNT = 31;

    private final RiftSharkEntity shark;
    private final RiftDisplayPart[] parts = new RiftDisplayPart[PART_COUNT];
    private final Quaternionf root = new Quaternionf();
    private int cursor;
    private float scale = 1.0F;

    // eased pose channels
    private float gape = 0.15F, raise = 0.25F, sweep = 0.35F, lift, amp = 0.24F, curl, tip, roll;
    private float phase, spin;

    RiftSharkRigController(RiftSharkEntity shark) {
        this.shark = shark;
    }

    void tick(RiftSharkPose pose, int poseTicks) {
        if (!(this.shark.level() instanceof ServerLevel level) || this.shark.isRemoved()) {
            return;
        }
        Vec3 anchor = this.shark.position().add(0.0, this.shark.getBbHeight() * 0.5, 0.0);
        boolean missing = false;
        for (RiftDisplayPart part : this.parts) {
            if (part == null || part.isRemoved()) {
                missing = true;
            } else {
                part.setPos(anchor.x, anchor.y, anchor.z);
            }
        }
        // positions move every tick; shapes update every 2 ticks to match the interpolation duration
        if (missing || (this.shark.tickCount & 1) == 0) {
            this.animate(pose, poseTicks);
            this.layout(level, anchor);
        }
    }

    void discard() {
        for (int i = 0; i < this.parts.length; i++) {
            if (this.parts[i] != null) {
                this.parts[i].discard();
                this.parts[i] = null;
            }
        }
    }

    private void animate(RiftSharkPose pose, int t) {
        float gapeT = 0.14F, raiseT = 0.25F, sweepT = 0.35F, liftT = 0.0F, ampT = 0.24F;
        float curlT = 0.0F, tipT = 0.0F, rollT = 0.0F, freq = 0.25F;
        switch (pose) {
            case SWIM -> {
                gapeT = 0.14F + 0.06F * Mth.sin(this.phase * 0.5F);
                liftT = 0.14F * Mth.sin(this.phase * 0.7F);
            }
            case TELEGRAPH_DASH -> {
                gapeT = 0.90F; raiseT = 1.0F; sweepT = 0.05F; liftT = 0.25F; ampT = 0.10F; freq = 0.90F;
            }
            case DASH -> {
                gapeT = 0.20F + 0.50F * Math.abs(Mth.sin(t * 1.1F)); raiseT = 0.0F; sweepT = 1.05F;
                liftT = -0.10F; ampT = 0.28F; freq = 1.10F;
            }
            case WAVE_CAST -> {
                gapeT = 0.55F; raiseT = 0.65F; sweepT = -0.20F; liftT = 0.50F; ampT = 0.14F; freq = 0.45F;
            }
            case MAELSTROM -> {
                gapeT = 0.35F; raiseT = 0.70F; sweepT = 0.60F; liftT = 0.20F; ampT = 0.08F;
                curlT = 0.55F; rollT = 0.35F; freq = 0.60F;
            }
            case FISSURE -> {
                boolean slam = t >= 20;
                gapeT = slam ? 0.20F : 0.75F; raiseT = 1.0F; sweepT = slam ? 0.90F : 0.0F;
                liftT = slam ? -0.45F : 0.55F; tipT = slam ? 0.70F : -0.45F; freq = 0.40F;
            }
            case DEATH_THRASH -> {
                gapeT = 0.25F + 0.65F * Math.abs(Mth.sin(t * 0.9F)); raiseT = 0.5F + 0.5F * Mth.sin(t * 1.3F);
                liftT = 0.60F * Mth.sin(t * 1.1F); ampT = 0.65F; freq = 1.30F;
                tipT = 0.30F; rollT = t * 0.14F;
            }
        }
        this.gape = ease(this.gape, gapeT);
        this.raise = ease(this.raise, raiseT);
        this.sweep = ease(this.sweep, sweepT);
        this.lift = ease(this.lift, liftT);
        this.amp = ease(this.amp, ampT);
        this.curl = ease(this.curl, curlT);
        this.tip = ease(this.tip, tipT);
        this.roll = ease(this.roll, rollT);
        this.phase += freq * 2.0F;
        if (pose == RiftSharkPose.MAELSTROM) {
            this.spin += 0.9F;
        } else {
            this.spin = (float) Math.IEEEremainder(this.spin, Math.PI * 2.0) * 0.4F;
        }
    }

    private void layout(ServerLevel level, Vec3 at) {
        this.scale = this.shark.getScale() / 2.65F;
        this.cursor = 0;
        float yaw = this.shark.yBodyRot * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(this.shark.getXRot(), -60.0F, 60.0F) * Mth.DEG_TO_RAD;
        this.root.rotationY(-yaw - this.spin).rotateX(pitch + this.tip).rotateZ(this.roll);

        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        BlockState crying = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        BlockState frame = Blocks.END_PORTAL_FRAME.defaultBlockState();
        BlockState glass = Blocks.MAGENTA_STAINED_GLASS.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();

        // armored skull
        this.emit(level, at, obsidian, false, v(0, 0.38F, 1.30F), none(), v(1.70F, 0.85F, 1.50F));
        this.emit(level, at, crying, false, v(0, 0.30F, 2.50F), none(), v(1.20F, 0.55F, 1.10F));
        for (int s = -1; s <= 1; s += 2) {
            this.emit(level, at, amethyst, false, v(0.72F * s, 0.78F, 1.70F),
                    new Quaternionf().rotationZ(-0.3F * s), v(0.45F, 0.25F, 1.00F));
            this.emit(level, at, lantern, true, v(0.83F * s, 0.40F, 1.90F), none(), v(0.26F, 0.24F, 0.36F));
            this.emit(level, at, obsidian, false, v(0.78F * s, -0.05F, 0.90F), none(), v(0.34F, 0.75F, 0.90F));
        }
        this.emit(level, at, frame, true, v(0, 0.90F, 1.15F), none(), v(0.70F, 0.30F, 0.70F));

        // hinged jaws
        Vector3f hinge = v(0, 0.02F, 1.25F);
        Quaternionf upper = new Quaternionf().rotationX(-this.gape * 0.25F);
        Quaternionf lower = new Quaternionf().rotationX(this.gape);
        this.emit(level, at, amethyst, false, joint(hinge, upper, 0, -0.06F, 1.30F), upper, v(1.00F, 0.18F, 1.40F));
        this.emit(level, at, crying, false, joint(hinge, lower, 0, -0.30F, 0.90F), lower, v(1.25F, 0.35F, 2.00F));
        for (int s = -1; s <= 1; s += 2) {
            this.emit(level, at, amethyst, false, joint(hinge, lower, 0.46F * s, -0.02F, 1.75F),
                    lower, v(0.18F, 0.36F, 0.18F));
        }
        this.emit(level, at, glass, true, v(0, -0.06F, 0.85F), none(), v(0.90F, 0.30F, 0.80F));

        // torso
        this.emit(level, at, obsidian, false, v(0, 0.10F, -0.10F), none(), v(1.80F, 1.25F, 1.50F));
        this.emit(level, at, glass, true, v(0, -0.55F, -0.05F), none(), v(1.25F, 0.30F, 1.30F));

        // dorsal rift crown
        float rake = 1.25F - this.raise;
        Quaternionf spine = new Quaternionf().rotationX(-rake);
        float[] spineZ = {0.50F, 0.02F, -0.50F};
        float[] spineH = {0.95F, 1.35F, 1.00F};
        for (int i = 0; i < 3; i++) {
            this.emit(level, at, i == 1 ? crying : amethyst, false,
                    joint(v(0, 0.68F, spineZ[i]), spine, 0, spineH[i] * 0.5F, 0), spine, v(0.20F, spineH[i], 0.34F));
        }
        for (int s = -1; s <= 1; s += 2) {
            Quaternionf side = new Quaternionf().rotationZ(-0.55F * s).rotateX(-rake * 0.7F);
            this.emit(level, at, amethyst, false, joint(v(0.55F * s, 0.75F, 0.80F), side, 0, 0.40F, 0),
                    side, v(0.16F, 0.85F, 0.22F));
        }

        // swept pectoral wings
        for (int s = -1; s <= 1; s += 2) {
            Vector3f shoulder = v(0.85F * s, -0.12F, 0.25F);
            Quaternionf wing = new Quaternionf().rotationY(this.sweep * s).rotateZ(this.lift * s);
            this.emit(level, at, obsidian, false, joint(shoulder, wing, 0.70F * s, 0, -0.20F),
                    wing, v(1.45F, 0.18F, 0.85F));
            Vector3f wrist = joint(shoulder, wing, 1.35F * s, 0, -0.35F);
            Quaternionf end = new Quaternionf(wing).rotateY(0.35F * s);
            this.emit(level, at, amethyst, false, joint(wrist, end, 0.55F * s, 0, -0.10F),
                    end, v(1.25F, 0.12F, 0.45F));
        }

        // 4-segment tail, S-wave travels backwards
        Vector3f link = v(0, 0.10F, -0.80F);
        float heading = 0.0F;
        float[] length = {1.05F, 1.00F, 0.95F, 0.90F};
        float[] width = {1.35F, 1.00F, 0.70F, 0.46F};
        float[] height = {1.00F, 0.78F, 0.56F, 0.40F};
        BlockState[] skin = {obsidian, crying, obsidian, amethyst};
        Quaternionf segment = new Quaternionf();
        for (int i = 0; i < 4; i++) {
            heading += this.amp * Mth.sin(this.phase - i * 0.9F) * (0.5F + 0.25F * i) + this.curl;
            segment = new Quaternionf().rotationY(heading);
            this.emit(level, at, skin[i], false, joint(link, segment, 0, 0, -length[i] * 0.5F),
                    segment, v(width[i], height[i], length[i] + 0.15F));
            link = joint(link, segment, 0, 0, -length[i]);
        }
        Quaternionf top = new Quaternionf(segment).rotateX(-0.7F);
        Quaternionf bottom = new Quaternionf(segment).rotateX(0.6F);
        this.emit(level, at, crying, false, joint(link, top, 0, 0.65F, 0), top, v(0.18F, 1.45F, 0.55F));
        this.emit(level, at, amethyst, false, joint(link, bottom, 0, -0.45F, 0), bottom, v(0.16F, 0.95F, 0.42F));
    }

    private void emit(ServerLevel level, Vec3 at, BlockState state, boolean glow,
                      Vector3f center, Quaternionf local, Vector3f size) {
        Vector3f c = this.root.transform(new Vector3f(center).mul(this.scale));
        Quaternionf r = new Quaternionf(this.root).mul(local);
        Transformation next = RiftDisplayPart.box(c, r, new Vector3f(size).mul(this.scale));
        RiftDisplayPart part = this.parts[this.cursor];
        if (part == null || part.isRemoved()) {
            this.parts[this.cursor] = RiftDisplayPart.spawn(level, state, at, next, glow, 2);
        } else {
            part.morph(next);
        }
        this.cursor++;
    }

    private static float ease(float from, float to) {
        return from + (to - from) * 0.55F;
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static Quaternionf none() {
        return new Quaternionf();
    }

    private static Vector3f joint(Vector3f pivot, Quaternionf rotation, float x, float y, float z) {
        return rotation.transform(new Vector3f(x, y, z)).add(pivot);
    }
}
