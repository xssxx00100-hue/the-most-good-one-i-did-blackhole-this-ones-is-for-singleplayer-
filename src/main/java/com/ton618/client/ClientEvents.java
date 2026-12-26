package com.ton618.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ton618.BlackHoleMath;
import com.ton618.ClientState;
import com.ton618.Dimensions;
import com.ton618.ModContent;
import com.ton618.Ton618Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Ton618Mod.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final ResourceLocation FROST = Ton618Mod.id("textures/misc/frost.png");
    private static boolean passingOut;

    private ClientEvents() {
    }

    private static boolean isLocalPlayerFrozen() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.hasEffect(ModContent.frozenEffect());
    }

    /** Frozen: no walking, jumping, sneaking or getting out of the ship. */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(ModContent.frozenEffect())) {
            return;
        }
        Input input = event.getInput();
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    /** Frozen: no chat box, inventory or any other screen (Esc menu still works). */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!isLocalPlayerFrozen() || event.getCurrentScreen() != null) {
            return;
        }
        Screen screen = event.getNewScreen();
        if (screen instanceof PauseScreen || screen instanceof DeathScreen) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean alone = minecraft.getSingleplayerServer() != null
                && minecraft.getSingleplayerServer().getPlayerCount() <= 1;
        if (alone && screen instanceof ChatScreen) {
            return; // lets a solo tester type /ton618 thaw
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!isLocalPlayerFrozen()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        RenderSystem.enableBlend();
        graphics.blit(FROST, 0, 0, 200, 0.0F, 0.0F, width, height, width, height);
        RenderSystem.disableBlend();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        graphics.drawCenteredString(Minecraft.getInstance().font, Component.translatable("ton618.overlay.frozen"),
                width / 2, height / 2 - 4, 0xE8FBFF);
        graphics.pose().popPose();
    }

    /** Keep the sky growing between server updates, and lie on your back when passing out. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) {
            return;
        }
        if (ClientState.phase > 0) {
            ClientState.age++;
        }
        boolean pulledInSpace = false;
        if (ClientState.phase > 0 && !player.isPassenger() && player.level().dimension().equals(Dimensions.SPACE)) {
            Vec3 center = new Vec3(BlackHoleMath.SPACE_X, BlackHoleMath.SPACE_Y, BlackHoleMath.SPACE_Z);
            double gap = center.distanceTo(player.position()) - BlackHoleMath.spaceRadius(ClientState.age);
            pulledInSpace = gap < 250.0;
        }
        if (pulledInSpace) {
            player.setForcedPose(Pose.SLEEPING);
            player.setXRot(Math.max(-80.0F, player.getXRot() - 2.5F));
            passingOut = true;
        } else if (passingOut) {
            player.setForcedPose(null);
            passingOut = false;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            SkyRenderer.render(event);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.reset();
    }
}
