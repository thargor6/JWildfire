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

/**
 * 3D post symmetry with one of the 230 space groups: copies of the (3D) flame on a crystal lattice.
 *
 * The conventional cell has edges a = Distance, b = a * Aspect, c = a * C ratio and the angles of its
 * crystal system (SpaceGroupData.CrystalSystem):
 * <ul>
 * <li>triclinic: alpha = beta = gamma = Lattice angle</li>
 * <li>monoclinic (unique axis b): beta = Lattice angle, alpha = gamma = 90</li>
 * <li>orthorhombic: all angles 90</li>
 * <li>tetragonal: b = a, all angles 90</li>
 * <li>trigonal and hexagonal (rhombohedral groups on hexagonal axes): b = a, gamma = 120</li>
 * <li>cubic: b = c = a, all angles 90</li>
 * </ul>
 * a lies along x and b in the x-y plane, turned by the post symmetry rotation about z, the cell origin at
 * (Centre X, Centre Y, 0). c points into z, so the third fractional coordinate is z / c_z and Layers cells
 * are used along it (centred on z = 0); along a and b the copies reach over the whole view.
 *
 * A point goes to a random operation (W, w) of the group and a random lattice translation t among those
 * that can land in the view: f' = W f + w + t in fractional coordinates. The cost per point is constant
 * however many copies there are; LogScaleCalculator weights the counts by getBrightnessFactor() so every
 * copy is as bright as the flame alone.
 */
public class SpaceGroupSymmetry implements RandomCopySymmetry, Symmetry3D {
  private static final int MAX_CELLS_PER_AXIS = 400;

  private final int number;
  private final double[][] ops;
  /** cell vectors (columns of M) in the local frame, and the inverse of M */
  private final double[] m = new double[9], mi = new double[9];
  private final double cx, cy, cosr, sinr;
  private final double g1min, g2min, g3min;
  private final int n1, n2, n3;
  private final int plotsPerSample;
  /** Cut: the Dirichlet cell of a reference point (null when the cut is off) */
  private final Cut cut;

  public static int clampGroup(int pNumber) {
    return pNumber < 1 ? 1 : (pNumber > 230 ? 230 : pNumber);
  }

  public static int clampLayers(int pLayers) {
    return pLayers < 1 ? 1 : (pLayers > 64 ? 64 : pLayers);
  }

  public SpaceGroupSymmetry(Flame pFlame, int pImageWidth, int pImageHeight) {
    number = clampGroup(pFlame.getPostSymmetrySpaceGroup());
    ops = SpaceGroupData.getOperations(number);
    double[] cell = cellVectors(number, pFlame.getPostSymmetryDistance(), pFlame.getPostSymmetryAspect(), pFlame.getPostSymmetryCRatio(), pFlame.getPostSymmetryAngle());
    System.arraycopy(cell, 0, m, 0, 9);
    invert(m, mi);
    cx = pFlame.getPostSymmetryCentreX();
    cy = pFlame.getPostSymmetryCentreY();
    double r = Math.toRadians(pFlame.getPostSymmetryRotation());
    cosr = Math.cos(r);
    sinr = Math.sin(r);
    int layers = clampLayers(pFlame.getPostSymmetryLayers());
    // the slab: the view box in x, y; layers cells deep along c (whose z component is m[8])
    double[] box = RandomCopySymmetry.localViewBox(pFlame, pImageWidth, pImageHeight);
    double zh = 0.5 * layers * m[8];
    double f1lo = Double.MAX_VALUE, f1hi = -Double.MAX_VALUE, f2lo = Double.MAX_VALUE, f2hi = -Double.MAX_VALUE;
    for (int c = 0; c < 8; c++) {
      double x = (c & 1) == 0 ? box[0] : box[1], y = (c & 2) == 0 ? box[2] : box[3], z = (c & 4) == 0 ? -zh : zh;
      double f1 = mi[0] * x + mi[1] * y + mi[2] * z, f2 = mi[3] * x + mi[4] * y + mi[5] * z;
      f1lo = Math.min(f1lo, f1);
      f1hi = Math.max(f1hi, f1);
      f2lo = Math.min(f2lo, f2);
      f2hi = Math.max(f2hi, f2);
    }
    g1min = f1lo;
    g2min = f2lo;
    n1 = (int) Math.max(1.0, Math.min(MAX_CELLS_PER_AXIS, Math.ceil(f1hi - f1lo) + 2.0));
    n2 = (int) Math.max(1.0, Math.min(MAX_CELLS_PER_AXIS, Math.ceil(f2hi - f2lo) + 2.0));
    g3min = -0.5 * layers;
    n3 = layers;
    plotsPerSample = RandomCopySymmetry.plotsPerSample(pFlame);
    cut = pFlame.isPostSymmetryCut() ? new Cut(pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryCutOffset(), pFlame.getPostSymmetryGap()) : null;
  }

