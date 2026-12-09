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

import java.util.Arrays;

import org.jwildfire.create.tina.base.raster.AbstractRaster;
import org.jwildfire.create.tina.base.raster.RasterPoint;

/**
 * The flame's density as a height map, one value per output pixel, shared by relief and contour rendering.
 * Height = log(1 + count / mean count) over all oversampled raster cells of the pixel, divided by its 99.5th
 * percentile (so 0..1), then smoothed with three box blurs (about a Gaussian of radius pSoftness pixels).
 */
public class DensityHeightMap {
  public final int width, height;
  /** heights 0..1, row-major */
  public final double[] h;
  /** pixels the flame reached */
  public final boolean[] covered;

  public DensityHeightMap(int pWidth, int pHeight, double[] pH, boolean[] pCovered) {
    width = pWidth;
    height = pHeight;
    h = pH;
    covered = pCovered;
  }

  /** null if the raster is empty or the size too small */
  public static DensityHeightMap compute(AbstractRaster pRaster, int pBorderWidth, int pOversample, int pWidth, int pHeight, double pSoftness) {
    int bw = pWidth, bh = pHeight;
    if (pRaster == null || bw < 3 || bh < 3) {
      return null;
    }
    int os = pOversample < 1 ? 1 : pOversample;
    double[] cnt = new double[bw * bh];
    RasterPoint rp = new RasterPoint(0);
    double sum = 0.0;
    int nonZero = 0;
    for (int y = 0; y < bh; y++) {
      for (int x = 0; x < bw; x++) {
        long c = 0;
        for (int py = 0; py < os; py++) {
          for (int px = 0; px < os; px++) {
            pRaster.readRasterPointSafe(x * os + px + pBorderWidth, y * os + py + pBorderWidth, rp);
            c += rp.count;
          }
        }
        cnt[y * bw + x] = c;
        if (c > 0) {
          sum += c;
          nonZero++;
        }
      }
    }
    if (nonZero == 0) {
      return null;
    }
    double mean = sum / nonZero;
    double[] height = new double[bw * bh];
    boolean[] covered = new boolean[bw * bh];
    double[] nz = new double[nonZero];
    int k = 0;
    for (int i = 0; i < height.length; i++) {
      if (cnt[i] > 0) {
        height[i] = Math.log1p(cnt[i] / mean);
        covered[i] = true;
        nz[k++] = height[i];
      }
    }
    Arrays.sort(nz);
    double top = nz[Math.min(nz.length - 1, (int) (0.995 * (nz.length - 1)))];
    if (!(top > 0.0)) {
      top = 1.0;
    }
    for (int i = 0; i < height.length; i++) {
      height[i] = Math.min(1.0, height[i] / top);
    }
    if (pSoftness > 0.05) {
      int r = (int) Math.max(1, Math.round(pSoftness * 0.6));
      for (int pass = 0; pass < 3; pass++) {
        height = boxBlur(height, bw, bh, r);
      }
    }
    return new DensityHeightMap(bw, bh, height, covered);
  }

  /** separable box blur with radius r, edges clamped */
  static double[] boxBlur(double[] src, int w, int h, int r) {
    double[] tmp = new double[src.length], dst = new double[src.length];
    double norm = 1.0 / (2 * r + 1);
    for (int y = 0; y < h; y++) {
      double acc = 0.0;
      for (int i = -r; i <= r; i++) {
        acc += src[y * w + Math.min(w - 1, Math.max(0, i))];
      }
      for (int x = 0; x < w; x++) {
        tmp[y * w + x] = acc * norm;
        acc += src[y * w + Math.min(w - 1, x + r + 1)] - src[y * w + Math.max(0, x - r)];
      }
    }
    for (int x = 0; x < w; x++) {
      double acc = 0.0;
      for (int i = -r; i <= r; i++) {
        acc += tmp[Math.min(h - 1, Math.max(0, i)) * w + x];
      }
      for (int y = 0; y < h; y++) {
        dst[y * w + x] = acc * norm;
        acc += tmp[Math.min(h - 1, y + r + 1) * w + x] - tmp[Math.max(0, y - r) * w + x];
      }
    }
    return dst;
  }
}
