package dev.travelboy.terranatalis.spawn;

/**
 * Walks grid points outward from a center in square rings: ring 0 is the center, ring r is the
 * 8r points at Chebyshev distance r. Nearer rings always come first. No allocation per step.
 * Past {@link #FULL_RINGS} rings the walk thins out: with stride k = r / FULL_RINGS it visits only
 * every k-th ring and every k-th point on it, so a far search stays fast (climate zones are wide there).
 */
public final class RingWalk {
    public static final int FULL_RINGS = 32;
    private final int centerX, centerZ, step, maxRing;
    private int ring = 0, index = 0;
    private int x, z;

    public RingWalk(int centerX, int centerZ, int step, int radius) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.step = step;
        this.maxRing = Math.max(0, radius / step);
    }

    /** Moves to the next point. Returns false when every ring up to the radius has been walked. */
    public boolean next() {
        if (ring > maxRing) return false;
        if (ring == 0) {
            x = centerX;
            z = centerZ;
            ring = 1;
            index = 0;
            return true;
        }
        int side = 2 * ring; // points per side, corners counted once
        if (index >= 4 * side) {
            ring++;
            // skip rings that the stride leaves out
            while (ring <= maxRing && ring % stride(ring) != 0) ring++;
            index = 0;
            if (ring > maxRing) return false;
            side = 2 * ring;
        }
        int r = ring, i = index;
        index += stride(r);
        int dx, dz;
        int edge = i / side, t = i % side;
        switch (edge) {
            case 0 -> { dx = -r + t; dz = -r; }      // north edge, west to east
            case 1 -> { dx = r; dz = -r + t; }       // east edge, north to south
            case 2 -> { dx = r - t; dz = r; }        // south edge, east to west
            default -> { dx = -r; dz = r - t; }      // west edge, south to north
        }
        x = centerX + dx * step;
        z = centerZ + dz * step;
        return true;
    }

    static int stride(int ring) {
        return Math.max(1, ring / FULL_RINGS);
    }

    public int x() {
        return x;
    }

    public int z() {
        return z;
    }

    /** The ring of the current point (0 for the center). */
    public int ring() {
        return ring == 1 && index == 0 ? 0 : ring;
    }
}
