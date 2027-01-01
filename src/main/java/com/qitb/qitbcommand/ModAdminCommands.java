package com.qitb.qitbcommand;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.qitb.qitbcommand.network.KrathFogPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Random;

public class ModAdminCommands {
    private static final Random RNG = new Random();
    private static volatile boolean krathFogEnabled = true;

    public static boolean isKrathFogEnabled() {
        return krathFogEnabled;
    }

    private static final SuggestionProvider<CommandSourceStack> EVENT_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(new String[]{"earthquake", "swarm_surge", "void_pulse", "kraken_awakening", "trench_surge"}, builder);

    private static final SuggestionProvider<CommandSourceStack> SPAWN_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(new String[]{"crate", "relay", "vent", "outcrop", "pod"}, builder);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("qitbadmin")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("event")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(EVENT_SUGGESTIONS)
                                .executes(ctx -> {
                                    String eventName = StringArgumentType.getString(ctx, "name");
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Triggered rift event: " + eventName).withStyle(ChatFormatting.GOLD), false);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("spawn")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests(SPAWN_SUGGESTIONS)
                                .executes(ctx -> {
                                    String type = StringArgumentType.getString(ctx, "type");
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ServerLevel level = sp.serverLevel();
                                    BlockPos pos = sp.blockPosition().offset(4, 0, 0);
                                    switch (type) {
                                        case "crate" -> {
                                            level.setBlockAndUpdate(pos, ModBlocks.SALVAGE_CRATE.get().defaultBlockState());
                                            OceanSalvageSpawner.trackCrate(pos);
                                        }
                                        case "relay" -> {
                                            level.setBlockAndUpdate(pos, ModBlocks.SUNKEN_RELAY.get().defaultBlockState());
                                            OceanSalvageSpawner.trackRelay(pos);
                                        }
                                        case "vent" -> {
                                            level.setBlockAndUpdate(pos, ModBlocks.HYDRO_VENT.get().defaultBlockState());
                                            OceanSalvageSpawner.trackVent(pos);
                                        }
                                        case "outcrop" -> {
                                            level.setBlockAndUpdate(pos, ModBlocks.MINERAL_OUTCROP.get().defaultBlockState());
                                            OceanSalvageSpawner.trackOutcrop(pos);
                                        }
                                        case "pod" -> {
                                            EmpireSavedData data = EmpireSavedData.get(level);
                                            int dx = pos.getX();
                                            int dz = pos.getZ();
                                            int dy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dx, dz);
                                            data.getPendingDrops().add(new EmpireSavedData.PendingDrop(sp.getUUID(), new BlockPos(dx, dy, dz), 60, 1));
                                            data.setDirty();
                                        }
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Spawned " + type + " at " + pos.toShortString()).withStyle(ChatFormatting.AQUA), false);
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("reset_drop").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
                    EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
                    pd.dropCooldownTicks = 0;
                    data.setDirty();
                    CommandLogic.sendSync(sp, false);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Supply pod cooldown reset.").withStyle(ChatFormatting.GREEN), false);
                    return 1;
                }))
                .then(Commands.literal("reset_all").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
                    EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
                    pd.dropCooldownTicks = 0;
                    pd.warpCooldownTicks = 0;
                    pd.rationCooldownTicks = 0;
                    pd.rerollCooldownTicks = 0;
                    pd.contractCooldownTicks = 0;
                    data.setDirty();
                    CommandLogic.sendSync(sp, false);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] All cooldowns reset.").withStyle(ChatFormatting.GREEN), false);
                    return 1;
                }))
                .then(Commands.literal("spawn_pod").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel level = sp.serverLevel();
                    EmpireSavedData data = EmpireSavedData.get(level);
                    int dx = sp.blockPosition().getX() + 6;
                    int dz = sp.blockPosition().getZ() + 6;
                    int dy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dx, dz);
                    int tier = RNG.nextInt(3);
                    data.getPendingDrops().add(new EmpireSavedData.PendingDrop(sp.getUUID(), new BlockPos(dx, dy, dz), 60, tier));
                    data.setDirty();
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Incoming pod spawned (tier " + tier + ").").withStyle(ChatFormatting.GOLD), false);
                    return 1;
                }))
                .then(Commands.literal("spawn_crate").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel level = sp.serverLevel();
                    BlockPos pos = sp.blockPosition().offset(4, 0, 0);
                    level.setBlockAndUpdate(pos, ModBlocks.SALVAGE_CRATE.get().defaultBlockState());
                    OceanSalvageSpawner.trackCrate(pos);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Salvage Sea Crate spawned at " + pos.toShortString()).withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("spawn_relay").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel level = sp.serverLevel();
                    BlockPos pos = sp.blockPosition().offset(4, 0, 0);
                    level.setBlockAndUpdate(pos, ModBlocks.SUNKEN_RELAY.get().defaultBlockState());
                    OceanSalvageSpawner.trackRelay(pos);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Sunken Relay spawned at " + pos.toShortString()).withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("spawn_vent").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    BlockPos pos = sp.blockPosition().offset(4, 0, 0);
                    sp.serverLevel().setBlockAndUpdate(pos, ModBlocks.HYDRO_VENT.get().defaultBlockState());
                    OceanSalvageSpawner.trackVent(pos);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Hydrothermal Vent spawned!").withStyle(ChatFormatting.GOLD), false);
                    return 1;
                }))
                .then(Commands.literal("spawn_outcrop").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    BlockPos pos = sp.blockPosition().offset(4, 0, 0);
                    sp.serverLevel().setBlockAndUpdate(pos, ModBlocks.MINERAL_OUTCROP.get().defaultBlockState());
                    OceanSalvageSpawner.trackOutcrop(pos);
                    ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Mineral Outcrop spawned!").withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("complete_contract").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
                    EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
                    if (pd.contractType == 0) {
                        ctx.getSource().sendFailure(Component.literal("[QitB Admin] No active contract to complete."));
                        return 0;
                    }
                    CommandLogic.completeContract(sp, data, pd);
                    return 1;
                }))
                .then(Commands.literal("rift_event")
                        .then(Commands.literal("earthquake")
                                .executes(ctx -> triggerRiftEvent(ctx, DesolateRiftsEvents.ManualEvent.EARTHQUAKE)))
                        .then(Commands.literal("swarm_surge")
                                .executes(ctx -> triggerRiftEvent(ctx, DesolateRiftsEvents.ManualEvent.SWARM_SURGE)))
                        .then(Commands.literal("void_pulse")
                                .executes(ctx -> triggerRiftEvent(ctx, DesolateRiftsEvents.ManualEvent.VOID_PULSE))))
        );
        d.register(Commands.literal("krath")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("fog")
                        .then(Commands.literal("on")
                                .executes(ctx -> setKrathFog(ctx, true)))
                        .then(Commands.literal("off")
                                .executes(ctx -> setKrathFog(ctx, false)))
                        .then(Commands.literal("toggle")
                                .executes(ctx -> setKrathFog(ctx, !krathFogEnabled))))
        );
    }

    private static int setKrathFog(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        krathFogEnabled = enabled;
        PacketDistributor.sendToAllPlayers(new KrathFogPayload(enabled));
        String stateLabel = enabled ? "ON" : "OFF";
        ctx.getSource().sendSuccess(
                () -> Component.literal("[Krath] Black fog set to " + stateLabel + ".")
                        .withStyle(enabled ? ChatFormatting.DARK_PURPLE : ChatFormatting.GREEN),
                true
        );
        return 1;
    }

    private static int triggerRiftEvent(CommandContext<CommandSourceStack> ctx,
                                        DesolateRiftsEvents.ManualEvent event) throws CommandSyntaxException {
        ServerPlayer sp = ctx.getSource().getPlayerOrException();
        if (!DesolateRiftsEvents.triggerManual(sp, event)) {
            ctx.getSource().sendFailure(Component.literal("[QitB Admin] Cannot trigger a rift event for that player."));
            return 0;
        }
        String label = switch (event) {
            case EARTHQUAKE -> "Earthquake";
            case SWARM_SURGE -> "Swarm Surge";
            case VOID_PULSE -> "Void Pulse";
        };
        ctx.getSource().sendSuccess(() -> Component.literal("[QitB Admin] Triggered " + label + ".")
                .withStyle(ChatFormatting.AQUA), false);
        return 1;
    }
}
