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
import org.jwildfire.create.tina.base.PostSymmetryType;

/**
 * 3D post symmetry with one of the seven polyhedral point groups (Schoenflies notation, order in brackets):
 * <ul>
 * <li>T (12): the rotations of the tetrahedron; Td (24) with its mirrors; Th (24) with the inversion (the
 * pyritohedron's group)</li>
 * <li>O (24): the rotations of the cube / octahedron; Oh (48) with mirrors and inversion</li>
 * <li>I (60): the rotations of the icosahedron / dodecahedron; Ih (120) with mirrors and inversion</li>
 * </ul>
 * Standard orientation: the 2-fold (T, I) or 4-fold (O) axes along x, y and z, a 3-fold axis along (1, 1, 1)
 * and, for I, a 5-fold axis along (0, 1, phi). Every element is written as e * M * R5^j: M a signed
 * permutation matrix, R5 the rotation by 72 degrees about (0, 1, phi), e = +-1:
 * <ul>
 * <li>T: even permutations with an even number of sign changes; Td: all permutations, even sign changes;
 * Th: even permutations, any signs; O: permutations and signs with determinant +1; Oh: all 48</li>
 * <li>I = T R5^j (j = 0..4, the five cosets of T in I); Ih = +-I</li>
 * </ul>
 * The GPU code (PostSymmetryGroupWFFunc) decodes the elements from the same numbering, see element().
 *
 * The polyhedron is turned by Q = Rx(tilt) Rz(spin) (spin = post symmetry Rotation, tilt = post symmetry Tilt)
 * and centred on (Centre X, Centre Y, 0); a copy is c + Q g Q^T (p - c). Each plotted point goes to one random
 * element g; LogScaleCalculator weights the counts by getBrightnessFactor() so every copy is as bright as the
 * flame alone.
 *
 * Cut: the Dirichlet region of a reference direction r, i.e. the points whose nearest copy of r is r itself:
 * a cone from the centre bounded by the planes through the centre between r and g r. Its copies fill space
 * exactly once. r lies in direction Cut angle (azimuth in the world), just above the world's z = 0 plane (0.01
 * degrees), whatever the spin and tilt. So the cone always contains a piece of that plane, where flat flames
 * lie: when the plane is a mirror of the group it is a face of the cone, and points on a face are kept.
 * r is turned on in steps of 1.3 degrees while another copy of it is closer than 0.02 (r near an axis or a
 * mirror other than z = 0 would give a needle-thin cone).
 * Gap drops points within Gap / 2 of a bounding plane.
 */
public class PolyhedralSymmetry implements RandomCopySymmetry, Symmetry3D {
  /** the permutations: 0..2 even, 3..5 odd; row r of M has its entry in column PERMS[p][r] */
  public static final int[][] PERMS = { { 0, 1, 2 }, { 1, 2, 0 }, { 2, 0, 1 }, { 1, 0, 2 }, { 0, 2, 1 }, { 2, 1, 0 } };
  /** sign patterns (bit r set = row r negated) with an even and with an odd number of sign changes */
  public static final int[] EVEN_SIGNS = { 0, 3, 5, 6 }, ODD_SIGNS = { 1, 2, 4, 7 };
  public static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;

  private final PostSymmetryType type;
  /** group elements in the polyhedron's frame (row-major 3 x 3) and in the world frame (Q g Q^T) */
  private final double[][] local, world;
  private final double[] q = new double[9];
  private final double cx, cy;
  private final int plotsPerSample;
  private final Cut cut;

  /**
   * The numbering of a group's elements: {permutations (3 = even only, 6 = all), sign mode (0 = even sign
   * changes, 1 = any, 2 = determinant +1), cosets j of T in I (1 or 5), signs e (1 or 2)}
   */
  public static int[] spec(PostSymmetryType pType) {
    switch (pType) {
      case POLY_T:
        return new int[] { 3, 0, 1, 1 };
      case POLY_TD:
        return new int[] { 6, 0, 1, 1 };
      case POLY_TH:
        return new int[] { 3, 1, 1, 1 };
      case POLY_O:
        return new int[] { 6, 2, 1, 1 };
      case POLY_OH:
        return new int[] { 6, 1, 1, 1 };
      case POLY_I:
        return new int[] { 3, 0, 5, 1 };
      case POLY_IH:
        return new int[] { 3, 0, 5, 2 };
      default:
        throw new IllegalArgumentException(String.valueOf(pType));
    }
  }

