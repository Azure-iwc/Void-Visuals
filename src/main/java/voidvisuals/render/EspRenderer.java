package voidvisuals.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import voidvisuals.config.VisualsConfig;

/**
 * Главный рендерер ESP (Fabric, MC 1.21.11).
 * Все примитивы рисуются с отключённой проверкой глубины, поэтому видно сквозь стены.
 */
public final class EspRenderer {

    private EspRenderer() {}

    public static void render(MatrixStack matrices, float tickDelta, VisualsConfig cfg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;

        Vec3d cam = mc.gameRenderer.getCamera().getPos();

        // 1. Сущности (игроки / мобы / предметы)
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || e.isHidden()) continue;
            if (!(e instanceof LivingEntity) && !(e instanceof net.minecraft.entity.ItemEntity)) continue;

            double dist = cam.distanceTo(e.getPos());
            if (dist > cfg.maxEntityDistance) continue;

            int color;
            if (e instanceof PlayerEntity p) {
                if (!cfg.playerEsp) continue;
                color = isTeammate(mc.player, p) ? cfg.teamColor : cfg.playerColor;
            } else if (e instanceof net.minecraft.entity.ItemEntity) {
                if (!cfg.itemEsp) continue;
                color = cfg.itemColor;
            } else {
                if (!cfg.mobEsp) continue;
                color = cfg.mobColor;
            }

            Box box = interpolatedBox(e, tickDelta);
            drawBox(matrices, cam, box, color, cfg.espBoxes, cfg.espFilled);

