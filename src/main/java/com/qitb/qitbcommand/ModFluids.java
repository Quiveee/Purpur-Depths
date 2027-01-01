package com.qitb.qitbcommand;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.FogRenderer;
import org.joml.Vector3f;

import java.util.function.Consumer;

public class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, QitBCommandMod.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, QitBCommandMod.MODID);

    public static final DeferredHolder<FluidType, FluidType> ICHRINE_TYPE = FLUID_TYPES.register("ichrine", () -> new FluidType(
            FluidType.Properties.create()
                    .lightLevel(12)
                    .density(2000)
                    .viscosity(3000)
                    .canSwim(true)
                    .canConvertToSource(false)
    ) {
        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new IClientFluidTypeExtensions() {
                private static final ResourceLocation STILL = ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "block/ichrine_still");
                private static final ResourceLocation FLOW = ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "block/ichrine_flow");

                @Override
                public ResourceLocation getStillTexture() {
                    return STILL;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return FLOW;
                }

                @Override
                public ResourceLocation getOverlayTexture() {
                    return STILL;
                }

                @Override
                public int getTintColor() {
                    return 0xFFFFFFFF;
                }

                @Override
                public Vector3f modifyFogColor(net.minecraft.client.Camera camera, float partialTick, net.minecraft.client.multiplayer.ClientLevel level, int renderDistance, float darkenWorldAmount, Vector3f fluidFogColor) {
                    return fluidFogColor.set(0.92F, 0.85F, 0.25F);
                }

                @Override
                public void modifyFogRender(net.minecraft.client.Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float nearDistance, float farDistance, FogShape shape) {
                    RenderSystem.setShaderFogStart(0.0F);
                    RenderSystem.setShaderFogEnd(5.0F);
                }
            });
        }
    });

    public static final DeferredHolder<Fluid, FlowingFluid> ICHRINE_SOURCE = FLUIDS.register("ichrine",
            () -> new BaseFlowingFluid.Source(ModFluids.ICHRINE_PROPERTIES) {
                @Override
                protected boolean canBeReplacedWith(net.minecraft.world.level.material.FluidState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, Fluid fluid, net.minecraft.core.Direction direction) {
                    if (fluid.is(net.minecraft.tags.FluidTags.WATER) || fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER) {
                        return false;
                    }
                    return super.canBeReplacedWith(state, level, pos, fluid, direction);
                }
            });
    public static final DeferredHolder<Fluid, FlowingFluid> ICHRINE_FLOWING = FLUIDS.register("flowing_ichrine",
            () -> new BaseFlowingFluid.Flowing(ModFluids.ICHRINE_PROPERTIES) {
                @Override
                protected boolean canBeReplacedWith(net.minecraft.world.level.material.FluidState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, Fluid fluid, net.minecraft.core.Direction direction) {
                    if (fluid.is(net.minecraft.tags.FluidTags.WATER) || fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER) {
                        return false;
                    }
                    return super.canBeReplacedWith(state, level, pos, fluid, direction);
                }
            });

    public static final BaseFlowingFluid.Properties ICHRINE_PROPERTIES = new BaseFlowingFluid.Properties(
            ICHRINE_TYPE, ICHRINE_SOURCE, ICHRINE_FLOWING
    )
            .block(ModBlocks.ICHRINE)
            .bucket(ModItems.ICHRINE_BUCKET)
            .slopeFindDistance(2)
            .levelDecreasePerBlock(1);

    public static final DeferredHolder<FluidType, FluidType> SPENT_ICHRINE_TYPE = FLUID_TYPES.register("spent_ichrine", () -> new FluidType(
            FluidType.Properties.create()
                    .lightLevel(0)
                    .density(2200)
                    .viscosity(3400)
                    .canSwim(true)
                    .canConvertToSource(false)
    ) {
        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new IClientFluidTypeExtensions() {
                private static final ResourceLocation STILL = ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "block/spent_ichrine_still");
                private static final ResourceLocation FLOW = ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "block/spent_ichrine_flow");

                @Override
                public ResourceLocation getStillTexture() {
                    return STILL;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return FLOW;
                }

                @Override
                public ResourceLocation getOverlayTexture() {
                    return STILL;
                }

                @Override
                public int getTintColor() {
                    return 0xFFFFFFFF;
                }
            });
        }
    });

    public static final DeferredHolder<Fluid, FlowingFluid> SPENT_ICHRINE_SOURCE = FLUIDS.register("spent_ichrine",
            () -> new BaseFlowingFluid.Source(ModFluids.SPENT_ICHRINE_PROPERTIES));
    public static final DeferredHolder<Fluid, FlowingFluid> SPENT_ICHRINE_FLOWING = FLUIDS.register("flowing_spent_ichrine",
            () -> new BaseFlowingFluid.Flowing(ModFluids.SPENT_ICHRINE_PROPERTIES));

    public static final BaseFlowingFluid.Properties SPENT_ICHRINE_PROPERTIES = new BaseFlowingFluid.Properties(
            SPENT_ICHRINE_TYPE, SPENT_ICHRINE_SOURCE, SPENT_ICHRINE_FLOWING
    )
            .block(ModBlocks.SPENT_ICHRINE)
            .bucket(ModItems.SPENT_ICHRINE_BUCKET)
            .slopeFindDistance(2)
            .levelDecreasePerBlock(1);

    public static void registerInteractions() {
    }
}
