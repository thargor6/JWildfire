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

import java.util.ArrayList;
import java.util.List;

import org.jwildfire.create.tina.base.Flame;

/**
 * Post symmetry "Cut": the flame is cut to one fundamental region before it is copied, so the copies tile
 * the plane edge to edge instead of overlapping.
 *
 * The region is the Dirichlet cell of a reference point c: the points closer to c than to any other copy
 * of c. Its copies are disjoint and fill the plane (c must not be fixed by any symmetry, which is
 * checked). Its edges are perpendicular bisectors between c and its copies; for mirror groups these are
 * exactly the mirrors, so the cell is the usual kaleidoscope triangle or rectangle. For rotations they run
 * through the rotation centres, giving wedges whose position follows c.
 *
 * c is set by Cut angle (its direction from the symmetry centre) and Cut offset (its distance, in lattice
 * cells, wallpaper groups only). Gap leaves a band of that width (flame units) empty along every cut edge:
 * a point is kept only if it is at least Gap / 2 from all bisectors, so every seam becomes a gap of width
 * Gap, like grout between tiles. For the X and Y axis symmetries the region is a half plane bounded by the
 * axis of the reflection that relates the two copies (see forAxis). Dihedral symmetry gives a wedge
 * between two mirrors, frieze groups a cell of the strip, and quasiperiodic tilings cut every copy to its
 * own tile (QuasiSymmetry).
 *
 * All symmetry maps are isometries, so distances can be measured in any frame. Instances are not thread
 * safe: each render thread makes its own (DefaultRenderIterationState).
 */
public abstract class SymmetryCut {

  public static boolean isActive(Flame pFlame) {
    return pFlame != null && pFlame.isPostSymmetryCut() && pFlame.getPostSymmetryType() != null;
  }

  /** whether the source point (pX, pY), in flame coordinates before copying, is kept */
  public abstract boolean keep(double pX, double pY);

  protected final double halfGap;

  protected SymmetryCut(double pGap) {
    halfGap = Math.max(0.0, pGap) * 0.5;
  }

  // ---------------------------------------------------------------------------------------------
  // finite symmetry sets (point and axis symmetry)

  /** Dirichlet cell of c among a finite set of other copies of c (all in flame coordinates) */
  public static class Finite extends SymmetryCut {
    private final double cx, cy;
    private final double[] qx, qy, qlen;

    public Finite(double pCx, double pCy, List<double[]> pOthers, double pGap) {
      super(pGap);
      cx = pCx;
      cy = pCy;
      int n = pOthers.size();
      qx = new double[n];
      qy = new double[n];
      qlen = new double[n];
      for (int i = 0; i < n; i++) {
        qx[i] = pOthers.get(i)[0];
        qy[i] = pOthers.get(i)[1];
        qlen[i] = Math.hypot(qx[i] - cx, qy[i] - cy);
      }
    }

    /** the reference point c (flame coordinates) */
    public double[] getReference() {
      return new double[] { cx, cy };
    }

    @Override
    public boolean keep(double pX, double pY) {
      double dx = pX - cx, dy = pY - cy;
      double d0 = dx * dx + dy * dy;
      for (int i = 0; i < qx.length; i++) {
        double ex = pX - qx[i], ey = pY - qy[i];
        // (|p - q|^2 - |p - c|^2) / (2 |q - c|) = distance of p from the bisector, on c's side
        if (ex * ex + ey * ey - d0 < 2.0 * halfGap * qlen[i]) {
          return false;
        }
      }
      return true;
    }
  }

  /**
   * Point symmetry of order n about (centre): copies of c rotated by multiples of 360 / n. The cell is a
   * wedge of 360 / n degrees around the direction pAngle (degrees).
   */
  public static SymmetryCut forPoint(int pOrder, double pCentreX, double pCentreY, double pAngle, double pGap) {
    int n = Math.max(1, pOrder);
    double a = Math.toRadians(pAngle);
    double cx = pCentreX + Math.cos(a), cy = pCentreY + Math.sin(a);
    List<double[]> others = new ArrayList<double[]>();
    for (int i = 1; i < n; i++) {
      double r = a + 2.0 * Math.PI * i / n;
      others.add(new double[] { pCentreX + Math.cos(r), pCentreY + Math.sin(r) });
    }
    return new Finite(cx, cy, others, pGap);
  }

