package com.example.deathstrike;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Упрощённая 3D-модель шахеда из Blender (assets/deathstrike/mesh/drone.bin).
 * Формат (little-endian): int вершин, int треугольников, float[3*вершин] позиции,
 * byte[3*вершин] цвета RGB, ushort[3*треугольников] индексы.
 * Нос смотрит в +Z, верх — +Y.
 */
public class DroneMesh {
    public static final ResourceLocation ID = new ResourceLocation(DeathStrikeMod.MOD_ID, "mesh/drone.bin");

    public final int faceCount;
    public final float[] pos;
    public final float[] nrm;
    public final byte[] col;
    public final short[] idx;

    private DroneMesh(int faceCount, float[] pos, float[] nrm, byte[] col, short[] idx) {
        this.faceCount = faceCount;
        this.pos = pos;
        this.nrm = nrm;
        this.col = col;
        this.idx = idx;
    }

    public static DroneMesh load(ResourceManager manager) throws IOException {
        byte[] data;
        try (InputStream in = manager.open(ID)) {
            data = in.readAllBytes();
        }
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int nv = buf.getInt();
        int nf = buf.getInt();

        float[] pos = new float[nv * 3];
        for (int i = 0; i < pos.length; i++) pos[i] = buf.getFloat();
        byte[] col = new byte[nv * 3];
        buf.get(col);
        short[] idx = new short[nf * 3];
        for (int i = 0; i < idx.length; i++) idx[i] = buf.getShort();

        // сглаженные нормали: сумма нормалей граней (с весом по площади) в каждой вершине
        float[] nrm = new float[nv * 3];
        for (int f = 0; f < nf; f++) {
            int a = (idx[f * 3] & 0xFFFF) * 3;
            int b = (idx[f * 3 + 1] & 0xFFFF) * 3;
            int c = (idx[f * 3 + 2] & 0xFFFF) * 3;
            float ux = pos[b] - pos[a], uy = pos[b + 1] - pos[a + 1], uz = pos[b + 2] - pos[a + 2];
            float vx = pos[c] - pos[a], vy = pos[c + 1] - pos[a + 1], vz = pos[c + 2] - pos[a + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            for (int k : new int[]{a, b, c}) {
                nrm[k] += nx;
                nrm[k + 1] += ny;
                nrm[k + 2] += nz;
            }
        }
        for (int i = 0; i < nv; i++) {
            float x = nrm[i * 3], y = nrm[i * 3 + 1], z = nrm[i * 3 + 2];
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (len < 1.0E-8f) {
                nrm[i * 3 + 1] = 1.0f;
            } else {
                nrm[i * 3] = x / len;
                nrm[i * 3 + 1] = y / len;
                nrm[i * 3 + 2] = z / len;
            }
        }
        return new DroneMesh(nf, pos, nrm, col, idx);
    }
}
