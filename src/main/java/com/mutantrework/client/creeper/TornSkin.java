package com.mutantrework.client.creeper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Piel falsa del creeper que se quema como papel. Cada pixel de la textura tiene el momento en que desaparece;
 * se dibujan por filas, juntando los pixeles seguidos que estan igual. Solo usa la geometria del modelo original.
 */
public final class TornSkin {
    private static final float WIDTH = 128.0F;
    private static final float HEIGHT = 64.0F;
    private static final int GONE = 0;
    private static final int WHOLE = 1;
    private static final int CHARRED = 2;
    private static final int EMBER = 3;
    private static final float CHAR = 0.09F;
    private static final float GLOW = 0.035F;

    private static Map<String, List<Face>> faces;

    private TornSkin() {
    }

    /** Una cara del modelo en coordenadas de su hueso. */
    private record Face(Vector3f origin, Vector3f across, Vector3f down, float u, float v, float du, float dv,
                        int columns, int rows, Vector3f normal, float[] burnsAt) {
    }

    public static void render(CreeperRig rig, PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        rig.embers.clear();
        if (rig.torn >= 2.0F) return;
        if (faces == null) faces = bake(rig.pelvis);
        int burnt = multiply(color, 0x3A2A1C);
        Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        Vector3f normal = new Vector3f();
        rig.pelvis.visit(pose, (at, path, index, cube) -> {
            if (index > 0 || rig.headless && path.contains("/head")) return;
            for (Face face : faces.getOrDefault(path, List.of())) {
                at.transformNormal(face.normal, normal);
                for (int j = 0; j < face.rows; j++) {
                    int start = 0;
                    int state = state(rig, face.burnsAt[j * face.columns]);
                    for (int i = 1; i <= face.columns; i++) {
                        int next = i == face.columns ? -1 : state(rig, face.burnsAt[j * face.columns + i]);
                        if (next == state) continue;
                        if (state != GONE) {
                            strip(face, at, corners, start, i, j);
                            if (state == EMBER) {
                                for (Vector3f corner : corners) {
                                    rig.embers.add(corner.x);
                                    rig.embers.add(corner.y);
                                    rig.embers.add(corner.z);
                                }
                            }
                            int argb = state == WHOLE ? color : burnt;
                            for (int c = 0; c < 4; c++) {
                                float s = (float) (c == 1 || c == 2 ? i : start) / face.columns;
                                float t = (float) (c >= 2 ? j + 1 : j) / face.rows;
                                out.addVertex(corners[c].x, corners[c].y, corners[c].z, argb, face.u + face.du * s, face.v + face.dv * t,
                                        overlay, light, normal.x, normal.y, normal.z);
                            }
                        }
                        start = i;
                        state = next;
                    }
                }
            }
        });
    }

    private static int state(CreeperRig rig, float burnsAt) {
        float left = burnsAt - rig.torn;
        if (left <= 0.0F) return GONE;
        if (rig.burning && left < GLOW) return EMBER;
        return left < CHAR && rig.torn > 0.0F ? CHARRED : WHOLE;
    }

    private static void strip(Face face, PoseStack.Pose pose, Vector3f[] corners, int from, int to, int row) {
        for (int c = 0; c < 4; c++) {
            float s = (float) (c == 1 || c == 2 ? to : from) / face.columns;
            float t = (float) (c >= 2 ? row + 1 : row) / face.rows;
            corners[c].set(face.origin.x + face.across.x * s + face.down.x * t, face.origin.y + face.across.y * s + face.down.y * t,
                    face.origin.z + face.across.z * s + face.down.z * t);
            pose.pose().transformPosition(corners[c]);
        }
    }

