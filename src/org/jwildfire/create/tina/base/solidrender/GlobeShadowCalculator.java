/*
  JWildfire - an image and animation processor written in Java 
  Copyright (C) 1995-2016 Andreas Maschke

  Light globe shadows: Brad Stefanov (snicker02), 2026, with Campfire (snicker02.github.io).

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
package org.jwildfire.create.tina.base.solidrender;

import java.io.Serializable;
import java.util.List;

import org.jwildfire.base.Tools;
import org.jwildfire.base.mathlib.GfxMathLib;
import org.jwildfire.base.mathlib.MathLib;
import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.raster.NormalsCalculator;
import org.jwildfire.create.tina.base.raster.RasterPoint;
import org.jwildfire.create.tina.render.PlotSample;
import org.jwildfire.create.tina.render.filter.FilterKernel;
import org.jwildfire.create.tina.render.filter.GaussianFilterKernel;

/**
 * The shadows of the light globes (LightGlobe) that cast them: a cube shadow map per globe, six faces of S x S
 * around it, each cell holding the distance of the nearest point in its direction. The faces lie side by side in
 * one row (face f's cell (px, py) at py * 6S + f * S + px), as in Campfire (engine/solid.js cubeCell), whose GPU
 * renderer fills the same layout. Every point the render plots goes in (also those outside the view), one face per
 * point, so a globe costs about what one more shadow-casting distant light does.
 *
 * A surface point is in shadow when a nearer point lies in its direction. The test allows for the cell size,
 * which grows with the distance (2d / S) and with how far the surface is turned from the globe (1 / cos), and
 * takes the nearest point of the cell and its neighbours on the same face, so occluders whose points are still
 * thin don't let light through. Fast and smooth shadows as for the distant lights (ShadowCalculator).
 */
@SuppressWarnings("serial")
public class GlobeShadowCalculator implements Serializable {
  /** the faces of a cube map lie in one row: at most 682 wide each (a 4096 texture in Campfire's GPU renderer) */
  public static final int CUBE_MAX = 682;

  private final int rasterWidth, rasterHeight;
  private final float originXBuf[][], originYBuf[][], originZBuf[][];
  private final float nxBuf[][], nyBuf[][], nzBuf[][];
  private final int globeCount;
  private final double gx[], gy[], gz[], shadowIntensity[];
  private final float cubeBuf[][];          // per globe that casts shadows, else null
  private final int size;
  private final double bias;
  private float accBuf[][][];               // per globe: 1 lit, 0 in shadow, ZMIN without a point
  private boolean shadowSoften;
  private final int shadowSmoothRadius;
  private final double shadowSmoothKernel[][];

  public GlobeShadowCalculator(int rasterWidth, int rasterHeight, float[][] originXBuf, float[][] originYBuf, float[][] originZBuf,
      float[][] nxBuf, float[][] nyBuf, float[][] nzBuf, double imgSize, Flame flame) {
    this.rasterWidth = rasterWidth;
    this.rasterHeight = rasterHeight;
    this.originXBuf = originXBuf;
    this.originYBuf = originYBuf;
    this.originZBuf = originZBuf;
    this.nxBuf = nxBuf;
    this.nyBuf = nyBuf;
    this.nzBuf = nzBuf;
    SolidRenderSettings s = flame.getSolidRenderSettings();
    List<LightGlobe> globes = s.getGlobes();
    globeCount = globes.size();
    gx = new double[globeCount];
    gy = new double[globeCount];
    gz = new double[globeCount];
    shadowIntensity = new double[globeCount];
    cubeBuf = new float[globeCount][];
    size = cubeSize(flame);
    bias = s.getShadowmapBias();
    for (int i = 0; i < globeCount; i++) {
      LightGlobe g = globes.get(i);
      gx[i] = g.getX();
      gy[i] = g.getY();
      gz[i] = g.getZ();
      shadowIntensity[i] = 1.0 - GfxMathLib.clamp(g.getShadowIntensity(), 0.0, 1.0);
      if (g.isCastShadows()) {
        cubeBuf[i] = new float[6 * size * size];
        java.util.Arrays.fill(cubeBuf[i], NormalsCalculator.ZBUF_ZMIN);
      }
    }
    // the smoothing of ShadowCalculator
    shadowSoften = ShadowType.SMOOTH.equals(s.getShadowType());
    double rawSmoothRadius = s.getShadowSmoothRadius();
    if (rawSmoothRadius < MathLib.EPSILON) {
      rawSmoothRadius = 0.0;
    }
    int r = Tools.FTOI(rawSmoothRadius * 6.0 * imgSize / 1000.0);
    shadowSmoothRadius = r < 128 ? r : 128;
    if (shadowSmoothRadius < 1.0) {
      shadowSoften = false;
      shadowSmoothKernel = null;
    }
    else {
      shadowSmoothKernel = smoothKernel(shadowSmoothRadius);
    }
  }