  /** the half plane n . p >= d (|n| = 1), shrunk by Gap / 2 */
  public static class HalfPlane extends SymmetryCut {
    private final double nx, ny, d;

    public HalfPlane(double pNx, double pNy, double pD, double pGap) {
      super(pGap);
      nx = pNx;
      ny = pNy;
      d = pD;
    }

    @Override
    public boolean keep(double pX, double pY) {
      return nx * pX + ny * pY - d >= halfGap;
    }
  }

  /**
   * Axis symmetry: the projector plots A(p) and B(p), so B = A o M with M = A^-1 o B. M is a reflection
   * (with Rotation its mirror is turned with it); its axis is computed as the line n . x = (n . t) / 2, which
   * would also hold for a glide reflection. M swaps the two sides of that axis,
   * so cutting the flame to one side H of that axis makes A(H) and B(H) = A(M(H)) the two halves of the
   * plane. The side is the one containing c, placed so that A(c) lies in direction pAngle (degrees) from
   * the centre, measured from +x for the X axis and from +y for the Y axis: angle 0 keeps what A puts right
   * of (X axis) or above (Y axis) the centre, 180 the other side.
   */
  public static SymmetryCut forAxis(boolean pXAxis, double pDistance, double pCentreX, double pCentreY, double pRotation, double pAngle, double pGap) {
    double[] A = axisMatrix(pXAxis, true, pDistance, pCentreX, pCentreY, pRotation);
    double[] B = axisMatrix(pXAxis, false, pDistance, pCentreX, pCentreY, pRotation);
    double[] M = compose(invert(A), B);
    // M = (L, t), L a reflection: its axis direction u has L u = u, its normal n has L n = -n. The axis is
    // the line n . x = (n . t) / 2 (M maps it onto itself, shifted along it by the u-part of t).
    // L = [[cos2f, sin2f], [sin2f, -cos2f]] for an axis at angle f
    double f = 0.5 * Math.atan2(M[1] + M[2], M[0] - M[3]);
    double nx = -Math.sin(f), ny = Math.cos(f);
    double d = 0.5 * (nx * M[4] + ny * M[5]);
    double a = Math.toRadians(pXAxis ? pAngle : pAngle + 90.0);
    double[] c = null;
    double side = 0.0;
    for (int attempt = 0; attempt < 24; attempt++) {
      c = apply(invert(A), pCentreX + Math.cos(a), pCentreY + Math.sin(a));
      side = nx * c[0] + ny * c[1] - d;
      if (Math.abs(side) > 1.0e-3) {
        break;
      }
      // c on the axis (angle along the symmetry axis): turn it off the axis
      a += Math.toRadians(1.3);
    }
    if (side < 0.0) {
      nx = -nx;
      ny = -ny;
      d = -d;
    }
    return new HalfPlane(nx, ny, d, pGap);
  }

  /** f o g for affine maps {m00, m01, m10, m11, tx, ty} */
  static double[] compose(double[] f, double[] g) {
    return new double[] {
        f[0] * g[0] + f[1] * g[2], f[0] * g[1] + f[1] * g[3],
        f[2] * g[0] + f[3] * g[2], f[2] * g[1] + f[3] * g[3],
        f[0] * g[4] + f[1] * g[5] + f[4], f[2] * g[4] + f[3] * g[5] + f[5] };
  }

  /** the affine map {m00, m01, m10, m11, tx, ty} of copy a or b of DefaultRenderIterationState's axis projectors */
  static double[] axisMatrix(boolean pXAxis, boolean pCopyA, double pDistance, double pCentreX, double pCentreY, double pRotation) {
    double[] o = axisMap(pXAxis, pCopyA, pDistance, pCentreX, pCentreY, pRotation, 0.0, 0.0);
    double[] ex = axisMap(pXAxis, pCopyA, pDistance, pCentreX, pCentreY, pRotation, 1.0, 0.0);
    double[] ey = axisMap(pXAxis, pCopyA, pDistance, pCentreX, pCentreY, pRotation, 0.0, 1.0);
    return new double[] { ex[0] - o[0], ey[0] - o[0], ex[1] - o[1], ey[1] - o[1], o[0], o[1] };
  }

