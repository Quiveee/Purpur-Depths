package com.qitb.qitbcommand.mixin;

import com.qitb.qitbcommand.worldgen.DesolateRiftsBiomeInjector;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiNoiseBiomeSource.class)
public abstract class DesolateRiftsBiomeMixin {
    @Inject(
            method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void qitb$applySparseDesolateRiftsMask(int quartX, int quartY, int quartZ,
                                                   Climate.Sampler sampler,
                                                   CallbackInfoReturnable<Holder<Biome>> cir) {
        Holder<Biome> original = cir.getReturnValue();
        Holder<Biome> masked = DesolateRiftsBiomeInjector.maskBiome(quartX, quartZ, original);
        if (masked != original) {
            cir.setReturnValue(masked);
        }
    }
}