  /** whether the source point is plotted at all (Cut); always true without the cut */
  public boolean keep(double pX, double pY, double pZ) {
    if (cut == null) {
      return true;
    }
    double dx = pX - cx, dy = pY - cy;
    return cut.keep(cosr * dx + sinr * dy, -sinr * dx + cosr * dy, pZ);
  }

  public Cut getCut() {
    return cut;
  }

  /**
   * Cut for space groups: the Dirichlet cell of a reference point c, i.e. the points closer to c than to any
   * other copy op(c) + t. Its copies fill space exactly once, so the copies of the flame no longer overlap.
   * c lies in direction Cut angle (azimuth, 0.01 degrees above the z = 0 plane) at Cut offset times a from
   * the cell origin, and is turned on in steps of 1.3 degrees (and moved slightly inwards) while another copy of it is closer
   * than 0.01 a (c near an axis or a mirror other than z = 0 would give a thin cell). Being just above the z = 0 plane, where
   * flat flames lie, the cell always contains a piece of it: when that plane is a mirror it becomes a face of
   * the cell, and points on a face are kept, so a flat flame still shows (its mirror copy falls on the same
   * points). For each operation the nearest lattice
   * translate is found with an LLL-reduced basis (rounding, then the 3 x 3 x 3 neighbours). Gap: points
   * closer than Gap / 2 to a cell face are dropped.
   */
  public class Cut {
    private final double rx, ry, rz;
    private final double[] ocx, ocy, ocz;
    private final double[] u = new double[9], ui = new double[9];
    private final double halfGap, scale2;

    Cut(double pAngle, double pOffset, double pGap) {
      halfGap = Math.max(0.0, pGap) * 0.5;
      double alen = Math.sqrt(m[0] * m[0] + m[3] * m[3] + m[6] * m[6]);
      scale2 = alen * alen;
      reducedBasis(m, u);
      invert(u, ui);
      double off = Math.abs(pOffset) < 1.0e-3 ? 1.0e-3 : Math.abs(pOffset);
      double az = Math.toRadians(pAngle), el = Math.toRadians(0.01);
      ocx = new double[ops.length];
      ocy = new double[ops.length];
      ocz = new double[ops.length];
      double px = 0, py = 0, pz = 0;
      for (int attempt = 0; attempt < 32; attempt++) {
        px = off * alen * Math.cos(az) * Math.cos(el);
        py = off * alen * Math.sin(az) * Math.cos(el);
        pz = off * alen * Math.sin(el);
        fillCopies(px, py, pz);
        if (minSelfDistance(px, py, pz) > 0.01 * alen) {
          break;
        }
        az += Math.toRadians(1.3);
        off *= 0.97;
      }
      rx = px;
      ry = py;
      rz = pz;
    }

    private void fillCopies(double px, double py, double pz) {
      double f1 = mi[0] * px + mi[1] * py + mi[2] * pz, f2 = mi[3] * px + mi[4] * py + mi[5] * pz, f3 = mi[6] * px + mi[7] * py + mi[8] * pz;
      for (int k = 0; k < ops.length; k++) {
        double[] o = ops[k];
        double g1 = o[0] * f1 + o[1] * f2 + o[2] * f3 + o[9];
        double g2 = o[3] * f1 + o[4] * f2 + o[5] * f3 + o[10];
        double g3 = o[6] * f1 + o[7] * f2 + o[8] * f3 + o[11];
        ocx[k] = m[0] * g1 + m[1] * g2 + m[2] * g3;
        ocy[k] = m[3] * g1 + m[4] * g2 + m[5] * g3;
        ocz[k] = m[6] * g1 + m[7] * g2 + m[8] * g3;
      }
    }

