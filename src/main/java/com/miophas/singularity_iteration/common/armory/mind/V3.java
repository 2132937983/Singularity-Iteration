package com.miophas.singularity_iteration.common.armory.mind;

/** A place or a direction, blocks. */
public record V3(double x, double y, double z) {
    public static final V3 ZERO = new V3(0, 0, 0);
    public static final V3 UP = new V3(0, 1, 0);

    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 add(double ax, double ay, double az) { return new V3(x + ax, y + ay, z + az); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(double k) { return new V3(x * k, y * k, z * k); }
    /** This plus {@code k} times {@code o}. */
    public V3 mad(V3 o, double k) { return new V3(x + o.x * k, y + o.y * k, z + o.z * k); }
    public double dot(V3 o) { return x * o.x + y * o.y + z * o.z; }
    public V3 cross(V3 o) { return new V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x); }
    public double len2() { return x * x + y * y + z * z; }
    public double len() { return Math.sqrt(len2()); }
    public double flatLen() { return Math.sqrt(x * x + z * z); }
    public double dist2(V3 o) { double a = x - o.x, b = y - o.y, c = z - o.z; return a * a + b * b + c * c; }
    public double dist(V3 o) { return Math.sqrt(dist2(o)); }
    public double flatDist(V3 o) { double a = x - o.x, c = z - o.z; return Math.sqrt(a * a + c * c); }
    public V3 flat() { return new V3(x, 0, z); }
    public V3 neg() { return new V3(-x, -y, -z); }

    /** The unit vector along this, or {@code other} when this is as good as zero. */
    public V3 unitOr(V3 other) {
        double l = len();
        return l < 1.0E-7 ? other : mul(1 / l);
    }

    public V3 unit() { return unitOr(ZERO); }

    /** This, no longer than {@code max}. */
    public V3 atMost(double max) {
        double l2 = len2();
        return l2 <= max * max ? this : mul(max / Math.sqrt(l2));
    }

    public V3 lerp(V3 to, double t) { return new V3(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t); }

    /** Turned about the vertical by {@code a} radians (from +x towards +z). */
    public V3 yaw(double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new V3(x * c - z * s, y, x * s + z * c);
    }

    public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }

    /** Distance from {@code p} to the segment {@code a}-{@code b}. */
    public static double toSegment(V3 p, V3 a, V3 b) {
        V3 d = b.sub(a);
        double l2 = d.len2();
        if (l2 < 1.0E-9) return p.dist(a);
        double t = Math.max(0, Math.min(1, p.sub(a).dot(d) / l2));
        return p.dist(a.mad(d, t));
    }

    /** The turn from {@code a} to {@code b} about the vertical, radians, -pi to pi. */
    public static double turn(double a, double b) { return Math.IEEEremainder(b - a, Math.PI * 2); }
}
