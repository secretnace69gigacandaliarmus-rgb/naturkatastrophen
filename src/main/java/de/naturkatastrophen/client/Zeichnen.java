package de.naturkatastrophen.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Kleine Geometrie-Helfer fuer die selbstgebauten Modelle (Drehkoerper, Ringe, Kegel, Quader, Billboards). */
public final class Zeichnen {
    public static final float ZWEI_PI = (float) (Math.PI * 2);

    private Zeichnen() {}

    public static void ecke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float x, float y, float z, float u, float v,
                            float r, float g, float b, float a, int licht, float nx, float ny, float nz) {
        vc.vertex(pos, x, y, z).color(r, g, b, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(licht)
                .normal(nrm, nx, ny, nz).next();
    }

    /**
     * Quadrat in der xy-Ebene (nach Drehung mit der Kamera-Rotation ein Billboard). Die Vorderseite zeigt nach -z,
     * also zur Kamera - wichtig fuer Render-Layer mit Rueckseiten-Culling (z. B. das additive Leuchten).
     */
    public static void billboard(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float s, float r, float g, float b, float a, int licht) {
        ecke(vc, pos, nrm, -s, -s, 0, 0, 1, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, -s, s, 0, 0, 0, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, s, s, 0, 1, 0, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, s, -s, 0, 1, 1, r, g, b, a, licht, 0, 0, -1);
    }

    /**
     * Drehkoerper um die y-Achse aus einem Profil (Radius, Hoehe). Die Textur laeuft u rundherum (uWdh mal),
     * v entlang des Profils von v0 bis v1.
     */
    public static void drehkoerper(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float[] rad, float[] hoe, int segmente,
                                   float uWdh, float v0, float v1, float r, float g, float b, float a, int licht) {
        int n = rad.length;
        for (int i = 0; i < n - 1; i++) {
            float va = MathHelper.lerp(i / (float) (n - 1), v0, v1), vb = MathHelper.lerp((i + 1) / (float) (n - 1), v0, v1);
            float dr = rad[i + 1] - rad[i], dy = hoe[i + 1] - hoe[i];
            float l = MathHelper.sqrt(dr * dr + dy * dy) + 1e-4f;
            float nr = dy / l, ny = -dr / l;
            for (int j = 0; j < segmente; j++) {
                float w0 = j * ZWEI_PI / segmente, w1 = (j + 1) * ZWEI_PI / segmente;
                float u0 = j * uWdh / segmente, u1 = (j + 1) * uWdh / segmente;
                float c0 = MathHelper.cos(w0), s0 = MathHelper.sin(w0), c1 = MathHelper.cos(w1), s1 = MathHelper.sin(w1);
                ecke(vc, pos, nrm, rad[i] * c0, hoe[i], rad[i] * s0, u0, va, r, g, b, a, licht, nr * c0, ny, nr * s0);
                ecke(vc, pos, nrm, rad[i + 1] * c0, hoe[i + 1], rad[i + 1] * s0, u0, vb, r, g, b, a, licht, nr * c0, ny, nr * s0);
                ecke(vc, pos, nrm, rad[i + 1] * c1, hoe[i + 1], rad[i + 1] * s1, u1, vb, r, g, b, a, licht, nr * c1, ny, nr * s1);
                ecke(vc, pos, nrm, rad[i] * c1, hoe[i], rad[i] * s1, u1, va, r, g, b, a, licht, nr * c1, ny, nr * s1);
            }
        }
    }

    /** Flacher Ring in der xz-Ebene, u rundherum, v von innen (0) nach aussen (1). */
    public static void ring(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float innen, float aussen, float y, int segmente,
                            float uWdh, float uVersatz, float r, float g, float b, float a, int licht) {
        for (int j = 0; j < segmente; j++) {
            float w0 = j * ZWEI_PI / segmente, w1 = (j + 1) * ZWEI_PI / segmente;
            float u0 = uVersatz + j * uWdh / segmente, u1 = uVersatz + (j + 1) * uWdh / segmente;
            float c0 = MathHelper.cos(w0), s0 = MathHelper.sin(w0), c1 = MathHelper.cos(w1), s1 = MathHelper.sin(w1);
            ecke(vc, pos, nrm, innen * c0, y, innen * s0, u0, 0, r, g, b, a, licht, 0, 1, 0);
            ecke(vc, pos, nrm, aussen * c0, y, aussen * s0, u0, 1, r, g, b, a, licht, 0, 1, 0);
            ecke(vc, pos, nrm, aussen * c1, y, aussen * s1, u1, 1, r, g, b, a, licht, 0, 1, 0);
            ecke(vc, pos, nrm, innen * c1, y, innen * s1, u1, 0, r, g, b, a, licht, 0, 1, 0);
        }
    }

    /** Ring in der xy-Ebene (fuer Billboards), Alpha innen aInnen, aussen aAussen. */
    public static void ringXY(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float innen, float aussen, int segmente,
                              float r, float g, float b, float aInnen, float aAussen, int licht) {
        for (int j = 0; j < segmente; j++) {
            float w0 = j * ZWEI_PI / segmente, w1 = (j + 1) * ZWEI_PI / segmente;
            float c0 = MathHelper.cos(w0), s0 = MathHelper.sin(w0), c1 = MathHelper.cos(w1), s1 = MathHelper.sin(w1);
            // Farbe wird mit dem Alpha vormultipliziert, damit es auch bei additivem Leuchten weich ausblendet
            ecke(vc, pos, nrm, innen * c0, innen * s0, 0, 0.5f, 0.5f, r * aInnen, g * aInnen, b * aInnen, aInnen, licht, 0, 0, -1);
            ecke(vc, pos, nrm, innen * c1, innen * s1, 0, 0.5f, 0.5f, r * aInnen, g * aInnen, b * aInnen, aInnen, licht, 0, 0, -1);
            ecke(vc, pos, nrm, aussen * c1, aussen * s1, 0, 0.5f, 0.5f, r * aAussen, g * aAussen, b * aAussen, aAussen, licht, 0, 0, -1);
            ecke(vc, pos, nrm, aussen * c0, aussen * s0, 0, 0.5f, 0.5f, r * aAussen, g * aAussen, b * aAussen, aAussen, licht, 0, 0, -1);
        }
    }

    /** Kegelstumpf (oder Zylinder) von a nach b, Radius ra bei a, rb bei b. v laeuft entlang der Achse. */
    public static void kegel(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vector3f a, Vector3f b, float ra, float rb,
                             int segmente, float vWdh, float vVersatz, float r, float g, float bl, float aA, float aB, int licht) {
        Vector3f achse = new Vector3f(b).sub(a);
        float laenge = achse.length();
        if (laenge < 1e-4f) return;
        achse.div(laenge);
        Vector3f hilf = Math.abs(achse.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        Vector3f e1 = new Vector3f(achse).cross(hilf).normalize();
        Vector3f e2 = new Vector3f(achse).cross(e1).normalize();
        for (int j = 0; j < segmente; j++) {
            float w0 = j * ZWEI_PI / segmente, w1 = (j + 1) * ZWEI_PI / segmente;
            float c0 = MathHelper.cos(w0), s0 = MathHelper.sin(w0), c1 = MathHelper.cos(w1), s1 = MathHelper.sin(w1);
            float nx0 = e1.x * c0 + e2.x * s0, ny0 = e1.y * c0 + e2.y * s0, nz0 = e1.z * c0 + e2.z * s0;
            float nx1 = e1.x * c1 + e2.x * s1, ny1 = e1.y * c1 + e2.y * s1, nz1 = e1.z * c1 + e2.z * s1;
            float u0 = j / (float) segmente, u1 = (j + 1) / (float) segmente;
            ecke(vc, pos, nrm, a.x + nx0 * ra, a.y + ny0 * ra, a.z + nz0 * ra, u0, vVersatz, r, g, bl, aA, licht, nx0, ny0, nz0);
            ecke(vc, pos, nrm, b.x + nx0 * rb, b.y + ny0 * rb, b.z + nz0 * rb, u0, vVersatz + vWdh, r, g, bl, aB, licht, nx0, ny0, nz0);
            ecke(vc, pos, nrm, b.x + nx1 * rb, b.y + ny1 * rb, b.z + nz1 * rb, u1, vVersatz + vWdh, r, g, bl, aB, licht, nx1, ny1, nz1);
            ecke(vc, pos, nrm, a.x + nx1 * ra, a.y + ny1 * ra, a.z + nz1 * ra, u1, vVersatz, r, g, bl, aA, licht, nx1, ny1, nz1);
        }
    }

    /** Achsparalleler Quader mit derselben Texturflaeche auf allen Seiten. */
    public static void quader(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float x0, float y0, float z0, float x1, float y1,
                              float z1, float u0, float v0, float u1, float v1, float r, float g, float b, float a, int licht) {
        // oben / unten
        ecke(vc, pos, nrm, x0, y1, z0, u0, v0, r, g, b, a, licht, 0, 1, 0);
        ecke(vc, pos, nrm, x0, y1, z1, u0, v1, r, g, b, a, licht, 0, 1, 0);
        ecke(vc, pos, nrm, x1, y1, z1, u1, v1, r, g, b, a, licht, 0, 1, 0);
        ecke(vc, pos, nrm, x1, y1, z0, u1, v0, r, g, b, a, licht, 0, 1, 0);
        ecke(vc, pos, nrm, x0, y0, z0, u0, v0, r, g, b, a, licht, 0, -1, 0);
        ecke(vc, pos, nrm, x1, y0, z0, u1, v0, r, g, b, a, licht, 0, -1, 0);
        ecke(vc, pos, nrm, x1, y0, z1, u1, v1, r, g, b, a, licht, 0, -1, 0);
        ecke(vc, pos, nrm, x0, y0, z1, u0, v1, r, g, b, a, licht, 0, -1, 0);
        // vorne / hinten (z)
        ecke(vc, pos, nrm, x0, y0, z1, u0, v1, r, g, b, a, licht, 0, 0, 1);
        ecke(vc, pos, nrm, x1, y0, z1, u1, v1, r, g, b, a, licht, 0, 0, 1);
        ecke(vc, pos, nrm, x1, y1, z1, u1, v0, r, g, b, a, licht, 0, 0, 1);
        ecke(vc, pos, nrm, x0, y1, z1, u0, v0, r, g, b, a, licht, 0, 0, 1);
        ecke(vc, pos, nrm, x0, y0, z0, u0, v1, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, x0, y1, z0, u0, v0, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, x1, y1, z0, u1, v0, r, g, b, a, licht, 0, 0, -1);
        ecke(vc, pos, nrm, x1, y0, z0, u1, v1, r, g, b, a, licht, 0, 0, -1);
        // links / rechts (x)
        ecke(vc, pos, nrm, x1, y0, z0, u0, v1, r, g, b, a, licht, 1, 0, 0);
        ecke(vc, pos, nrm, x1, y1, z0, u0, v0, r, g, b, a, licht, 1, 0, 0);
        ecke(vc, pos, nrm, x1, y1, z1, u1, v0, r, g, b, a, licht, 1, 0, 0);
        ecke(vc, pos, nrm, x1, y0, z1, u1, v1, r, g, b, a, licht, 1, 0, 0);
        ecke(vc, pos, nrm, x0, y0, z0, u0, v1, r, g, b, a, licht, -1, 0, 0);
        ecke(vc, pos, nrm, x0, y0, z1, u1, v1, r, g, b, a, licht, -1, 0, 0);
        ecke(vc, pos, nrm, x0, y1, z1, u1, v0, r, g, b, a, licht, -1, 0, 0);
        ecke(vc, pos, nrm, x0, y1, z0, u0, v0, r, g, b, a, licht, -1, 0, 0);
    }

    /** Zickzack-Blitzbogen von a nach b als zur Kamera gedrehtes Band (blick = Richtung zur Kamera). */
    public static void blitzbogen(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vector3f a, Vector3f b, Vector3f blick,
                                  float breite, long saat, float r, float g, float bl, float alpha, int licht) {
        java.util.Random rnd = new java.util.Random(saat);
        int teile = 7;
        Vector3f vorher = new Vector3f(a);
        Vector3f dir = new Vector3f(b).sub(a);
        float laenge = dir.length();
        for (int i = 1; i <= teile; i++) {
            float t = i / (float) teile;
            Vector3f p = new Vector3f(a).lerp(b, t);
            if (i < teile) p.add((rnd.nextFloat() - 0.5f) * laenge * 0.25f, (rnd.nextFloat() - 0.5f) * laenge * 0.25f,
                    (rnd.nextFloat() - 0.5f) * laenge * 0.25f);
            Vector3f seg = new Vector3f(p).sub(vorher);
            Vector3f seite = new Vector3f(seg).cross(blick);
            if (seite.lengthSquared() < 1e-8f) seite.set(1, 0, 0);
            seite.normalize().mul(breite * (1 - t * 0.5f));
            ecke(vc, pos, nrm, vorher.x - seite.x, vorher.y - seite.y, vorher.z - seite.z, 0, 0, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, vorher.x + seite.x, vorher.y + seite.y, vorher.z + seite.z, 1, 0, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, p.x + seite.x, p.y + seite.y, p.z + seite.z, 1, 1, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, p.x - seite.x, p.y - seite.y, p.z - seite.z, 0, 1, r, g, bl, alpha, licht, 0, 1, 0);
            // Rueckseite (bei Layern mit Culling sonst unsichtbar)
            ecke(vc, pos, nrm, vorher.x - seite.x, vorher.y - seite.y, vorher.z - seite.z, 0, 0, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, p.x - seite.x, p.y - seite.y, p.z - seite.z, 0, 1, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, p.x + seite.x, p.y + seite.y, p.z + seite.z, 1, 1, r, g, bl, alpha, licht, 0, 1, 0);
            ecke(vc, pos, nrm, vorher.x + seite.x, vorher.y + seite.y, vorher.z + seite.z, 1, 0, r, g, bl, alpha, licht, 0, 1, 0);
            vorher = p;
        }
    }
}
