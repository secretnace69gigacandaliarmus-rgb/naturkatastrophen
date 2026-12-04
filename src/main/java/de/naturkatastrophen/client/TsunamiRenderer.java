package de.naturkatastrophen.client;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.TsunamiEntity;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zeichnet die Tsunami-Welle als glatte Wasseroberflaeche: auf See eine flache Duenung, vor der Kueste eine
 * steile, brechende Wand mit ueberhaengender Lippe, an Land eine schaeumende Walze. Darueber eine Schaumschicht.
 */
public class TsunamiRenderer extends EntityRenderer<TsunamiEntity> {
    private static final Identifier WASSER = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/tsunami_wasser.png");
    private static final Identifier SCHAUM = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/tsunami_schaum.png");

    // Profile (x in Wellenhoehen vor/hinter dem Kamm, y Anteil der Hoehe), gleiche Punktzahl zum Mischen
    private static final float[][] DUENUNG = {
            {-1.6f, 0.30f}, {-1.2f, 0.42f}, {-0.9f, 0.58f}, {-0.65f, 0.74f}, {-0.45f, 0.86f}, {-0.25f, 0.95f}, {-0.08f, 1.0f},
            {0.08f, 0.99f}, {0.25f, 0.92f}, {0.42f, 0.80f}, {0.58f, 0.66f}, {0.72f, 0.52f}, {0.85f, 0.40f}, {0.97f, 0.28f},
            {1.08f, 0.18f}, {1.18f, 0.09f}, {1.28f, 0.0f}};
    private static final float[][] BRECHER = {
            {-1.6f, 0.30f}, {-1.2f, 0.45f}, {-0.9f, 0.62f}, {-0.65f, 0.78f}, {-0.45f, 0.90f}, {-0.25f, 0.97f}, {-0.08f, 1.0f},
            {0.10f, 0.99f}, {0.30f, 0.94f}, {0.47f, 0.83f}, {0.56f, 0.68f}, {0.50f, 0.55f}, {0.32f, 0.47f}, {0.12f, 0.36f},
            {0.06f, 0.22f}, {0.12f, 0.09f}, {0.22f, 0.0f}};
    private static final float[][] WALZE = {
            {-1.6f, 0.30f}, {-1.2f, 0.45f}, {-0.9f, 0.62f}, {-0.65f, 0.78f}, {-0.45f, 0.90f}, {-0.25f, 0.97f}, {-0.08f, 1.0f},
            {0.08f, 1.0f}, {0.16f, 0.96f}, {0.22f, 0.88f}, {0.26f, 0.76f}, {0.28f, 0.62f}, {0.30f, 0.50f}, {0.31f, 0.38f},
            {0.33f, 0.24f}, {0.35f, 0.11f}, {0.38f, 0.0f}};
    private static final int M = DUENUNG.length;
    /** Schaumanteil je Profilpunkt fuer Brecher und Walze. */
    private static final float[] SCHAUM_BRECHER = {0.15f, 0.12f, 0.12f, 0.15f, 0.3f, 0.55f, 0.9f, 0.95f, 0.95f, 0.9f, 0.85f, 0.5f,
            0.25f, 0.2f, 0.35f, 0.7f, 0.9f};

