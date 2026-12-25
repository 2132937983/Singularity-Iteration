package lab;

import com.miophas.singularity_iteration.common.armory.mind.Terrain;
import com.miophas.singularity_iteration.common.armory.mind.V3;

/** A small world of blocks: stone, glass (solid, seen through) and air. Below it is stone, round it is air. */
final class World implements Terrain {
    static final double HALF = 0.3, HIGH = 1.8;
    static final byte STONE = 1, GLASS = 2;
    final int sx, sy, sz;
    final byte[] b;
    /** What it was asked: a body swept, a line of sight, a body tested. */
    long sweeps, rays, fits;

    World(int sx, int sy, int sz) { this.sx = sx; this.sy = sy; this.sz = sz; b = new byte[sx * sy * sz]; }

    byte at(int x, int y, int z) { return y < 0 ? STONE : x < 0 || z < 0 || x >= sx || z >= sz || y >= sy ? 0 : b[(y * sz + z) * sx + x]; }
    boolean solid(int x, int y, int z) { return at(x, y, z) != 0; }

    World fill(int x0, int y0, int z0, int x1, int y1, int z1, int what) {
        for (int y = Math.max(0, y0); y <= Math.min(sy - 1, y1); y++) for (int z = Math.max(0, z0); z <= Math.min(sz - 1, z1); z++)
            for (int x = Math.max(0, x0); x <= Math.min(sx - 1, x1); x++) b[(y * sz + z) * sx + x] = (byte) what;
        return this;
    }

    boolean room(double x, double y, double z, double half, double high) {
        int x0 = (int) Math.floor(x - half + 1e-7), x1 = (int) Math.floor(x + half - 1e-7), y0 = (int) Math.floor(y + 1e-7), y1 = (int) Math.floor(y + high - 1e-7),
            z0 = (int) Math.floor(z - half + 1e-7), z1 = (int) Math.floor(z + half - 1e-7);
        for (int j = y0; j <= y1; j++) for (int k = z0; k <= z1; k++) for (int i = x0; i <= x1; i++) if (solid(i, j, k)) return false;
        return true;
    }

    @Override public boolean fits(V3 f) { fits++; return room(f.x(), f.y(), f.z(), HALF, HIGH); }

    @Override public double sweep(V3 f, V3 d, double far) { sweeps++; return free(f, d, far, HALF, HIGH); }

    double free(V3 f, V3 d, double far, double half, double high) {
        double last = 0;
        for (double s = Math.min(0.2, far); ; s = Math.min(far, s + 0.2)) {
            if (!room(f.x() + d.x() * s, f.y() + d.y() * s, f.z() + d.z() * s, half, high)) {
                double lo = last, hi = s;
                for (int i = 0; i < 6; i++) { double m = (lo + hi) / 2; if (room(f.x() + d.x() * m, f.y() + d.y() * m, f.z() + d.z() * m, half, high)) lo = m; else hi = m; }
                return lo;
            }
            if (s >= far) return far;
            last = s;
        }
    }

    @Override public boolean sees(V3 a, V3 c) {
        rays++;
        V3 d = c.sub(a);
        double l = d.len();
        int n = (int) Math.ceil(l / 0.1);
        for (int i = 0; i <= n; i++) {
            double t = n == 0 ? 0 : i / (double) n;
            if (at((int) Math.floor(a.x() + d.x() * t), (int) Math.floor(a.y() + d.y() * t), (int) Math.floor(a.z() + d.z() * t)) == STONE) return false;
        }
        return true;
    }

    @Override public double above(V3 f, double far) { return sweep(f, V3.UP, far); }
    @Override public double below(V3 f, double far) { return sweep(f, V3.UP.neg(), far); }
}
