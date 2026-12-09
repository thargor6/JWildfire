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

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.jwildfire.create.tina.base.Flame;
import org.jwildfire.create.tina.base.PostSymmetryType;

/**
 * Quasiperiodic post symmetry: the view is covered by a rhomb tiling with 5-, 8-, 10- or 12-fold symmetry
 * and every tile gets one copy of the flame, centred on the tile and turned with it.
 *
 * The tilings come from de Bruijn's multigrid method: N families of parallel lines e_j . z = k + g_j
 * (unit normals e_j, integers k, offsets g_j). Every crossing of two lines, of families r and s, becomes a
 * rhomb with edges e_r and e_s at the vertex sum_j K_j e_j, where K_j = ceil(e_j . z - g_j) counts the
 * lines of family j below the crossing (K_r, K_s are the two crossing lines). For a regular multigrid (no
 * three lines through one point) the rhombs cover the plane exactly once.
 * <ul>
 * <li>5-fold: N = 5, normals 72 degrees apart, all g_j = 1/5 (sum 1): the Penrose rhomb tiling (thick
 * 72 and thin 36 degree rhombs) with exact 5-fold symmetry about the centre</li>
 * <li>10-fold: N = 5, normals 36 degrees apart, all g_j = 1/2: the same two rhombs, a generalised Penrose
 * tiling with exact 10-fold symmetry about the centre</li>
 * <li>8-fold: N = 4, normals 45 degrees apart, all g_j = 1/2: the Ammann-Beenker tiling (squares and 45
 * degree rhombs)</li>
 * <li>12-fold: N = 6, normals 30 degrees apart, all g_j = 1/2: squares, 30 and 60 degree rhombs</li>
 * </ul>
 * The offsets get a tiny generic shift (below 1e-6) so the multigrid is always regular; it only decides how
 * the tiles at an exactly symmetric centre are resolved.
 *
 * Phason (amount A, direction phi): g_j += A cos(2 theta_j - phi). This moves the cut window of the
 * underlying cut-and-project construction: the tiling stays the same kind (sum g_j is unchanged, so QUASI_5
 * stays a true Penrose tiling) but is a different member of its family, without the symmetry about the centre.
 * Animating it flips tiles locally ("phason flips"). A is periodic with period 1.
 *
 * Distance = tile edge length, Rotation and Centre place the tiling. A copy maps the flame point p (relative
 * to the centre, in edge units) to tile centre + R(tile angle) p, the tile angle being the direction of
 * e_r + e_s. With Cut, a copy is plotted only if it falls inside its own tile (shrunk by Gap / 2 along every
 * edge), so the copies fill the tiles edge to edge.
 */
public class QuasiSymmetry implements RandomCopySymmetry {
  private static final int MAX_TILES = 1000000;

  private final int nFam;
  private final double[] ex, ey, g;
  /** per family pair: orientation and the inverse of the edge basis (e_r, e_s), sine of the rhomb angle */
  private final double[] pairCos, pairSin, pairI00, pairI01, pairI10, pairI11, pairSinAngle;
  private final int[] pairR, pairS;
  /** tiles: centres (edge units, local frame) and family pair */
  private final double[] tileX, tileY;
  private final byte[] tilePair;
  private final int tileCount;
  private final double a, cx, cy, cosr, sinr;
  private final int plotsPerSample;
  private final boolean cut;
  private final double halfGap;

