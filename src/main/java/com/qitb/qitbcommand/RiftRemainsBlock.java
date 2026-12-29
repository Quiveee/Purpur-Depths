package com.qitb.qitbcommand;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class RiftRemainsBlock extends Block {
    public RiftRemainsBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(3.0F, 9.0F)
                .sound(SoundType.DEEPSLATE)
                .lightLevel(state -> 3)
                .requiresCorrectToolForDrops());
    }
}
