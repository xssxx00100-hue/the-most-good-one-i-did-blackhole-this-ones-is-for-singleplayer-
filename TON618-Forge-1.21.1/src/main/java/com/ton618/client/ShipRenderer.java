package com.ton618.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ton618.ModContent;
import com.ton618.entity.ShipEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the ship using the 3D item model "ship_model". */
public class ShipRenderer extends EntityRenderer<ShipEntity> {
    private final ItemRenderer itemRenderer;
    private ItemStack model;

    public ShipRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(ShipEntity ship, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (this.model == null) {
            this.model = new ItemStack(ModContent.SHIP_MODEL.get());
        }
        pose.pushPose();
        pose.translate(0.0, 1.1, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (ship.isFlipped()) {
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
        }
        pose.scale(2.2F, 2.2F, 2.2F);
        this.itemRenderer.renderStatic(this.model, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, ship.level(), ship.getId());
        pose.popPose();
        super.render(ship, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ShipEntity ship) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
