package com.astra.render;

import com.astra.Astra;
import com.astra.module.impl.Esp;
import com.astra.module.impl.Tracers;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public final class WorldEsp {
    public static void render(WorldRenderContext ctx) {
        var mc = Astra.mc();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;

        boolean boxes = Esp.INSTANCE != null && Esp.INSTANCE.enabled;
        boolean lines = Tracers.INSTANCE != null && Tracers.INSTANCE.enabled;
        if (!boxes && !lines) return;

        MatrixStack matrices = ctx.matrixStack();
        VertexConsumerProvider consumers = ctx.consumers();
        if (matrices == null || consumers == null || ctx.camera() == null) return;

        Vec3d cam = ctx.camera().getPos();
        VertexConsumer buf = consumers.getBuffer(RenderLayer.getLines());

        double boxRange = boxes ? Esp.INSTANCE.range.value : 0;
        double lineRange = lines ? Tracers.INSTANCE.range.value : 0;
        double maxRange = Math.max(boxRange, lineRange);

        Box area = p.getBoundingBox().expand(maxRange + 2.0);
        List<Entity> ents = mc.world.getOtherEntities(p, area);

        List<Vec3d> labelPos = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.defaultBlendFunc();

        for (Entity e : ents) {
            if (!(e instanceof LivingEntity)) continue;
            LivingEntity le = (LivingEntity) e;
            if (!le.isAlive() || le instanceof ArmorStandEntity) continue;

            double dist = p.distanceTo(le);
            if (dist > maxRange) continue;

            if (boxes && dist <= boxRange) {
                Box b = le.getBoundingBox().offset(-cam.x, -cam.y, -cam.z);
                drawBox(matrices, buf, b, 0.96f, 0.36f, 0.42f, 1f);
            }

            if (lines && dist <= lineRange) {
                Vec3d tip = le.getLerpedPos(1f).add(0, le.getHeight() * 0.5, 0).subtract(cam);
                Matrix4f m = matrices.peek().getPositionMatrix();
                buf.vertex(m, 0f, 0f, 0f).color(0.48f, 0.36f, 1f, 1f).normal(0f, 1f, 0f);
                buf.vertex(m, (float) tip.x, (float) tip.y, (float) tip.z)
                        .color(0.13f, 0.83f, 0.93f, 1f).normal(0f, 1f, 0f);
            }

            if (boxes && dist <= boxRange && Esp.INSTANCE.names.bool) {
                labelPos.add(le.getLerpedPos(1f).add(0, le.getHeight() + 0.35, 0).subtract(cam));
                String label = le.getName().getString() + "  " + String.format("%.0f", dist) + "m";
                if (Esp.INSTANCE.health.bool) label += "  " + (int) le.getHealth() + "hp";
                labels.add(label);
            }
        }

        if (consumers instanceof VertexConsumerProvider.Immediate) {
            ((VertexConsumerProvider.Immediate) consumers).draw(RenderLayer.getLines());
        }

        TextRenderer tr = mc.textRenderer;
        for (int i = 0; i < labelPos.size(); i++) {
            drawLabel(matrices, consumers, tr, labels.get(i), labelPos.get(i));
        }

        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void drawBox(MatrixStack ms, VertexConsumer buf, Box b,
                                float r, float g, float bl, float a) {
        float x1 = (float) b.minX;
        float y1 = (float) b.minY;
        float z1 = (float) b.minZ;
        float x2 = (float) b.maxX;
        float y2 = (float) b.maxY;
        float z2 = (float) b.maxZ;

        line(ms, buf, x1, y1, z1, x2, y1, z1, r, g, bl, a);
        line(ms, buf, x1, y1, z2, x2, y1, z2, r, g, bl, a);
        line(ms, buf, x1, y2, z1, x2, y2, z1, r, g, bl, a);
        line(ms, buf, x1, y2, z2, x2, y2, z2, r, g, bl, a);

        line(ms, buf, x1, y1, z1, x1, y1, z2, r, g, bl, a);
        line(ms, buf, x2, y1, z1, x2, y1, z2, r, g, bl, a);
        line(ms, buf, x1, y2, z1, x1, y2, z2, r, g, bl, a);
        line(ms, buf, x2, y2, z1, x2, y2, z2, r, g, bl, a);

        line(ms, buf, x1, y1, z1, x1, y2, z1, r, g, bl, a);
        line(ms, buf, x2, y1, z1, x2, y2, z1, r, g, bl, a);
        line(ms, buf, x1, y1, z2, x1, y2, z2, r, g, bl, a);
        line(ms, buf, x2, y1, z2, x2, y2, z2, r, g, bl, a);
    }

    private static void line(MatrixStack ms, VertexConsumer buf,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float r, float g, float b, float a) {
        Matrix4f m = ms.peek().getPositionMatrix();
        float nx = x2 - x1;
        float ny = y2 - y1;
        float nz = z2 - z1;
        buf.vertex(m, x1, y1, z1).color(r, g, b, a).normal(nx, ny, nz);
        buf.vertex(m, x2, y2, z2).color(r, g, b, a).normal(nx, ny, nz);
    }

    private static void drawLabel(MatrixStack matrices, VertexConsumerProvider consumers, TextRenderer tr,
                                  String text, Vec3d pos) {
        matrices.push();
        matrices.translate(pos.x, pos.y, pos.z);
        matrices.multiply(Astra.mc().gameRenderer.getCamera().getRotation());
        matrices.scale(-0.025f, -0.025f, 0.025f);
        tr.draw(Text.literal(text), -tr.getWidth(text) / 2f, 0f, 0xFFE6E9F2, true,
                matrices.peek().getPositionMatrix(), consumers,
                TextRenderer.TextLayerType.SEE_THROUGH, 0, 0xF000F0);
        matrices.pop();
    }
}