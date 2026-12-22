package fieldpreview;

import java.util.Arrays;

/** A small block world that repeats every 128 blocks: hills, water, trees and a plaza at the origin. */
final class World {
    static final int SIZE = 128, WATER = 62;
    static final int GRASS = 0, DIRT = 1, STONE = 2, SAND = 3, WATER_TOP = 4, LOG = 5, LEAVES = 6, BRICK = 7, LAMP = 8;
    private static final int LOW = 48, HIGH = 104;
    private static final byte[][][] BLOCKS = build();

    private World() {}

    /** Top of the ground (the first free y), without trees. */
    static int height(int x, int z) {
        double u = 2 * Math.PI * x / SIZE, v = 2 * Math.PI * z / SIZE;
        double h = 65.5 + 4.2 * Math.sin(u + 1.1 * Math.sin(v)) + 3.1 * Math.cos(2 * v + 0.6) + 2.2 * Math.sin(3 * u + 2 * v) + 1.1 * Math.cos(5 * u - 3 * v);
        double r = Math.hypot(near(x), near(z));
        double k = Math.max(0, Math.min(1, (r - 13) / 9));
        return (int) Math.floor(66 + (h - 66) * k);
    }

    private static int near(int a) { return Math.floorMod(a + SIZE / 2, SIZE) - SIZE / 2; }

    private static byte[][][] build() {
        byte[][][] b = new byte[SIZE][HIGH - LOW][SIZE];
        for (byte[][] p : b) for (byte[] q : p) Arrays.fill(q, (byte) -1);
        java.util.Random random = new java.util.Random(7);
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
            int h = height(x, z), px = near(x), pz = near(z);
            boolean plaza = Math.max(Math.abs(px), Math.abs(pz)) <= 11;
            for (int y = LOW; y < h; y++) set(b, x, y, z, plaza && y == h - 1 ? BRICK : y < h - 4 ? STONE : h <= WATER + 1 ? SAND : y == h - 1 ? GRASS : DIRT);
            for (int y = h; y < WATER; y++) set(b, x, y, z, WATER_TOP);
            if (plaza && (Math.abs(px) == 9 && Math.abs(pz) == 9)) for (int y = h; y < h + 6; y++) set(b, x, y, z, y == h + 5 ? LAMP : BRICK);
            if (plaza && pz == 8 && px >= -3 && px <= 6) for (int y = h; y < h + 3; y++) set(b, x, y, z, BRICK);
        }
        for (int n = 0; n < 90; n++) {
            int x = random.nextInt(SIZE), z = random.nextInt(SIZE), h = height(x, z);
            if (h <= WATER + 1 || Math.hypot(near(x), near(z)) < 20) continue;
            int tall = 4 + random.nextInt(3);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = tall - 2; dy <= tall + 1; dy++) {
                int r = dy > tall - 1 ? 1 : 2;
                if (Math.abs(dx) <= r && Math.abs(dz) <= r && (Math.abs(dx) + Math.abs(dz) < 2 * r || random.nextBoolean())) set(b, x + dx, h + dy, z + dz, LEAVES);
            }
            for (int dy = 0; dy < tall; dy++) set(b, x, h + dy, z, LOG);
        }
        return b;
    }

    private static void set(byte[][][] b, int x, int y, int z, int block) { if (y >= LOW && y < HIGH) b[Math.floorMod(x, SIZE)][y - LOW][Math.floorMod(z, SIZE)] = (byte) block; }

    static int get(int x, int y, int z) { return y < LOW ? STONE : y >= HIGH ? -1 : BLOCKS[Math.floorMod(x, SIZE)][y - LOW][Math.floorMod(z, SIZE)]; }

    /** The first surface below. */
    static double ground(double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        for (int k = Math.min((int) Math.floor(y + 0.01), HIGH - 1); k > LOW; k--) {
            int at = get(bx, k - 1, bz);
            if (at >= 0) return at == WATER_TOP ? k - 0.12 : k;
        }
        return LOW;
    }

    /** x y z, face (0 down, 1 up, 2 north, 3 south, 4 west, 5 east), block; two triangles a face. */
    static float[] mesh() {
        float[] out = new float[1 << 20];
        int n = 0;
        int[][] side = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
        float[][] face = {{0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1}, {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0}, {0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0},
            {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1}, {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0}, {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1}};
        for (int x = 0; x < SIZE; x++) for (int y = LOW + 1; y < HIGH; y++) for (int z = 0; z < SIZE; z++) {
            int block = get(x, y, z);
            if (block < 0) continue;
            for (int s = 0; s < 6; s++) {
                int next = get(x + side[s][0], y + side[s][1], z + side[s][2]);
                if (next >= 0 && !(next == WATER_TOP && block != WATER_TOP)) continue;
                if (block == WATER_TOP && s != 1) continue;
                if (n + 30 > out.length) out = Arrays.copyOf(out, out.length * 2);
                for (int k : new int[]{0, 1, 2, 0, 2, 3}) {
                    float fy = face[s][k * 3 + 1];
                    out[n++] = x + face[s][k * 3];
                    out[n++] = y + (block == WATER_TOP && fy > 0 ? 0.88F : fy);
                    out[n++] = z + face[s][k * 3 + 2];
                    out[n++] = s;
                    out[n++] = block;
                }
            }
        }
        return Arrays.copyOf(out, n);
    }
}