    private double minSelfDistance(double px, double py, double pz) {
      double best = Double.MAX_VALUE;
      for (int k = 0; k < ops.length; k++) {
        double wx = px - ocx[k], wy = py - ocy[k], wz = pz - ocz[k];
        double t1 = Math.rint(ui[0] * wx + ui[1] * wy + ui[2] * wz), t2 = Math.rint(ui[3] * wx + ui[4] * wy + ui[5] * wz), t3 = Math.rint(ui[6] * wx + ui[7] * wy + ui[8] * wz);
        for (int i = -1; i <= 1; i++) {
          for (int j = -1; j <= 1; j++) {
            for (int l = -1; l <= 1; l++) {
              if (k == 0 && t1 + i == 0 && t2 + j == 0 && t3 + l == 0) {
                continue;
              }
              double a1 = t1 + i, a2 = t2 + j, a3 = t3 + l;
              double ex = wx - (u[0] * a1 + u[1] * a2 + u[2] * a3), ey = wy - (u[3] * a1 + u[4] * a2 + u[5] * a3), ez = wz - (u[6] * a1 + u[7] * a2 + u[8] * a3);
              // the mirror image of c in the z = 0 plane is meant to be close (that plane becomes a face)
              double tol = 1.0e-9 * Math.sqrt(scale2);
              if (Math.abs(ex) < tol && Math.abs(ey) < tol && Math.abs(ez - 2.0 * pz) < tol) {
                continue;
              }
              best = Math.min(best, Math.sqrt(ex * ex + ey * ey + ez * ez));
            }
          }
        }
      }
      return best;
    }

    /** the point (local frame: centred, turned by the rotation) is inside the cell */
    public boolean keep(double px, double py, double pz) {
      double dx = px - rx, dy = py - ry, dz = pz - rz;
      double d0 = dx * dx + dy * dy + dz * dz;
      double g2 = 2.0 * halfGap;
      for (int k = 0; k < ops.length; k++) {
        double wx = px - ocx[k], wy = py - ocy[k], wz = pz - ocz[k];
        double t1 = Math.rint(ui[0] * wx + ui[1] * wy + ui[2] * wz), t2 = Math.rint(ui[3] * wx + ui[4] * wy + ui[5] * wz), t3 = Math.rint(ui[6] * wx + ui[7] * wy + ui[8] * wz);
        for (int i = -1; i <= 1; i++) {
          for (int j = -1; j <= 1; j++) {
            for (int l = -1; l <= 1; l++) {
              double a1 = t1 + i, a2 = t2 + j, a3 = t3 + l;
              double tx = u[0] * a1 + u[1] * a2 + u[2] * a3, ty = u[3] * a1 + u[4] * a2 + u[5] * a3, tz = u[6] * a1 + u[7] * a2 + u[8] * a3;
              double qcx = ocx[k] + tx - rx, qcy = ocy[k] + ty - ry, qcz = ocz[k] + tz - rz;
              double qc2 = qcx * qcx + qcy * qcy + qcz * qcz;
              if (qc2 < 1.0e-18 * scale2) {
                continue; // c itself
              }
              double ex = wx - tx, ey = wy - ty, ez = wz - tz;
              double diff = ex * ex + ey * ey + ez * ez - d0;
              // ties (a point on a face, e.g. a flat flame lying in a mirror plane) are kept: both copies coincide
              if (diff < -1.0e-12 * scale2 || (g2 > 0.0 && diff < g2 * Math.sqrt(qc2))) {
                return false;
              }
            }
          }
        }
      }
      return true;
    }

    /** the reference point (local frame), for tests */
    public double[] getReference() {
      return new double[] { rx, ry, rz };
    }
  }

