package dev.alienshift.client;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * A fixed, chaotic set of spikes around one character: random directions, lengths, widths, twist and
 * a random delay so they do not all appear at once. Seeded by the entity so it never flickers.
 */
public final class SpikeField {
    public static final int COUNT = 30;

    public final Vec3[] dir = new Vec3[COUNT];
    public final Vec3[] u = new Vec3[COUNT];
    public final Vec3[] v = new Vec3[COUNT];
    public final float[] length = new float[COUNT];
    public final float[] width = new float[COUNT];
    public final float[] delay = new float[COUNT];

    private static final SpikeField[] CACHE = new SpikeField[64];

    public static SpikeField of(int seed) {
        int slot = Math.floorMod(seed, CACHE.length);
        SpikeField f = CACHE[slot];
        if (f == null || f.seed != seed) CACHE[slot] = f = new SpikeField(seed);
        return f;
    }

    private final int seed;

    private SpikeField(int seed) {
        this.seed = seed;
        Random r = new Random(seed * 0x9E3779B97F4A7C15L);
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < COUNT; i++) {
            // spread over the sphere, mostly sideways and up: spikes pointing into the ground are wasted
            double y = 1 - (i + 0.5) / COUNT * 1.35;
            double radius = Math.sqrt(Math.max(0, 1 - y * y));
            double theta = golden * i + r.nextDouble() * 0.5;
            Vec3 d = new Vec3(Math.cos(theta) * radius + r.nextGaussian() * 0.12, y + r.nextGaussian() * 0.1,
                    Math.sin(theta) * radius + r.nextGaussian() * 0.12).normalize();
            dir[i] = d;
            Vec3 ref = Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 a = d.cross(ref).normalize();
            Vec3 b = d.cross(a).normalize();
            double twist = r.nextDouble() * Math.PI / 2;
            u[i] = a.scale(Math.cos(twist)).add(b.scale(Math.sin(twist)));
            v[i] = d.cross(u[i]).normalize();
            length[i] = 0.45f + r.nextFloat() * 1.3f;
            width[i] = 0.55f + r.nextFloat() * 0.95f;
            delay[i] = r.nextFloat() * 0.5f;
        }
    }
}
