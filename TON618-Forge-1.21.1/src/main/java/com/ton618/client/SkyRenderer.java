package com.ton618.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ton618.BlackHoleMath;
import com.ton618.ClientState;
import com.ton618.Dimensions;
import com.ton618.Ton618Mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/** Paints the black hole (and planets, in space) on the sky, behind the world. */
final class SkyRenderer {
    private static final ResourceLocation BLACK_HOLE = Ton618Mod.id("textures/environment/black_hole.png");
    private static final ResourceLocation EARTH = Ton618Mod.id("textures/environment/planet_earth.png");
    private static final ResourceLocation MARS = Ton618Mod.id("textures/environment/planet_mars.png");
    private static final ResourceLocation VENUS = Ton618Mod.id("textures/environment/planet_venus.png");
    /** Distance at which sky objects are drawn (size is scaled to match). */
    private static final double DISTANCE = 60.0;
    /** Texture half-width divided by the radius of the black circle in it. */
    private static final double TEXTURE_SCALE = 3.3;

    private SkyRenderer() {
    }

    @SuppressWarnings("removal")
    static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        ResourceKey<Level> dim = minecraft.level.dimension();
        boolean space = dim.equals(Dimensions.SPACE);
        boolean blackHole = ClientState.phase > 0 && Dimensions.seesBlackHole(dim);
        if (!space && !blackHole) {
            return;
        }
        Matrix4f view = event.getPoseStack(); // camera rotation
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);

        if (space) {
            quad(view, EARTH, new Vec3(-0.55, -0.35, -0.75), 16.0);
            quad(view, MARS, new Vec3(0.75, 0.15, -0.65), 5.0);
            quad(view, VENUS, new Vec3(0.4, -0.1, 0.9), 7.0);
        }
        if (blackHole) {
            Vec3 camera = event.getCamera().getPosition();
            Vec3 center = space
                    ? new Vec3(BlackHoleMath.SPACE_X, BlackHoleMath.SPACE_Y, BlackHoleMath.SPACE_Z)
                    : new Vec3(ClientState.x, ClientState.y, ClientState.z);
            double radius = space ? BlackHoleMath.spaceRadius(ClientState.age) : BlackHoleMath.radius(ClientState.age);
            Vec3 to = center.subtract(camera);
            double angle = Math.asin(Math.min(0.95, radius / Math.max(to.length(), 1.0)));
            quad(view, BLACK_HOLE, to, Math.tan(angle) * DISTANCE * TEXTURE_SCALE);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void quad(Matrix4f view, ResourceLocation texture, Vec3 direction, double halfSize) {
        Vec3 forward = direction.normalize();
        Vec3 side = Math.abs(forward.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0)
                : forward.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = side.cross(forward).normalize();
        Vec3 center = forward.scale(DISTANCE);
        Vec3 right = side.scale(halfSize);
        Vec3 top = up.scale(halfSize);

        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        vertex(buffer, view, center.subtract(right).subtract(top), 0.0F, 1.0F);
        vertex(buffer, view, center.add(right).subtract(top), 1.0F, 1.0F);
        vertex(buffer, view, center.add(right).add(top), 1.0F, 0.0F);
        vertex(buffer, view, center.subtract(right).add(top), 0.0F, 0.0F);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static void vertex(BufferBuilder buffer, Matrix4f view, Vec3 point, float u, float v) {
        Vector3f p = view.transformPosition(new Vector3f((float) point.x, (float) point.y, (float) point.z));
        buffer.addVertex(p.x(), p.y(), p.z()).setUv(u, v).setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
