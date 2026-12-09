/*
  JWildfire - an image and animation processor written in Java
  Copyright (C) 1995-2026 Andreas Maschke

  This is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser
  General Public License as published by the Free Software Foundation; either version 2.1 of the
  License, or (at your option) any later version.

  This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
  even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License along with this software;
  if not, write to the Free Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
  02110-1301 USA, or see the FSF site: http://www.fsf.org.
*/
package org.jwildfire.create.tina.render;

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.raster.AbstractRaster;
import org.jwildfire.image.SimpleImage;

/**
 * Relief rendering: the flame's density is used as a height map and lit from a direction, after the normal
 * image has been made. Flat parts keep their colour; slopes facing the light get brighter, slopes facing away
 * darker, and a highlight appears where the surface mirrors the light towards the viewer. Pixels the flame did
 * not reach (background) are left alone.
 *
 * Height: log(1 + count / mean count) of each output pixel (all its oversampled raster cells), divided by its
 * 99.5th percentile, smoothed by a blur of Softness pixels. Normal: (-Depth dh/dx, -Depth dh/dy, 1).
 */
public class ReliefShader {

  public static boolean isActive(Flame pFlame) {
    return pFlame != null && pFlame.isReliefEnabled() && !pFlame.getSolidRenderSettings().isSolidRenderingEnabled();
  }

  /**
   * Shades pImage in place. pRenderScale > 1: the image is pRenderScale times larger than the raster's image
   * (fast preview), the height map is scaled up to it.
   */
  public static void apply(Flame pFlame, AbstractRaster pRaster, int pRasterWidth, int pRasterHeight, int pBorderWidth, int pOversample,
      SimpleImage pImage, int pRenderScale) {
    if (pImage == null) {
      return;
    }
    apply(pFlame, pRaster, pRasterWidth, pRasterHeight, pBorderWidth, pOversample, pImage, pRenderScale, pImage.getImageWidth(), pImage.getImageHeight());
  }

  /** as above, shading only the top left pWidth x pHeight pixels of pImage */
  public static void apply(Flame pFlame, AbstractRaster pRaster, int pRasterWidth, int pRasterHeight, int pBorderWidth, int pOversample,
      SimpleImage pImage, int pRenderScale, int pWidth, int pHeight) {
    if (!isActive(pFlame) || pRaster == null || pImage == null) {
      return;
    }
    int scale = pRenderScale < 1 ? 1 : pRenderScale;
    int w = Math.min(pWidth, pImage.getImageWidth()), h = Math.min(pHeight, pImage.getImageHeight());
    int bw = w / scale, bh = h / scale;
    if (bw < 3 || bh < 3) {
      return;
    }
    DensityHeightMap map = DensityHeightMap.compute(pRaster, pBorderWidth, pOversample, bw, bh, pFlame.getReliefSoftness());
    if (map == null) {
      return;
    }
    double[] height = map.h;
    boolean[] covered = map.covered;

    // light
    double depth = pFlame.getReliefDepth();
    double az = Math.toRadians(pFlame.getReliefAzimuth()), el = Math.toRadians(clamp(pFlame.getReliefElevation(), 1.0, 90.0));
    double lx = Math.cos(el) * Math.cos(az), ly = -Math.cos(el) * Math.sin(az), lz = Math.sin(el);
    double hx = lx, hy = ly, hz = lz + 1.0;
    double hl = Math.sqrt(hx * hx + hy * hy + hz * hz);
    hx /= hl;
    hy /= hl;
    hz /= hl;
    double ambient = clamp(pFlame.getReliefAmbient(), 0.0, 1.0);
    double specular = Math.max(0.0, pFlame.getReliefSpecular());
    double shininess = clamp(pFlame.getReliefShininess(), 1.0, 1000.0);
    double tint = clamp(pFlame.getReliefTint(), 0.0, 1.0);
    double flatSpec = Math.pow(hz, shininess);
    double flatDiffuse = lz;

    for (int y = 0; y < h; y++) {
      int by = Math.min(bh - 1, y / scale);
      int ym = Math.max(0, by - 1), yp = Math.min(bh - 1, by + 1);
      for (int x = 0; x < w; x++) {
        int bx = Math.min(bw - 1, x / scale);
        if (!covered[by * bw + bx]) {
          continue;
        }
        int xm = Math.max(0, bx - 1), xp = Math.min(bw - 1, bx + 1);
        double dhx = (height[by * bw + xp] - height[by * bw + xm]) / Math.max(1, xp - xm);
        double dhy = (height[yp * bw + bx] - height[ym * bw + bx]) / Math.max(1, yp - ym);
        double nx = -depth * dhx, ny = -depth * dhy, nzz = 1.0;
        double nl = Math.sqrt(nx * nx + ny * ny + nzz * nzz);
        nx /= nl;
        ny /= nl;
        nzz /= nl;
        double diffuse = Math.max(0.0, nx * lx + ny * ly + nzz * lz);
        double shade = ambient + (1.0 - ambient) * diffuse / flatDiffuse;
        double spec = specular * Math.max(0.0, Math.pow(Math.max(0.0, nx * hx + ny * hy + nzz * hz), shininess) - flatSpec);

        int argb = pImage.getARGBValue(x, y);
        int a = (argb >>> 24) & 0xff;
        double r = ((argb >> 16) & 0xff) / 255.0, g = ((argb >> 8) & 0xff) / 255.0, b = (argb & 0xff) / 255.0;
        if (tint > 0.0) {
          double lum = 0.299 * r + 0.587 * g + 0.114 * b;
          r += tint * (lum - r);
          g += tint * (lum - g);
          b += tint * (lum - b);
        }
        r = r * shade + spec;
        g = g * shade + spec;
        b = b * shade + spec;
        pImage.setARGB(x, y, a, toByte(r), toByte(g), toByte(b));
      }
    }
  }

  private static int toByte(double v) {
    int i = (int) (v * 255.0 + 0.5);
    return i < 0 ? 0 : (i > 255 ? 255 : i);
  }

  private static double clamp(double v, double lo, double hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }
}