  /** LLL-reduced basis (delta 0.99) of the columns of pM, written as columns into pOut */
  static void reducedBasis(double[] pM, double[] pOut) {
    double[][] b = { { pM[0], pM[3], pM[6] }, { pM[1], pM[4], pM[7] }, { pM[2], pM[5], pM[8] } };
    int k = 1;
    for (int guard = 0; guard < 1000 && k < 3; guard++) {
      double[][] bs = new double[3][];
      double[][] mu = new double[3][3];
      gramSchmidt(b, bs, mu);
      for (int j = k - 1; j >= 0; j--) {
        double q = Math.rint(mu[k][j]);
        if (q != 0.0) {
          for (int d = 0; d < 3; d++) {
            b[k][d] -= q * b[j][d];
          }
          gramSchmidt(b, bs, mu);
        }
      }
      double lhs = dot(bs[k], bs[k]), rhs = (0.99 - mu[k][k - 1] * mu[k][k - 1]) * dot(bs[k - 1], bs[k - 1]);
      if (lhs >= rhs) {
        k++;
      }
      else {
        double[] t = b[k];
        b[k] = b[k - 1];
        b[k - 1] = t;
        k = Math.max(k - 1, 1);
      }
    }
    for (int c = 0; c < 3; c++) {
      pOut[c] = b[c][0];
      pOut[3 + c] = b[c][1];
      pOut[6 + c] = b[c][2];
    }
  }

  private static void gramSchmidt(double[][] b, double[][] bs, double[][] mu) {
    for (int i = 0; i < 3; i++) {
      bs[i] = b[i].clone();
      for (int j = 0; j < i; j++) {
        mu[i][j] = dot(b[i], bs[j]) / dot(bs[j], bs[j]);
        for (int d = 0; d < 3; d++) {
          bs[i][d] -= mu[i][j] * bs[j][d];
        }
      }
    }
  }

  private static double dot(double[] x, double[] y) {
    return x[0] * y[0] + x[1] * y[1] + x[2] * y[2];
  }

  /**
   * The conventional cell of group pNumber as the columns of a 3 x 3 matrix (row-major): a along x, b in the
   * x-y plane, c with a positive z component.
   */
  public static double[] cellVectors(int pNumber, double pDistance, double pAspect, double pCRatio, double pAngle) {
    double a = Math.abs(pDistance);
    if (a < 1.0e-3) {
      a = 1.0e-3;
    }
    double bRatio = clamp(Math.abs(pAspect), 0.05, 20.0), cRatio = clamp(Math.abs(pCRatio), 0.05, 20.0);
    double ang = pAngle;
    double b, c, alpha = 90.0, beta = 90.0, gamma = 90.0;
    switch (SpaceGroupData.getCrystalSystem(pNumber)) {
      case TRICLINIC:
        b = a * bRatio;
        c = a * cRatio;
        // equal angles: a valid cell for 0 < angle < 120
        alpha = beta = gamma = clamp(ang, 30.0, 115.0);
        break;
      case MONOCLINIC:
        b = a * bRatio;
        c = a * cRatio;
        beta = clamp(ang, 30.0, 150.0);
        break;
      case ORTHORHOMBIC:
        b = a * bRatio;
        c = a * cRatio;
        break;
      case TETRAGONAL:
        b = a;
        c = a * cRatio;
        break;
      case TRIGONAL:
      case HEXAGONAL:
        b = a;
        c = a * cRatio;
        gamma = 120.0;
        break;
      case CUBIC:
      default:
        b = a;
        c = a;
        break;
    }
    double ca = Math.cos(Math.toRadians(alpha)), cb = Math.cos(Math.toRadians(beta)), cg = Math.cos(Math.toRadians(gamma)), sg = Math.sin(Math.toRadians(gamma));
    double c1 = c * cb;
    double c2 = c * (ca - cb * cg) / sg;
    double c3 = Math.sqrt(Math.max(1.0e-12, c * c - c1 * c1 - c2 * c2));
    // columns a, b, c
    return new double[] {
        a, b * cg, c1,
        0.0, b * sg, c2,
        0.0, 0.0, c3 };
  }