  public static int order(int[] pSpec) {
    return pSpec[0] * (pSpec[1] == 1 ? 8 : 4) * pSpec[2] * pSpec[3];
  }

  /** element k (0 = identity) of the group with numbering pSpec, row-major */
  public static double[] element(int[] pSpec, int k) {
    int ns = pSpec[1] == 1 ? 8 : 4;
    int s = k % ns;
    k /= ns;
    int pi = k % pSpec[0];
    k /= pSpec[0];
    int j = k % pSpec[2];
    k /= pSpec[2];
    int inv = k;
    int bits = pSpec[1] == 1 ? s : (pSpec[1] == 0 || pi < 3 ? EVEN_SIGNS[s] : ODD_SIGNS[s]);
    double e = inv == 0 ? 1.0 : -1.0;
    double[] m = new double[9];
    for (int r = 0; r < 3; r++) {
      m[3 * r + PERMS[pi][r]] = ((bits >> r) & 1) != 0 ? -e : e;
    }
    if (j == 0) {
      return m;
    }
    return mul(m, rotation(0.0, 1.0, PHI, 2.0 * Math.PI * j / 5.0));
  }

  /** rotation by pAngle about the axis (pX, pY, pZ) (Rodrigues), row-major */
  static double[] rotation(double pX, double pY, double pZ, double pAngle) {
    double n = Math.sqrt(pX * pX + pY * pY + pZ * pZ);
    double x = pX / n, y = pY / n, z = pZ / n, c = Math.cos(pAngle), s = Math.sin(pAngle), t = 1.0 - c;
    return new double[] { t * x * x + c, t * x * y - s * z, t * x * z + s * y, t * x * y + s * z, t * y * y + c, t * y * z - s * x, t * x * z - s * y, t * y * z + s * x, t * z * z + c };
  }

  static double[] mul(double[] a, double[] b) {
    double[] r = new double[9];
    for (int i = 0; i < 3; i++) {
      for (int j = 0; j < 3; j++) {
        r[3 * i + j] = a[3 * i] * b[j] + a[3 * i + 1] * b[3 + j] + a[3 * i + 2] * b[6 + j];
      }
    }
    return r;
  }

