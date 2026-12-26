package com.ton618;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /ton618 give | thaw | skip | reset   (and "travel", used by the clickable menu) */
@Mod.EventBusSubscriber(modid = Ton618Mod.MODID)
public final class TonCommands {
    private TonCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ton618")
                .then(Commands.literal("travel")
                        .then(Commands.argument("where", StringArgumentType.word()).executes(context -> {
                            Travel.travel(context.getSource().getPlayerOrException(),
                                    StringArgumentType.getString(context, "where"));
                            return 1;
                        })))
                .then(Commands.literal("give").requires(source -> source.hasPermission(2)).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    player.getInventory().add(new ItemStack(ModContent.TON_618.get()));
                    player.getInventory().add(new ItemStack(ModContent.SHIP_KEY.get()));
                    return 1;
                }))
                .then(Commands.literal("thaw").requires(source -> source.hasPermission(2))
                        .executes(TonCommands::thaw))
                .then(Commands.literal("skip").requires(source -> source.hasPermission(2))
                        .executes(TonCommands::skip))
                .then(Commands.literal("reset").requires(source -> source.hasPermission(2))
                        .executes(TonCommands::reset)));
    }

    private static int thaw(CommandContext<CommandSourceStack> context) {
        int count = 0;
        for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
            if (FrozenLogic.isFrozen(player)) {
                FrozenLogic.thaw(player);
                count++;
            }
        }
        int thawed = count;
        context.getSource().sendSuccess(() -> Component.translatable("ton618.cmd.thawed", thawed), true);
        return thawed;
    }

    /** Jump 5 minutes forward, handy for testing. */
    private static int skip(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        BlackHoleData data = BlackHoleData.get(server);
        if (data.phase != BlackHoleData.NONE) {
            data.age += 6000;
            data.setDirty();
            BlackHoleLogic.sync(server, data);
        }
        context.getSource().sendSuccess(() -> Component.translatable("ton618.cmd.skip"), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        BlackHoleData data = BlackHoleData.get(server);
        data.phase = BlackHoleData.NONE;
        data.age = 0;
        data.chosen = null;
        data.setDirty();
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (FrozenLogic.isFrozen(player)) {
                FrozenLogic.thaw(player);
            }
            BlackHoleLogic.clearPlayer(player);
            if (!player.level().dimension().equals(Level.OVERWORLD)) {
                player.stopRiding();
                player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, 0.0F, 0.0F);
            }
        }
        BlackHoleLogic.sync(server, data);
        context.getSource().sendSuccess(() -> Component.translatable("ton618.cmd.reset"), true);
        return 1;
    }
}
