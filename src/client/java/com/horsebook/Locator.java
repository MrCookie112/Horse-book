package com.horsebook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Repère de localisation d'un cheval :
 *  - un faisceau lumineux dans le monde,
 *  - une icône à l'écran, à la hauteur du cheval, avec son nom et la distance.
 * Il disparaît à l'arrivée ou après la durée choisie dans les paramètres.
 */
public final class Locator {

    private Locator() {}

    private static String targetId;
    private static long startMs;
    private static Vec3 cameraPos;

    public static boolean isTracking(HorseRecord r) {
        return r != null && r.id.equals(targetId);
    }

    /** Lance le repère, ou l'arrête s'il vise déjà ce cheval. */
    public static void toggle(Minecraft mc, HorseRecord r) {
        if (isTracking(r)) {
            stop();
            return;
        }
        if (!r.hasPos && !Tracker.LOADED.containsKey(r.id)) {
            say(mc, "§c" + L.t("msg.no_position"));
            return;
        }
        targetId = r.id;
        startMs = System.currentTimeMillis();
        say(mc, "§a" + L.t("msg.locating", r.displayName()));
    }

    public static void stop() {
        targetId = null;
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal(text));
    }

    private static HorseRecord target() {
        Notebook nb = Notebook.get();
        return nb == null ? null : nb.find(targetId);
    }

    /** Position du cheval : en direct s'il est chargé, sinon la dernière connue. */
    private static Vec3 targetPos(HorseRecord r) {
        AbstractHorse live = Tracker.LOADED.get(r.id);
        if (live != null && !live.isRemoved()) return live.position();
        return new Vec3(r.x, r.y, r.z);
    }

    private static boolean sameDimension(Minecraft mc, HorseRecord r) {
        if (mc.level == null) return false;
        AbstractHorse live = Tracker.LOADED.get(r.id);
        if (live != null && !live.isRemoved()) return true;
        return mc.level.dimension().identifier().toString().equals(r.dim);
    }

    public static void tick(Minecraft mc) {
        if (targetId == null) return;
        HorseRecord r = target();
        if (r == null || mc.player == null) {
            stop();
            return;
        }
        Settings s = Settings.get();
        if (s.markerSeconds > 0 && System.currentTimeMillis() - startMs > s.markerSeconds * 1000L) {
            stop();
            say(mc, "§7" + L.t("msg.marker_expired"));
            return;
        }
        if (sameDimension(mc, r) && mc.player.position().distanceTo(targetPos(r)) <= s.arriveDistance) {
            stop();
            say(mc, "§a" + L.t("msg.arrived", r.displayName()));
        }
    }

    // ---------- faisceau dans le monde ----------

    public static void renderBeam(LevelRenderContext ctx) {
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        cameraPos = cam;
        if (targetId == null || !Settings.get().beam) return;
        Minecraft mc = Minecraft.getInstance();
        HorseRecord r = target();
        if (r == null || !sameDimension(mc, r)) return;

        Vec3 p = targetPos(r);
        double dx = p.x - cam.x;
        double dz = p.z - cam.z;
        double dist = Math.sqrt(dx * dx + dz * dz);

        // Au-delà de la distance d'affichage, on rapproche le faisceau dans la bonne direction
        double max = Math.max(32, mc.options.getEffectiveRenderDistance() * 16 - 24);
        if (dist > max) {
            dx = dx / dist * max;
            dz = dz / dist * max;
        }
        double w = Math.max(0.2, Math.min(dist, max) / 140.0);
        double y0 = p.y - cam.y - 0.5;
        AABB core = new AABB(dx - w, y0, dz - w, dx + w, y0 + 300, dz + w);
        AABB glow = core.inflate(w * 1.5, 0, w * 1.5);

        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ctx.submitNodeCollector().submitCustomGeometry(ps, RenderTypes.debugFilledBox(),
                (pose, buffer) -> {
                    drawBox(pose, buffer, glow, 0x30FFD54A);
                    drawBox(pose, buffer, core, 0x90FFE27A);
                });
        ps.popPose();
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer b, int color,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4) {
        b.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(color);
        b.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(color);
        b.addVertex(pose, (float) x3, (float) y3, (float) z3).setColor(color);
        b.addVertex(pose, (float) x4, (float) y4, (float) z4).setColor(color);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer b, AABB a, int c) {
        quad(pose, b, c, a.minX, a.minY, a.minZ, a.maxX, a.minY, a.minZ, a.maxX, a.maxY, a.minZ, a.minX, a.maxY, a.minZ);
        quad(pose, b, c, a.maxX, a.minY, a.maxZ, a.minX, a.minY, a.maxZ, a.minX, a.maxY, a.maxZ, a.maxX, a.maxY, a.maxZ);
        quad(pose, b, c, a.minX, a.minY, a.maxZ, a.minX, a.minY, a.minZ, a.minX, a.maxY, a.minZ, a.minX, a.maxY, a.maxZ);
        quad(pose, b, c, a.maxX, a.minY, a.minZ, a.maxX, a.minY, a.maxZ, a.maxX, a.maxY, a.maxZ, a.maxX, a.maxY, a.minZ);
        quad(pose, b, c, a.minX, a.maxY, a.minZ, a.maxX, a.maxY, a.minZ, a.maxX, a.maxY, a.maxZ, a.minX, a.maxY, a.maxZ);
        quad(pose, b, c, a.minX, a.minY, a.maxZ, a.maxX, a.minY, a.maxZ, a.maxX, a.minY, a.minZ, a.minX, a.minY, a.minZ);
    }

    // ---------- icône à l'écran ----------

    public static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (targetId == null || !Settings.get().icon) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null) return;
        HorseRecord r = target();
        if (r == null) return;

        int w = g.guiWidth();
        int h = g.guiHeight();

        if (!sameDimension(mc, r)) {
            String txt = L.t("hud.other_dimension", r.displayName(), r.dim);
            g.fill(w / 2 - mc.font.width(txt) / 2 - 4, 4, w / 2 + mc.font.width(txt) / 2 + 4, 18, 0xA0000000);
            g.text(mc.font, txt, w / 2 - mc.font.width(txt) / 2, 7, 0xFFFFD54A, true);
            return;
        }

        Vec3 cam = cameraPos != null ? cameraPos : mc.player.getEyePosition();
        Vec3 target = targetPos(r).add(0, 1.9, 0);
        double dx = target.x - cam.x, dy = target.y - cam.y, dz = target.z - cam.z;

        double yaw = Math.toRadians(mc.player.getYRot());
        double pitch = Math.toRadians(mc.player.getXRot());
        double right = -dx * Math.cos(yaw) - dz * Math.sin(yaw);
        double fwdH = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
        double fwd = fwdH * Math.cos(pitch) - dy * Math.sin(pitch);
        double up = fwdH * Math.sin(pitch) + dy * Math.cos(pitch);

        double fov = Math.toRadians(mc.options.fov().get());
        double scale = (h / 2.0) / Math.tan(fov / 2.0);

        double sx, sy;
        boolean onScreen;
        if (fwd > 0.1) {
            sx = w / 2.0 + right / fwd * scale;
            sy = h / 2.0 - up / fwd * scale;
            onScreen = sx > 14 && sx < w - 14 && sy > 14 && sy < h - 30;
        } else {
            sx = w / 2.0 + (right >= 0 ? 1 : -1) * w;
            sy = h / 2.0;
            onScreen = false;
        }
        if (!onScreen) {
            // On colle l'icône au bord de l'écran, dans la direction du cheval
            double cx = sx - w / 2.0, cy = sy - h / 2.0;
            double k = Math.min((w / 2.0 - 16) / Math.max(1e-3, Math.abs(cx)), (h / 2.0 - 32) / Math.max(1e-3, Math.abs(cy)));
            sx = w / 2.0 + cx * k;
            sy = h / 2.0 + cy * k;
        }

        int ix = (int) sx, iy = (int) sy;
        double dist = cam.distanceTo(target);

        // Pastille avec un petit cheval
        g.fill(ix - 11, iy - 9, ix + 11, iy + 9, 0xFF3B2A1A);
        g.fill(ix - 10, iy - 8, ix + 10, iy + 8, 0xFFF2E6C4);
        HorsePixelArt.drawRecord(g, ix - 8, iy - 6, 1, r);
        // Pointe vers le bas
        g.fill(ix - 3, iy + 9, ix + 3, iy + 10, 0xFF3B2A1A);
        g.fill(ix - 1, iy + 10, ix + 1, iy + 12, 0xFF3B2A1A);

        String label = r.displayName() + " · " + (int) dist + " m";
        int lw = mc.font.width(label);
        g.fill(ix - lw / 2 - 3, iy + 13, ix + lw / 2 + 3, iy + 24, 0xA0000000);
        g.text(mc.font, label, ix - lw / 2, iy + 15, onScreen ? 0xFFFFFFFF : 0xFFFFD54A, true);
    }
}