    public TsunamiRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.shadowRadius = 0;
    }

    @Override
    public boolean shouldRender(TsunamiEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(TsunamiEntity entity) {
        return WASSER;
    }

    private static float glatt(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Oberflaeche (Boden oder Wasser) an einer Stelle, Laub und Staemme werden uebersprungen. */
    private static int boden(World w, int x, int z) {
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        BlockPos.Mutable p = new BlockPos.Mutable(x, y - 1, z);
        for (int i = 0; i < 24 && y > w.getBottomY(); i++) {
            BlockState s = w.getBlockState(p);
            if (!(s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.LOGS) || s.isAir())) break;
            y--;
            p.setY(y - 1);
        }
        return y;
    }

    @Override
    public void render(TsunamiEntity e, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vcp, int light) {
        World w = e.getWorld();
        int saat = e.getSaat(), pegel = e.getPegel(), r = e.getRichtung();
        float maxH = e.getHoehe();
        double front = e.getFront() + TsunamiEntity.TEMPO * tickDelta;
        int dx = TsunamiEntity.dirX(r), dz = TsunamiEntity.dirZ(r), qx = -dz, qz = dx;
        double ex = MathHelper.lerp(tickDelta, e.prevX, e.getX());
        double ey = MathHelper.lerp(tickDelta, e.prevY, e.getY());
        double ez = MathHelper.lerp(tickDelta, e.prevZ, e.getZ());
        float zeit = e.age + tickDelta;

        int hb = TsunamiEntity.HALBE_BREITE;
        int spalten = hb + 1;
        float[][] px = new float[spalten][M], py = new float[spalten][M], pz = new float[spalten][M];
        float[][] alpha = new float[spalten][M], schaum = new float[spalten][M], hell = new float[spalten][M];
        float[] along = new float[M];

        for (int c = 0; c < spalten; c++) {
            int q = -hb + c * 2;
            double lokal = front + TsunamiEntity.versatz(q, saat);
            double h = maxH * TsunamiEntity.hoehenFaktor(q, saat) * TsunamiEntity.entwicklung(lokal);
            float ende = 1f - glatt(TsunamiEntity.ENDE - 6, TsunamiEntity.ENDE + 10, (float) lokal);
            float anfang = glatt(TsunamiEntity.START, TsunamiEntity.START + 25, (float) lokal);
            float walze = glatt(-2f, 14f, (float) lokal);
            float brecher = glatt(-48f, -14f, (float) lokal) * (1 - walze);
            float duenung = Math.max(0, 1 - walze - brecher);
            float skala = (float) Math.max(6, h * 0.9);
            for (int j = 0; j < M; j++) {
                float xs = duenung * DUENUNG[j][0] + brecher * BRECHER[j][0] + walze * WALZE[j][0];
                float ys = duenung * DUENUNG[j][1] + brecher * BRECHER[j][1] + walze * WALZE[j][1];
                double a = lokal + xs * skala;
                along[j] = (float) a;
                double wx = ex - 0.5 + 0.5 + dx * a + qx * q;
                double wz = ez - 0.5 + 0.5 + dz * a + qz * q;
                double welle = pegel + h * ys;
                int b = boden(w, MathHelper.floor(wx), MathHelper.floor(wz));
                double y = Math.max(welle, b + 0.05);
                px[c][j] = (float) (wx - ex);
                py[c][j] = (float) (y - ey);
                pz[c][j] = (float) (wz - ez);
                float sichtbar = (float) MathHelper.clamp((welle - b) / 1.4, 0, 1) * glatt(0.0f, 0.1f, ys) * ende * anfang;
                alpha[c][j] = sichtbar;
                float sb = j >= 7 ? SCHAUM_BRECHER[j] : SCHAUM_BRECHER[j] * (0.5f + 0.5f * brecher);
                schaum[c][j] = MathHelper.clamp(duenung * (j >= 5 && j <= 8 ? 0.2f : 0.05f) + brecher * sb
                        + walze * (j >= 6 ? 0.95f : 0.35f), 0f, 1f) * sichtbar;
                // Licht scheint durch die duenne, steile Wellenfront (tuerkis), unten und hinten tief dunkel
                hell[c][j] = (j >= 9 && j <= 14 ? brecher * 0.8f : 0f) + ys * 0.25f;
            }
        }

        MatrixStack.Entry eintrag = matrices.peek();
        Matrix4f pos = eintrag.getPositionMatrix();
        Matrix3f nrm = eintrag.getNormalMatrix();
        int licht = LightmapTextureManager.pack(0, 15);

        VertexConsumer wasser = vcp.getBuffer(RenderLayer.getEntityTranslucent(WASSER));
        for (int c = 0; c < spalten - 1; c++) {
            for (int j = 0; j < M - 1; j++) {
                float[] n = normale(px, py, pz, c, j);
                ecke(wasser, pos, nrm, px, py, pz, c, j, n, alpha, hell, zeit, along, false, schaum, licht);
                ecke(wasser, pos, nrm, px, py, pz, c + 1, j, n, alpha, hell, zeit, along, false, schaum, licht);
                ecke(wasser, pos, nrm, px, py, pz, c + 1, j + 1, n, alpha, hell, zeit, along, false, schaum, licht);
                ecke(wasser, pos, nrm, px, py, pz, c, j + 1, n, alpha, hell, zeit, along, false, schaum, licht);
            }
        }
        VertexConsumer weiss = vcp.getBuffer(RenderLayer.getEntityTranslucent(SCHAUM));
        for (int c = 0; c < spalten - 1; c++) {
            for (int j = 0; j < M - 1; j++) {
                float[] n = normale(px, py, pz, c, j);
                ecke(weiss, pos, nrm, px, py, pz, c, j, n, alpha, hell, zeit, along, true, schaum, licht);
                ecke(weiss, pos, nrm, px, py, pz, c + 1, j, n, alpha, hell, zeit, along, true, schaum, licht);
                ecke(weiss, pos, nrm, px, py, pz, c + 1, j + 1, n, alpha, hell, zeit, along, true, schaum, licht);
                ecke(weiss, pos, nrm, px, py, pz, c, j + 1, n, alpha, hell, zeit, along, true, schaum, licht);
            }
        }
        super.render(e, yaw, tickDelta, matrices, vcp, light);
    }

    private static float[] normale(float[][] px, float[][] py, float[][] pz, int c, int j) {
        float ax = px[c + 1][j] - px[c][j], ay = py[c + 1][j] - py[c][j], az = pz[c + 1][j] - pz[c][j];
        float bx = px[c][j + 1] - px[c][j], by = py[c][j + 1] - py[c][j], bz = pz[c][j + 1] - pz[c][j];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float l = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-4f) return new float[]{0, 1, 0};
        if (ny < 0) l = -l; // nach oben ausrichten (gleichmaessiges Licht)
        return new float[]{nx / l, ny / l, nz / l};
    }

    private static void ecke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float[][] px, float[][] py, float[][] pz,
                             int c, int j, float[] n, float[][] alpha, float[][] hell, float zeit, float[] along,
                             boolean schaumLage, float[][] schaum, int licht) {
        float x = px[c][j], y = py[c][j], z = pz[c][j];
        float u = c * 0.11f + (schaumLage ? 0.37f : 0f);
        float v = j / (float) (M - 1) * (schaumLage ? 1.4f : 2.2f) - zeit * (schaumLage ? 0.012f : 0.02f);
        float r, g, b, a;
        if (schaumLage) {
            float s = schaum[c][j];
            r = 0.94f;
            g = 0.97f;
            b = 1f;
            a = s;
            y += 0.06f;
        } else {
            float h = hell[c][j];
            r = 0.03f + 0.18f * h;
            g = 0.20f + 0.42f * h;
            b = 0.26f + 0.38f * h;
            a = alpha[c][j] * (0.98f - 0.1f * Math.min(1f, h));
        }
        vc.vertex(pos, x, y, z).color(r, g, b, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(licht)
                .normal(nrm, n[0], n[1], n[2]).next();
    }
}