  /** the same formulas as XAxisSymmetryProjector / YAxisSymmetryProjector */
  static double[] axisMap(boolean pXAxis, boolean pCopyA, double pDistance, double pCentreX, double pCentreY, double pRotation, double pX, double pY) {
    double h = pDistance / 2.0;
    double ang = pRotation * 2.0 * Math.PI / 180.0 / 2.0;
    boolean doRotate = Math.abs(ang) > 1.0e-8;
    double sina = Math.sin(ang), cosa = Math.cos(ang);
    double x = pX, y = pY;
    if (pXAxis) {
      double dx = pX - pCentreX;
      x = pCopyA ? pCentreX + dx + h : pCentreX - dx - h;
    }
    else {
      double dy = pY - pCentreY;
      y = pCopyA ? pCentreY + dy + h : pCentreY - dy - h;
    }
    if (doRotate) {
      double dx = x - pCentreX, dy = y - pCentreY;
      if (pCopyA) {
        x = pCentreX + dx * cosa + dy * sina;
        y = pCentreY + dy * cosa - dx * sina;
      }
      else {
        x = pCentreX + dx * cosa - dy * sina;
        y = pCentreY + dy * cosa + dx * sina;
      }
    }
    return new double[] { x, y };
  }

  static double[] apply(double[] m, double x, double y) {
    return new double[] { m[0] * x + m[1] * y + m[4], m[2] * x + m[3] * y + m[5] };
  }

  static double[] apply(double[] m, double[] p) {
    return apply(m, p[0], p[1]);
  }

  static double[] invert(double[] m) {
    double det = m[0] * m[3] - m[1] * m[2];
    double i00 = m[3] / det, i01 = -m[1] / det, i10 = -m[2] / det, i11 = m[0] / det;
    return new double[] { i00, i01, i10, i11, -(i00 * m[4] + i01 * m[5]), -(i10 * m[4] + i11 * m[5]) };
  }

  // ---------------------------------------------------------------------------------------------
  // wallpaper groups

  /**
   * Dirichlet cell of c for a wallpaper group: the copies of c are op(c) + t for every coset
   * representative op and every lattice vector t. For a point p and each op, the copy nearest to p is found
   * as the lattice vector nearest to p - op(c), with a Gauss-reduced basis: rounding in that basis and
   * checking the 3 x 3 neighbours finds the nearest lattice vector exactly.
   */
  public static class Wallpaper extends SymmetryCut {
    private final WallpaperSymmetry sym;
    private final double[][] ops;
    /** copies op(c) in the local frame */
    private final double[] ocx, ocy;
    private final double cx, cy;
    /** Gauss-reduced basis u, v and its inverse */
    private final double ux, uy, vx, vy, j00, j01, j10, j11;
    private final double[] local = new double[2];

    public Wallpaper(WallpaperSymmetry pSymmetry, double pAngle, double pOffset, double pGap) {
      super(pGap);
      sym = pSymmetry;
      ops = pSymmetry.getOps();
      double[] l = pSymmetry.getLattice();
      // Gauss (Lagrange) reduction
      double ax = l[0], ay = l[1], bx = l[2], by = l[3];
      for (int it = 0; it < 64; it++) {
        if (bx * bx + by * by < ax * ax + ay * ay) {
          double tx = ax, ty = ay;
          ax = bx;
          ay = by;
          bx = tx;
          by = ty;
        }
        double mu = Math.rint((ax * bx + ay * by) / (ax * ax + ay * ay));
        if (mu == 0.0) {
          break;
        }
        bx -= mu * ax;
        by -= mu * ay;
      }
      ux = ax;
      uy = ay;
      vx = bx;
      vy = by;
      double det = ux * vy - vx * uy;
      j00 = vy / det;
      j01 = -vx / det;
      j10 = -uy / det;
      j11 = ux / det;

      // the reference point: direction pAngle, pOffset first-lattice-vector lengths from the centre;
      // moved a little while it is (nearly) fixed by a symmetry, which would make its cell too large
      double s = Math.hypot(l[0], l[1]);
      double off = Math.abs(pOffset);
      if (off < 1.0e-3) {
        off = 1.0e-3;
      }
      double ang = Math.toRadians(pAngle);
      double px = 0.0, py = 0.0;
      ocx = new double[ops.length];
      ocy = new double[ops.length];
      for (int attempt = 0; attempt < 24; attempt++) {
        px = off * s * Math.cos(ang);
        py = off * s * Math.sin(ang);
        fillCopies(px, py);
        if (minSelfDistance(px, py) > 1.0e-4 * s) {
          break;
        }
        ang += Math.toRadians(1.3);
        off *= 0.97;
      }
      cx = px;
      cy = py;
    }