  private static final Map<String, QuasiSymmetry> cache = new LinkedHashMap<String, QuasiSymmetry>(8, 0.75f, true) {
    private static final long serialVersionUID = 1L;

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, QuasiSymmetry> pEldest) {
      return size() > 3;
    }
  };

  /** the (cached) tiling for a flame: tile lists are shared by all render threads */
  public static QuasiSymmetry get(Flame pFlame, int pImageWidth, int pImageHeight) {
    double[] box = RandomCopySymmetry.localViewBox(pFlame, pImageWidth, pImageHeight);
    String key = String.format(Locale.US, "%s|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%.12g|%d|%b|%.12g", pFlame.getPostSymmetryType(), pFlame.getPostSymmetryDistance(),
        pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), box[0], box[1], box[2], box[3],
        RandomCopySymmetry.plotsPerSample(pFlame), pFlame.isPostSymmetryCut(), pFlame.getPostSymmetryGap()) + String.format(Locale.US, "|%.12g|%.12g", pFlame.getPostSymmetryPhason(),
            pFlame.getPostSymmetryPhasonAngle());
    synchronized (cache) {
      QuasiSymmetry q = cache.get(key);
      if (q == null) {
        q = new QuasiSymmetry(pFlame, box);
        cache.put(key, q);
      }
      return q;
    }
  }

  private QuasiSymmetry(Flame pFlame, double[] pBox) {
    PostSymmetryType type = pFlame.getPostSymmetryType();
    int fold = type.getFold();
    double step;
    double offset;
    switch (fold) {
      case 8:
        nFam = 4;
        step = Math.PI / 4.0;
        offset = 0.5;
        break;
      case 10:
        nFam = 5;
        step = Math.PI / 5.0;
        offset = 0.5;
        break;
      case 12:
        nFam = 6;
        step = Math.PI / 6.0;
        offset = 0.5;
        break;
      case 5:
      default:
        nFam = 5;
        step = 2.0 * Math.PI / 5.0;
        offset = 0.2;
        break;
    }
    ex = new double[nFam];
    ey = new double[nFam];
    g = new double[nFam];
    double phason = pFlame.getPostSymmetryPhason(), phasonAngle = Math.toRadians(pFlame.getPostSymmetryPhasonAngle());
    for (int j = 0; j < nFam; j++) {
      ex[j] = Math.cos(j * step);
      ey[j] = Math.sin(j * step);
      // phason shift: g_j += A cos(2 theta_j - phi); the cosines sum to 0, so sum g_j (and with it the kind of
      // tiling, e.g. a true Penrose tiling) stays the same. Tiny generic shift: keeps the multigrid regular.
      g[j] = offset + phason * Math.cos(2.0 * j * step - phasonAngle) + 1.0e-7 * Math.sqrt(2.0 + j) * (j % 2 == 0 ? 1.0 : -0.7);
    }
    int pairs = nFam * (nFam - 1) / 2;
    pairCos = new double[pairs];
    pairSin = new double[pairs];
    pairI00 = new double[pairs];
    pairI01 = new double[pairs];
    pairI10 = new double[pairs];
    pairI11 = new double[pairs];
    pairSinAngle = new double[pairs];
    pairR = new int[pairs];
    pairS = new int[pairs];
    int p = 0;
    for (int r = 0; r < nFam; r++) {
      for (int s = r + 1; s < nFam; s++) {
        pairR[p] = r;
        pairS[p] = s;
        double dx = ex[r] + ex[s], dy = ey[r] + ey[s];
        double l = Math.hypot(dx, dy);
        pairCos[p] = dx / l;
        pairSin[p] = dy / l;
        double det = ex[r] * ey[s] - ex[s] * ey[r];
        pairI00[p] = ey[s] / det;
        pairI01[p] = -ex[s] / det;
        pairI10[p] = -ey[r] / det;
        pairI11[p] = ex[r] / det;
        pairSinAngle[p] = Math.abs(det);
        p++;
      }
    }

    double s0 = Math.abs(pFlame.getPostSymmetryDistance());
    a = s0 < 1.0e-3 ? 1.0e-3 : s0;
    cx = pFlame.getPostSymmetryCentreX();
    cy = pFlame.getPostSymmetryCentreY();
    double rot = Math.toRadians(pFlame.getPostSymmetryRotation());
    cosr = Math.cos(rot);
    sinr = Math.sin(rot);
    plotsPerSample = RandomCopySymmetry.plotsPerSample(pFlame);
    cut = pFlame.isPostSymmetryCut();
    halfGap = Math.max(0.0, pFlame.getPostSymmetryGap()) * 0.5 / a;

    // the view in edge units, with a margin of two tiles (copies of tiles just outside reach in)
    double x0 = pBox[0] / a - 2.0, x1 = pBox[1] / a + 2.0, y0 = pBox[2] / a - 2.0, y1 = pBox[3] / a + 2.0;
    double[][] t = enumerate(x0, x1, y0, y1);
    tileX = t[0];
    tileY = t[1];
    tilePair = new byte[tileX.length];
    for (int i = 0; i < tileX.length; i++) {
      tilePair[i] = (byte) t[2][i];
    }
    tileCount = tileX.length;
  }

  /** the tiles whose centres lie in the box (edge units): {x[], y[], pair[]} */
  private double[][] enumerate(double x0, double x1, double y0, double y1) {
    // a tile at t comes from a crossing near z = (2 / N) t (sum_j e_j e_j^T = N / 2 for evenly spread normals)
    double sc = 2.0 / nFam;
    double zx0 = x0 * sc - 1.5, zx1 = x1 * sc + 1.5, zy0 = y0 * sc - 1.5, zy1 = y1 * sc + 1.5;
    int cap = 1024;
    double[] xs = new double[cap], ys = new double[cap], ps = new double[cap];
    int n = 0;
    int[] K = new int[nFam];
    int p = 0;
    outer: for (int r = 0; r < nFam; r++) {
      for (int s = r + 1; s < nFam; s++, p++) {
        double[] kr = range(r, zx0, zx1, zy0, zy1), ks = range(s, zx0, zx1, zy0, zy1);
        double det = ex[r] * ey[s] - ex[s] * ey[r];
        for (long k1 = (long) kr[0]; k1 <= (long) kr[1]; k1++) {
          for (long k2 = (long) ks[0]; k2 <= (long) ks[1]; k2++) {
            // crossing of e_r . z = k1 + g_r and e_s . z = k2 + g_s
            double b1 = k1 + g[r], b2 = k2 + g[s];
            double zx = (b1 * ey[s] - b2 * ey[r]) / det, zy = (ex[r] * b2 - ex[s] * b1) / det;
            if (zx < zx0 || zx > zx1 || zy < zy0 || zy > zy1) {
              continue;
            }
            double vx = 0.0, vy = 0.0;
            for (int j = 0; j < nFam; j++) {
              long kj;
              if (j == r) {
                kj = k1;
              }
              else if (j == s) {
                kj = k2;
              }
              else {
                kj = (long) Math.ceil(ex[j] * zx + ey[j] * zy - g[j]);
              }
              vx += kj * ex[j];
              vy += kj * ey[j];
            }
            double tx = vx + 0.5 * (ex[r] + ex[s]), ty = vy + 0.5 * (ey[r] + ey[s]);
            if (tx < x0 || tx > x1 || ty < y0 || ty > y1) {
              continue;
            }
            if (n == cap) {
              if (cap >= MAX_TILES) {
                break outer;
              }
              cap = Math.min(MAX_TILES, cap * 2);
              xs = java.util.Arrays.copyOf(xs, cap);
              ys = java.util.Arrays.copyOf(ys, cap);
              ps = java.util.Arrays.copyOf(ps, cap);
            }
            xs[n] = tx;
            ys[n] = ty;
            ps[n] = p;
            n++;
          }
        }
      }
    }
    return new double[][] { java.util.Arrays.copyOf(xs, n), java.util.Arrays.copyOf(ys, n), java.util.Arrays.copyOf(ps, n) };
  }

  /** the integers k of family j whose lines cross the box */
  private double[] range(int j, double zx0, double zx1, double zy0, double zy1) {
    double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
    for (int c = 0; c < 4; c++) {
      double zx = (c & 1) == 0 ? zx0 : zx1, zy = (c & 2) == 0 ? zy0 : zy1;
      double v = ex[j] * zx + ey[j] * zy - g[j];
      lo = Math.min(lo, v);
      hi = Math.max(hi, v);
    }
    return new double[] { Math.floor(lo), Math.ceil(hi) };
  }

  @Override
  public int getPlotsPerSample() {
    return plotsPerSample;
  }

  @Override
  public double getBrightnessFactor() {
    return Math.max(1, tileCount) / (double) plotsPerSample;
  }

  public int getTileCount() {
    return tileCount;
  }

  @Override
  public boolean copy(double pX, double pY, double pU1, double pU2, double pU3, double[] pOut) {
    if (tileCount == 0) {
      return false;
    }
    int i = (int) (pU1 * tileCount);
    if (i >= tileCount) {
      i = tileCount - 1;
    }
    int p = tilePair[i];
    // the point relative to the centre, local frame, edge units
    double dx = pX - cx, dy = pY - cy;
    double ux = (cosr * dx + sinr * dy) / a;
    double uy = (-sinr * dx + cosr * dy) / a;
    // turned with the tile
    double qx = pairCos[p] * ux - pairSin[p] * uy;
    double qy = pairSin[p] * ux + pairCos[p] * uy;
    if (cut && !insideTile(p, qx, qy)) {
      return false;
    }
    double lx = (tileX[i] + qx) * a, ly = (tileY[i] + qy) * a;
    pOut[0] = cx + cosr * lx - sinr * ly;
    pOut[1] = cy + sinr * lx + cosr * ly;
    return true;
  }

  /** whether q (relative to the tile centre, edge units) lies in the rhomb of pair p, shrunk by the gap */
  public boolean insideTile(int p, double qx, double qy) {
    double al = pairI00[p] * qx + pairI01[p] * qy;
    double be = pairI10[p] * qx + pairI11[p] * qy;
    // (0.5 - |alpha|) * sin(angle) = distance to the two edges parallel to e_s
    return (0.5 - Math.abs(al)) * pairSinAngle[p] >= halfGap && (0.5 - Math.abs(be)) * pairSinAngle[p] >= halfGap;
  }

  // ---- for tests

  public double[] getTileCentre(int i) {
    return new double[] { tileX[i], tileY[i] };
  }

  public int getTilePair(int i) {
    return tilePair[i];
  }

  /** edges {e_r x, e_r y, e_s x, e_s y} of pair p (edge units, local frame) */
  public double[] getPairEdges(int p) {
    return new double[] { ex[pairR[p]], ey[pairR[p]], ex[pairS[p]], ey[pairS[p]] };
  }

  public int getPairCount() {
    return pairR.length;
  }
}