            if (cfg.espTracers) {
                drawTracer(matrices, cam, e, tickDelta, color);
            }
        }

        // 2. Сундуки и контейнеры (сканируем чанки вокруг игрока)
        if (cfg.chestEsp) {
            renderChests(matrices, mc, cam, cfg);
        }

        // 3. Руды
        if (cfg.oreEsp) {
            renderOres(matrices, mc, cam, cfg);
        }
    }

    /** Подписи над сущностями — рисуем в 2D уже поверх мира (из HUD-хука). */
    public static void renderLabels(DrawContext ctx, VisualsConfig cfg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d camPos = cam.getPos();

        Matrix4f projMat = ctx.getMatrices().peek().getPositionMatrix();

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player) continue;
            boolean player = e instanceof PlayerEntity;
            if (!player && !cfg.mobEsp) continue;
            if (player && !cfg.playerEsp) continue;
            if (camPos.distanceTo(e.getPos()) > cfg.maxEntityDistance) continue;

            Vec3d above = new Vec3d(e.getX(), e.getY() + e.getHeight() + 0.5, e.getZ());
            int[] screen = worldToScreen(ctx, camPos, above, projMat);
            if (screen == null) continue;

            String name = e.getName().getString();
            if (cfg.espNames && cfg.espHealth && e instanceof LivingEntity le) {
                name += " §c" + String.format("%.1f♥", le.getHealth());
            } else if (cfg.espHealth && e instanceof LivingEntity le) {
                name = "§c" + String.format("%.1f♥", le.getHealth());
            }
            if (!name.isEmpty()) {
                int w = mc.textRenderer.getWidth(name);
                ctx.drawTextWithShadow(mc.textRenderer, name, screen[0] - w / 2, screen[1], 0xFFFFFFFF);
            }
        }
    }

    // ==================== внутреннее ====================

    /** Плавная (интерполированная) позиция бокса сущности — как у самого клиента. */
    private static Box interpolatedBox(Entity e, float tickDelta) {
        Vec3d prev = e.getPrevPos();
        Vec3d cur = e.getPos();
        double x = prev.x + (cur.x - prev.x) * tickDelta;
        double y = prev.y + (cur.y - prev.y) * tickDelta;
        double z = prev.z + (cur.z - prev.z) * tickDelta;
        double hw = e.getWidth() / 2.0;
        return new Box(x - hw, y, z - hw, x + hw, y + e.getHeight(), z + hw);
    }

    private static void renderChests(MatrixStack matrices, MinecraftClient mc, Vec3d cam, VisualsConfig cfg) {
        int px = (int) Math.floor(mc.player.getX());
        int pz = (int) Math.floor(mc.player.getZ());
        int r = (int) Math.ceil(cfg.chestDistance);

        for (int cx = px - r; cx <= px + r; cx += 16) {
            for (int cz = pz - r; cz <= pz + r; cz += 16) {
                var chunk = mc.world.getChunk(cx >> 4, cz >> 4);
                if (!(chunk instanceof WorldChunk w)) continue;
                for (var entry : w.getBlockEntities().entrySet()) {
                    if (!(entry.getValue() instanceof net.minecraft.block.entity.LootableContainerBlockEntity)) continue;
                    var be = entry.getValue();
                    Vec3d pos = Vec3d.ofCenter(be.getPos());
                    if (cam.distanceTo(pos) > cfg.chestDistance) continue;

                    boolean opened = cfg.highlightOpened
                            && be instanceof net.minecraft.block.entity.ChestBlockEntity chest
                            && chest.getAnimationProgress(mc.getRenderTickCounter().getTickDelta(true)) > 0.05f;
                    int color = opened ? cfg.openedChestColor : cfg.chestColor;

                    Box b = new Box(be.getPos());
                    drawBox(matrices, cam, b, color, true, false);
                }
            }
        }
    }

    private static void renderOres(MatrixStack matrices, MinecraftClient mc, Vec3d cam, VisualsConfig cfg) {
        int r = cfg.oreDistance;
        int px = (int) mc.player.getX(), py = (int) mc.player.getY(), pz = (int) mc.player.getZ();
        for (int x = px - r; x <= px + r; x++) {
            for (int y = Math.max(py - r, mc.world.getBottomY()); y <= py + r; y++) {
                for (int z = pz - r; z <= pz + r; z++) {
                    var state = mc.world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z));
                    Integer color = cfg.oreColors.get(net.minecraft.registry.Registries.BLOCK.getId(state.getBlock()).toString());
                    if (color == null) continue;
                    Box b = new Box(x, y, z, x + 1, y + 1, z + 1);
                    drawBox(matrices, cam, b, color, true, false);
                }
            }
        }
    }

    /** Каркас куба (12 рёбер) + опциональная полупрозрачная заливка. Координаты бокса — мировые. */
    private static void drawBox(MatrixStack stack, Vec3d cam, Box box, int rgb, boolean outline, boolean filled) {
        if (!outline && !filled) return;
        stack.push();
        stack.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = stack.peek().getPositionMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.depthMask(false);

        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();

        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float bl = (rgb & 0xFF) / 255f;

        if (filled) {
            b.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
            fillBox(b, mat, box, r, g, bl, 0.25f);
            draw(t);
        }
        if (outline) {
            b.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
            boxEdges(b, mat, box, r, g, bl, 1f);
            draw(t);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        stack.pop();
    }

    private static void drawTracer(MatrixStack m, Vec3d cam, Entity e, float tickDelta, int rgb) {
        Vec3d target = lerpPos(e, tickDelta).subtract(cam);

        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        float r = ((rgb >> 16) & 0xFF) / 255f, g = ((rgb >> 8) & 0xFF) / 255f, bl = (rgb & 0xFF) / 255f;
        Matrix4f mat = m.peek().getPositionMatrix();
        b.vertex(mat, 0, 0, 0).color(r, g, bl, 1f).next();
        b.vertex(mat, (float) target.x, (float) target.y, (float) target.z).color(r, g, bl, 1f).next();
        draw(t);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static Vec3d lerpPos(Entity e, float tickDelta) {
        Vec3d prev = e.getPrevPos();
        Vec3d cur = e.getPos();
        return new Vec3d(
                prev.x + (cur.x - prev.x) * tickDelta,
                prev.y + (cur.y - prev.y) * tickDelta,
                prev.z + (cur.z - prev.z) * tickDelta);
    }

    /** Совместимость: в новых версиях Tessellator.draw() удалён — буфер рисуется напрямую. */
    private static void draw(Tessellator t) {
        try {
            t.getClass().getMethod("draw").invoke(t);
        } catch (ReflectiveOperationException ex) {
            VertexBuffer buf = t.getBuffer().end();
            buf.bind();
            buf.draw(RenderSystem.getModelViewMatrix(), GameRenderer.getPositionColorProgram());
            VertexBuffer.unbind();
        }
    }

    private static void boxEdges(BufferBuilder b, Matrix4f mat, Box box,
                                 float r, float g, float bl, float a) {
        float x1 = (float) box.minX, x2 = (float) box.maxX;
        float y1 = (float) box.minY, y2 = (float) box.maxY;
        float z1 = (float) box.minZ, z2 = (float) box.maxZ;
        // нижнее кольцо
        edge(b, mat, x1, y1, z1, x2, y1, z1, r, g, bl, a);
        edge(b, mat, x2, y1, z1, x2, y1, z2, r, g, bl, a);
        edge(b, mat, x2, y1, z2, x1, y1, z2, r, g, bl, a);
        edge(b, mat, x1, y1, z2, x1, y1, z1, r, g, bl, a);
        // верхнее кольцо
        edge(b, mat, x1, y2, z1, x2, y2, z1, r, g, bl, a);
        edge(b, mat, x2, y2, z1, x2, y2, z2, r, g, bl, a);
        edge(b, mat, x2, y2, z2, x1, y2, z2, r, g, bl, a);
        edge(b, mat, x1, y2, z2, x1, y2, z1, r, g, bl, a);
        // вертикальные рёбра
        edge(b, mat, x1, y1, z1, x1, y2, z1, r, g, bl, a);
        edge(b, mat, x2, y1, z1, x2, y2, z1, r, g, bl, a);
        edge(b, mat, x2, y1, z2, x2, y2, z2, r, g, bl, a);
        edge(b, mat, x1, y1, z2, x1, y2, z2, r, g, bl, a);
    }

    private static void edge(BufferBuilder b, Matrix4f m,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float r, float g, float bl, float a) {
        b.vertex(m, x1, y1, z1).color(r, g, bl, a).next();
        b.vertex(m, x2, y2, z2).color(r, g, bl, a).next();
    }

    private static void fillBox(BufferBuilder b, Matrix4f m, Box box,
                                float r, float g, float bl, float a) {
        float x1 = (float) box.minX, x2 = (float) box.maxX;
        float y1 = (float) box.minY, y2 = (float) box.maxY;
        float z1 = (float) box.minZ, z2 = (float) box.maxZ;
        // 6 граней по 2 треугольника
        quad(b, m, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, r, g, bl, a); // -Z
        quad(b, m, x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2, r, g, bl, a); // +Z
        quad(b, m, x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1, r, g, bl, a); // -X
        quad(b, m, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, r, g, bl, a); // +X
        quad(b, m, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, r, g, bl, a); // +Y
        quad(b, m, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, r, g, bl, a); // -Y
    }

    private static void quad(BufferBuilder b, Matrix4f m,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float r, float g, float bl, float a) {
        b.vertex(m, x1, y1, z1).color(r, g, bl, a).next();
        b.vertex(m, x2, y2, z2).color(r, g, bl, a).next();
        b.vertex(m, x3, y3, z3).color(r, g, bl, a).next();
        b.vertex(m, x1, y1, z1).color(r, g, bl, a).next();
        b.vertex(m, x3, y3, z3).color(r, g, bl, a).next();
        b.vertex(m, x4, y4, z4).color(r, g, bl, a).next();
    }

    /** Перевод мировой координаты в экранные пиксели; null — если точка вне экрана / позади камеры. */
    private static int[] worldToScreen(DrawContext ctx, Vec3d camPos, Vec3d world, Matrix4f projMat) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d rel = world.subtract(camPos);
        // перевод относительно камеры (поворот) и проекция
        Vector4f v = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1f);
        v.mul(cam.getRotationMatrix());
        v.mul(projMat);
        if (v.w <= 0) return null; // позади камеры
        float ndcX = v.x / v.w, ndcY = v.y / v.w;
        if (ndcX < -1 || ndcX > 1 || ndcY < -1 || ndcY > 1) return null;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        return new int[]{(int) ((ndcX * 0.5 + 0.5) * sw), (int) ((0.5 - ndcY * 0.5) * sh)};
    }

    private static boolean isTeammate(PlayerEntity self, PlayerEntity other) {
        var a = self.getScoreboardTeam();
        var b = other.getScoreboardTeam();
        return a != null && a == b;
    }
}
