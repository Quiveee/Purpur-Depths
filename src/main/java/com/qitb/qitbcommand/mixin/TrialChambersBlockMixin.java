package com.qitb.qitbcommand.mixin;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerator.class)
public abstract class TrialChambersBlockMixin {
    @Unique
    private static final ResourceKey<Biome> QITB_DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void qitb$blockTrialChambersInDesolateRifts(
            StructureSet.StructureSelectionEntry entry,
            StructureManager structureManager,
            RegistryAccess registryAccess,
            RandomState randomState,
            StructureTemplateManager templateManager,
            long seed,
            ChunkAccess chunk,
            ChunkPos chunkPos,
            SectionPos sectionPos,
            CallbackInfoReturnable<Boolean> cir
    ) {
        boolean isTrial = entry.structure().is(BuiltinStructures.TRIAL_CHAMBERS);
        boolean isMonument = entry.structure().is(BuiltinStructures.OCEAN_MONUMENT);
        if (!isTrial && !isMonument) {
            return;
        }

        ChunkGenerator self = (ChunkGenerator) (Object) this;
        int mx = chunkPos.getMiddleBlockX();
        int mz = chunkPos.getMiddleBlockZ();
        int[][] offsets = isMonument
                ? new int[][]{{0,0},{32,0},{-32,0},{0,32},{0,-32},{48,0},{-48,0},{0,48},{0,-48},{32,32},{-32,32},{32,-32},{-32,-32}}
                : new int[][]{{0,0}};
        int[] ys = isMonument ? new int[]{32, 48, 60} : new int[]{-32, -8, 16, 40};
        for (int[] off : offsets) {
            int qx = QuartPos.fromBlock(mx + off[0]);
            int qz = QuartPos.fromBlock(mz + off[1]);
            for (int y : ys) {
                Holder<Biome> biome = self.getBiomeSource().getNoiseBiome(
                        qx, QuartPos.fromBlock(y), qz, randomState.sampler());
                if (biome.is(QITB_DESOLATE_RIFTS)) {
                    cir.setReturnValue(false);
                    return;
                }
            }
        }
    }
}