    private void fillCopies(double px, double py) {
      for (int k = 0; k < ops.length; k++) {
        double[] o = ops[k];
        ocx[k] = o[0] * px + o[1] * py + o[4];
        ocy[k] = o[2] * px + o[3] * py + o[5];
      }
    }

    /** the smallest distance from c to another of its copies */
    private double minSelfDistance(double px, double py) {
      double best = Double.MAX_VALUE;
      for (int k = 0; k < ops.length; k++) {
        double wx = px - ocx[k], wy = py - ocy[k];
        double r1 = Math.rint(j00 * wx + j01 * wy), r2 = Math.rint(j10 * wx + j11 * wy);
        for (int i = -1; i <= 1; i++) {
          for (int j = -1; j <= 1; j++) {
            if (k == 0 && r1 + i == 0.0 && r2 + j == 0.0) {
              continue;
            }
            double tx = (r1 + i) * ux + (r2 + j) * vx, ty = (r1 + i) * uy + (r2 + j) * vy;
            double ex = wx - tx, ey = wy - ty;
            best = Math.min(best, Math.sqrt(ex * ex + ey * ey));
          }
        }
      }
      return best;
    }

    @Override
    public boolean keep(double pX, double pY) {
      sym.toLocal(pX, pY, local);
      return keepLocal(local[0], local[1]);
    }

    /** as keep, for a point already in the local frame */
    public boolean keepLocal(double px, double py) {
      double dx = px - cx, dy = py - cy;
      double d0 = dx * dx + dy * dy;
      double g2 = 2.0 * halfGap;
      for (int k = 0; k < ops.length; k++) {
        double wx = px - ocx[k], wy = py - ocy[k];
        double r1 = Math.rint(j00 * wx + j01 * wy), r2 = Math.rint(j10 * wx + j11 * wy);
        for (int i = -1; i <= 1; i++) {
          for (int j = -1; j <= 1; j++) {
            double t1 = r1 + i, t2 = r2 + j;
            double tx = t1 * ux + t2 * vx, ty = t1 * uy + t2 * vy;
            // the copy q = op(c) + t
            double qx = ocx[k] + tx, qy = ocy[k] + ty;
            double qcx = qx - cx, qcy = qy - cy;
            double qc2 = qcx * qcx + qcy * qcy;
            if (qc2 < 1.0e-18) {
              continue; // c itself
            }
            double ex = wx - tx, ey = wy - ty;
            double diff = ex * ex + ey * ey - d0;
            if (diff < 0.0 || (g2 > 0.0 && diff < g2 * Math.sqrt(qc2))) {
              return false;
            }
          }
        }
      }
      return true;
    }

    /** the reference point c in the local frame */
    public double[] getReference() {
      return new double[] { cx, cy };
    }

    /** the Gauss-reduced lattice basis {ux, uy, vx, vy} */
    public double[] getReducedBasis() {
      return new double[] { ux, uy, vx, vy };
    }
  }