    private static int multiply(int argb, int rgb) {
        int r = (argb >> 16 & 255) * (rgb >> 16 & 255) / 255;
        int g = (argb >> 8 & 255) * (rgb >> 8 & 255) / 255;
        int b = (argb & 255) * (rgb & 255) / 255;
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    // --- Preparacion: una sola vez ---

    private static Map<String, List<Face>> bake(ModelPart pelvis) {
        Map<String, List<Face>> map = new HashMap<>();
        pelvis.visit(new PoseStack(), (at, path, index, cube) -> {
            Reader reader = new Reader(path, map.computeIfAbsent(path, key -> new ArrayList<>()));
            cube.compile(new PoseStack().last(), reader, 0, OverlayTexture.NO_OVERLAY, -1);
        });
        return map;
    }

    /** Recibe los vertices de un cubo sin girar. */
    private static final class Reader implements VertexConsumer {
        private final String path;
        private final List<Face> out;
        private final float[][] quad = new float[4][5];
        private int count;

        Reader(String path, List<Face> out) {
            this.path = path;
            this.out = out;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.quad[this.count][0] = x;
            this.quad[this.count][1] = y;
            this.quad[this.count][2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.quad[this.count][3] = u;
            this.quad[this.count][4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (++this.count == 4) {
                this.count = 0;
                this.out.add(this.face(new Vector3f(x, y, z)));
            }
            return this;
        }

        private Face face(Vector3f normal) {
            // El lado 0-1 puede ir a lo largo de u o de v: se elige siempre el de u
            float[] a = this.quad[0];
            boolean turned = Math.abs(this.quad[1][3] - a[3]) < 1.0E-5F;
            float[] b = this.quad[turned ? 3 : 1];
            float[] d = this.quad[turned ? 1 : 3];
            Vector3f origin = new Vector3f(a[0], a[1], a[2]);
            Vector3f across = new Vector3f(b[0], b[1], b[2]).sub(origin);
            Vector3f down = new Vector3f(d[0], d[1], d[2]).sub(origin);
            int columns = Math.max(1, Math.round(Math.abs(b[3] - a[3]) * WIDTH));
            int rows = Math.max(1, Math.round(Math.abs(d[4] - a[4]) * HEIGHT));
            float[] burnsAt = new float[columns * rows];
            for (int j = 0; j < rows; j++) {
                for (int i = 0; i < columns; i++) {
                    float s = (i + 0.5F) / columns;
                    float t = (j + 0.5F) / rows;
                    burnsAt[j * columns + i] = burnsAt(this.path, (origin.x + across.x * s + down.x * t) * 16.0F,
                            (origin.y + across.y * s + down.y * t) * 16.0F, (origin.z + across.z * s + down.z * t) * 16.0F);
                }
            }
            return new Face(origin, across, down, a[3], a[4], b[3] - a[3], d[4] - a[4], columns, rows, normal, burnsAt);
        }
    }

    /** De 0 a 1 se quema al 75 % de vida; de 1 a 2, al 40 %. En pixeles del hueso. */
    private static float burnsAt(String path, float x, float y, float z) {
        // Positivo: zona rota, y cuanto falta hasta su borde
        float inside = switch (path) {
            case "/body/neck/head" -> Math.min(x, -y - 4.0F);
            case "/body/neck" -> Math.min(x - 1.0F, 3.5F - Math.abs(y + 9.0F));
            case "/body" -> Math.max(Math.min(4.0F - Math.abs(x), Math.min(-z - 0.5F, Math.min(y + 10.0F, 2.5F - y))),
                    Math.min(x - 1.0F, -y - 4.0F));
            case "" -> Math.min(x - 1.5F, -y - 7.0F);
            case "/front_right_leg" -> -z - 2.0F;
            case "/front_right_leg/front_right_fore_leg" -> 14.5F - y;
            default -> -6.0F;
        };
        int seed = path.hashCode();
        inside += (noise(seed, x * 0.45F, y * 0.45F, z * 0.45F) - 0.5F) * 4.0F + (noise(seed + 7, x, y, z) - 0.5F) * 1.6F;
        float patch = noise(seed + 31, x * 0.22F, y * 0.22F, z * 0.22F);
        if (inside > 0.0F) return Mth.clamp(0.9F - 0.6F * Math.min(1.0F, inside / 7.0F) - 0.25F * patch, 0.03F, 0.95F);
        if (inside > -1.6F) return 1.0F + 0.01F + 0.06F * -inside;
        return Mth.clamp(1.12F + patch * 0.85F, 1.12F, 1.97F);
    }

    private static float noise(int seed, float x, float y, float z) {
        int ix = Mth.floor(x);
        int iy = Mth.floor(y);
        int iz = Mth.floor(z);
        float fx = (float) Mth.smoothstep(x - ix);
        float fy = (float) Mth.smoothstep(y - iy);
        float fz = (float) Mth.smoothstep(z - iz);
        return Mth.lerp(fz,
                Mth.lerp(fy, Mth.lerp(fx, hash(seed, ix, iy, iz), hash(seed, ix + 1, iy, iz)),
                        Mth.lerp(fx, hash(seed, ix, iy + 1, iz), hash(seed, ix + 1, iy + 1, iz))),
                Mth.lerp(fy, Mth.lerp(fx, hash(seed, ix, iy, iz + 1), hash(seed, ix + 1, iy, iz + 1)),
                        Mth.lerp(fx, hash(seed, ix, iy + 1, iz + 1), hash(seed, ix + 1, iy + 1, iz + 1))));
    }

    private static float hash(int seed, int x, int y, int z) {
        int h = seed + x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0F;
    }
}