  static double[] transpose(double[] a) {
    return new double[] { a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8] };
  }

  /** Q = Rx(tilt) Rz(spin), row-major */
  public static double[] orientation(double pSpinDeg, double pTiltDeg) {
    double s = Math.toRadians(pSpinDeg), t = Math.toRadians(pTiltDeg);
    double[] rz = { Math.cos(s), -Math.sin(s), 0, Math.sin(s), Math.cos(s), 0, 0, 0, 1 };
    double[] rx = { 1, 0, 0, 0, Math.cos(t), -Math.sin(t), 0, Math.sin(t), Math.cos(t) };
    return mul(rx, rz);
  }

  public PolyhedralSymmetry(Flame pFlame) {
    type = pFlame.getPostSymmetryType();
    int[] spec = spec(type);
    int n = order(spec);
    local = new double[n][];
    world = new double[n][];
    System.arraycopy(orientation(pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryTilt()), 0, q, 0, 9);
    double[] qt = transpose(q);
    for (int k = 0; k < n; k++) {
      local[k] = element(spec, k);
      world[k] = mul(q, mul(local[k], qt));
    }
    cx = pFlame.getPostSymmetryCentreX();
    cy = pFlame.getPostSymmetryCentreY();
    plotsPerSample = RandomCopySymmetry.plotsPerSample(pFlame);
    cut = pFlame.isPostSymmetryCut() ? new Cut(pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryGap()) : null;
  }

  @Override
  public int getPlotsPerSample() {
    return plotsPerSample;
  }

  @Override
  public double getBrightnessFactor() {
    return local.length / (double) plotsPerSample;
  }

  @Override
  public boolean keep(double pX, double pY, double pZ) {
    if (cut == null) {
      return true;
    }
    double dx = pX - cx, dy = pY - cy;
    // to the polyhedron's frame: Q^T (p - c)
    double lx = q[0] * dx + q[3] * dy + q[6] * pZ, ly = q[1] * dx + q[4] * dy + q[7] * pZ, lz = q[2] * dx + q[5] * dy + q[8] * pZ;
    return cut.keepLocal(lx, ly, lz);
  }

  @Override
  public void copy3D(double pX, double pY, double pZ, double pU1, double pU2, double pU3, double pU4, double[] pOut) {
    int k = (int) (pU1 * world.length);
    if (k >= world.length) {
      k = world.length - 1;
    }
    double[] g = world[k];
    double dx = pX - cx, dy = pY - cy;
    pOut[0] = cx + g[0] * dx + g[1] * dy + g[2] * pZ;
    pOut[1] = cy + g[3] * dx + g[4] * dy + g[5] * pZ;
    pOut[2] = g[6] * dx + g[7] * dy + g[8] * pZ;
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

  public int getOrder() {
    return local.length;
  }

  /** the elements in the polyhedron's frame (for tests) */
  public double[][] getLocalElements() {
    return local;
  }

  /** the elements in the world frame, about the centre (for tests) */
  public double[][] getWorldElements() {
    return world;
  }

  /** Q, row-major */
  public double[] getOrientation() {
    return q.clone();
  }

  public Cut getCut() {
    return cut;
  }

  public class Cut {
    private final double rx, ry, rz;
    /** w_k = r - g_k r for the elements that move r, and |w_k| */
    private final double[] wx, wy, wz, wl;
    private final int nw;
    private final double g2;

    Cut(double pAngle, double pGap) {
      g2 = Math.max(0.0, pGap);
      double az = Math.toRadians(pAngle), el = Math.toRadians(0.01);
      int n = local.length;
      wx = new double[n];
      wy = new double[n];
      wz = new double[n];
      wl = new double[n];
      double px = 0, py = 0, pz = 0;
      int count = 0;
      for (int attempt = 0; attempt < 32; attempt++) {
        // r is chosen in the world frame (just above the world's z = 0 plane, where flat flames lie, whatever
        // the tilt) and taken to the polyhedron's frame: Q^T r
        double wx0 = Math.cos(az) * Math.cos(el), wy0 = Math.sin(az) * Math.cos(el), wz0 = Math.sin(el);
        px = q[0] * wx0 + q[3] * wy0 + q[6] * wz0;
        py = q[1] * wx0 + q[4] * wy0 + q[7] * wz0;
        pz = q[2] * wx0 + q[5] * wy0 + q[8] * wz0;
        // its mirror image in the world's z = 0 plane, in the polyhedron's frame
        double mx = q[0] * wx0 + q[3] * wy0 - q[6] * wz0, my = q[1] * wx0 + q[4] * wy0 - q[7] * wz0, mz = q[2] * wx0 + q[5] * wy0 - q[8] * wz0;
        count = 0;
        double minMove = Double.MAX_VALUE;
        for (int k = 1; k < n; k++) {
          double[] g = local[k];
          double ex = px - (g[0] * px + g[1] * py + g[2] * pz), ey = py - (g[3] * px + g[4] * py + g[5] * pz), ez = pz - (g[6] * px + g[7] * py + g[8] * pz);
          double l = Math.sqrt(ex * ex + ey * ey + ez * ez);
          // the mirror image of r in the world's z = 0 plane is meant to be close (when that plane is a mirror
          // it becomes a face); any other copy close to r means r is near an axis or another mirror, which
          // gives a thin cone
          boolean zMirror = Math.abs(ex - (px - mx)) < 1.0e-9 && Math.abs(ey - (py - my)) < 1.0e-9 && Math.abs(ez - (pz - mz)) < 1.0e-9;
          if (!zMirror) {
            minMove = Math.min(minMove, l);
          }
          wx[count] = ex;
          wy[count] = ey;
          wz[count] = ez;
          wl[count] = l;
          count++;
        }
        if (minMove > 0.02) {
          break;
        }
        az += Math.toRadians(1.3);
      }
      nw = count;
      rx = px;
      ry = py;
      rz = pz;
    }

    /** the point (polyhedron frame, relative to the centre) is inside the cone */
    public boolean keepLocal(double px, double py, double pz) {
      double p2 = px * px + py * py + pz * pz;
      for (int k = 0; k < nw; k++) {
        if (wl[k] < 1.0e-9) {
          continue;
        }
        // |p - g r|^2 - |p - r|^2 = 2 p . (r - g r); ties (points on a bounding plane) are kept
        double diff = 2.0 * (px * wx[k] + py * wy[k] + pz * wz[k]);
        if (diff < -1.0e-12 * p2 || (g2 > 0.0 && diff < g2 * wl[k])) {
          return false;
        }
      }
      return true;
    }

    /** the reference direction (polyhedron frame) */
    public double[] getReference() {
      return new double[] { rx, ry, rz };
    }
  }
}