  /** the cut for a flame's post symmetry, or null if it has none or the cut is off */
  /**
   * Dihedral symmetry of order n about (centre), mirrors at pMirror + k 180 / n degrees: the cell is a
   * wedge of 180 / n degrees between two neighbouring mirrors, the one containing direction pAngle.
   */
  public static SymmetryCut forDihedral(int pOrder, double pCentreX, double pCentreY, double pMirror, double pAngle, double pGap) {
    int n = Math.max(1, pOrder);
    double m2 = Math.toRadians(2.0 * pMirror);
    double c2 = Math.cos(m2), s2 = Math.sin(m2);
    double a = Math.toRadians(pAngle);
    List<double[]> others = null;
    double cx = 0.0, cy = 0.0;
    for (int attempt = 0; attempt < 24; attempt++) {
      double dx = Math.cos(a), dy = Math.sin(a);
      // the mirror image of c's direction
      double mx = c2 * dx + s2 * dy, my = s2 * dx - c2 * dy;
      others = new ArrayList<double[]>();
      double minDist = Double.MAX_VALUE;
      for (int i = 0; i < n; i++) {
        double r = 2.0 * Math.PI * i / n, cr = Math.cos(r), sr = Math.sin(r);
        if (i > 0) {
          others.add(new double[] { pCentreX + cr * dx - sr * dy, pCentreY + sr * dx + cr * dy });
        }
        others.add(new double[] { pCentreX + cr * mx - sr * my, pCentreY + sr * mx + cr * my });
      }
      cx = pCentreX + dx;
      cy = pCentreY + dy;
      for (double[] q : others) {
        minDist = Math.min(minDist, Math.hypot(q[0] - cx, q[1] - cy));
      }
      if (minDist > 1.0e-3) {
        break;
      }
      // direction along a mirror: turn it off the mirror
      a += Math.toRadians(1.3 * 0.5 / n + 0.11);
    }
    return new Finite(cx, cy, others, pGap);
  }

  /**
   * Dirichlet cell of c for a frieze group: the copies of c are op(c) + k a along the axis. For each op the
   * nearest translate is found by rounding (checked against both neighbours).
   */
  public static class Frieze extends SymmetryCut {
    private final FriezeSymmetry sym;
    private final double[] ocx, ocy;
    private final double cx, cy, a;
    private final double[] local = new double[2];

    public Frieze(FriezeSymmetry pSymmetry, double pAngle, double pOffset, double pGap) {
      super(pGap);
      sym = pSymmetry;
      double[][] ops = pSymmetry.getOps();
      a = pSymmetry.getTranslation();
      double off = Math.abs(pOffset);
      if (off < 1.0e-3) {
        off = 1.0e-3;
      }
      double ang = Math.toRadians(pAngle);
      ocx = new double[ops.length];
      ocy = new double[ops.length];
      double px = 0.0, py = 0.0;
      for (int attempt = 0; attempt < 24; attempt++) {
        px = off * a * Math.cos(ang);
        py = off * a * Math.sin(ang);
        double best = Double.MAX_VALUE;
        for (int k = 0; k < ops.length; k++) {
          double[] o = ops[k];
          ocx[k] = o[0] * px + o[1] * py + o[4];
          ocy[k] = o[2] * px + o[3] * py + o[5];
          double t = Math.rint((px - ocx[k]) / a);
          for (int j = -1; j <= 1; j++) {
            if (k == 0 && t + j == 0.0) {
              continue;
            }
            best = Math.min(best, Math.hypot(px - ocx[k] - (t + j) * a, py - ocy[k]));
          }
        }
        if (best > 1.0e-4 * a) {
          break;
        }
        ang += Math.toRadians(1.3);
        off *= 0.97;
      }
      cx = px;
      cy = py;
    }

    @Override
    public boolean keep(double pX, double pY) {
      sym.toLocal(pX, pY, local);
      return keepLocal(local[0], local[1]);
    }

    public boolean keepLocal(double px, double py) {
      double dx = px - cx, dy = py - cy;
      double d0 = dx * dx + dy * dy;
      double g2 = 2.0 * halfGap;
      for (int k = 0; k < ocx.length; k++) {
        double t = Math.rint((px - ocx[k]) / a);
        for (int j = -1; j <= 1; j++) {
          double qx = ocx[k] + (t + j) * a, qy = ocy[k];
          double qcx = qx - cx, qcy = qy - cy;
          double qc2 = qcx * qcx + qcy * qcy;
          if (qc2 < 1.0e-18) {
            continue;
          }
          double ex = px - qx, ey = py - qy;
          double diff = ex * ex + ey * ey - d0;
          if (diff < 0.0 || (g2 > 0.0 && diff < g2 * Math.sqrt(qc2))) {
            return false;
          }
        }
      }
      return true;
    }

    public double[] getReference() {
      return new double[] { cx, cy };
    }
  }

