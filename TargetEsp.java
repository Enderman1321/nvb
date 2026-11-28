package pl.visualsy.plus.combat;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import pl.visualsy.plus.core.ColorSet;
import pl.visualsy.plus.core.Lines;
import pl.visualsy.plus.core.Module;
import pl.visualsy.plus.core.Setting;

public class TargetEsp extends Module {
    private final Setting mode = mode("mode", "Mode", 0, "Spinner", "Ring", "Box", "Halo");
    private final Setting hold = num("hold", "Hold time (s)", 3, 0.5, 10, 0.5);
    private final Setting radius = num("radius", "Extra radius", 0.15, 0.0, 0.6, 0.05);
    private final Setting speed = num("speed", "Spin speed", 1.0, 0.3, 3.0, 0.1);
    private final Setting thick = num("thick", "Thickness", 2, 1, 4, 1);
    private final Setting pop = bool("pop", "Pop-in animation", true);
    private final Setting hurt = bool("hurt", "Flash red when hurt", true);
    private final ColorSet color = color("color", "Colour", 280);

    private LivingEntity last;
    private long start, seen;

    public TargetEsp() {
        super("targetesp", "Target ESP", "Marks your current target; starts spinning the moment you hit it.", Category.COMBAT);
        enabled = true;
    }

    @Override
    public void onWorld(WorldRenderContext ctx, float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        LivingEntity t = CombatTracker.target;
        if (mc.player == null || t == null || !t.isAlive() || t.isRemoved()) return;
        final long now = System.currentTimeMillis();
        if (now - CombatTracker.targetTime > hold.n * 1000) return;

        // animation restarts when a new target is hit (or the old one was off-screen for a while)
        if (t != last || now - seen > hold.n * 1000 + 500) {
            last = t;
            start = now;
        }
        seen = now;

        final Vec3d p = t.getLerpedPos(td);
        final double h = t.getHeight();
        double popF = 1.0;
        if (pop.b) {
            double k = Math.min(1.0, (now - start) / 280.0);
            popF = 1.0 + 0.7 * Math.pow(1 - k, 3);
        }
        final double r = (t.getWidth() * 0.5 + radius.n) * popF;
        final int col = (hurt.b && t.hurtTime > 0) ? 0xFFFF3030 : color.argb(255);
        final int layers = (int) thick.n;
        final double spin = (now - start) / 1000.0 * speed.n * Math.PI * 2 * 0.6;
        final double slide = 0.5 + 0.5 * Math.sin((now - start) / 1000.0 * speed.n * Math.PI * 1.2);

        Lines.with(ctx, (vc, e) -> {
            switch (mode.mode) {
                case 0 -> { // two counter-rotating dashed rings sliding along the body
                    for (int i = 0; i < layers; i++) {
                        double y = p.y + h * slide + i * 0.012;
                        Lines.dashed(vc, e, p.x, y, p.z, r, 6, 0.6, spin, col);
                        Lines.dashed(vc, e, p.x, y, p.z, r * 0.8, 4, 0.55, -spin * 1.4, col);
                    }
                }
                case 1 -> { // solid ring sliding up and down
                    for (int i = 0; i < layers; i++)
                        Lines.ring(vc, e, p.x, p.y + h * slide + i * 0.012, p.z, r, 40, col, 0, 0);
                }
                case 2 -> { // box + spinning ring at the feet
                    double dx = p.x - t.getX(), dy = p.y - t.getY(), dz = p.z - t.getZ();
                    for (int i = 0; i < layers; i++) {
                        Lines.box(vc, e, t.getBoundingBox().offset(dx, dy, dz).expand(0.03 + radius.n * 0.3 + i * 0.01), col);
                        Lines.dashed(vc, e, p.x, p.y + 0.02 + i * 0.012, p.z, r + 0.2, 8, 0.5, spin, col);
                    }
                }
                default -> { // halo above head, spinning
                    for (int i = 0; i < layers; i++) {
                        Lines.dashed(vc, e, p.x, p.y + h + 0.25 + i * 0.012, p.z, Math.max(0.3, r * 0.8), 5, 0.65, spin, col);
                    }
                }
            }
        });
    }
}