  private static double clamp(double v, double lo, double hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  private static void invert(double[] a, double[] r) {
    double det = a[0] * (a[4] * a[8] - a[5] * a[7]) - a[1] * (a[3] * a[8] - a[5] * a[6]) + a[2] * (a[3] * a[7] - a[4] * a[6]);
    r[0] = (a[4] * a[8] - a[5] * a[7]) / det;
    r[1] = (a[2] * a[7] - a[1] * a[8]) / det;
    r[2] = (a[1] * a[5] - a[2] * a[4]) / det;
    r[3] = (a[5] * a[6] - a[3] * a[8]) / det;
    r[4] = (a[0] * a[8] - a[2] * a[6]) / det;
    r[5] = (a[2] * a[3] - a[0] * a[5]) / det;
    r[6] = (a[3] * a[7] - a[4] * a[6]) / det;
    r[7] = (a[1] * a[6] - a[0] * a[7]) / det;
    r[8] = (a[0] * a[4] - a[1] * a[3]) / det;
  }

  @Override
  public int getPlotsPerSample() {
    return plotsPerSample;
  }

  public int getOrder() {
    return ops.length;
  }

  public int getNumber() {
    return number;
  }

  @Override
  public double getBrightnessFactor() {
    return (double) ops.length * n1 * n2 * n3 / (double) plotsPerSample;
  }

  /** 2D form (z = 0), for the RandomCopySymmetry interface; the renderer uses copy3D */
  @Override
  public boolean copy(double pX, double pY, double pU1, double pU2, double pU3, double[] pOut) {
    double[] o = new double[3];
    copy3D(pX, pY, 0.0, pU1, pU2, pU3, 0.5, o);
    pOut[0] = o[0];
    pOut[1] = o[1];
    return true;
  }

  /** one random copy of (pX, pY, pZ); pU1..pU4 uniform in [0, 1) */
  public void copy3D(double pX, double pY, double pZ, double pU1, double pU2, double pU3, double pU4, double[] pOut) {
    double dx = pX - cx, dy = pY - cy;
    double ux = cosr * dx + sinr * dy, uy = -sinr * dx + cosr * dy, uz = pZ;
    double f1 = mi[0] * ux + mi[1] * uy + mi[2] * uz;
    double f2 = mi[3] * ux + mi[4] * uy + mi[5] * uz;
    double f3 = mi[6] * ux + mi[7] * uy + mi[8] * uz;
    int k = (int) (pU1 * ops.length);
    if (k >= ops.length) {
      k = ops.length - 1;
    }
    double[] o = ops[k];
    double g1 = o[0] * f1 + o[1] * f2 + o[2] * f3 + o[9];
    double g2 = o[3] * f1 + o[4] * f2 + o[5] * f3 + o[10];
    double g3 = o[6] * f1 + o[7] * f2 + o[8] * f3 + o[11];
    int d1 = Math.min(n1 - 1, (int) (pU2 * n1)), d2 = Math.min(n2 - 1, (int) (pU3 * n2)), d3 = Math.min(n3 - 1, (int) (pU4 * n3));
    g1 += Math.floor(g1min - g1) + d1;
    g2 += Math.floor(g2min - g2) + d2;
    // ceil: g3 lands in [g3min + d3, g3min + d3 + 1), so the layers are exactly the slab |z| <= layers c_z / 2
    g3 += Math.ceil(g3min - g3) + d3;
    double px = m[0] * g1 + m[1] * g2 + m[2] * g3;
    double py = m[3] * g1 + m[4] * g2 + m[5] * g3;
    double pz = m[6] * g1 + m[7] * g2 + m[8] * g3;
    pOut[0] = cx + cosr * px - sinr * py;
    pOut[1] = cy + sinr * px + cosr * py;
    pOut[2] = pz;
  }

  /** the cell as columns (row-major 3 x 3), for tests */
  public double[] getCell() {
    return m.clone();
  }

  public double[][] getOps() {
    return ops;
  }

  /** {g1min, g2min, g3min, n1, n2, n3} */
  public double[] getTranslationRange() {
    return new double[] { g1min, g2min, g3min, n1, n2, n3 };
  }
}