  /**
   * Hyperbolic tilings: the central tile cut to a fundamental region of its stabiliser. Rotations only
   * (HYPERBOLIC): a wedge of 360 / p degrees starting at Cut angle; with mirrors (HYPERBOLIC_M): the wedge of
   * 180 / p degrees between the mirror through the first edge midpoint and the one through the next vertex.
   * Gap (flame units) is measured in the central tile; its copies shrink with their tiles towards the rim.
   */
  public static class Hyperbolic extends SymmetryCut {
    private final HyperbolicSymmetry sym;
    private final double start, width, gapDisk;
    private final double[][] edges;
    private final double[] disk = new double[2];

    public Hyperbolic(HyperbolicSymmetry pSymmetry, double pAngle, double pGap) {
      super(pGap);
      sym = pSymmetry;
      int p = pSymmetry.getP();
      if (pSymmetry.hasMirrors()) {
        start = 0.0;
        width = Math.PI / p;
      }
      else {
        start = Math.toRadians(pAngle);
        width = 2.0 * Math.PI / p;
      }
      gapDisk = halfGap / pSymmetry.getRadius();
      edges = new double[p][];
      for (int k = 0; k < p; k++) {
        edges[k] = pSymmetry.getEdgeCircle(k);
      }
    }

    @Override
    public boolean keep(double pX, double pY) {
      sym.toDisk(pX, pY, disk);
      return keepDisk(disk[0], disk[1]);
    }

    public boolean keepDisk(double x, double y) {
      double r = Math.hypot(x, y);
      if (r >= 1.0) {
        return false;
      }
      double t = Math.atan2(y, x) - start;
      t -= 2.0 * Math.PI * Math.floor(t / (2.0 * Math.PI));
      if (t >= width) {
        return false;
      }
      if (gapDisk > 0.0) {
        double d1 = t < 0.5 * Math.PI ? r * Math.sin(t) : r;
        double d2 = (width - t) < 0.5 * Math.PI ? r * Math.sin(width - t) : r;
        if (d1 < gapDisk || d2 < gapDisk) {
          return false;
        }
      }
      for (double[] e : edges) {
        if (Math.hypot(x - e[0], y - e[1]) - e[2] < gapDisk) {
          return false;
        }
      }
      return true;
    }
  }

  /**
   * The cut for a flame's post symmetry, or null if it has none or the cut is off. Quasiperiodic tilings
   * cut each copy to its own tile instead (QuasiSymmetry), so there is no source cut for them.
   */
  public static SymmetryCut create(Flame pFlame, RandomCopySymmetry pCopies) {
    if (!isActive(pFlame)) {
      return null;
    }
    double gap = pFlame.getPostSymmetryGap();
    switch (pFlame.getPostSymmetryType()) {
      case POINT:
        if (pFlame.getPostSymmetryOrder() <= 1) {
          return null;
        }
        return forPoint(Math.min(64, pFlame.getPostSymmetryOrder()), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), pFlame.getPostSymmetryCutAngle(), gap);
      case DIHEDRAL:
        return forDihedral(Math.max(1, Math.min(64, pFlame.getPostSymmetryOrder())), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryCutAngle(), gap);
      case X_AXIS:
        return forAxis(true, pFlame.getPostSymmetryDistance(), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryCutAngle(), gap);
      case Y_AXIS:
        return forAxis(false, pFlame.getPostSymmetryDistance(), pFlame.getPostSymmetryCentreX(), pFlame.getPostSymmetryCentreY(), pFlame.getPostSymmetryRotation(), pFlame.getPostSymmetryCutAngle(), gap);
      default:
        if (pCopies instanceof WallpaperSymmetry) {
          return new Wallpaper((WallpaperSymmetry) pCopies, pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryCutOffset(), gap);
        }
        if (pCopies instanceof HyperbolicSymmetry) {
          return new Hyperbolic((HyperbolicSymmetry) pCopies, pFlame.getPostSymmetryCutAngle(), gap);
        }
        if (pCopies instanceof FriezeSymmetry) {
          return new Frieze((FriezeSymmetry) pCopies, pFlame.getPostSymmetryCutAngle(), pFlame.getPostSymmetryCutOffset(), gap);
        }
        return null;
    }
  }
}