  /** half the distant lights' shadow map size (each face covers a quarter of what one of their maps does), 64 .. 682 */
  public static int cubeSize(Flame flame) {
    int sz = Tools.FTOI(flame.getSolidRenderSettings().getShadowmapSize() * flame.getPixelsPerUnitScale() / 2.0);
    if (sz < 64) {
      sz = 64;
    }
    return Math.min(CUBE_MAX, sz);
  }

  public int getGlobeCount() {
    return globeCount;
  }

  /** the cell of a cube map of face size s for the direction (dx, dy, dz) from its globe, or -1 at the globe itself */
  public static int cubeCell(double dx, double dy, double dz, int s) {
    double ax = dx < 0 ? -dx : dx, ay = dy < 0 ? -dy : dy, az = dz < 0 ? -dz : dz;
    int face;
    double m, u, v;
    if (ax >= ay && ax >= az) {
      face = dx > 0 ? 0 : 1; m = ax; u = dy; v = dz;
    }
    else if (ay >= az) {
      face = dy > 0 ? 2 : 3; m = ay; u = dx; v = dz;
    }
    else {
      face = dz > 0 ? 4 : 5; m = az; u = dx; v = dy;
    }
    if (!(m > 1e-12)) {
      return -1;
    }
    int px = (int) Math.floor((u / m * 0.5 + 0.5) * s), py = (int) Math.floor((v / m * 0.5 + 0.5) * s);
    if (px > s - 1) px = s - 1;
    if (py > s - 1) py = s - 1;
    return py * 6 * s + face * s + px;
  }

  /** the points of one plot buffer (x, y, z in the flame's own coordinates): the nearest per cube cell */
  public void addSamples(PlotSample[] pBuffer, int pCount) {
    for (int i = 0; i < globeCount; i++) {
      float[] cube = cubeBuf[i];
      if (cube == null) {
        continue;
      }
      for (int k = 0; k < pCount; k++) {
        PlotSample sample = pBuffer[k];
        double dx = sample.x - gx[i], dy = sample.y - gy[i], dz = sample.z - gz[i];
        int c = cubeCell(dx, dy, dz, size);
        if (c < 0) {
          continue;
        }
        float z = (float) -Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (z > cube[c]) {
          cube[c] = z;
        }
      }
    }
  }

  /** 1 where the raster cell (pX, pY) is lit by globe i, 0 in its shadow, ZMIN where it has no point */
  private float litAt(int i, int pX, int pY) {
    float originX = originXBuf[pX][pY], originY = originYBuf[pX][pY], originZ = originZBuf[pX][pY];
    if (originX == NormalsCalculator.ZBUF_ZMIN || originY == NormalsCalculator.ZBUF_ZMIN || originZ == NormalsCalculator.ZBUF_ZMIN) {
      return NormalsCalculator.ZBUF_ZMIN;
    }
    float[] cube = cubeBuf[i];
    double dx = originX - gx[i], dy = originY - gy[i], dz = originZ - gz[i];
    int k = cubeCell(dx, dy, dz, size);
    if (k < 0) {
      return NormalsCalculator.ZBUF_ZMIN;
    }
    // the nearest point in the cell and its neighbours on the same face
    int row = 6 * size, py = k / row, fx = k - py * row, face = fx / size, px = fx - face * size;
    float near = NormalsCalculator.ZBUF_ZMIN;
    for (int yy = py > 0 ? py - 1 : py; yy <= py + 1 && yy < size; yy++) {
      for (int xx = px > 0 ? px - 1 : px; xx <= px + 1 && xx < size; xx++) {
        float z = cube[yy * row + face * size + xx];
        if (z > near) {
          near = z;
        }
      }
    }
    if (near == NormalsCalculator.ZBUF_ZMIN) {
      return 1.0f;
    }
    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
    double slope = 1.0;
    float nx = nxBuf[pX][pY];
    if (nx != NormalsCalculator.ZBUF_ZMIN) {
      double cosa = Math.abs(dx * nx + dy * nyBuf[pX][pY] + dz * nzBuf[pX][pY]) / d;
      slope = 1.0 / Math.max(cosa, 0.1);
    }
    return d > -near + bias + 2.5 * 2.0 / size * d * slope ? 0.0f : 1.0f;
  }

