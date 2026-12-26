package com.ton618;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * "Frozen solid": you do not die, but you cannot move, talk, use commands,
 * break, place, use, attack, drop or pick up anything.
 */
@Mod.EventBusSubscriber(modid = Ton618Mod.MODID)
public final class FrozenLogic {
    private static final String FROZEN = "ton618_frozen";
    private static final String X = "ton618_fx";
    private static final String Z = "ton618_fz";
    private static final String DIM = "ton618_fdim";

    private FrozenLogic() {
    }

    public static boolean isFrozen(Player player) {
        if (player instanceof ServerPlayer) {
            return player.getPersistentData().getBoolean(FROZEN);
        }
        return player.hasEffect(ModContent.frozenEffect());
    }

    public static void freeze(ServerPlayer player) {
        if (isFrozen(player)) {
            return;
        }
        player.getPersistentData().putBoolean(FROZEN, true);
        moveAnchor(player);
        applyEffects(player);
        player.closeContainer();
        player.stopUsingItem();
        BlackHoleLogic.title(player,
                Component.translatable("ton618.msg.frozen_title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.translatable("ton618.msg.frozen_sub").withStyle(ChatFormatting.GRAY));
        player.playNotifySound(SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        if (player.getServer() != null) {
            player.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("ton618.msg.frozen_player", player.getDisplayName())
                            .withStyle(ChatFormatting.AQUA), false);
        }
    }

    public static void thaw(ServerPlayer player) {
        player.getPersistentData().remove(FROZEN);
        SurvivalLogic.resetCold(player);
        player.removeEffect(ModContent.frozenEffect());
        player.removeEffect(MobEffects.BLINDNESS);
        player.setTicksFrozen(0);
        player.sendSystemMessage(Component.translatable("ton618.msg.thawed").withStyle(ChatFormatting.GREEN));
    }

    /** Remember where the frozen player stands (also after being carried somewhere). */
    static void moveAnchor(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        tag.putDouble(X, player.getX());
        tag.putDouble(Z, player.getZ());
        tag.putString(DIM, player.level().dimension().location().toString());
    }

    private static void applyEffects(ServerPlayer player) {
        if (!player.hasEffect(ModContent.frozenEffect())) {
            player.addEffect(new MobEffectInstance(ModContent.frozenEffect(),
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
        }
        if (!player.hasEffect(MobEffects.BLINDNESS)) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || !isFrozen(player)) {
            return;
        }
        applyEffects(player);
        player.setSprinting(false);
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        CompoundTag tag = player.getPersistentData();
        String dim = player.level().dimension().location().toString();
        if (player.isPassenger() || !dim.equals(tag.getString(DIM))) {
            moveAnchor(player);
            return;
        }
        double dx = player.getX() - tag.getDouble(X);
        double dz = player.getZ() - tag.getDouble(Z);
        boolean fellOut = player.getY() < player.level().getMinBuildHeight() - 8;
        if (dx * dx + dz * dz > 0.01 || fellOut) {
            player.connection.teleport(tag.getDouble(X), fellOut ? 101.0 : player.getY(), tag.getDouble(Z),
                    player.getYRot(), player.getXRot());
        }
    }

    // ---------------------------------------------------------- can't talk

    @SubscribeEvent
    public static void onChat(ServerChatEvent event) {
        if (isFrozen(event.getPlayer())) {
            event.setCanceled(true);
            deny(event.getPlayer(), "ton618.msg.cant_talk");
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !isFrozen(player)) {
            return;
        }
        String command = event.getParseResults().getReader().getString();
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        // only when playing completely alone, so you can't get stuck forever while testing
        boolean aloneThaw = player.getServer() != null && player.getServer().getPlayerCount() <= 1
                && source.hasPermission(2) && command.startsWith("ton618 thaw");
        if (!aloneThaw) {
            event.setCanceled(true);
            deny(player, "ton618.msg.cant_command");
        }
    }

    private static void deny(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.AQUA), true);
    }

    // ---------------------------------------------------------- can't do anything

    private static void stop(Player player, Event event) {
        if (isFrozen(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onEntityInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onBreakBlock(BlockEvent.BreakEvent event) {
        stop(event.getPlayer(), event);
    }

    @SubscribeEvent
    public static void onPlaceBlock(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player) {
            stop(player, event);
        }
    }

    @SubscribeEvent
    public static void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player) {
            stop(player, event);
        }
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        stop(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && isFrozen(player)) {
            player.getInventory().add(event.getEntity().getItem().copy()); // give it straight back
            player.containerMenu.sendAllDataToRemote();
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------- don't die

    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && (isFrozen(player) || (event.getSource().is(DamageTypes.FREEZE)
                && Dimensions.isDeadWorld(player.level().dimension())))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isFrozen(player)) {
            event.setCanceled(true);
            player.setHealth(1.0F);
        }
    }
}