  /** after the render (the normals known): the lit / shadowed cells, as ShadowCalculator.accelerateShadows */
  public void accelerateShadows() {
    accBuf = new float[globeCount][][];
    for (int i = 0; i < globeCount; i++) {
      if (cubeBuf[i] == null) {
        continue;
      }
      accBuf[i] = new float[rasterWidth][rasterHeight];
      for (int pX = 0; pX < rasterWidth; pX++) {
        for (int pY = 0; pY < rasterHeight; pY++) {
          accBuf[i][pX][pY] = litAt(i, pX, pY);
        }
      }
    }
  }

  /** the globes' visibility at a raster cell (1 = fully lit), into pDest.globeVisibility */
  public void calcShadows(int pX, int pY, RasterPoint pDest) {
    if (pDest.globeVisibility == null || pDest.globeVisibility.length != globeCount) {
      pDest.globeVisibility = new double[globeCount];
    }
    for (int i = 0; i < globeCount; i++) {
      double v = 1.0;
      if (cubeBuf[i] != null) {
        if (shadowSoften) {
          // ShadowCalculator.calcSmoothShadowIntensity over the lit / shadowed cells
          double vis = 1.0, total = 0.0;
          int dl = shadowSmoothRadius / 8 + 1;
          for (int k = -shadowSmoothRadius; k <= shadowSmoothRadius; k += dl) {
            int dstX = pX + k;
            if (dstX < 0 || dstX >= rasterWidth) continue;
            for (int l = -shadowSmoothRadius; l <= shadowSmoothRadius; l += dl) {
              int dstY = pY + l;
              if (dstY < 0 || dstY >= rasterHeight) continue;
              float a = accBuf != null && accBuf[i] != null ? accBuf[i][dstX][dstY] : litAt(i, dstX, dstY);
              if (a > NormalsCalculator.ZBUF_ZMIN) {
                double w = shadowSmoothKernel[k + shadowSmoothRadius][l + shadowSmoothRadius];
                total += w;
                vis += a * w;
              }
            }
          }
          if (total > MathLib.EPSILON) {
            vis /= total;
          }
          v = vis;
        }
        else {
          float a = accBuf != null && accBuf[i] != null ? accBuf[i][pX][pY] : litAt(i, pX, pY);
          if (a > NormalsCalculator.ZBUF_ZMIN) {
            v = a;
          }
        }
        v = GfxMathLib.clamp(v + shadowIntensity[i]);
      }
      pDest.globeVisibility[i] = v;
    }
    pDest.hasGlobeShadows = true;
  }

  private static double[][] smoothKernel(int radius) {
    FilterKernel kernel = new GaussianFilterKernel();
    double inv = 1.0 / radius * 1.0 * kernel.getSpatialSupport();
    int sz = 2 * radius + 1;
    double res[][] = new double[sz][sz];
    for (int k = -radius; k <= radius; k++) {
      double kk = MathLib.sqr(k * inv);
      for (int l = -radius; l <= radius; l++) {
        res[radius + k][radius + l] = kernel.getFilterCoeff(MathLib.sqrt(kk + MathLib.sqr(l * inv)));
      }
    }
    return res;
  }
}
